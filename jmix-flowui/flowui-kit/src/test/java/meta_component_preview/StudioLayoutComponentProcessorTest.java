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

package meta_component_preview;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Text;
import com.vaadin.flow.component.accordion.Accordion;
import com.vaadin.flow.component.accordion.AccordionPanel;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.NativeDetails;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.html.NativeForm;
import com.vaadin.flow.component.html.Table;
import com.vaadin.flow.component.html.TableBody;
import com.vaadin.flow.component.html.TableCaption;
import com.vaadin.flow.component.html.TableColumn;
import com.vaadin.flow.component.html.TableColumnGroup;
import com.vaadin.flow.component.html.TableDataCell;
import com.vaadin.flow.component.html.TableFoot;
import com.vaadin.flow.component.html.TableHead;
import com.vaadin.flow.component.html.TableHeaderCell;
import com.vaadin.flow.component.html.TableRow;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.splitlayout.SplitLayout;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import io.jmix.flowui.kit.component.stepper.JmixStepper;
import io.jmix.flowui.kit.component.stepper.StepperStep;
import io.jmix.flowui.kit.meta.component.preview.processor.StudioLayoutComponentProcessor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StudioLayoutComponentProcessorTest {

    final StudioLayoutComponentProcessor processor = new StudioLayoutComponentProcessor();

    @Test
    void testSupportsScrollerSplitLayoutAccordionDetailsAndGenericHasComponents() {
        assertTrue(processor.isSupported(new Scroller()));
        assertTrue(processor.isSupported(new SplitLayout()));
        assertTrue(processor.isSupported(new Accordion()));
        assertTrue(processor.isSupported(new Details()));
        assertTrue(processor.isSupported(new VerticalLayout()));
    }

    /**
     * Regression: Vaadin's {@code Tabs} declares its own {@code add}/{@code addComponentAtIndex}
     * instead of implementing {@code HasComponents}, so a plain {@code <tabs>} used to match no
     * branch at all - the tab processor only accepts a {@code TabSheet} parent - and silently
     * swallowed its {@code <tab>} children, previewing as an empty tab bar.
     */
    @Test
    void testTabsAcceptsTabChildrenAtIndexAndRemovesThem() {
        Tabs tabs = new Tabs();
        Tab first = new Tab("first");
        Tab second = new Tab("second");

        assertTrue(processor.isSupported(tabs));
        assertTrue(processor.addChild(tabs, second, -1));
        assertTrue(processor.addChild(tabs, first, 0));

        assertEquals(2, tabs.getComponentCount());
        assertEquals(0, tabs.getIndexOf(first));
        assertEquals(1, tabs.getIndexOf(second));

        assertTrue(processor.removeChild(tabs, first));
        assertEquals(1, tabs.getComponentCount());
    }

    /**
     * Same defect class as {@code Tabs}: {@code NativeDetails} extends {@code HtmlComponent}, not
     * {@code HasComponents}, so its single declared child was dropped and the {@code <details>}
     * previewed with nothing but its summary.
     */
    @Test
    void testNativeDetailsAcceptsItsSingleChild() {
        NativeDetails details = new NativeDetails();
        details.setSummaryText("Native details");
        Span child = new Span("inside details");

        assertTrue(processor.isSupported(details));
        assertTrue(processor.addChild(details, child, -1));

        assertEquals(child, details.getContent());

        // Vaadin rejects setContent(null), so removal detaches the element instead.
        assertTrue(processor.removeChild(details, child));
        assertTrue(child.getElement().getParent() == null);
    }

    @Test
    void testDoesNotSupportComponentWithoutAChildSlot() {
        Component leaf = new Text("leaf");
        assertFalse(processor.isSupported(leaf));
        assertFalse(processor.addChild(leaf, new Div(), -1));
        assertFalse(processor.removeChild(leaf, new Div()));
    }

    @Test
    void testScrollerAddSetsSingleContentAndRemoveClearsIt() {
        Scroller scroller = new Scroller();
        Div content = new Div();

        assertTrue(processor.addChild(scroller, content, -1));
        assertEquals(content, scroller.getContent());

        assertTrue(processor.removeChild(scroller, content));
        assertNull(scroller.getContent());
    }

    @Test
    void testSplitLayoutFillsPrimaryThenSecondaryAndRemoveDetaches() {
        SplitLayout splitLayout = new SplitLayout();
        Div first = new Div();
        Div second = new Div();

        assertTrue(processor.addChild(splitLayout, first, -1));
        assertEquals(first, splitLayout.getPrimaryComponent());

        assertTrue(processor.addChild(splitLayout, second, -1));
        assertEquals(second, splitLayout.getSecondaryComponent());

        assertTrue(processor.removeChild(splitLayout, first));
        assertNull(splitLayout.getPrimaryComponent());
        assertEquals(second, splitLayout.getSecondaryComponent());
    }

    @Test
    void testAccordionAddsPanelAndRemoveDetachesIt() {
        Accordion accordion = new Accordion();
        AccordionPanel panel = new AccordionPanel("summary", new Div());

        assertTrue(processor.addChild(accordion, panel, -1));
        assertTrue(accordion.getChildren().anyMatch(component -> component == panel));

        assertTrue(processor.removeChild(accordion, panel));
        assertTrue(accordion.getChildren().noneMatch(component -> component == panel));
    }

    @Test
    void testAccordionRejectsNonPanelChild() {
        Accordion accordion = new Accordion();
        assertFalse(processor.addChild(accordion, new Div(), -1));
    }

    @Test
    void testDetailsAddsAndRemovesContentLikeGenericHasComponents() {
        Details details = new Details();
        Div content = new Div();

        assertTrue(processor.addChild(details, content, -1));
        assertTrue(details.getContent().anyMatch(component -> component == content));

        assertTrue(processor.removeChild(details, content));
        assertTrue(details.getContent().noneMatch(component -> component == content));
    }

    @Test
    void testGenericHasComponentsAppendsWhenIndexNegative() {
        VerticalLayout layout = new VerticalLayout();
        Div first = new Div();
        Div second = new Div();
        layout.add(first);

        assertTrue(processor.addChild(layout, second, -1));

        assertEquals(List.of(first, second), layout.getChildren().toList());
    }

    @Test
    void testGenericHasComponentsInsertsAtIndex() {
        VerticalLayout layout = new VerticalLayout();
        Div first = new Div();
        Div second = new Div();
        layout.add(first);

        assertTrue(processor.addChild(layout, second, 0));

        assertEquals(List.of(second, first), layout.getChildren().toList());
    }

    @Test
    void testGenericHasComponentsRemoveDetaches() {
        VerticalLayout layout = new VerticalLayout();
        Div child = new Div();
        layout.add(child);

        assertTrue(processor.removeChild(layout, child));

        assertTrue(layout.getChildren().noneMatch(component -> component == child));
    }

    @Test
    void testStepperAcceptsStepsAndStepAcceptsContent() {
        JmixStepper stepper = new JmixStepper();
        StepperStep first = new StepperStep();
        StepperStep second = new StepperStep();
        Div content = new Div();

        assertTrue(processor.isSupported(stepper));
        assertTrue(processor.addChild(stepper, second, -1));
        assertTrue(processor.addChild(stepper, first, 0));
        assertFalse(processor.addChild(stepper, new Div(), -1));
        assertEquals(List.of(first, second), stepper.getSteps());

        assertTrue(processor.isSupported(first));
        assertTrue(processor.addChild(first, content, -1));
        assertSame(content, first.getContent());

        assertTrue(processor.removeChild(first, content));
        assertNull(first.getContent());
        assertTrue(processor.removeChild(stepper, second));
        assertEquals(List.of(first), stepper.getSteps());
    }

    @Test
    void testStepContentMovedToAnotherStepBeforeItIsRemovedStaysThere() {
        JmixStepper stepper = new JmixStepper();
        StepperStep first = new StepperStep();
        StepperStep second = new StepperStep();
        Div content = new Div();
        processor.addChild(stepper, first, -1);
        processor.addChild(stepper, second, -1);
        processor.addChild(first, content, -1);

        // Studio adds the component to its new parent first and then removes it from the old one
        assertTrue(processor.addChild(second, content, -1));
        processor.removeChild(first, content);

        assertNull(first.getContent());
        assertSame(content, second.getContent());
        assertSame(stepper, content.getParent().orElse(null));
    }

    @Test
    void testStepperSelectsTheFirstStepOnInsertionAndMovesAStepAddedAgain() {
        JmixStepper stepper = new JmixStepper();
        StepperStep first = new StepperStep();
        StepperStep second = new StepperStep();
        StepperStep inserted = new StepperStep();
        stepper.add(first);
        stepper.add(second);

        assertTrue(processor.addChild(stepper, inserted, 0));

        // As when the XML is loaded: the first step is current, the others are not reached yet
        assertSame(inserted, stepper.getSelectedStep());
        assertEquals(StepperStep.State.CURRENT, inserted.getState());
        assertEquals(StepperStep.State.UNAVAILABLE, first.getState());

        // Adding a step again moves it, as HasComponents does with a child
        assertTrue(processor.addChild(stepper, second, 0));
        assertEquals(List.of(second, inserted, first), stepper.getSteps());

        // So is a step of another stepper moved here
        JmixStepper other = new JmixStepper();
        StepperStep foreign = new StepperStep();
        other.add(foreign);

        assertTrue(processor.addChild(stepper, foreign, 1));
        assertEquals(List.of(second, foreign, inserted, first), stepper.getSteps());
        assertTrue(other.getSteps().isEmpty());
    }

    @Test
    void testNativeFormRefusesNestedForm() {
        NativeForm form = new NativeForm();
        Div existing = new Div();
        Div inserted = new Div();

        assertTrue(processor.addChild(form, existing, -1));
        assertTrue(processor.addChild(form, inserted, 0));
        assertFalse(processor.addChild(form, new NativeForm(), -1));
        assertFalse(processor.addChild(form, new NativeForm(), 0));
        assertEquals(List.of(inserted, existing), form.getChildren().toList());
    }

    @Test
    void testTableAcceptsPartsAtIndexAndRemovesTheNamedOne() {
        Table table = new Table();
        TableBody first = new TableBody();
        TableBody second = new TableBody();
        TableBody third = new TableBody();

        assertTrue(processor.isSupported(table));
        assertTrue(processor.addChild(table, first, -1));
        assertTrue(processor.addChild(table, second, -1));
        assertTrue(processor.addChild(table, third, 1));
        assertEquals(List.of(first, third, second), table.getBodies());

        // An index past the end appends
        TableColumnGroup group = new TableColumnGroup();
        assertTrue(processor.addChild(table, group, 10));
        assertEquals(List.of(first, third, second, group), table.getChildren().toList());

        // Studio adds the new head before it removes the old one
        TableHead oldHead = new TableHead();
        TableHead newHead = new TableHead();
        assertTrue(processor.addChild(table, oldHead, -1));
        assertTrue(processor.addChild(table, newHead, -1));
        assertTrue(processor.removeChild(table, oldHead));
        assertSame(newHead, table.getHead());
        assertFalse(processor.removeChild(table, oldHead));
        assertSame(newHead, table.getHead());

        assertTrue(processor.addChild(table, new TableCaption(), 0));
        assertTrue(table.hasCaption());

        long partCount = table.getChildren().count();
        assertFalse(processor.addChild(table, new Div(), -1));
        assertEquals(partCount, table.getChildren().count());
    }

    @Test
    void testTablePartsAcceptOnlyTheirChildren() {
        assertAcceptsOnly(new TableHead(), new TableRow(), new TableRow());
        assertAcceptsOnly(new TableBody(), new TableRow(), new TableRow());
        assertAcceptsOnly(new TableFoot(), new TableRow(), new TableRow());
        assertAcceptsOnly(new TableRow(), new TableDataCell(), new TableHeaderCell());
        assertAcceptsOnly(new TableColumnGroup(), new TableColumn(), new TableColumn());
    }

    private void assertAcceptsOnly(Component parent, Component existing, Component inserted) {
        assertTrue(processor.isSupported(parent));
        assertTrue(processor.addChild(parent, existing, -1));
        assertTrue(processor.addChild(parent, inserted, 0));
        assertEquals(List.of(inserted, existing), parent.getChildren().toList());

        assertFalse(processor.addChild(parent, new Div(), -1));
        assertTrue(processor.removeChild(parent, existing));
        assertEquals(List.of(inserted), parent.getChildren().toList());
    }

    @Test
    void testColumnGroupWithSpanRefusesColumns() {
        TableColumnGroup group = new TableColumnGroup();
        group.setSpan(2);

        assertFalse(processor.addChild(group, new TableColumn(), -1));
        assertTrue(group.getColumns().isEmpty());
    }
}
