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

package component_stepper;

import io.jmix.flowui.kit.component.stepper.JmixStepper;
import io.jmix.flowui.kit.component.stepper.StepperStep;
import org.jspecify.annotations.Nullable;

class TestStepper extends JmixStepper {

    int selectionChanges;

    void select(StepperStep step) {
        setSelectedStepInternal(step, false);
    }

    @Override
    protected void onSelectedStepChanged(@Nullable StepperStep fromStep, @Nullable StepperStep toStep,
                                         boolean fromClient) {
        selectionChanges++;
    }
}
