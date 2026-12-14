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

import com.vaadin.flow.component.ComponentUtil
import com.vaadin.flow.signals.local.ValueSignal
import component.stepper.view.StepperFragmentStepView
import component.stepper.view.StepperTestView
import io.jmix.flowui.UiComponents
import io.jmix.flowui.component.stepper.Stepper
import io.jmix.flowui.component.validation.ValidationErrors
import io.jmix.flowui.kit.component.stepper.JmixStepper
import io.jmix.flowui.kit.component.stepper.StepperStep
import io.jmix.flowui.testassist.notification.NotificationInfo
import io.jmix.flowui.testassist.notification.OpenedNotifications
import io.jmix.flowui.util.OperationResult
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import test_support.spec.FlowuiTestSpecification

@SpringBootTest
class StepperTest extends FlowuiTestSpecification {

    @Autowired
    UiComponents uiComponents

    StepperTestView view
    List<String> events = []
    Stepper.BeforeStepCompleteEvent postponed

    @Override
    void setup() {
        registerViewBasePackages("component.stepper.view")
        view = navigateToView(StepperTestView)
        view.wizard.addBeforeStepCompleteListener {
            events << "complete:${id(it.step)}>${it.nextStep == null ? 'none' : id(it.nextStep)}".toString()
        }
        view.wizard.addStepChangeListener {
            events << "change:${id(it.fromStep)}>${id(it.toStep)}:${it.fromClient}".toString()
        }
        view.wizard.addFinishListener { events << "finish" }
    }

    def "Next keeps the user on a step whose field is invalid"() {
        when: "The required name is empty"
        def result = view.wizard.next()

        then: "The step is not completed, and Next reports it"
        view.wizard.selectedStep.is(view.accountStep)
        events.isEmpty()
        result.status == OperationResult.Status.FAIL

        when: "The name is filled"
        view.nameField.value = "Alice"
        result = view.wizard.next()

        then: "The step is completed and the next one selected"
        view.wizard.selectedStep.is(view.addressStep)
        events == ["complete:accountStep>addressStep", "change:accountStep>addressStep:false"]
        result.status == OperationResult.Status.SUCCESS
    }

    def "A failed check shows the notification only while showValidationErrors is on"() {
        given:
        view.wizard.showValidationErrors = false

        when: "The required name is empty"
        view.wizard.next()

        then:
        view.wizard.selectedStep.is(view.accountStep)
        openedNotifications().isEmpty()

        when:
        view.wizard.showValidationErrors = true
        view.wizard.next()

        then:
        openedNotifications().size() == 1
    }

    def "Errors added to BeforeStepCompleteEvent fail the completion and are shown"() {
        given: "A listener finds the name taken and also prevents the completion"
        view.nameField.value = "Alice"
        Stepper.BeforeStepCompleteEvent refused = null
        view.wizard.addBeforeStepCompleteListener {
            refused = it
            def errors = new ValidationErrors()
            errors.add(view.nameField, "The name is taken")
            it.addErrors(errors)
            it.preventStepComplete()
        }

        when:
        def result = view.wizard.next()

        then: "The errors win over the prevention: the operation fails at once"
        view.wizard.selectedStep.is(view.accountStep)
        result.status == OperationResult.Status.FAIL
        openedNotifications().size() == 1
        openedNotifications()[0].message.contains("The name is taken")

        when: "The prevented completion is resumed, for example from a dialog"
        refused.resume()

        then: "The failed operation does not go on"
        view.wizard.selectedStep.is(view.accountStep)
    }

    def "Errors added while the completion is postponed fail the operation at once and are shown"() {
        given: "A listener postpones the completion, for example to run a check in a dialog"
        view.nameField.value = "Alice"
        postponeCompletionOf(view.accountStep)
        def outcome = outcomeOf(view.wizard.next())

        when: "The check finds the name taken after the listener has returned"
        def errors = new ValidationErrors()
        errors.add(view.nameField, "The name is taken")
        postponed.addErrors(errors)

        then: "The errors are shown, and the operation fails without a resume"
        view.wizard.selectedStep.is(view.accountStep)
        outcome == ["fail"]
        openedNotifications().size() == 1
        openedNotifications()[0].message.contains("The name is taken")

        when: "The dialog handler adds more errors and resumes the event"
        postponed.addErrors(errors)
        postponed.resume()

        then: "Nothing changes"
        view.wizard.selectedStep.is(view.accountStep)
        events == ["complete:accountStep>addressStep"]
        outcome == ["fail"]
        openedNotifications().size() == 1
    }

