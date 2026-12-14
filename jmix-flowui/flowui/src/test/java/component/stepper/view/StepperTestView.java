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

package component.stepper.view;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.component.stepper.Stepper;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.kit.component.stepper.StepperStep;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;

@Route(value = "stepper-test-view")
@ViewController("StepperTestView")
@ViewDescriptor("stepper-test-view.xml")
public class StepperTestView extends StandardView {

    @ViewComponent
    public Stepper wizard;
    @ViewComponent
    public StepperStep accountStep;
    @ViewComponent
    public StepperStep addressStep;
    @ViewComponent
    public StepperStep optionsStep;
    @ViewComponent
    public StepperStep confirmStep;
    @ViewComponent
    public TypedTextField<String> nameField;
    @ViewComponent
    public TypedTextField<String> cityField;
    @ViewComponent
    public JmixButton backButton;
    @ViewComponent
    public JmixButton nextButton;
    @ViewComponent
    public JmixButton finishButton;
}
