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

    @NullMarked
    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        this.applicationContext = applicationContext;
    }

    @Override
    public void afterPropertiesSet() {
        autowireDependencies();
        initComponent();
    }

    protected void autowireDependencies() {
        viewValidation = applicationContext.getBean(ViewValidation.class);
        messages = applicationContext.getBean(Messages.class);
    }

    protected void initComponent() {
        // The client announces the new current step with it, filling in {number}, {count} and {label}.
        getElement().setProperty("announcementTemplate", messages.getMessage("stepper.step.announcement"));
    }

    /**
     * Completes the current step and selects the next visible step. Does nothing on the last visible step.
     *
     * @return {@link OperationResult#success()} if the next step is selected; {@link OperationResult#fail()} if
     * the current step failed its check, a {@link BeforeStepCompleteEvent} listener prevented its completion, or
     * there is no next visible step
     */
    public OperationResult next() {
        return nextInternal(false) ? OperationResult.success() : OperationResult.fail();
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
     * otherwise, for example when a step failed its check or a {@link BeforeStepCompleteEvent} listener prevented
     * its completion
     */
    public OperationResult finish() {
        StepperStep last = getLastVisibleStep();
        if (last == null || getSelectedStep() == null || !moveForwardTo(last, false)) {
            return OperationResult.fail();
        }

        // A listener of the completion may have shown a step after the last one.
        if (!completeStep(last, null, false) || getLastVisibleStep() != last) {
            return OperationResult.fail();
        }

        fireEvent(new FinishEvent(this, false));
        return OperationResult.success();
    }

    /**
     * Selects a step. Backward it is one transition without a check. Forward it runs the series of Next up to the
     * step and stops at the first step that fails its check.
     *
     * @param step a visible step of this stepper
     * @throws IllegalArgumentException if the step is not added to this stepper or is hidden
     */
    public void setSelectedStep(StepperStep step) {
        Preconditions.checkNotNullArgument(step);
        if (!steps.contains(step)) {
            throw new IllegalArgumentException("The step is not added to this stepper");
        }

        if (!step.isVisible()) {
            throw new IllegalArgumentException("A hidden step cannot be selected");
        }

        StepperStep current = getSelectedStep();
        if (current == step) {
            return;
        }

        // Without a selected step there is nothing to complete.
        if (current == null || steps.indexOf(step) < steps.indexOf(current)) {
            setSelectedStepInternal(step, false);
        } else {
            moveForwardTo(step, false);
        }
    }

    /**
     * Starts over: selects the first visible step without a check and makes the steps after it unavailable again,
     * as before the user reached them. Fires {@link StepChangeEvent} if the selected step changes. The values
     * entered in the steps are kept.
     */
    public void reset() {
        StepperStep first = getFirstVisibleStep();
        furthestReachedStep = first;
        setSelectedStepInternal(first, false);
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
            moveForwardTo(step, event.isFromClient());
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

    protected boolean nextInternal(boolean fromClient) {
        StepperStep current = getSelectedStep();
        if (current == null) {
            return false;
        }

        StepperStep next = getNextVisibleStep(current);
        if (next == null || !completeStep(current, next, fromClient)) {
            return false;
        }

        // A listener of the completion may have shown or hidden steps.
        next = getNextVisibleStep(current);
        if (next == null) {
            return false;
        }

        setSelectedStepInternal(next, fromClient);
        return true;
    }

    /**
     * Runs Next hop by hop until the target step is selected.
     *
     * @return {@code true} if the target step is selected, {@code false} if a hop was refused or a listener moved
     * the selection back or past the target
     */
    protected boolean moveForwardTo(StepperStep target, boolean fromClient) {
        while (getSelectedStep() != target) {
            int before = steps.indexOf(getSelectedStep());
            if (!nextInternal(fromClient)) {
                return false;
            }

            int after = steps.indexOf(getSelectedStep());
            if (after <= before || after > steps.indexOf(target)) {
                return false;
            }
        }

        return true;
    }

    protected boolean completeStep(StepperStep step, @Nullable StepperStep nextStep, boolean fromClient) {
        if (!validateStep(step)) {
            return false;
        }

        BeforeStepCompleteEvent event = new BeforeStepCompleteEvent(this, fromClient, step, nextStep);
        fireEvent(event);
        return !event.isStepCompletePrevented();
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

        viewValidation.showValidationErrors(errors);
        viewValidation.focusProblemComponent(errors);

        return false;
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
     */
    public static class BeforeStepCompleteEvent extends ComponentEvent<Stepper> {

        protected final StepperStep step;
        @Nullable
        protected final StepperStep nextStep;

        protected boolean stepCompletePrevented = false;

        public BeforeStepCompleteEvent(Stepper source, boolean fromClient,
                                       StepperStep step, @Nullable StepperStep nextStep) {
            super(source, fromClient);
            this.step = step;
            this.nextStep = nextStep;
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
         * Keeps the user on the step.
         */
        public void preventStepComplete() {
            stepCompletePrevented = true;
        }

        /**
         * @return {@code true} if a listener kept the user on the step
         */
        public boolean isStepCompletePrevented() {
            return stepCompletePrevented;
        }
    }

    /**
     * Fired after the selected step changes: on navigation, once per step a forward jump passes; when the first
     * visible step gets selected; when the selected step is hidden or removed. The selection of the first step
     * happens while the view's XML is loaded, before {@code @Subscribe} handlers are attached, so read the
     * initial step with {@link Stepper#getSelectedStep()}.
     */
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
    public static class FinishEvent extends ComponentEvent<Stepper> {

        public FinishEvent(Stepper source, boolean fromClient) {
            super(source, fromClient);
        }
    }
}
