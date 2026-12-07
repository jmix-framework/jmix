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

package io.jmix.flowui.action.stepper;

import com.vaadin.flow.component.Component;
import io.jmix.flowui.action.ExecutableAction;
import io.jmix.flowui.action.SecuredBaseAction;
import io.jmix.flowui.action.TargetAction;
import io.jmix.flowui.component.stepper.Stepper;
import io.jmix.flowui.kit.action.ActionPerformedEvent;
import io.jmix.flowui.kit.component.stepper.StepperStep;
import io.micrometer.observation.Observation;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * Base class of the actions that drive a {@link Stepper}.
 *
 * @param <A> type of the action
 */
public abstract class StepperAction<A extends StepperAction<A>> extends SecuredBaseAction<A>
        implements TargetAction<Stepper>, ExecutableAction {

    protected Stepper target;

    public StepperAction(String id) {
        super(id);
    }

    @Nullable
    @Override
    public Stepper getTarget() {
        return target;
    }

    @Override
    public void setTarget(@Nullable Stepper target) {
        if (!Objects.equals(this.target, target)) {
            this.target = target;

            refreshState();
        }
    }

    public A withTarget(@Nullable Stepper target) {
        setTarget(target);
        return self();
    }

    /**
     * @deprecated use {@link #perform} instead
     */
    @Deprecated(since = "3.2", forRemoval = true)
    @Override
    public void actionPerform(Component component) {
        // if standard behaviour
        if (!hasListener(ActionPerformedEvent.class)) {
            getUiObservationSupport()
                    .map(support -> support.createActionExecutionObservation(this, component))
                    .orElse(Observation.NOOP)
                    .observe(this::execute);
        } else {
            super.actionPerform(component);
        }
    }

    @Override
    protected boolean isApplicable() {
        return target != null && target.getSelectedStep() != null;
    }

    /**
     * @return {@code true} if the selected step is the first visible step of the target
     */
    protected boolean isFirstStepSelected() {
        if (target == null || target.getSelectedStep() == null) {
            return false;
        }

        for (StepperStep step : target.getSteps()) {
            if (step.isVisible()) {
                return step == target.getSelectedStep();
            }
        }

        return false;
    }

    /**
     * @return {@code true} if the selected step is the last visible step of the target
     */
    protected boolean isLastStepSelected() {
        if (target == null || target.getSelectedStep() == null) {
            return false;
        }

        List<StepperStep> steps = target.getSteps();
        for (int i = steps.size() - 1; i >= 0; i--) {
            if (steps.get(i).isVisible()) {
                return steps.get(i) == target.getSelectedStep();
            }
        }

        return false;
    }

    protected void checkTarget() {
        if (target == null) {
            throw new IllegalStateException(String.format("%s target is not set", getClass().getSimpleName()));
        }
    }
}