    def "Next checks the fields of a fragment nested in the step content"() {
        given: "The current step is a layout holding a fragment with a required empty field"
        def view = navigateToView(StepperFragmentStepView)

        when:
        view.fragmentWizard.next()

        then:
        view.fragmentWizard.selectedStep.is(view.nestedFragmentStep)
    }

    def "A postponed Next goes on when the event is resumed"() {
        given:
        view.nameField.value = "Alice"
        postponeCompletionOf(view.accountStep)

        when:
        def result = view.wizard.next()
        def outcome = outcomeOf(result)

        then: "The user stays on the step, and the result is not known yet"
        view.wizard.selectedStep.is(view.accountStep)
        result.status == OperationResult.Status.UNKNOWN
        outcome.isEmpty()

        when: "The dialog handler adds what its check found, nothing, and resumes the event"
        postponed.addErrors(new ValidationErrors())
        postponed.resume()

        then: "The step is completed without another event, and the next one selected"
        view.wizard.selectedStep.is(view.addressStep)
        events == ["complete:accountStep>addressStep", "change:accountStep>addressStep:false"]
        outcome == ["success"]

        when: "The event is resumed again"
        postponed.resume()

        then: "Nothing changes"
        view.wizard.selectedStep.is(view.addressStep)
        outcome == ["success"]
    }

    def "A postponed header jump goes on to its target when the event is resumed"() {
        given: "The user reached the last step and went back to the first one"
        reachStep(view.confirmStep)
        clickHeader(view.accountStep)
        postponeCompletionOf(view.addressStep)
        events.clear()

        when: "The user clicks the last step, and the completion of the address step is postponed"
        clickHeader(view.confirmStep)

        then:
        view.wizard.selectedStep.is(view.addressStep)

        when:
        postponed.resume()

        then: "The series goes on from the address step, each hop as the user caused it"
        view.wizard.selectedStep.is(view.confirmStep)
        events == ["complete:accountStep>addressStep", "change:accountStep>addressStep:true",
                   "complete:addressStep>optionsStep", "change:addressStep>optionsStep:true",
                   "complete:optionsStep>confirmStep", "change:optionsStep>confirmStep:true"]
    }

    def "A postponed jump goes on when a step before the current one is removed meanwhile"() {
        given: "A step before the account step, the user on the last step and back on the account step"
        def introStep = step("introStep")
        view.wizard.add(introStep, 0)
        reachStep(view.confirmStep)
        clickHeader(view.accountStep)
        postponeCompletionOf(view.addressStep)
        clickHeader(view.confirmStep)

        when: "The step before is removed while the completion of the address step is postponed"
        view.wizard.remove(introStep)
        postponed.resume()

        then:
        view.wizard.selectedStep.is(view.confirmStep)
    }

    def "A postponed Finish goes on through the remaining steps and finishes when the event is resumed"() {
        given:
        reachAddressStep()
        postponeCompletionOf(view.optionsStep)
        events.clear()

        when:
        def outcome = outcomeOf(view.wizard.finish())

        then:
        view.wizard.selectedStep.is(view.optionsStep)
        outcome.isEmpty()

        when:
        postponed.resume()

        then:
        view.wizard.selectedStep.is(view.confirmStep)
        events == ["complete:addressStep>optionsStep", "change:addressStep>optionsStep:false",
                   "complete:optionsStep>confirmStep", "change:optionsStep>confirmStep:false",
                   "complete:confirmStep>none", "finish"]
        outcome == ["success"]
    }

    def "Resuming a step the user has left changes nothing and fails the operation"() {
        given: "Next on the address step is postponed, and the user goes back"
        reachAddressStep()
        postponeCompletionOf(view.addressStep)
        def outcome = outcomeOf(view.wizard.next())
        view.wizard.back()
        events.clear()

        when:
        postponed.resume()

        then:
        view.wizard.selectedStep.is(view.accountStep)
        events.isEmpty()
        outcome == ["fail"]
    }

    def "A completion prevented with a result ends the operation with it"() {
        given:
        view.nameField.value = "Alice"
        Stepper.BeforeStepCompleteEvent refused = null
        view.wizard.addBeforeStepCompleteListener {
            refused = it
            it.preventStepComplete(OperationResult.fail())
        }

        when:
        def result = view.wizard.next()

        then:
        refused.stepCompletePrevented
        result.status == OperationResult.Status.FAIL

        when: "The event is resumed"
        refused.resume()

        then: "Nothing changes"
        view.wizard.selectedStep.is(view.accountStep)
    }

