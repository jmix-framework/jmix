/*
 * Copyright 2026 Haulmont.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.jmix.flowui.component.stepper;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEvent;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.shared.Registration;
import io.jmix.core.Messages;
import io.jmix.core.common.util.Preconditions;
import io.jmix.flowui.component.ComponentContainer;
import io.jmix.flowui.component.UiComponentUtils;
import io.jmix.flowui.component.validation.ValidationErrors;
import io.jmix.flowui.fragment.Fragment;
import io.jmix.flowui.fragment.FragmentUtils;
import io.jmix.flowui.kit.action.Action;
import io.jmix.flowui.kit.component.HasActions;
import io.jmix.flowui.kit.component.HasSubParts;
import io.jmix.flowui.kit.component.stepper.JmixStepper;
import io.jmix.flowui.kit.component.stepper.StepperStep;
import io.jmix.flowui.util.OperationResult;
import io.jmix.flowui.util.UnknownOperationResult;
import io.jmix.flowui.view.ViewValidation;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Supplier;

/**
 * A container of ordered steps for step-by-step forms. Shows the content of one step at a time and a header with
 * the steps and their state, owns the navigation between steps and checks a step before the user leaves it
 * forward. Buttons are placed by the developer and bound to the stepper's actions.
 */
public class Stepper extends JmixStepper implements ComponentContainer, HasSubParts, HasActions,
        ApplicationContextAware, InitializingBean {

    protected ApplicationContext applicationContext;
    protected ViewValidation viewValidation;
    protected Messages messages;

    protected StepperActionsSupport actionsSupport;

    protected boolean showValidationErrors = true;
    // Grows with every change of the selected step and with every reset: a completion prevented before it is stale.
    protected int selectionVersion;

    @NullMarked
    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        this.applicationContext = applicationContext;
    }

    @Override
    public void afterPropertiesSet() {
        autowireDependencies();
        initComponentMessages();
    }

    protected void autowireDependencies() {
        viewValidation = applicationContext.getBean(ViewValidation.class);
        messages = applicationContext.getBean(Messages.class);
    }

    protected void initComponentMessages() {
        // The client announces the new current step with them, filling in {number}, {count} and {label}; a step
        // without a label and a description gets the second one.
        getElement().setProperty("announcementTemplate", messages.getMessage("stepper.step.announcement"));
        getElement().setProperty("unlabeledAnnouncementTemplate",
                messages.getMessage("stepper.step.announcementWithoutLabel"));
    }

    /**
     * Completes the current step and selects the next visible step. Does nothing on the last visible step.
     *
     * @return {@link OperationResult#success()} if the next step is selected; {@link OperationResult#fail()} if
     * the current step failed its check or there is no next visible step; if a {@link BeforeStepCompleteEvent}
     * listener prevented the completion, the result the listener chose: by default an unknown result, resolved
     * when the event is resumed
     */
    public OperationResult next() {
        return nextInternal(false, OperationResult::success);
    }

    /**
     * Selects the previous visible step without a check. Does nothing on the first visible step.
     *
     * @return {@link OperationResult#success()} if the previous step is selected; {@link OperationResult#fail()}
     * if there is no previous visible step
     */
    public OperationResult back() {
        StepperStep current = getSelectedStep();
        StepperStep previous = current != null ? getPreviousVisibleStep(current) : null;
        if (previous == null) {
            return OperationResult.fail();
        }

        setSelectedStepInternal(previous, false);
        return OperationResult.success();
    }

    /**
     * Completes the last visible step and fires {@link FinishEvent}. Called on an earlier step, first runs the
     * series of Next up to the last visible step, so the event fires only when every remaining step passes its
     * check.
     *
     * @return {@link OperationResult#success()} if {@link FinishEvent} is fired; {@link OperationResult#fail()}
     * if it is not, for example when a step failed its check; if a {@link BeforeStepCompleteEvent} listener
     * prevented a completion, the result the listener chose: by default an unknown result, resolved when the
     * event is resumed
     */
    public OperationResult finish() {
        StepperStep last = getLastVisibleStep();
        if (last == null || getSelectedStep() == null) {
            return OperationResult.fail();
        }

        return moveForwardTo(last, false, () -> completeStep(last, null, false, () -> {
            // A listener of the completion may have shown a step after the last one.
            if (getLastVisibleStep() != last) {
                return OperationResult.fail();
            }

            fireEvent(new FinishEvent(this, false));
            return OperationResult.success();
        }));
    }

    /**
     * Selects a step. Backward it is one transition without a check. Forward it runs the series of Next up to the
     * step and stops at the first step that fails its check.
     *
     * @param step a visible step of this stepper
     * @return the result of the operation: success once the step is selected, failure when a check refused or a
     * listener moved the selection elsewhere, and an unknown result while a listener keeps a completion prevented
     * @throws IllegalArgumentException if the step is not added to this stepper or is hidden
     */
    public OperationResult setSelectedStep(StepperStep step) {
        Preconditions.checkNotNullArgument(step);
        if (!steps.contains(step)) {
            throw new IllegalArgumentException("The step is not added to this stepper");
        }

        if (!step.isVisible()) {
            throw new IllegalArgumentException("A hidden step cannot be selected");
        }

        StepperStep current = getSelectedStep();
        if (current == step) {
            return OperationResult.success();
        }

        // Without a selected step there is nothing to complete.
        if (current == null || steps.indexOf(step) < steps.indexOf(current)) {
            setSelectedStepInternal(step, false);
            return OperationResult.success();
        }

        return moveForwardTo(step, false, OperationResult::success);
    }

    /**
     * Starts over: selects the first visible step without a check and makes the steps after it unavailable again,
     * as before the user reached them. Fires {@link StepChangeEvent} if the selected step changes. The values
     * entered in the steps are kept.
     */
    public void reset() {
        // A prevented completion does not go on after the reset, even when its step is selected again.
        selectionVersion++;

        StepperStep first = getFirstVisibleStep();
        furthestReachedStep = first;
        setSelectedStepInternal(first, false);
    }

    /**
     * @return {@code true} if a failed step check shows a notification with the errors
     */
    public boolean isShowValidationErrors() {
        return showValidationErrors;
    }

    /**
     * Sets whether a failed step check shows a notification with the errors, as
     * {@link io.jmix.flowui.view.StandardDetailView#setShowValidationErrors(boolean)} does. The first invalid
     * component gets the focus either way.
     *
     * @param showValidationErrors {@code true} to show the notification, {@code false} otherwise
     */
    public void setShowValidationErrors(boolean showValidationErrors) {
        this.showValidationErrors = showValidationErrors;
    }

    /**
     * Adds a listener for {@link BeforeStepCompleteEvent}, fired before a step is completed.
     *
     * @param listener the listener to add
     * @return a registration for removing the listener
     */
    public Registration addBeforeStepCompleteListener(ComponentEventListener<BeforeStepCompleteEvent> listener) {
        return addListener(BeforeStepCompleteEvent.class, listener);
    }

    /**
     * Adds a listener for {@link StepChangeEvent}, fired after the selected step changes.
     *
     * @param listener the listener to add
     * @return a registration for removing the listener
     */
    public Registration addStepChangeListener(ComponentEventListener<StepChangeEvent> listener) {
        return addListener(StepChangeEvent.class, listener);
    }

    /**
     * Adds a listener for {@link FinishEvent}, fired after the last step is completed.
     *
     * @param listener the listener to add
     * @return a registration for removing the listener
     */
    public Registration addFinishListener(ComponentEventListener<FinishEvent> listener) {
        return addListener(FinishEvent.class, listener);
    }

    @Override
    public void addAction(Action action, int index) {
        getActionsSupport().addAction(action, index);
    }

    @Override
    public void removeAction(Action action) {
        getActionsSupport().removeAction(action);
    }

    @Override
    public Collection<Action> getActions() {
        return getActionsSupport().getActions();
    }

    @Nullable
    @Override
    public Action getAction(String id) {
        return getActionsSupport().getAction(id).orElse(null);
    }

    @NullMarked
    @Override
    protected void onStepClick(StepClickEvent event) {
        StepperStep step = event.getStep();
        if (step == null || !step.isVisible()) {
            return;
        }

        int index = steps.indexOf(step);
        if (index < steps.indexOf(getSelectedStep())) {
            setSelectedStepInternal(step, event.isFromClient());
        } else if (furthestReachedStep != null && index <= steps.indexOf(furthestReachedStep)) {
            moveForwardTo(step, event.isFromClient(), OperationResult::success);
        }
    }

    /**
     * Tells assistive technologies which steps are completed. The current and unavailable steps are announced
     * through the current-step and disabled attributes, and a visited step needs no text.
     */
    @NullMarked
    @Nullable
    @Override
    protected String getStateText(StepperStep.State state) {
        return state == StepperStep.State.COMPLETED ? messages.getMessage("stepper.step.completed") : null;
    }

    @NullMarked
    @Override
    protected void onSelectedStepChanged(@Nullable StepperStep fromStep, @Nullable StepperStep toStep,
                                         boolean fromClient) {
        selectionVersion++;

        fireEvent(new StepChangeEvent(this, fromStep, toStep, fromClient));
    }

    /**
     * Also refreshes the actions: which step is first or last can change with any step update.
     */
    @Override
    protected void updateStepStates() {
        super.updateStepStates();

        getActions().forEach(Action::refreshState);
    }

    /**
     * Completes the selected step, selects the next visible step and runs the rest of the operation.
     *
     * @param rest the rest of the operation, run once the next step is selected
     * @return the result of the operation
     */
    protected OperationResult nextInternal(boolean fromClient, Supplier<OperationResult> rest) {
        StepperStep current = getSelectedStep();
        StepperStep next = current != null ? getNextVisibleStep(current) : null;
        if (current == null || next == null) {
            return OperationResult.fail();
        }

        return completeStep(current, next, fromClient, () -> {
            // A listener of the completion may have shown or hidden steps.
            StepperStep nextAfterCompletion = getNextVisibleStep(current);
            if (nextAfterCompletion == null) {
                return OperationResult.fail();
            }

            setSelectedStepInternal(nextAfterCompletion, fromClient);
            return rest.get();
        });
    }

    /**
     * Runs Next hop by hop until the target step is selected, then runs the rest of the operation.
     *
     * @param rest the rest of the operation, run once the target step is selected
     * @return the result of the operation: fails if a hop was refused or a listener moved the selection back or
     * past the target
     */
    protected OperationResult moveForwardTo(StepperStep target, boolean fromClient, Supplier<OperationResult> rest) {
        if (getSelectedStep() == target) {
            return rest.get();
        }

        StepperStep from = getSelectedStep();
        return nextInternal(fromClient, () -> {
            // Steps may have been added or removed while a completion was prevented, so the indexes are taken now.
            int after = steps.indexOf(getSelectedStep());
            if (after <= steps.indexOf(from) || after > steps.indexOf(target)) {
                return OperationResult.fail();
            }

            return moveForwardTo(target, fromClient, rest);
        });
    }

    /**
     * Checks a step and fires {@link BeforeStepCompleteEvent}. If no listener adds errors or prevents the
     * completion, goes on with the operation at once; a prevented completion is kept by the event for
     * {@link BeforeStepCompleteEvent#resume()}.
     *
     * @param goOn the rest of the operation after the step is completed
     * @return the result of the operation
     */
    protected OperationResult completeStep(StepperStep step, @Nullable StepperStep nextStep, boolean fromClient,
                                           Supplier<OperationResult> goOn) {
        if (!validateStep(step)) {
            return OperationResult.fail();
        }

        // A listener, or code run while the completion is prevented, may have selected another step or reset the
        // stepper: the operation does not go on then, even if the step is selected again.
        int version = selectionVersion;
        Supplier<OperationResult> goOnFromStep = () -> selectionVersion == version
                ? goOn.get()
                : OperationResult.fail();

        BeforeStepCompleteEvent event = new BeforeStepCompleteEvent(this, fromClient, step, nextStep, goOnFromStep);
        fireEvent(event);

        if (!event.getErrors().isEmpty()) {
            handleValidationErrors(event.getErrors());
            return OperationResult.fail();
        }

        OperationResult preventedResult = event.stepCompleteResult;
        if (preventedResult == null) {
            return goOnFromStep.get();
        }

        event.postponed = true;
        return preventedResult;
    }

    protected boolean validateStep(StepperStep step) {
        Component content = step.getContent();
        if (content == null) {
            return true;
        }

        List<Component> components = new ArrayList<>();
        collectComponents(content, components);

        ValidationErrors errors = viewValidation.validateUiComponents(components);
        if (errors.isEmpty()) {
            return true;
        }

        handleValidationErrors(errors);
        return false;
    }

    /**
     * Shows the errors of a failed step check, unless {@link #setShowValidationErrors(boolean)} turned it off, and
     * focuses the first invalid component.
     *
     * @param errors the errors to show
     */
    protected void handleValidationErrors(ValidationErrors errors) {
        if (showValidationErrors) {
            viewValidation.showValidationErrors(errors);
        }

        viewValidation.focusProblemComponent(errors);
    }

    /**
     * Collects the component and everything inside it, the fragments at any depth included:
     * {@link UiComponentUtils#getComponents(Component)} does not walk into a fragment nested in a layout.
     *
     * @param component  the component to start from: the content of a step may be a single field
     * @param components the list to add the components to
     */
    protected void collectComponents(Component component, List<Component> components) {
        components.add(component);

        if (UiComponentUtils.isContainer(component) || component instanceof Fragment<?>) {
            for (Component child : UiComponentUtils.getOwnComponents(component)) {
                collectComponents(child, components);
            }
        }
    }

    @NullMarked
    @Override
    public Optional<Component> findOwnComponent(String id) {
        BiPredicate<Component, String> idComparator = getIdComparator();
        return getOwnComponents().stream()
                .filter(component -> idComparator.test(component, id))
                .findAny();
    }

    /**
     * @return the content components of the steps
     */
    @NullMarked
    @Override
    public Collection<Component> getOwnComponents() {
        List<Component> components = new ArrayList<>();
        for (StepperStep step : steps) {
            Component content = step.getContent();
            if (content != null) {
                components.add(content);
            }
        }

        return components;
    }

    /**
     * @param name the step id
     * @return the step with the given id, or {@code null} if not found
     */
    @Nullable
    @Override
    public Object getSubPart(String name) {
        BiPredicate<Component, String> idComparator = getIdComparator();
        return steps.stream()
                .filter(step -> idComparator.test(step, name))
                .findAny()
                .orElse(null);
    }

    /**
     * Returns how to compare component ids: inside a fragment the loader keeps a component's id in the
     * fragment's own storage instead of the element id.
     *
     * @return the id comparator for components of this stepper
     */
    protected BiPredicate<Component, String> getIdComparator() {
        return UiComponentUtils.findFragment(this) == null
                ? UiComponentUtils::sameId
                : FragmentUtils::sameId;
    }

    protected StepperActionsSupport getActionsSupport() {
        if (actionsSupport == null) {
            actionsSupport = createActionsSupport();
        }

        return actionsSupport;
    }

    protected StepperActionsSupport createActionsSupport() {
        return new StepperActionsSupport(this);
    }

    /**
     * Fired before a step is completed: before the user leaves it forward, and on finish. Not fired on the way
     * back. Prevent it to keep the user on the step.
     * <p>
     * A forward header click or {@link Stepper#setSelectedStep(StepperStep)} goes through the steps one Next at a
     * time, so the event fires for every step it passes, including the steps the user has passed before: a listener
     * that asks the user asks again on every pass unless it remembers the answer.
     * <p>
     * Ask the user and go on after the answer:
     * <pre>{@code
     * @Subscribe("wizard")
     * public void onWizardBeforeStepComplete(final Stepper.BeforeStepCompleteEvent event) {
     *     if (event.getStep() == contactsStep && contactsDc.getItems().isEmpty()) {
     *         event.preventStepComplete();
     *
     *         dialogs.createOptionDialog()
     *                 .withText("No contacts are added. Go on?")
     *                 .withActions(
     *                         new DialogAction(DialogAction.Type.YES).withHandler(e -> event.resume()),
     *                         new DialogAction(DialogAction.Type.NO).withHandler(e ->
     *                                 event.resume(OperationResult.fail())))
     *                 .open();
     *     }
     * }
     * }</pre>
     */
    @NullMarked
    public static class BeforeStepCompleteEvent extends ComponentEvent<Stepper> {

        protected final StepperStep step;
        @Nullable
        protected final StepperStep nextStep;
        protected final Supplier<OperationResult> resumeAction;
        protected final ValidationErrors errors = new ValidationErrors();

        @Nullable
        protected OperationResult stepCompleteResult;
        // Set by the stepper when it returns the prevented result: the listeners have returned without errors.
        protected boolean postponed = false;
        protected boolean resumed = false;

        /**
         * @param resumeAction completes the step and goes on with the operation that completes it
         */
        public BeforeStepCompleteEvent(Stepper source, boolean fromClient, StepperStep step,
                                       @Nullable StepperStep nextStep, Supplier<OperationResult> resumeAction) {
            super(source, fromClient);
            this.step = step;
            this.nextStep = nextStep;
            this.resumeAction = resumeAction;
        }

        /**
         * @return the step being completed
         */
        public StepperStep getStep() {
            return step;
        }

        /**
         * @return the step that follows, or {@code null} on finish
         */
        @Nullable
        public StepperStep getNextStep() {
            return nextStep;
        }

        /**
         * Adds errors found by a custom check, as {@link io.jmix.flowui.view.StandardDetailView.ValidationEvent}
         * does for a detail view. The step is not completed: the stepper shows the errors and focuses the first
         * invalid component, as for a failed field check, and the operation fails at once, whether or not the
         * completion is also prevented. Errors added after the listener has returned, while the prevented
         * operation waits, for example from a dialog, end it as soon as they are added, so a later
         * {@link #resume()} does nothing.
         *
         * @param errors the errors to add
         */
        public void addErrors(ValidationErrors errors) {
            Preconditions.checkNotNullArgument(errors);
            this.errors.addAll(errors);

            // Errors added by a listener are handled by the stepper once the listeners have returned.
            if (postponed && !resumed && !this.errors.isEmpty()
                    && stepCompleteResult instanceof UnknownOperationResult unknownResult) {
                resumed = true;
                getSource().handleValidationErrors(this.errors);
                unknownResult.resume(OperationResult.fail());
            }
        }

        /**
         * @return the errors added by the listeners
         */
        public ValidationErrors getErrors() {
            return errors;
        }

        /**
         * Keeps the user on the step for now. The operation that completes the step, that is Next, a forward jump
         * or Finish, returns an unknown result: call {@link #resume()} to complete the step after all and go on,
         * or {@link #resume(OperationResult)} to end the operation with a result.
         */
        public void preventStepComplete() {
            preventStepComplete(new UnknownOperationResult());
        }

        /**
         * Keeps the user on the step and ends the operation that completes the step with the given result.
         *
         * @param result the result of the operation, for example {@link OperationResult#fail()}
         */
        public void preventStepComplete(OperationResult result) {
            Preconditions.checkNotNullArgument(result);
            stepCompleteResult = result;
        }

        /**
         * Completes the step after all, without checking it again, and goes on with the operation that was
         * prevented: selects the next step, runs the rest of a forward jump, or finishes. If another step was selected
         * meanwhile, even if the user came back to this one, or the stepper was reset, nothing changes and the
         * operation fails. Does nothing if the completion was prevented with a
         * result, if errors were added, or if the event was already resumed. Call it after the listener has
         * returned, for example from a dialog; called by a listener before it returns, it takes the prevention back,
         * and the step is completed once the listeners have returned, as if it had not been prevented.
         */
        public void resume() {
            if (!postponed) {
                // The operation has not returned its result yet: resolving it now would lose the outcome
                if (stepCompleteResult instanceof UnknownOperationResult && errors.isEmpty()) {
                    stepCompleteResult = null;
                }
                return;
            }

            if (stepCompleteResult instanceof UnknownOperationResult unknownResult && !resumed && errors.isEmpty()) {
                resumed = true;
                unknownResult.resume(resumeAction.get());
            }
        }

        /**
         * Ends the prevented operation with the given result. The user stays on the step. Does nothing if the
         * completion was prevented with a result, if errors were added, or if the event was already resumed.
         * Called by a listener before it returns, it ends the operation with the result once the listeners have
         * returned, as {@link #preventStepComplete(OperationResult)} does.
         *
         * @param result the result of the operation, for example {@link OperationResult#fail()}
         */
        public void resume(OperationResult result) {
            Preconditions.checkNotNullArgument(result);
            if (!postponed) {
                if (stepCompleteResult instanceof UnknownOperationResult && errors.isEmpty()) {
                    stepCompleteResult = result;
                }
                return;
            }

            if (stepCompleteResult instanceof UnknownOperationResult unknownResult && !resumed && errors.isEmpty()) {
                resumed = true;
                unknownResult.resume(result);
            }
        }

        /**
         * @return {@code true} if a listener kept the user on the step
         */
        public boolean isStepCompletePrevented() {
            return stepCompleteResult != null;
        }
    }

    /**
     * Fired after the selected step changes: on navigation, once per step a forward jump passes; when the first
     * visible step gets selected; when the selected step is hidden or removed. The selection of the first step
     * happens while the view's XML is loaded, before {@code @Subscribe} handlers are attached, so read the
     * initial step with {@link Stepper#getSelectedStep()}.
     */
    @NullMarked
    public static class StepChangeEvent extends ComponentEvent<Stepper> {

        @Nullable
        protected final StepperStep fromStep;
        @Nullable
        protected final StepperStep toStep;

        public StepChangeEvent(Stepper source, @Nullable StepperStep fromStep, @Nullable StepperStep toStep,
                               boolean fromClient) {
            super(source, fromClient);
            this.fromStep = fromStep;
            this.toStep = toStep;
        }

        /**
         * @return the previously selected step, or {@code null} if no step was selected
         */
        @Nullable
        public StepperStep getFromStep() {
            return fromStep;
        }

        /**
         * @return the selected step, or {@code null} if no step is visible any more
         */
        @Nullable
        public StepperStep getToStep() {
            return toStep;
        }
    }

    /**
     * Fired after the last step is completed.
     */
    @NullMarked
    public static class FinishEvent extends ComponentEvent<Stepper> {

        public FinishEvent(Stepper source, boolean fromClient) {
            super(source, fromClient);
        }
    }
}
