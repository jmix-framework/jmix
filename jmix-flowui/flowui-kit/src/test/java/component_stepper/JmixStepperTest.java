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

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.dom.Element;
import io.jmix.flowui.kit.component.stepper.JmixStepper;
import io.jmix.flowui.kit.component.stepper.StepperStep;
import io.jmix.flowui.kit.component.stepper.StepperStep.State;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JmixStepperTest {

    @Test
    void add_firstVisibleStep_isSelected() {
        TestStepper stepper = new TestStepper();
        StepperStep hidden = step("hidden");
        hidden.setVisible(false);
        StepperStep first = step("first");

        stepper.add(hidden);
        stepper.add(first);

        assertSame(first, stepper.getSelectedStep());
    }

    @Test
    void add_atIndex_keepsStepElementsInStepOrder() {
        TestStepper stepper = new TestStepper();
        StepperStep a = step("a");
        StepperStep c = step("c");
        StepperStep b = step("b");
        stepper.add(a);
        stepper.add(c);

        stepper.add(b, 1);

        assertEquals(List.of(a, b, c), stepper.getSteps());
        List<Element> stepElements = stepper.getElement().getChildren()
                .filter(element -> "jmix-step".equals(element.getTag()))
                .toList();
        assertEquals(List.of(a.getElement(), b.getElement(), c.getElement()), stepElements);
    }

    @Test
    void stepStates_followSelectionAndFurthestReachedStep() {
        TestStepper stepper = new TestStepper();
        StepperStep a = step("a");
        StepperStep b = step("b");
        StepperStep c = step("c");
        StepperStep d = step("d");
        stepper.add(a);
        stepper.add(b);
        stepper.add(c);
        stepper.add(d);

        stepper.select(c);
        stepper.select(b);

        assertEquals(State.COMPLETED, a.getState());
        assertEquals(State.CURRENT, b.getState());
        assertEquals(State.VISITED, c.getState());
        assertEquals(State.UNAVAILABLE, d.getState());
        assertEquals("current", b.getElement().getProperty("state"));
    }

    @Test
    void numberAndLast_countVisibleStepsOnly() {
        TestStepper stepper = new TestStepper();
        StepperStep a = step("a");
        StepperStep b = step("b");
        StepperStep c = step("c");
        stepper.add(a);
        stepper.add(b);
        stepper.add(c);

        b.setVisible(false);

        assertEquals(1, a.getElement().getProperty("number", 0));
        assertEquals(2, c.getElement().getProperty("number", 0));
        assertTrue(c.getElement().getProperty("last", false));

        c.setVisible(false);

        assertTrue(a.getElement().getProperty("last", false));
    }

    @Test
    void setVisible_hidingSelectedStep_selectsNearestVisibleStepBefore() {
        TestStepper stepper = new TestStepper();
        StepperStep a = step("a");
        StepperStep b = step("b");
        StepperStep c = step("c");
        stepper.add(a);
        stepper.add(b);
        stepper.add(c);
        stepper.select(b);

        b.setVisible(false);

        assertSame(a, stepper.getSelectedStep());
    }

    @Test
    void setVisible_hidingSelectedFirstStep_selectsNearestVisibleStepAfter() {
        TestStepper stepper = new TestStepper();
        StepperStep a = step("a");
        StepperStep b = step("b");
        stepper.add(a);
        stepper.add(b);

        a.setVisible(false);

        assertSame(b, stepper.getSelectedStep());
    }

    @Test
    void getSteps_removingEveryStepWhileIterating_removesThemAll() {
        TestStepper stepper = new TestStepper();
        stepper.add(step("a"));
        stepper.add(step("b"));

        stepper.getSteps().forEach(stepper::remove);

        assertTrue(stepper.getSteps().isEmpty());
    }

    @Test
    void remove_selectedStep_selectsNearestVisibleStepBefore() {
        TestStepper stepper = new TestStepper();
        StepperStep a = step("a");
        StepperStep b = step("b");
        StepperStep c = step("c");
        stepper.add(a);
        stepper.add(b);
        stepper.add(c);
        stepper.select(b);

        stepper.remove(b);

        assertSame(a, stepper.getSelectedStep());
        assertFalse(stepper.getElement().getChildren().anyMatch(b.getElement()::equals));
    }

    @Test
    void setSelectedStepInternal_selectedStepAgain_reportsNoChange() {
        TestStepper stepper = new TestStepper();
        StepperStep a = step("a");
        stepper.add(a);
        int changes = stepper.selectionChanges;

        stepper.select(a);

        assertEquals(changes, stepper.selectionChanges);
    }

    @Test
    void content_onlySelectedStepContentIsRenderedAndEnabled() {
        TestStepper stepper = new TestStepper();
        StepperStep a = stepWithContent("a");
        StepperStep b = stepWithContent("b");
        stepper.add(a);
        stepper.add(b);

        assertActiveContent(a);
        assertInactiveContent(b);

        stepper.select(b);

        assertInactiveContent(a);
        assertActiveContent(b);
    }

    @Test
    void setOrientation_sendsTheOrientationToTheClient() {
        TestStepper stepper = new TestStepper();

        stepper.setOrientation(JmixStepper.Orientation.VERTICAL);

        assertEquals("vertical", stepper.getElement().getProperty("orientation"));
    }

    @Test
    void setHeaderNavigationEnabled_sendsItToTheClient() {
        TestStepper stepper = new TestStepper();

        stepper.setHeaderNavigationEnabled(false);

        assertFalse(stepper.getElement().getProperty("headerNavigationEnabled", true));
    }

    @Test
    void remove_furthestReachedStep_keepsTheStepBeforeItReachable() {
        TestStepper stepper = new TestStepper();
        StepperStep a = step("a");
        StepperStep b = step("b");
        StepperStep c = step("c");
        stepper.add(a);
        stepper.add(b);
        stepper.add(c);
        stepper.select(c);
        stepper.select(a);

        stepper.remove(c);

        assertEquals(State.VISITED, b.getState());
    }

    @Test
    void ariaLabelAndLabelledBy_nameTheListOfStepsOnTheClient() {
        TestStepper stepper = new TestStepper();

        stepper.setAriaLabel("Order");
        stepper.setAriaLabelledBy("orderTitle");

        assertEquals("Order", stepper.getElement().getProperty("accessibleName"));
        assertEquals("orderTitle", stepper.getElement().getProperty("accessibleNameRef"));
        assertEquals("Order", stepper.getAriaLabel().orElse(null));
        assertEquals("orderTitle", stepper.getAriaLabelledBy().orElse(null));
        // The host has no role, so the name would be lost on it.
        assertNull(stepper.getElement().getAttribute("aria-label"));
        assertNull(stepper.getElement().getAttribute("aria-labelledby"));
    }

    @Test
    void setContent_attachesTheNewContentAndDetachesTheOldOne() {
        TestStepper stepper = new TestStepper();
        StepperStep a = stepWithContent("a");
        StepperStep b = stepWithContent("b");
        stepper.add(a);
        stepper.add(b);
        Component oldContent = b.getContent();
        Div newContent = new Div();

        b.setContent(newContent);

        assertNotNull(oldContent);
        assertFalse(stepper.getElement().getChildren().anyMatch(oldContent.getElement()::equals));
        assertTrue(stepper.getElement().getChildren().anyMatch(newContent.getElement()::equals));
        assertInactiveContent(b);
    }

    @Test
    void add_stepOfAnotherStepper_isRejected() {
        StepperStep a = step("a");
        new TestStepper().add(a);

        assertThrows(IllegalArgumentException.class, () -> new TestStepper().add(a));
    }

    @Test
    void add_labelAndContent_addsAStepWithThem() {
        TestStepper stepper = new TestStepper();
        Div content = new Div();

        StepperStep step = stepper.add("First", content);

        assertEquals(List.of(step), stepper.getSteps());
        assertEquals("First", step.getLabel());
        assertSame(content, step.getContent());
    }

    @Test
    void setFurthestReachedStep_makesTheStepsUpToItVisited() {
        TestStepper stepper = new TestStepper();
        StepperStep a = step("a");
        StepperStep b = step("b");
        StepperStep c = step("c");
        StepperStep d = step("d");
        stepper.add(a);
        stepper.add(b);
        stepper.add(c);
        stepper.add(d);

        stepper.setFurthestReachedStep(c);

        assertSame(c, stepper.getFurthestReachedStep());
        assertEquals(State.CURRENT, a.getState());
        assertEquals(State.VISITED, b.getState());
        assertEquals(State.VISITED, c.getState());
        assertEquals(State.UNAVAILABLE, d.getState());
    }

    @Test
    void setFurthestReachedStep_beforeTheSelectedStep_keepsTheSelectedStepTheFurthest() {
        TestStepper stepper = new TestStepper();
        StepperStep a = step("a");
        StepperStep b = step("b");
        stepper.add(a);
        stepper.add(b);
        stepper.select(b);

        stepper.setFurthestReachedStep(a);

        assertSame(b, stepper.getFurthestReachedStep());
    }

    @Test
    void setFurthestReachedStep_ofAStepOfAnotherStepper_isRejected() {
        TestStepper stepper = new TestStepper();
        stepper.add(step("a"));

        assertThrows(IllegalArgumentException.class, () -> stepper.setFurthestReachedStep(step("foreign")));
    }

    @Test
    void visibleStepNeighbours_ofAStepOfAnotherStepper_areNull() {
        TestStepper stepper = new TestStepper();
        stepper.add(step("a"));

        StepperStep foreign = step("foreign");

        assertNull(stepper.getNextVisibleStep(foreign));
        assertNull(stepper.getPreviousVisibleStep(foreign));
    }

    static StepperStep step(String id) {
        StepperStep step = new StepperStep();
        step.setId(id);
        return step;
    }

    static StepperStep stepWithContent(String id) {
        StepperStep step = step(id);
        step.setContent(new Div());
        return step;
    }

    static void assertActiveContent(StepperStep step) {
        Component content = step.getContent();
        assertNotNull(content);
        assertFalse(content.getElement().hasAttribute("slot"));
        assertTrue(content.getElement().getNode().isEnabledSelf());
    }

    static void assertInactiveContent(StepperStep step) {
        Component content = step.getContent();
        assertNotNull(content);
        assertEquals("inactive", content.getElement().getAttribute("slot"));
        assertFalse(content.getElement().getNode().isEnabledSelf());
    }
}