    def "Resuming with a result ends the operation with it, and the user stays on the step"() {
        given:
        view.nameField.value = "Alice"
        postponeCompletionOf(view.accountStep)
        def outcome = outcomeOf(view.wizard.next())

        when:
        postponed.resume(OperationResult.fail())

        then:
        view.wizard.selectedStep.is(view.accountStep)
        outcome == ["fail"]
    }

    def "Resuming before the listener returns gives Next its result: #resumption"() {
        given: "A listener prevents the completion and resumes at once; a later one notes the selected step"
        view.nameField.value = "Alice"
        view.wizard.addBeforeStepCompleteListener {
            it.preventStepComplete()
            resumption == "resume()" ? it.resume() : it.resume(OperationResult.fail())
        }
        String selectedForLaterListener = null
        view.wizard.addBeforeStepCompleteListener { selectedForLaterListener = id(view.wizard.selectedStep) }

        when:
        def result = view.wizard.next()

        then: "Next returns the outcome, and the step changes, if at all, after every listener has run"
        result.status == status
        id(view.wizard.selectedStep) == selected
        selectedForLaterListener == "accountStep"

        where:
        resumption     || status                         | selected
        "resume()"     || OperationResult.Status.SUCCESS | "addressStep"
        "resume(fail)" || OperationResult.Status.FAIL    | "accountStep"
    }

    def "setSelectedStep returns the result of the move"() {
        when: "Forward past a step whose field is invalid"
        def refused = view.wizard.setSelectedStep(view.addressStep)

        then:
        refused.status == OperationResult.Status.FAIL
        view.wizard.selectedStep.is(view.accountStep)

        when: "Forward once the field is valid, then back"
        view.nameField.value = "Alice"
        def forward = view.wizard.setSelectedStep(view.addressStep)
        def backward = view.wizard.setSelectedStep(view.accountStep)

        then:
        forward.status == OperationResult.Status.SUCCESS
        backward.status == OperationResult.Status.SUCCESS
        view.wizard.selectedStep.is(view.accountStep)
    }

    def "Finish on an earlier step runs the series of Next and stops at the first failing step"() {
        given: "The name is filled, the city is required and empty"
        view.nameField.value = "Alice"
        view.cityField.required = true

        when:
        def result = view.wizard.finish()

        then: "The series stops on the address step and nothing finishes"
        view.wizard.selectedStep.is(view.addressStep)
        !events.contains("finish")
        result.status == OperationResult.Status.FAIL

        when: "The city is filled"
        view.cityField.value = "Samara"
        events.clear()
        result = view.wizard.finish()

        then: "Every remaining step is completed, then the stepper finishes"
        result.status == OperationResult.Status.SUCCESS
        view.wizard.selectedStep.is(view.confirmStep)
        events == ["complete:addressStep>optionsStep", "change:addressStep>optionsStep:false",
                   "complete:optionsStep>confirmStep", "change:optionsStep>confirmStep:false",
                   "complete:confirmStep>none", "finish"]
    }

    def "Back runs no check and fires no BeforeStepCompleteEvent"() {
        given: "The address step is current and its field is invalid"
        reachAddressStep()
        view.cityField.required = true
        events.clear()

        when:
        def result = view.wizard.back()

        then:
        view.wizard.selectedStep.is(view.accountStep)
        events == ["change:addressStep>accountStep:false"]
        result.status == OperationResult.Status.SUCCESS

        when: "Back on the first step"
        result = view.wizard.back()

        then: "Nothing changes, and Back reports it"
        view.wizard.selectedStep.is(view.accountStep)
        result.status == OperationResult.Status.FAIL
    }

    def "A header click forward runs the series of Next and stops at the first failing step"() {
        given: "The user reached the last step and went back to the first one"
        reachStep(view.confirmStep)
        clickHeader(view.accountStep)
        view.cityField.required = true
        events.clear()

        when: "The user clicks the header of the last step"
        clickHeader(view.confirmStep)

        then: "The series stops on the address step: its field check fails before any event"
        view.wizard.selectedStep.is(view.addressStep)
        events == ["complete:accountStep>addressStep", "change:accountStep>addressStep:true"]
    }

    def "The furthest reached step limits header clicks but not setSelectedStep"() {
        given:
        view.nameField.value = "Alice"

        when: "The user clicks a step that was never reached"
        clickHeader(view.optionsStep)

        then:
        view.wizard.selectedStep.is(view.accountStep)

        when: "The developer selects it"
        view.wizard.setSelectedStep(view.optionsStep)

        then: "The series of Next reaches it"
        view.wizard.selectedStep.is(view.optionsStep)
        events.findAll { it.startsWith("change:") } ==
                ["change:accountStep>addressStep:false", "change:addressStep>optionsStep:false"]
    }

