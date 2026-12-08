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

import io.jmix.core.Messages;
import io.jmix.flowui.action.ActionType;
import io.jmix.flowui.icon.Icons;
import io.jmix.flowui.kit.icon.JmixFontIcon;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Selects the previous visible step of the target {@link io.jmix.flowui.component.stepper.Stepper}.
 * Disabled on the first visible step.
 */
@ActionType(StepperBackAction.ID)
public class StepperBackAction extends StepperAction<StepperBackAction> {

    public static final String ID = "stepper_back";

    public StepperBackAction() {
        this(ID);
    }

    public StepperBackAction(String id) {
        super(id);
    }

    @Autowired
    protected void setMessages(Messages messages) {
        this.text = messages.getMessage("actions.stepper.Back");
    }

    @Autowired
    protected void setIcons(Icons icons) {
        this.icon = icons.get(JmixFontIcon.STEPPER_BACK_ACTION);
    }

    @Override
    protected boolean isApplicable() {
        return super.isApplicable() && !isFirstStepSelected();
    }

    @Override
    public void execute() {
        checkTarget();

        target.back();
    }
}
