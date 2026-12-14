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

package io.jmix.flowui.kit.component.stepper;

import com.google.common.base.Preconditions;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEvent;
import com.vaadin.flow.component.DomEvent;
import com.vaadin.flow.component.EventData;
import com.vaadin.flow.component.HasAriaLabel;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.component.shared.HasThemeVariant;
import com.vaadin.flow.dom.Element;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Server-side component for the {@code <jmix-stepper>} element: ordered {@link StepperStep StepperSteps}, a header
 * that shows every visible step with its state, and the content of the selected step.
 * <p>
 * This class keeps the steps, the selected step, the furthest step reached so far and the state of each step.
 * It applies no navigation rules: a click on a step header only fires {@link StepClickEvent}, unless header
 * navigation is off ({@link #setHeaderNavigationEnabled(boolean)}).
 */
@NullMarked
@Tag("jmix-stepper")
@JsModule("./src/stepper/jmix-stepper.js")
public class JmixStepper extends Component implements HasSize, HasStyle, HasThemeVariant<StepperVariant>,
        HasAriaLabel {

    protected static final String STEPS_SLOT = "steps";
    protected static final String INACTIVE_CONTENT_SLOT = "inactive";

    protected final List<StepperStep> steps = new ArrayList<>();

    @Nullable
    protected StepperStep selectedStep;
    @Nullable
    protected StepperStep furthestReachedStep;

    protected Orientation orientation = Orientation.HORIZONTAL;
    protected boolean headerNavigationEnabled = true;

    public JmixStepper() {
        initComponent();
    }

    protected void initComponent() {
        getElement().setProperty("orientation", orientation.getValue());

        addListener(StepClickEvent.class, event -> {
            // The client sends no clicks with header navigation off, and a request sent anyway changes nothing
            if (headerNavigationEnabled) {
                onStepClick(event);
            }
        });
    }

    /**
     * @return an unmodifiable copy of the list of all steps, hidden ones included, so that steps can be added or
     * removed while iterating it
     */
    public List<StepperStep> getSteps() {
        return List.copyOf(steps);
    }

    /**
     * Adds a step after the existing ones. The first visible step added becomes the selected step.
     *
     * @param step the step to add
     */
    public void add(StepperStep step) {
        add(step, steps.size());
    }

    /**
     * Inserts a step at the given position. The first visible step added becomes the selected step.
     *
     * @param step  the step to add
     * @param index the position of the step among all steps
     */
    public void add(StepperStep step, int index) {
        Preconditions.checkNotNull(step, "Step cannot be null");
        Preconditions.checkArgument(step.getStepper() == null, "The step is already added to a stepper");
        Preconditions.checkPositionIndex(index, steps.size());

        attachStepElement(step, index);
        steps.add(index, step);
        step.setStepper(this);
        attachContent(step);

        if (selectedStep == null && step.isVisible()) {
            setSelectedStepInternal(step, false);
        } else {
            updateContent();
            updateStepStates();
        }
    }

    /**
     * Creates a step with the given label and content and adds it after the existing ones.
     *
     * @param label   the step label, or {@code null} for a step without a label
     * @param content the content of the step, or {@code null} for a step without content
     * @return the added step
     */
    public StepperStep add(@Nullable String label, @Nullable Component content) {
        StepperStep step = new StepperStep();
        step.setLabel(label);
        step.setContent(content);

        add(step);
        return step;
    }

    /**
     * Removes a step. Removing the selected step selects the nearest visible step before it, or after it when
     * there is none before.
     *
     * @param step the step to remove
     */
    public void remove(StepperStep step) {
        Preconditions.checkNotNull(step, "Step cannot be null");
        int index = steps.indexOf(step);
        Preconditions.checkArgument(index >= 0, "The step is not added to this stepper");

        boolean selected = step == selectedStep;
        StepperStep replacement = selected ? findReplacementStep(step) : null;
        if (step == furthestReachedStep) {
            furthestReachedStep = index > 0 ? steps.get(index - 1) : null;
        }

        steps.remove(index);
        step.setStepper(null);
        step.getElement().removeAttribute("slot");
        getElement().removeChild(step.getElement());
        detachContent(step.getContent());

        if (selected) {
            setSelectedStepInternal(replacement, false);
        } else {
            updateStepStates();
        }
    }

    /**
     * @return the selected step, or {@code null} if no step is visible
     */
    @Nullable
    public StepperStep getSelectedStep() {
        return selectedStep;
    }

    /**
     * Returns the furthest step selected so far: the steps up to it show as completed or visited, the steps after
     * it as unavailable.
     *
     * @return the furthest reached step, or {@code null} if no step has been selected
     */
    @Nullable
    public StepperStep getFurthestReachedStep() {
        return furthestReachedStep;
    }

    /**
     * Sets the furthest reached step, for example when the steps edit existing data or a saved draft is restored:
     * the steps after the selected one up to it show as visited. A step before the selected one leaves the selected
     * step the furthest.
     *
     * @param step a step of this stepper
     * @throws IllegalArgumentException if the step is not added to this stepper
     */
    public void setFurthestReachedStep(StepperStep step) {
        Preconditions.checkNotNull(step, "Step cannot be null");
        int index = steps.indexOf(step);
        Preconditions.checkArgument(index >= 0, "The step is not added to this stepper");

        int selectedIndex = selectedStep != null ? steps.indexOf(selectedStep) : -1;
        furthestReachedStep = index >= selectedIndex ? step : selectedStep;
        updateStepStates();
    }

    /**
     * @return the first visible step, or {@code null} if no step is visible
     */
    @Nullable
    public StepperStep getFirstVisibleStep() {
        return steps.stream()
                .filter(Component::isVisible)
                .findFirst()
                .orElse(null);
    }

    /**
     * @return the last visible step, or {@code null} if no step is visible
     */
    @Nullable
    public StepperStep getLastVisibleStep() {
        for (int i = steps.size() - 1; i >= 0; i--) {
            if (steps.get(i).isVisible()) {
                return steps.get(i);
            }
        }

        return null;
    }

    /**
     * @param step a step of this stepper
     * @return the nearest visible step after the given one, or {@code null} if there is none or the step is not
     * added to this stepper
     */
    @Nullable
    public StepperStep getNextVisibleStep(StepperStep step) {
        int index = steps.indexOf(step);
        if (index < 0) {
            return null;
        }

        for (int i = index + 1; i < steps.size(); i++) {
            if (steps.get(i).isVisible()) {
                return steps.get(i);
            }
        }

        return null;
    }

    /**
     * @param step a step of this stepper
     * @return the nearest visible step before the given one, or {@code null} if there is none or the step is not
     * added to this stepper
     */
    @Nullable
    public StepperStep getPreviousVisibleStep(StepperStep step) {
        for (int i = steps.indexOf(step) - 1; i >= 0; i--) {
            if (steps.get(i).isVisible()) {
                return steps.get(i);
            }
        }

        return null;
    }

    /**
     * @return the orientation of the header
     */
    public Orientation getOrientation() {
        return orientation;
    }

    /**
     * Sets the orientation of the header: a row above the content, or a column beside it.
     *
     * @param orientation the orientation
     */
    public void setOrientation(Orientation orientation) {
        Preconditions.checkNotNull(orientation, "Orientation cannot be null");

        this.orientation = orientation;
        getElement().setProperty("orientation", orientation.getValue());
    }

    /**
     * @return whether the user can select a step in the header
     * @see #setHeaderNavigationEnabled(boolean)
     */
    public boolean isHeaderNavigationEnabled() {
        return headerNavigationEnabled;
    }

    /**
     * Sets whether the user can select a completed or visited step in the header, by a click or by Enter or Space on
     * it. With header navigation off, the header only shows the steps and their states: the steps are not buttons
     * and not tab stops, and a click on them changes nothing. Navigation in other ways, such as Next and Back, is not
     * affected. Header navigation is on by default.
     *
     * @param headerNavigationEnabled {@code true} to let the user select a step in the header, {@code false}
     *                                otherwise
     */
    public void setHeaderNavigationEnabled(boolean headerNavigationEnabled) {
        this.headerNavigationEnabled = headerNavigationEnabled;
        getElement().setProperty("headerNavigationEnabled", headerNavigationEnabled);
    }

    /**
     * Sets the accessible name of the list of steps. The list is rendered inside the component, which has no role
     * itself, so the name goes to the list on the client instead of the {@code aria-label} attribute of the host.
     *
     * @param ariaLabel the accessible name, or {@code null} to remove it
     */
    @Override
    public void setAriaLabel(@Nullable String ariaLabel) {
        getElement().setProperty("accessibleName", ariaLabel);
    }

    @Override
    public Optional<String> getAriaLabel() {
        return Optional.ofNullable(getElement().getProperty("accessibleName"));
    }

    /**
     * Sets the id of the element whose text names the list of steps. The client refers to the element itself: an id
     * reference cannot reach into the component, where the list is rendered. The client looks the element up when
     * the reference is set or the stepper is first shown, so an element added to the page later is not found.
     *
     * @param ariaLabelledBy the id of the naming element, or {@code null} to remove the reference
     */
    @Override
    public void setAriaLabelledBy(@Nullable String ariaLabelledBy) {
        getElement().setProperty("accessibleNameRef", ariaLabelledBy);
    }

    @Override
    public Optional<String> getAriaLabelledBy() {
        return Optional.ofNullable(getElement().getProperty("accessibleNameRef"));
    }

    /**
     * Selects a step without any check and calls {@link #onSelectedStepChanged} if the selection changed.
     *
     * @param step       the step to select, or {@code null} if no step is visible
     * @param fromClient whether the user caused the change in the header
     */
    protected void setSelectedStepInternal(@Nullable StepperStep step, boolean fromClient) {
        StepperStep fromStep = selectedStep;
        selectedStep = step;

        if (step != null
                && (furthestReachedStep == null || steps.indexOf(step) > steps.indexOf(furthestReachedStep))) {
            furthestReachedStep = step;
        }

        updateContent();
        updateStepStates();

        if (fromStep != step) {
            onSelectedStepChanged(fromStep, step, fromClient);
        }
    }

    /**
     * Called after every change of the selected step. Does nothing on this level: subclasses fire their
     * events here.
     *
     * @param fromStep   the previously selected step, or {@code null} if no step was selected
     * @param toStep     the selected step, or {@code null} if no step is visible any more
     * @param fromClient whether the user caused the change in the header
     */
    protected void onSelectedStepChanged(@Nullable StepperStep fromStep, @Nullable StepperStep toStep,
                                         boolean fromClient) {
        // No events on this level.
    }

    protected void onStepVisibilityChanged(StepperStep step) {
        if (step == selectedStep && !step.isVisible()) {
            setSelectedStepInternal(findReplacementStep(step), false);
        } else if (selectedStep == null && step.isVisible()) {
            setSelectedStepInternal(getFirstVisibleStep(), false);
        } else {
            updateStepStates();
        }
    }

    protected void onStepContentChanged(StepperStep step, @Nullable Component oldContent) {
        detachContent(oldContent);
        attachContent(step);
        updateContent();
    }

    /**
     * Handles a click on a step header. Does nothing on this level: navigation rules belong to subclasses. Not called
     * while header navigation is off.
     *
     * @param event the click event
     */
    protected void onStepClick(StepClickEvent event) {
        // No navigation rules on this level.
    }

    protected void attachStepElement(StepperStep step, int index) {
        step.getElement().setAttribute("slot", STEPS_SLOT);

        if (index < steps.size()) {
            Element nextStepElement = steps.get(index).getElement();
            getElement().insertChild(getElement().indexOfChild(nextStepElement), step.getElement());
        } else {
            getElement().appendChild(step.getElement());
        }
    }

    protected void attachContent(StepperStep step) {
        Component content = step.getContent();
        if (content != null) {
            getElement().appendChild(content.getElement());
        }
    }

    protected void detachContent(@Nullable Component content) {
        if (content != null && getElement().equals(content.getElement().getParent())) {
            content.getElement().removeAttribute("slot");
            getElement().removeChild(content.getElement());
        }
    }

    /**
     * Shows and enables the content of the selected step. Moves the content of every other step to a slot that
     * is not rendered and disables it at the node level, so the client cannot change it.
     */
    protected void updateContent() {
        for (StepperStep step : steps) {
            Component content = step.getContent();
            if (content == null) {
                continue;
            }

            Element contentElement = content.getElement();
            if (step == selectedStep) {
                contentElement.removeAttribute("slot");
                contentElement.setEnabled(true);
            } else {
                contentElement.setAttribute("slot", INACTIVE_CONTENT_SLOT);
                // Can't use setEnabled(false): it would also mark the elements as disabled in the DOM.
                contentElement.getNode().setEnabled(false);
            }
        }
    }

    /**
     * Sends the state, its text for assistive technologies, the number and the last-step flag of every step to
     * the client.
     */
    protected void updateStepStates() {
        int selectedIndex = selectedStep != null ? steps.indexOf(selectedStep) : -1;
        int furthestIndex = furthestReachedStep != null ? steps.indexOf(furthestReachedStep) : -1;
        StepperStep lastVisibleStep = getLastVisibleStep();

        int number = 0;
        for (int i = 0; i < steps.size(); i++) {
            StepperStep step = steps.get(i);
            if (step.isVisible()) {
                number++;
            }

            StepperStep.State state = getStepState(i, selectedIndex, furthestIndex);
            String stateText = getStateText(state);

            Element element = step.getElement();
            element.setProperty("number", number);
            element.setProperty("last", step == lastVisibleStep);
            element.setProperty("stateText", stateText != null ? stateText : "");
            step.setState(state);
        }
    }

    /**
     * Returns the text that tells assistive technologies the state of a step, for example that it is completed.
     * The text is not shown on screen. Returns {@code null} on this level: subclasses provide localized texts.
     *
     * @param state the state of a step
     * @return the text, or {@code null} for no text
     */
    @Nullable
    protected String getStateText(StepperStep.State state) {
        return null;
    }

    protected StepperStep.State getStepState(int index, int selectedIndex, int furthestIndex) {
        if (index == selectedIndex) {
            return StepperStep.State.CURRENT;
        } else if (index < selectedIndex) {
            return StepperStep.State.COMPLETED;
        } else if (index <= furthestIndex) {
            return StepperStep.State.VISITED;
        } else {
            return StepperStep.State.UNAVAILABLE;
        }
    }

    @Nullable
    protected StepperStep findReplacementStep(StepperStep step) {
        StepperStep previous = getPreviousVisibleStep(step);
        return previous != null ? previous : getNextVisibleStep(step);
    }

    /**
     * Orientation of the stepper header.
     */
    public enum Orientation {

        /**
         * The headers in a row above the content.
         */
        HORIZONTAL("horizontal"),

        /**
         * The headers in a column on the inline-start side of the content.
         */
        VERTICAL("vertical");

        private final String value;

        Orientation(String value) {
            this.value = value;
        }

        /**
         * @return the value of the {@code orientation} property of the client component
         */
        public String getValue() {
            return value;
        }
    }

    /**
     * Fired when the user clicks a step header, or presses Enter or Space on it, for a completed or visited step.
     */
    @DomEvent("jmix-stepper-step-click")
    public static class StepClickEvent extends ComponentEvent<JmixStepper> {

        protected final int stepIndex;

        public StepClickEvent(JmixStepper source, boolean fromClient,
                              @EventData("event.detail.index") int stepIndex) {
            super(source, fromClient);
            this.stepIndex = stepIndex;
        }

        /**
         * @return the index of the step among all steps, hidden ones included
         */
        public int getStepIndex() {
            return stepIndex;
        }

        /**
         * @return the clicked step, or {@code null} if the index is out of range
         */
        @Nullable
        public StepperStep getStep() {
            List<StepperStep> steps = getSource().getSteps();
            return stepIndex >= 0 && stepIndex < steps.size() ? steps.get(stepIndex) : null;
        }
    }
}