    def "Forged header clicks change nothing"() {
        given:
        reachAddressStep()
        view.accountStep.visible = false
        events.clear()

        when: "Clicks for the current step, a hidden completed step, an unreached step and an index out of range"
        clickHeader(view.addressStep)
        clickHeader(view.accountStep)
        clickHeader(view.confirmStep)
        clickIndex(42)

        then:
        view.wizard.selectedStep.is(view.addressStep)
        events.isEmpty()
    }

    def "Header clicks change nothing while header navigation is off, and setSelectedStep still works"() {
        given:
        reachAddressStep()
        view.wizard.headerNavigationEnabled = false
        events.clear()

        when: "The user clicks the completed step before the current one"
        clickHeader(view.accountStep)

        then:
        view.wizard.selectedStep.is(view.addressStep)
        events.isEmpty()

        when: "The developer selects it, and the user clicks the visited step after it"
        view.wizard.setSelectedStep(view.accountStep)
        clickHeader(view.addressStep)

        then: "Only the developer's selection is made"
        view.wizard.selectedStep.is(view.accountStep)
        events == ["change:addressStep>accountStep:false"]
    }

    def "Next and Back skip a hidden step"() {
        given:
        view.nameField.value = "Alice"
        view.addressStep.visible = false

        when:
        view.wizard.next()

        then:
        view.wizard.selectedStep.is(view.optionsStep)

        when:
        view.wizard.back()

        then:
        view.wizard.selectedStep.is(view.accountStep)
    }

    def "setSelectedStep rejects a hidden step"() {
        given:
        view.optionsStep.visible = false

        when:
        view.wizard.setSelectedStep(view.optionsStep)

        then:
        thrown(IllegalArgumentException)
    }

    def "StepChangeEvent reports every change of the selected step, also from and to no step"() {
        given: "A stepper without steps and a listener"
        def stepper = uiComponents.create(Stepper)
        List<String> changes = []
        stepper.addStepChangeListener { changes << "${id(it.fromStep)}>${id(it.toStep)}".toString() }
        def first = step("first")
        def second = step("second")

        when: "Steps are added, the current one is hidden, then the last visible one, then one is shown again"
        stepper.add(first)
        stepper.add(second)
        first.visible = false
        second.visible = false
        first.visible = true

        then:
        changes == ["none>first", "first>second", "second>none", "none>first"]
    }

    def "A step hidden while the previous one is completed is skipped"() {
        given: "Leaving the account step hides the address step"
        view.nameField.value = "Alice"
        view.wizard.addBeforeStepCompleteListener {
            if (it.step.is(view.accountStep)) {
                view.addressStep.visible = false
            }
        }

        when:
        view.wizard.next()

        then:
        view.wizard.selectedStep.is(view.optionsStep)
    }

    def "Next keeps the user on the step when completing it hides every step after it"() {
        given: "Leaving the options step hides the confirm step, the only one after it"
        reachStep(view.optionsStep)
        view.wizard.addBeforeStepCompleteListener {
            if (it.step.is(view.optionsStep)) {
                view.confirmStep.visible = false
            }
        }

        when:
        def result = view.wizard.next()

        then:
        view.wizard.selectedStep.is(view.optionsStep)
        result.status == OperationResult.Status.FAIL
    }

    def "Finish does not finish when completing the last step shows a step after it"() {
        given: "The last step is current and the confirm step is hidden"
        view.nameField.value = "Alice"
        view.confirmStep.visible = false
        view.wizard.setSelectedStep(view.optionsStep)
        view.wizard.addBeforeStepCompleteListener {
            if (it.step.is(view.optionsStep)) {
                view.confirmStep.visible = true
            }
        }
        events.clear()

        when: "Completing the options step shows the confirm step again"
        def result = view.wizard.finish()

        then:
        !events.contains("finish")
        result.status == OperationResult.Status.FAIL
    }

    def "A listener that moves the selection back does not make a forward jump loop"() {
        given: "A listener sends the user back whenever the options step is reached"
        view.nameField.value = "Alice"
        int changes = 0
        view.wizard.addStepChangeListener {
            if (++changes > 20) {
                throw new IllegalStateException("The forward jump does not stop")
            }
            if (it.toStep.is(view.optionsStep)) {
                view.wizard.back()
            }
        }

        when:
        view.wizard.setSelectedStep(view.confirmStep)

        then: "The jump stops where the listener left the user"
        view.wizard.selectedStep.is(view.addressStep)
    }

