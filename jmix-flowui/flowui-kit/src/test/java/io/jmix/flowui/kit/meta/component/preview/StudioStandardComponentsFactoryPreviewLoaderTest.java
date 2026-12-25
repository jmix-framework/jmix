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

package io.jmix.flowui.kit.meta.component.preview;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.datetimepicker.DateTimePicker;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.SvgIcon;
import com.vaadin.flow.component.listbox.ListBox;
import com.vaadin.flow.component.markdown.Markdown;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.popover.Popover;
import com.vaadin.flow.component.popover.PopoverPosition;
import com.vaadin.flow.component.slider.DecimalSlider;
import com.vaadin.flow.component.slider.IntegerRangeSlider;
import com.vaadin.flow.component.slider.IntegerSlider;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.timepicker.TimePicker;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.kit.component.menubar.JmixMenuBar;
import io.jmix.flowui.kit.component.stepper.JmixStepper;
import io.jmix.flowui.kit.component.stepper.StepperStep;
import org.dom4j.Namespace;
import org.dom4j.tree.BaseElement;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class StudioStandardComponentsFactoryPreviewLoaderTest {

    static final Namespace VIEW_NS = Namespace.get("http://jmix.io/schema/flowui/view");

    /** Fake env; only needs to be non-NOOP to exercise the placeholder-fill gate. */
    static class FakeEnv implements StudioPreviewEnvironment {
        final Map<String, String> messages = new HashMap<>();

        @Override
        public String resolveMessage(String messageKey) {
            return messages.get(messageKey);
        }

        @Override
        public String propertyCaption(String dataContainerId, String metaClass, String propertyPath) {
            return null;
        }
    }

    final StudioStandardComponentsPreviewLoader loader = new StudioStandardComponentsPreviewLoader();

    BaseElement element(String name) {
        return new BaseElement(name, VIEW_NS);
    }

    @Test
    void testDoesNotClaimHtmlElements() {
        assertFalse(loader.isSupported(element("div")));
    }

    /**
     * {@code content} is an element rather than a component, but the fragment and card meanings of it
     * hold real children, so it must preview as a visible container - an invisible stand-in would
     * swallow them. {@code Div} is what Studio's own meta declares for the tag.
     */
    @Test
    void testContentElementPreviewsAsAVisibleDiv() {
        BaseElement element = element("content");

        // Claiming it matters as much as building it: without isSupported the provider never asks.
        assertTrue(loader.isSupported(element));

        Component component = loader.load(element, element("view"));

        assertInstanceOf(Div.class, component);
        assertTrue(component.isVisible());
    }

    /**
     * The generic {@code <component class=…>} names an application class the kit cannot instantiate,
     * so it previews as a labelled placeholder instead of being declined (which, with Studio's
     * reflection fallback disabled, left an empty hole in the preview).
     */
    @Test
    void testGenericComponentPreviewsAsALabelledPlaceholder() {
        BaseElement element = element("component");

        assertTrue(loader.isSupported(element));

        Component component = loader.load(element, element("view"));

        assertInstanceOf(Image.class, component);
        assertEquals("COMPONENT", ((Image) component).getAlt().orElse(null));
    }

    @Test
    void testEveryFactoryElementInstantiates() {
        for (String name : StudioStandardComponentsPreviewLoader.supportedElements()) {
            BaseElement element = element(name);
            assertTrue(loader.isSupported(element), name);
            assertNotNull(loader.load(element, element("view")), name);
        }
    }

    @Test
    void testButtonWithAttributes() {
        BaseElement element = element("button");
        element.addAttribute("id", "saveBtn");
        element.addAttribute("text", "msg://save");
        element.addAttribute("icon", "CHECK");
        element.addAttribute("width", "12em");
        element.addAttribute("enabled", "false");
        element.addAttribute("alignSelf", "CENTER");
        element.addAttribute("css", "color: red");

        FakeEnv environment = new FakeEnv();
        environment.messages.put("msg://save", "Save");

        Component component = loader.load(element, element("view"), environment);

        assertInstanceOf(JmixButton.class, component);
        JmixButton button = (JmixButton) component;
        assertEquals("saveBtn", button.getId().orElse(null));
        assertEquals("Save", button.getText());
        assertNotNull(button.getIcon());
        assertEquals("12em", button.getWidth());
        assertFalse(button.isEnabled());
        assertEquals("center", button.getStyle().get("align-self"));
        assertEquals("red", button.getStyle().get("color"));
    }

    @Test
    void testTextFieldAttributesAreLoadedExplicitly() {
        BaseElement element = element("textField");
        element.addAttribute("label", "Name");
        element.addAttribute("placeholder", "Enter a name");
        element.addAttribute("required", "true");
        element.addAttribute("clearButtonVisible", "true");
        element.addAttribute("maxLength", "40");

        TextField field = (TextField) loader.load(element, element("view"), new FakeEnv());

        assertEquals("Name", field.getLabel());
        assertEquals("Enter a name", field.getPlaceholder());
        assertTrue(field.isRequired());
        assertTrue(field.isClearButtonVisible());
        assertEquals(40, field.getMaxLength());
    }

    @Test
    void testTimePickerAndScrollerTypedAttributes() {
        BaseElement timePickerElement = element("timePicker");
        timePickerElement.addAttribute("step", "5m");
        TimePicker timePicker = (TimePicker) loader.load(timePickerElement, element("view"), new FakeEnv());
        assertEquals(Duration.ofMinutes(5), timePicker.getStep());

        BaseElement scrollerElement = element("scroller");
        scrollerElement.addAttribute("scrollBarsDirection", "BOTH");
        Scroller scroller = (Scroller) loader.load(scrollerElement, element("view"), new FakeEnv());
        assertEquals(Scroller.ScrollDirection.BOTH, scroller.getScrollDirection());
    }

    @Test
    void testDatePickersLoadDisabledDates() {
        Set<LocalDate> disabledDates = Set.of(LocalDate.of(2026, 12, 25), LocalDate.of(2027, 1, 1));
        Set<DayOfWeek> disabledWeekdays = Set.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY);

        DatePicker datePicker = (DatePicker) loader.load(
                pickerElement("datePicker", "2026-12-25, 2027-01-01", "SATURDAY, SUNDAY"), element("view"));
        assertEquals(disabledDates, datePicker.getDisabledDates());
        assertEquals(disabledWeekdays, datePicker.getDisabledWeekdays());

        DateTimePicker dateTimePicker = (DateTimePicker) loader.load(
                pickerElement("dateTimePicker", "2026-12-25, 2027-01-01", "SATURDAY, SUNDAY"), element("view"));
        assertEquals(disabledDates, dateTimePicker.getDisabledDates());
        assertEquals(disabledWeekdays, dateTimePicker.getDisabledWeekdays());
    }

    /**
     * A date that is still being typed must not hide the picker or its other attributes.
     */
    @Test
    void testDatePickerWithMalformedDisabledDatesRendersAnyway() {
        DatePicker unfinishedDate = (DatePicker) loader.load(
                pickerElement("datePicker", "2026-12-25, 2027-01", "SATURDAY"), element("view"));
        assertTrue(unfinishedDate.getDisabledDates().isEmpty());
        assertEquals(Set.of(DayOfWeek.SATURDAY), unfinishedDate.getDisabledWeekdays());

        DatePicker unfinishedWeekday = (DatePicker) loader.load(
                pickerElement("datePicker", "2026-12-25", "SATURDAY, SUN"), element("view"));
        assertEquals(Set.of(LocalDate.of(2026, 12, 25)), unfinishedWeekday.getDisabledDates());
        assertTrue(unfinishedWeekday.getDisabledWeekdays().isEmpty());
    }

    private BaseElement pickerElement(String name, String disabledDates, String disabledWeekdays) {
        BaseElement element = element(name);
        element.addAttribute("disabledDates", disabledDates);
        element.addAttribute("disabledWeekdays", disabledWeekdays);
        return element;
    }

    @Test
    void testLayoutFlexAttributes() {
        BaseElement element = element("hbox");
        element.addAttribute("alignItems", "CENTER");

        Component component = loader.load(element, element("view"));
        assertInstanceOf(HorizontalLayout.class, component);
    }

    @Test
    void testFilterPlaceholders() {
        assertInstanceOf(TextField.class, loader.load(element("propertyFilter"), element("view")));
    }

    @Test
    void testIconUsesIconAttribute() {
        BaseElement element = element("icon");
        element.addAttribute("icon", "CHECK");
        assertInstanceOf(Icon.class, loader.load(element, element("view")));
    }

    /**
     * The source attribute is {@code resource} in layout.xsd (the runtime ImageLoader maps it onto
     * setSrc); there is no {@code src} attribute, so reading one would never match a valid view.
     */
    @Test
    void testImageReadsResourceAttributeForAbsoluteUrls() {
        BaseElement element = element("image");
        element.addAttribute("resource", "https://example.com/logo.png");

        Component component = loader.load(element, element("view"));

        assertInstanceOf(Image.class, component);
        assertEquals("https://example.com/logo.png", ((Image) component).getSrc());
    }

    /** A theme/classpath resource can't be resolved from the preview classloader, so it is skipped. */
    @Test
    void testImageIgnoresNonAbsoluteResource() {
        BaseElement element = element("image");
        element.addAttribute("resource", "icons/logo.png");

        Component component = loader.load(element, element("view"));

        assertInstanceOf(Image.class, component);
        assertTrue(((Image) component).getSrc() == null || ((Image) component).getSrc().isEmpty());
    }

    @Test
    void testSvgIconReadsSymbolAndResourceAttributes() {
        BaseElement element = element("svgIcon");
        element.addAttribute("symbol", "some-symbol");
        element.addAttribute("resource", "icons/icon.svg");

        Component component = loader.load(element, element("view"));

        assertInstanceOf(SvgIcon.class, component);
        assertEquals("some-symbol", ((SvgIcon) component).getSymbol());
        assertEquals("icons/icon.svg", ((SvgIcon) component).getSrc());
    }

    @Test
    void testNoLongerSupportsDropdownButtonOrComboButton() {
        assertFalse(loader.isSupported(element("dropdownButton")));
        assertFalse(loader.isSupported(element("comboButton")));
    }

    @Test
    void testNoLongerSupportsGridColumnVisibility() {
        assertFalse(loader.isSupported(element("gridColumnVisibility")));
    }

    @Test
    void testHasListDataViewComponentGetsThreePlaceholderItemsWithRealEnvironment() {
        ComboBox<?> comboBox = (ComboBox<?>) loader.load(element("comboBox"), element("view"), new FakeEnv());
        assertEquals(3, comboBox.getListDataView().getItemCount());

        ListBox<?> listBox = (ListBox<?>) loader.load(element("listBox"), element("view"), new FakeEnv());
        assertEquals(3, listBox.getListDataView().getItemCount());
    }

    @Test
    void testHasListDataViewComponentGetsNoPlaceholderItemsWithNoopEnvironment() {
        ComboBox<?> comboBox = (ComboBox<?>) loader.load(element("comboBox"), element("view"),
                StudioPreviewEnvironment.NOOP);
        assertEquals(0, comboBox.getListDataView().getItemCount());
    }

    @Test
    void testHorizontalMenuGetsFivePlaceholderItemsWithRealEnvironment() {
        JmixMenuBar menuBar = (JmixMenuBar) loader.load(element("horizontalMenu"), element("view"), new FakeEnv());
        assertEquals(5, menuBar.getItems().size());
    }

    @Test
    void testHorizontalMenuGetsNoPlaceholderItemsWithNoopEnvironment() {
        JmixMenuBar menuBar = (JmixMenuBar) loader.load(element("horizontalMenu"), element("view"),
                StudioPreviewEnvironment.NOOP);
        assertEquals(0, menuBar.getItems().size());
    }

    @Test
    void testPlainComponentUnaffectedByPlaceholderFill() {
        Component component = loader.load(element("textField"), element("view"), new FakeEnv());
        assertInstanceOf(TextField.class, component);
    }

    @Test
    void testMarkdownReadsContentAttribute() {
        BaseElement element = element("markdown");
        element.addAttribute("content", "# Title");

        Component component = loader.load(element, element("view"));
        assertInstanceOf(Markdown.class, component);
        assertEquals("# Title", ((Markdown) component).getContent());
    }

    @Test
    void testIntegerSliderAttributes() {
        BaseElement element = element("integerSlider");
        element.addAttribute("label", "Quantity");
        element.addAttribute("min", "10");
        element.addAttribute("max", "90");
        element.addAttribute("step", "5");
        element.addAttribute("value", "20");
        element.addAttribute("valueAlwaysVisible", "true");
        element.addAttribute("minMaxVisible", "true");

        Component component = loader.load(element, element("view"), new FakeEnv());

        assertInstanceOf(IntegerSlider.class, component);
        IntegerSlider slider = (IntegerSlider) component;
        assertEquals("Quantity", slider.getLabel());
        assertEquals(10, slider.getMin());
        assertEquals(90, slider.getMax());
        assertEquals(5, slider.getStep());
        assertEquals(20, slider.getValue());
        assertTrue(slider.isValueAlwaysVisible());
        assertTrue(slider.isMinMaxVisible());
    }

    @Test
    void testDecimalSliderAttributes() {
        BaseElement element = element("decimalSlider");
        element.addAttribute("min", "0.5");
        element.addAttribute("max", "10.5");
        element.addAttribute("step", "0.5");
        element.addAttribute("value", "2.5");

        Component component = loader.load(element, element("view"), new FakeEnv());

        assertInstanceOf(DecimalSlider.class, component);
        DecimalSlider slider = (DecimalSlider) component;
        assertEquals(0.5, slider.getMin());
        assertEquals(10.5, slider.getMax());
        assertEquals(0.5, slider.getStep());
        assertEquals(2.5, slider.getValue());
    }

    @Test
    void testIntegerRangeSliderValueAndAccessibleNames() {
        BaseElement element = element("integerRangeSlider");
        element.addAttribute("min", "0");
        element.addAttribute("max", "100");
        element.addAttribute("startValue", "20");
        element.addAttribute("accessibleNameStart", "msg://from");

        FakeEnv environment = new FakeEnv();
        environment.messages.put("msg://from", "From");

        Component component = loader.load(element, element("view"), environment);

        assertInstanceOf(IntegerRangeSlider.class, component);
        IntegerRangeSlider slider = (IntegerRangeSlider) component;
        assertEquals(20, slider.getValue().start());
        // The end value falls back to the max value, as in the runtime loader
        assertEquals(100, slider.getValue().end());
        assertEquals("From", slider.getAccessibleNameStart().orElse(null));
    }

    /**
     * A descriptor being edited is invalid most of the time: the component rejects a non-positive step
     * and a range that starts after it ends, so the preview keeps the defaults instead of throwing.
     */
    @Test
    void testSliderWithInvalidValuesRendersAnyway() {
        BaseElement sliderElement = element("integerSlider");
        sliderElement.addAttribute("step", "0");

        IntegerSlider slider = (IntegerSlider) loader.load(sliderElement, element("view"), new FakeEnv());
        assertNotNull(slider);
        assertEquals(1, slider.getStep());

        BaseElement rangeSliderElement = element("integerRangeSlider");
        rangeSliderElement.addAttribute("startValue", "80");
        rangeSliderElement.addAttribute("endValue", "20");

        IntegerRangeSlider rangeSlider =
                (IntegerRangeSlider) loader.load(rangeSliderElement, element("view"), new FakeEnv());
        assertNotNull(rangeSlider);
        assertEquals(0, rangeSlider.getValue().start());
        assertEquals(100, rangeSlider.getValue().end());
    }

    @Test
    void testPopoverWithAttributes() {
        BaseElement element = element("popover");
        element.addAttribute("id", "infoPopover");
        element.addAttribute("position", "BOTTOM_END");
        element.addAttribute("openOnHover", "true");
        element.addAttribute("openOnClick", "false");
        element.addAttribute("modal", "true");
        element.addAttribute("hoverDelay", "200");
        element.addAttribute("ariaRole", "tooltip");
        element.addAttribute("width", "20em");
        element.addAttribute("classNames", "my-popover");

        Component component = loader.load(element, element("view"));

        assertInstanceOf(Popover.class, component);
        Popover popover = (Popover) component;
        assertEquals("infoPopover", popover.getId().orElse(null));
        assertEquals(PopoverPosition.BOTTOM_END, popover.getPosition());
        assertTrue(popover.isOpenOnHover());
        assertFalse(popover.isOpenOnClick());
        assertTrue(popover.isModal());
        assertEquals(200, popover.getHoverDelay());
        assertEquals("tooltip", popover.getAriaRole().orElse(null));
        assertEquals("20em", popover.getElement().getProperty("width"));
        assertTrue(popover.getClassNames().contains("my-popover"));
    }

    @Test
    void testStepperAndStepAttributes() {
        BaseElement stepperElement = element("stepper");
        stepperElement.addAttribute("orientation", "VERTICAL");
        BaseElement stepElement = element("step");
        stepElement.addAttribute("label", "msg://account");
        stepElement.addAttribute("description", "Who you are");
        stepElement.addAttribute("icon", "USER");

        FakeEnv environment = new FakeEnv();
        environment.messages.put("msg://account", "Account");

        JmixStepper stepper = (JmixStepper) loader.load(stepperElement, element("view"), environment);
        StepperStep step = (StepperStep) loader.load(stepElement, element("view"), environment);

        assertEquals(JmixStepper.Orientation.VERTICAL, stepper.getOrientation());
        assertEquals("Account", step.getLabel());
        assertEquals("Who you are", step.getDescription());
        assertInstanceOf(Icon.class, step.getIcon());
    }

    @Test
    void testStepWithUnknownIconLoadsWithoutIcon() {
        BaseElement stepElement = element("step");
        stepElement.addAttribute("icon", "NOT_AN_ICON");

        StepperStep step = (StepperStep) loader.load(stepElement, element("view"), new FakeEnv());

        assertNull(step.getIcon());
    }
}
