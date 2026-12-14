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

package io.jmix.flowui.kit.meta.action;

import io.jmix.flowui.kit.meta.StudioAction;
import io.jmix.flowui.kit.meta.StudioUiKit;

@StudioUiKit
interface StudioStepperActions {

    @StudioAction(
            type = "stepper_back",
            description = "Selects the previous step of the stepper",
            classFqn = "io.jmix.flowui.action.stepper.StepperBackAction",
            documentationLink = "%VERSION%/flow-ui/vc/layouts/stepper.html#actions",
            propertyGroups = StudioActionPropertyGroups.StepperBackActionComponent.class)
    void stepperBackAction();

    @StudioAction(
            type = "stepper_next",
            description = "Completes the current step of the stepper and selects the next one",
            classFqn = "io.jmix.flowui.action.stepper.StepperNextAction",
            documentationLink = "%VERSION%/flow-ui/vc/layouts/stepper.html#actions",
            propertyGroups = StudioActionPropertyGroups.StepperNextActionComponent.class)
    void stepperNextAction();

    @StudioAction(
            type = "stepper_finish",
            description = "Completes the last step of the stepper and fires its FinishEvent",
            classFqn = "io.jmix.flowui.action.stepper.StepperFinishAction",
            documentationLink = "%VERSION%/flow-ui/vc/layouts/stepper.html#actions",
            propertyGroups = StudioActionPropertyGroups.StepperFinishActionComponent.class)
    void stepperFinishAction();
}