    def "A forward jump stops when a listener moves the selection past its target"() {
        given: "A listener moves the user from the address step on to the options step"
        view.nameField.value = "Alice"
        view.wizard.addStepChangeListener {
            if (it.toStep.is(view.addressStep)) {
                view.wizard.setSelectedStep(view.optionsStep)
            }
        }

        when: "The developer selects the address step"
        view.wizard.setSelectedStep(view.addressStep)

        then: "The jump does not run on past the options step"
        view.wizard.selectedStep.is(view.optionsStep)
        !events.contains("complete:optionsStep>confirmStep")
    }

    def "Reset selects the first visible step and makes the reached steps unavailable again"() {
        given: "The user reached the last step and went back to the address step"
        reachStep(view.confirmStep)
        clickHeader(view.addressStep)
        events.clear()

        expect:
        view.wizard.furthestReachedStep.is(view.confirmStep)

        when:
        view.wizard.reset()

        then: "The first step is selected without a check, and only it is reached"
        view.wizard.selectedStep.is(view.accountStep)
        view.wizard.furthestReachedStep.is(view.accountStep)
        view.addressStep.state == StepperStep.State.UNAVAILABLE
        view.confirmStep.state == StepperStep.State.UNAVAILABLE
        events == ["change:addressStep>accountStep:false"]
    }

    def "A backward header click reports that it came from the client"() {
        given:
        reachAddressStep()
        events.clear()

        when:
        clickHeader(view.accountStep)

        then:
        events == ["change:addressStep>accountStep:true"]
    }

    def "setSelectedStep rejects a step of another stepper"() {
        given:
        def foreign = step("foreign")
        uiComponents.create(Stepper).add(foreign)

        when:
        view.wizard.setSelectedStep(foreign)

        then:
        thrown(IllegalArgumentException)
    }

    def "Hiding the current step through a visibility signal selects a neighbour"() {
        given: "The address step is current and its visibility is bound to a signal"
        reachAddressStep()
        def visible = new ValueSignal<Boolean>(true)
        view.addressStep.bindVisible(visible)
        events.clear()

        when:
        visible.set(false)

        then:
        view.wizard.selectedStep.is(view.accountStep)
        events == ["change:addressStep>accountStep:false"]
    }

    def "A postponed completion does not go on after the stepper starts over"() {
        given: "Next on the account step is postponed, and the stepper is reset meanwhile"
        view.nameField.value = "Alice"
        postponeCompletionOf(view.accountStep)
        def outcome = outcomeOf(view.wizard.next())
        view.wizard.reset()
        events.clear()

        when:
        postponed.resume()

        then:
        view.wizard.selectedStep.is(view.accountStep)
        events.isEmpty()
        outcome == ["fail"]
    }

    def "A completed step carries a text that tells screen readers it is completed"() {
        when:
        reachAddressStep()

        then:
        view.accountStep.element.getProperty("stateText") == "Completed"
        view.addressStep.element.getProperty("stateText", "") == ""
    }

    def "The client gets the texts that announce the new current step"() {
        expect:
        view.wizard.element.getProperty("announcementTemplate") == "Step {number} of {count}: {label}"
        view.wizard.element.getProperty("unlabeledAnnouncementTemplate") == "Step {number} of {count}"
    }

    void postponeCompletionOf(StepperStep step) {
        view.wizard.addBeforeStepCompleteListener {
            if (it.step.is(step) && postponed == null) {
                postponed = it
                it.preventStepComplete()
            }
        }
    }

    List<NotificationInfo> openedNotifications() {
        applicationContext.getBean(OpenedNotifications).notifications
    }

    static List<String> outcomeOf(OperationResult result) {
        List<String> outcome = []
        result.then { outcome << "success" }.otherwise { outcome << "fail" }
        outcome
    }

    void reachAddressStep() {
        view.nameField.value = "Alice"
        view.wizard.next()
    }

    void reachStep(StepperStep step) {
        view.nameField.value = "Alice"
        view.wizard.setSelectedStep(step)
    }

    void clickHeader(StepperStep step) {
        clickIndex(view.wizard.steps.indexOf(step))
    }

    void clickIndex(int index) {
        ComponentUtil.fireEvent(view.wizard, new JmixStepper.StepClickEvent(view.wizard, true, index))
    }

    StepperStep step(String id) {
        def step = uiComponents.create(StepperStep)
        step.id = id
        step
    }

    static String id(StepperStep step) {
        step == null ? "none" : step.id.orElse("")
    }
}
