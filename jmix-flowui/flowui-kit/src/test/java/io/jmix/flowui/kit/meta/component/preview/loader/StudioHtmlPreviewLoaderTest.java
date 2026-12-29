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

package io.jmix.flowui.kit.meta.component.preview.loader;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Audio;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.IFrame;
import com.vaadin.flow.component.html.NativeForm;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.RangeInput;
import com.vaadin.flow.component.html.Source;
import com.vaadin.flow.component.html.Span;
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
import com.vaadin.flow.component.html.Video;
import io.jmix.flowui.kit.meta.component.preview.StudioPreviewEnvironment;
import org.dom4j.Namespace;
import org.dom4j.tree.BaseElement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class StudioHtmlPreviewLoaderTest {

    static final Namespace VIEW_NS = Namespace.get("http://jmix.io/schema/flowui/view");

    final StudioHtmlPreviewLoader loader = new StudioHtmlPreviewLoader();

    BaseElement element(String name) {
        return new BaseElement(name, VIEW_NS);
    }

    StudioPreviewEnvironment environment(String resolvedMessage) {
        return new StudioPreviewEnvironment() {
            @Override
            public String resolveMessage(String messageKey) {
                return resolvedMessage;
            }

            @Override
            public String propertyCaption(String dataContainerId, String metaClass, String propertyPath) {
                return null;
            }
        };
    }

    @Test
    void testSupportsHtmlElementsInViewNamespace() {
        assertTrue(loader.isSupported(element("div")));
        assertTrue(loader.isSupported(element("h1")));
        assertFalse(loader.isSupported(element("button")));
        assertFalse(loader.isSupported(new BaseElement("div", Namespace.get("http://other"))));
    }

    @Test
    void testLoadsComponentWithBaseAttributes() {
        BaseElement element = element("div");
        element.addAttribute("width", "100px");
        element.addAttribute("classNames", "styled");

        Component component = loader.load(element, element("view"));

        assertInstanceOf(Div.class, component);
        assertEquals("100px", ((Div) component).getWidth());
        assertTrue(((Div) component).hasClassName("styled"));
    }

    @Test
    void testLoadsHeadings() {
        assertInstanceOf(H1.class, loader.load(element("h1"), element("view")));
    }

    @Test
    void testLoadsLiteralText() {
        BaseElement element = element("p");
        element.addAttribute("text", "About Jmix");

        Component component = loader.load(element, element("view"));

        assertInstanceOf(Paragraph.class, component);
        assertEquals("About Jmix", ((Paragraph) component).getText());
    }

    @Test
    void testLoadsLocalizedText() {
        BaseElement element = element("h1");
        element.addAttribute("text", "msg://about.title");

        Component component = loader.load(element, element("view"), environment("About application"));

        assertInstanceOf(H1.class, component);
        assertEquals("About application", ((H1) component).getText());
    }

    @Test
    void testLoadsLocalizedSpanText() {
        BaseElement element = element("span");
        element.addAttribute("text", "msg://product.name");

        Component component = loader.load(element, element("view"), environment("B2B CRM"));

        assertInstanceOf(Span.class, component);
        assertEquals("B2B CRM", ((Span) component).getText());
    }

    @Test
    void testNativeHtmlAttributesMatchRuntime() {
        for (var entry : Map.of(
                "param", Map.of("name", "quality", "value", "high"),
                "htmlObject", Map.of("data", "example.svg", "type", "image/svg+xml"),
                "input", Map.of("type", "email", "placeholder", "Email", "name", "login", "autocomplete", "username"),
                "nativeDetails", Map.of("name", "faq")
        ).entrySet()) {
            BaseElement element = element(entry.getKey());
            entry.getValue().forEach(element::addAttribute);
            Component component = loader.load(element, element("view"));
            assertNotNull(component);
            entry.getValue().forEach((name, value) ->
                    assertEquals(value, component.getElement().getAttribute(name), entry.getKey() + "." + name));
        }

        BaseElement anchor = element("anchor");
        anchor.addAttribute("href", "msg://url").addAttribute("target", "BLANK")
                .addAttribute("title", "msg://title").addAttribute("tabIndex", "3")
                .addAttribute("ariaLabel", "msg://aria");
        Anchor link = assertInstanceOf(Anchor.class, loader.load(anchor, element("view"), environment("Resolved")));
        assertEquals("Resolved", link.getHref());
        assertEquals("_blank", link.getElement().getAttribute("target"));
        assertEquals("Resolved", link.getTitle().orElseThrow());
        assertEquals("Resolved", link.getAriaLabel().orElseThrow());
        assertEquals(3, link.getTabIndex());

        BaseElement button = element("nativeButton");
        button.addAttribute("type", "RESET");
        assertEquals("reset", loader.load(button, element("view")).getElement().getAttribute("type"));

        BaseElement range = element("rangeInput");
        range.addAttribute("min", "2").addAttribute("max", "20").addAttribute("step", "2")
                .addAttribute("orientation", "VERTICAL");
        RangeInput slider = assertInstanceOf(RangeInput.class, loader.load(range, element("view")));
        assertEquals(2, slider.getMin());
        assertEquals(20, slider.getMax());
        assertEquals(2, slider.getStep());
        assertEquals(RangeInput.Orientation.VERTICAL, slider.getOrientation());
    }

    @Test
    void testFrameLoadsDocumentAndSandboxWithoutFailingOnIncompleteValue() {
        BaseElement element = element("iframe");
        element.addAttribute("resourceDoc", "<p>Example</p>").addAttribute("name", "example")
                .addAttribute("allow", "fullscreen").addAttribute("sandbox", "ALLOW_SCRIPTS, incomplete");
        IFrame frame = assertInstanceOf(IFrame.class, loader.load(element, element("view")));
        assertEquals("<p>Example</p>", frame.getSrcdoc().orElseThrow());
        assertEquals("example", frame.getName().orElseThrow());
        assertEquals("fullscreen", frame.getAllow().orElseThrow());
        assertEquals("allow-scripts", frame.getElement().getAttribute("sandbox"));
    }

    @Test
    void testPlayersLoadAttributesWithoutAutoplay() {
        BaseElement element = element("video");
        element.addAttribute("autoplay", "true").addAttribute("controlsVisible", "false")
                .addAttribute("poster", "poster.jpg").addAttribute("preload", "incomplete");
        Video video = assertInstanceOf(Video.class, loader.load(element, element("view")));
        assertFalse(video.isAutoplay());
        assertFalse(video.isControlsVisible());
        assertEquals("poster.jpg", video.getPoster());
        assertNull(video.getPreload());

        BaseElement sourceElement = element("source");
        sourceElement.addAttribute("resource", "video.mp4").addAttribute("type", "video/mp4");
        Source source = assertInstanceOf(Source.class, loader.load(sourceElement, element("view")));
        assertEquals("video.mp4", source.getSrc());
        assertEquals("video/mp4", source.getType());

        assertInstanceOf(Audio.class, loader.load(element("audio"), element("view")));
    }

    @Test
    void testNativeFormIsNotSubmittedInDesigner() {
        BaseElement element = element("nativeForm");
        element.addAttribute("action", "import").addAttribute("method", "POST").addAttribute("target", "BLANK");
        NativeForm form = assertInstanceOf(NativeForm.class, loader.load(element, element("view")));
        assertNull(form.getAction());
        assertNull(form.getTarget());
        assertEquals(NativeForm.Method.DIALOG, form.getMethod());
    }

    @Test
    void testHtmlElementUsesInlineContent() {
        BaseElement element = element("html");
        BaseElement content = new BaseElement("content", VIEW_NS);
        content.setText("<b>bold</b>");
        element.add(content);

        Component component = loader.load(element, element("view"));
        assertNotNull(component);
        assertEquals("b", component.getElement().getTag());
    }

    @Test
    void testHtmlElementUsesContentAttribute() {
        BaseElement element = element("html");
        element.addAttribute("content", "<i>italic</i>");

        Component component = loader.load(element, element("view"));
        assertNotNull(component);
        assertEquals("i", component.getElement().getTag());
    }

    @Test
    void testHtmlElementWithoutContentUsesDefault() {
        Component component = loader.load(element("html"), element("view"));
        assertNotNull(component);
        assertEquals("span", component.getElement().getTag());
    }

    @Test
    void testHtmlElementWithNonMarkupContentUsesDefault() {
        BaseElement element = element("html");
        element.addAttribute("content", "plain text");

        Component component = loader.load(element, element("view"));
        assertNotNull(component);
        assertEquals("span", component.getElement().getTag());
    }

    @Test
    void testHtmlElementWithFileAttributeDeclinesSoStudioResolvesTheFile() {
        BaseElement element = element("html");
        element.addAttribute("file", "content/page.html");

        // A spring-free kit loader can't read the project file: decline (null) so Studio's fallback resolves it.
        assertNull(loader.load(element, element("view")));
    }

    @Test
    void testHtmlElementWithMultiRootContentDoesNotThrow() {
        BaseElement element = element("html");
        // Raw `new Html(...)` requires a single root; two siblings would throw.
        assertThrows(IllegalArgumentException.class, () -> new com.vaadin.flow.component.Html("<p>a</p><p>b</p>"));
        element.addAttribute("content", "<p>a</p><p>b</p>");

        Component component = loader.load(element, element("view"));
        assertNotNull(component);
    }

    @Test
    void testHtmlElementWithInlineContentAndFileUsesInlineContent() {
        BaseElement element = element("html");
        element.addAttribute("file", "content/page.html");
        BaseElement content = new BaseElement("content", VIEW_NS);
        content.setText("<b>bold</b>");
        element.add(content);

        Component component = loader.load(element, element("view"));
        assertNotNull(component);
        assertEquals("b", component.getElement().getTag());
    }

    @Test
    void testLoadsTableElements() {
        Map<String, Class<? extends Component>> elements = Map.of(
                "nativeTable", Table.class, "tableCaption", TableCaption.class,
                "tableColumnGroup", TableColumnGroup.class, "tableColumn", TableColumn.class,
                "tableHead", TableHead.class, "tableBody", TableBody.class, "tableFoot", TableFoot.class,
                "tableRow", TableRow.class, "tableHeaderCell", TableHeaderCell.class,
                "tableDataCell", TableDataCell.class);
        elements.forEach((name, type) ->
                assertInstanceOf(type, loader.load(element(name), element("view"))));
    }

    @Test
    void testLoadsTableAttributes() {
        BaseElement cellElement = element("tableHeaderCell");
        cellElement.addAttribute("colspan", "2");
        cellElement.addAttribute("rowspan", "0");
        cellElement.addAttribute("scope", "ROWGROUP");
        cellElement.addAttribute("headerIds", "a, b");
        TableHeaderCell cell = (TableHeaderCell) loader.load(cellElement, element("view"));
        assertEquals(2, cell.getColspan());
        assertEquals(0, cell.getRowspan());
        assertEquals(TableHeaderCell.Scope.ROWGROUP, cell.getScope().orElseThrow());
        assertEquals(List.of("a", "b"), cell.getHeaderIds());

        BaseElement columnElement = element("tableColumn");
        columnElement.addAttribute("span", "3");
        assertEquals(3, ((TableColumn) loader.load(columnElement, element("view"))).getSpan());

        BaseElement tableElement = element("nativeTable");
        tableElement.addAttribute("enabled", "false");
        assertFalse(loader.load(tableElement, element("view")).getElement().isEnabled());
    }

    @ParameterizedTest
    @CsvSource({"tableDataCell,colspan,0", "tableDataCell,colspan,abc", "tableDataCell,rowspan,-1",
            "tableColumn,span,0", "tableHeaderCell,scope,X"})
    void testInvalidTableAttributeIsSkipped(String elementName, String attribute, String value) {
        BaseElement element = element(elementName);
        element.addAttribute(attribute, value);

        Component component = loader.load(element, element("view"));

        assertNotNull(component);
        assertFalse(component.getElement().hasAttribute(attribute));
    }
}
