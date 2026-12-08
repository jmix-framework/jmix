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

package component.stepper

import com.vaadin.flow.component.icon.FontIcon
import component.stepper.view.StepperTestView
import io.jmix.flowui.Actions
import io.jmix.flowui.action.stepper.StepperFinishAction
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import test_support.spec.FlowuiTestSpecification

@SpringBootTest
class StepperActionsTest extends FlowuiTestSpecification {

    @Autowired
    Actions actions

    StepperTestView view

    @Override
    void setup() {
        registerViewBasePackages("component.stepper.view")
        view = navigateToView(StepperTestView)
    }

    def "Action state follows the selected step"() {
        expect: "On the first step"
        !view.wizard.getAction("backAction").enabled
        view.wizard.getAction("nextAction").visible
        !view.wizard.getAction("finishAction").visible

        when: "On the last step"
        view.nameField.value = "Alice"
        view.wizard.setSelectedStep(view.confirmStep)

        then:
        view.wizard.getAction("backAction").enabled
        !view.wizard.getAction("nextAction").visible
        view.wizard.getAction("finishAction").visible
    }

    def "An action bound to the stepper only as its target follows the selected step"() {
        given: "A Finish action that is not added to the stepper"
        def finishAction = (actions.create(StepperFinishAction.ID) as StepperFinishAction).withTarget(view.wizard)

        expect: "On the first step"
        !finishAction.visible

        when: "On the last step"
        view.nameField.value = "Alice"
        view.wizard.setSelectedStep(view.confirmStep)

        then:
        finishAction.visible
    }

    def "Hiding the step after the current one makes the current step the last"() {
        given: "The options step is current"
        view.nameField.value = "Alice"
        view.wizard.setSelectedStep(view.optionsStep)

        when: "The confirm step is hidden"
        view.confirmStep.visible = false

        then:
        !view.wizard.getAction("nextAction").visible
        view.wizard.getAction("finishAction").visible
    }

    def "Hiding the steps before the current one makes the current step the first"() {
        given: "The address step is current"
        view.nameField.value = "Alice"
        view.wizard.next()

        when: "The account step is hidden"
        view.accountStep.visible = false

        then:
        !view.wizard.getAction("backAction").enabled
    }

    def "Without a visible step no action applies, and Finish stays hidden"() {
        when:
        view.wizard.steps.each { it.visible = false }

        then:
        view.wizard.selectedStep == null
        !view.wizard.getAction("backAction").enabled
        !view.wizard.getAction("nextAction").enabled
        view.wizard.getAction("nextAction").visible
        !view.wizard.getAction("finishAction").visible
    }

    def "A removed action no longer targets the stepper"() {
        given:
        def action = view.wizard.getAction("nextAction")

        when:
        view.wizard.removeAction(action)

        then:
        action.target == null
    }

    def "An ActionPerformedEvent listener replaces the default behaviour of an action"() {
        given:
        boolean performed = false
        view.wizard.getAction("nextAction").addActionPerformedListener { performed = true }
        view.nameField.value = "Alice"

        when:
        view.nextButton.click()

        then:
        performed
        view.wizard.selectedStep.is(view.accountStep)
    }

    def "Buttons perform the actions"() {
        given:
        boolean finished = false
        view.wizard.addFinishListener { finished = true }
        view.nameField.value = "Alice"

        when:
        view.nextButton.click()

        then:
        view.wizard.selectedStep.is(view.addressStep)

        when:
        view.backButton.click()

        then:
        view.wizard.selectedStep.is(view.accountStep)

        when:
        view.wizard.setSelectedStep(view.confirmStep)
        view.finishButton.click()

        then:
        finished
    }

    def "Actions have default texts"() {
        expect:
        view.wizard.getAction("backAction").text == "Back"
        view.wizard.getAction("nextAction").text == "Next"
        view.wizard.getAction("finishAction").text == "Finish"
    }

    def "Actions have default icons"() {
        expect:
        iconClassNames("backAction").contains("jmix-font-icon-stepper-back-action")
        iconClassNames("nextAction").contains("jmix-font-icon-stepper-next-action")
        iconClassNames("finishAction").contains("jmix-font-icon-stepper-finish-action")
    }

    List<String> iconClassNames(String actionId) {
        def icon = view.wizard.getAction(actionId).icon
        icon instanceof FontIcon ? (icon as FontIcon).iconClassNames.toList() : []
    }
}
