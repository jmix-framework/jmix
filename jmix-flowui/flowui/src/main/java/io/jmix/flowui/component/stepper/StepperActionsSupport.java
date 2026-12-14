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

import io.jmix.flowui.action.stepper.StepperAction;
import io.jmix.flowui.kit.action.Action;
import io.jmix.flowui.kit.component.delegate.AbstractActionsHolderSupport;
import org.jspecify.annotations.NullMarked;

/**
 * Keeps the actions of a {@link Stepper} and sets the stepper as the target of its {@link StepperAction}s.
 */
@NullMarked
public class StepperActionsSupport extends AbstractActionsHolderSupport<Stepper> {

    public StepperActionsSupport(Stepper component) {
        super(component);
    }

    @Override
    protected void attachAction(Action action) {
        super.attachAction(action);

        if (action instanceof StepperAction<?> stepperAction) {
            stepperAction.setTarget(component);
        }
    }

    @Override
    protected void detachAction(Action action) {
        super.detachAction(action);

        if (action instanceof StepperAction<?> stepperAction) {
            stepperAction.setTarget(null);
        }
    }
}
