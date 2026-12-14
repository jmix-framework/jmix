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

package component_xml_load

import component_xml_load.screen.StepperBrokenFragmentView
import component_xml_load.screen.StepperBrokenNoIdView
import component_xml_load.screen.StepperFragmentView
import component_xml_load.screen.StepperView
import io.jmix.flowui.exception.GuiDevelopmentException
import io.jmix.flowui.kit.component.stepper.JmixStepper
import org.springframework.boot.test.context.SpringBootTest
import test_support.spec.FlowuiTestSpecification

@SpringBootTest
class StepperXmlLoadTest extends FlowuiTestSpecification {

    @Override
    void setup() {
        registerViewBasePackages("component_xml_load.screen")
    }

    def "Load stepper and its steps from XML"() {
        when: "Open the StepperView"
        def view = navigateToView(StepperView)

        then: "Stepper attributes are loaded"
        verifyAll(view.stepperId) {
            ariaLabel.orElse(null) == "Order steps"
            !showValidationErrors
            !headerNavigationEnabled
            orientation == JmixStepper.Orientation.VERTICAL
            element.themeList.containsAll(["small", "completed-success"])
            classNames.containsAll(["cssClassName1", "cssClassName2"])
            width == "30em"
            height == "20em"
            steps == [view.firstStep, view.hiddenStep, view.emptyStep, view.iconContentStep]
            selectedStep.is(view.firstStep)
        }

        and: "Step attributes and contents are loaded"
        verifyAll(view.firstStep) {
            label == "First"
            description == "First description"
            icon != null
            classNames.containsAll(["paymentStep", "wideStep"])
            content != null
            content.is(view.firstContent)
        }
        !view.hiddenStep.visible
        view.hiddenStep.content.is(view.hiddenContent)
        view.hiddenContent.text == "Hidden"
        view.emptyStep.content == null

        and: "A child <icon> is the step's content, not its icon"
        view.iconContentStep.content.is(view.iconContent)
        view.iconContentStep.icon == null
    }

    def "A step with more than one child component fails to load: #viewClass.simpleName"() {
        when: "Open a view whose step has two children, directly or inside a fragment"
        navigateToView(viewClass)

        then:
        def e = thrown(GuiDevelopmentException)
        e.message == message

        where:
        viewClass                 | message
        StepperBrokenFragmentView |"Step 'brokenFragmentStep' must have no more than one child component"
        StepperBrokenNoIdView     | "Step must have no more than one child component"
    }

    def "Steps and their content inside a fragment are found by their fragment ids"() {
        when: "Open a view hosting a fragment with a stepper"
        def fragment = navigateToView(StepperFragmentView).stepperFragment

        then: "The fragment gets its step and the step content injected"
        fragment.fragmentStep.is(fragment.fragmentStepper.steps[0])
        fragment.fragmentStepContent.is(fragment.fragmentStep.content)

        and: "The stepper finds its own component by the fragment id"
        fragment.fragmentStepper.findOwnComponent("fragmentStepContent").orElse(null).is(fragment.fragmentStepContent)

        and: "The layout in the step expands its field found by the fragment id"
        fragment.fragmentStepContent.getFlexGrow(fragment.fragmentStepField) == 1
    }
}
