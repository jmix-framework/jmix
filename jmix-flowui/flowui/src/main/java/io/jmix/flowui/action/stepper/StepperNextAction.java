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
 * Completes the current step of the target {@link io.jmix.flowui.component.stepper.Stepper} and selects the next
 * visible step. Hidden on the last visible step.
 */
@ActionType(StepperNextAction.ID)
public class StepperNextAction extends StepperAction<StepperNextAction> {

    public static final String ID = "stepper_next";

    public StepperNextAction() {
        this(ID);
    }

    public StepperNextAction(String id) {
        super(id);
    }

    @Autowired
    protected void setMessages(Messages messages) {
        this.text = messages.getMessage("actions.stepper.Next");
    }

    @Autowired
    protected void setIcons(Icons icons) {
        this.icon = icons.get(JmixFontIcon.STEPPER_NEXT_ACTION);
    }

    @Override
    protected void setVisibleInternal(boolean visible) {
        super.setVisibleInternal(visible && !isLastStepSelected());
    }

    @Override
    public void execute() {
        checkTarget();

        target.next();
    }
}
