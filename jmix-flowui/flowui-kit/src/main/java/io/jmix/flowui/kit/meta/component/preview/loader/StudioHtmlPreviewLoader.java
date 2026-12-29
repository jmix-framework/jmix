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
import com.vaadin.flow.component.Focusable;
import com.vaadin.flow.component.HasAriaLabel;
import com.vaadin.flow.component.HasText;
import com.vaadin.flow.component.HasTheme;
import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.HtmlComponent;
import com.vaadin.flow.component.html.*;
import io.jmix.flowui.kit.meta.StudioXmlElements;
import io.jmix.flowui.kit.meta.component.preview.StudioPreviewComponentLoader;
import io.jmix.flowui.kit.meta.component.preview.StudioPreviewEnvironment;
import org.jspecify.annotations.Nullable;
import org.dom4j.Element;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Studio preview loader for the HTML components of the flowui module.
 */
class StudioHtmlPreviewLoader implements StudioPreviewComponentLoader {

    protected static final String DEFAULT_HTML_CONTENT = "<span></span>";

    protected static final Map<String, Supplier<Component>> FACTORIES = Map.ofEntries(
            Map.entry(StudioXmlElements.DIV, Div::new),
            Map.entry(StudioXmlElements.SPAN, Span::new),
            Map.entry(StudioXmlElements.H1, H1::new),
            Map.entry(StudioXmlElements.H2, H2::new),
            Map.entry(StudioXmlElements.H3, H3::new),
            Map.entry(StudioXmlElements.H4, H4::new),
            Map.entry(StudioXmlElements.H5, H5::new),
            Map.entry(StudioXmlElements.H6, H6::new),
            Map.entry(StudioXmlElements.P, Paragraph::new),
            Map.entry(StudioXmlElements.PRE, Pre::new),
            Map.entry(StudioXmlElements.CODE, Code::new),
            Map.entry(StudioXmlElements.EMPHASIS, Emphasis::new),
            Map.entry(StudioXmlElements.HR, Hr::new),
            Map.entry(StudioXmlElements.ANCHOR, Anchor::new),
            Map.entry(StudioXmlElements.IFRAME, IFrame::new),
            Map.entry(StudioXmlElements.VIDEO, Video::new),
            Map.entry(StudioXmlElements.AUDIO, Audio::new),
            Map.entry(StudioXmlElements.SOURCE, Source::new),
            Map.entry(StudioXmlElements.INPUT, Input::new),
            Map.entry(StudioXmlElements.RANGE_INPUT, RangeInput::new),
            Map.entry(StudioXmlElements.LIST_ITEM, ListItem::new),
            Map.entry(StudioXmlElements.UNORDERED_LIST, UnorderedList::new),
            Map.entry(StudioXmlElements.ORDERED_LIST, OrderedList::new),
            Map.entry(StudioXmlElements.FIELD_SET, FieldSet::new),
            Map.entry(StudioXmlElements.DESCRIPTION_LIST, DescriptionList::new),
            Map.entry(StudioXmlElements.TERM, DescriptionList.Term::new),
            Map.entry(StudioXmlElements.DESCRIPTION, DescriptionList.Description::new),
            Map.entry(StudioXmlElements.SECTION, Section::new),
            Map.entry(StudioXmlElements.NAV, Nav::new),
            Map.entry(StudioXmlElements.MAIN, Main::new),
            Map.entry(StudioXmlElements.FOOTER, Footer::new),
            Map.entry(StudioXmlElements.ASIDE, Aside::new),
            Map.entry(StudioXmlElements.ARTICLE, Article::new),
            Map.entry(StudioXmlElements.HEADER, Header::new),
            Map.entry(StudioXmlElements.HTML_OBJECT, HtmlObject::new),
            Map.entry(StudioXmlElements.PARAM, Param::new),
            Map.entry(StudioXmlElements.NATIVE_LABEL, NativeLabel::new),
            Map.entry(StudioXmlElements.NATIVE_BUTTON, NativeButton::new),
            Map.entry(StudioXmlElements.NATIVE_DETAILS, NativeDetails::new),
            Map.entry(StudioXmlElements.NATIVE_FORM, NativeForm::new),
            Map.entry(StudioXmlElements.NATIVE_TABLE, Table::new),
            Map.entry(StudioXmlElements.TABLE_CAPTION, TableCaption::new),
            Map.entry(StudioXmlElements.TABLE_COLUMN_GROUP, TableColumnGroup::new),
            Map.entry(StudioXmlElements.TABLE_COLUMN, TableColumn::new),
            Map.entry(StudioXmlElements.TABLE_HEAD, TableHead::new),
            Map.entry(StudioXmlElements.TABLE_BODY, TableBody::new),
            Map.entry(StudioXmlElements.TABLE_FOOT, TableFoot::new),
            Map.entry(StudioXmlElements.TABLE_ROW, TableRow::new),
            Map.entry(StudioXmlElements.TABLE_HEADER_CELL, TableHeaderCell::new),
            Map.entry(StudioXmlElements.TABLE_DATA_CELL, TableDataCell::new)
    );

    @Override
    public boolean isSupported(Element element) {
        String elementName = element.getName();
        return hasViewOrFragmentSchema(element)
                && (StudioXmlElements.HTML.equals(elementName) || FACTORIES.containsKey(elementName));
    }

    @Nullable
    @Override
    public Component load(Element componentElement, Element viewElement) {
        return load(componentElement, viewElement, StudioPreviewEnvironment.NOOP);
    }

    @Nullable
    @Override
    public Component load(Element componentElement, Element viewElement, StudioPreviewEnvironment environment) {
        Component component = StudioXmlElements.HTML.equals(componentElement.getName())
                ? loadHtml(componentElement)
                : FACTORIES.get(componentElement.getName()).get();
        if (component == null) {
            return null;
        }
        loadComponentBaseAttributes(component, componentElement);
        loadFieldAttributes(component, componentElement, environment);
        if (!(component instanceof HasTheme)) {
            // The runtime applies themeNames to plain html components too (span badge styling etc.),
            // while loadComponentBaseAttributes only covers HasTheme implementors.
            loadString(componentElement, "themeNames").ifPresent(themeNames ->
                    split(themeNames).forEach(theme -> component.getElement().getThemeList().add(theme)));
        }
        if (component instanceof HasText hasText) {
            loadLocalizedString(componentElement, "text", environment, hasText::setText);
        }
        if (component instanceof FieldSet fieldSet) {
            loadLocalizedString(componentElement, "legendText", environment, fieldSet::setLegendText);
        }
        if (component instanceof NativeDetails nativeDetails) {
            loadLocalizedString(componentElement, "summaryText", environment, nativeDetails::setSummaryText);
            loadBoolean(componentElement, "open", nativeDetails::setOpen);
            loadString(componentElement, "name", nativeDetails::setName);
        }
        if (component instanceof HtmlComponent htmlComponent) {
            loadLocalizedString(componentElement, "title", environment, htmlComponent::setTitle);
        }
        if (component instanceof Focusable<?> focusable) {
            loadInteger(componentElement, "tabIndex", focusable::setTabIndex);
        }
        if (component instanceof HasAriaLabel hasAriaLabel) {
            loadLocalizedString(componentElement, "ariaLabel", environment, hasAriaLabel::setAriaLabel);
            loadString(componentElement, "ariaLabelledBy", hasAriaLabel::setAriaLabelledBy);
        }
        // URL-validating setters need a VaadinSession (and the servlet API), which the preview does not have.
        if (component instanceof Anchor anchor) {
            loadLocalizedString(componentElement, "href", environment, anchor::setUnsafeHref);
            loadEnum(componentElement, AnchorTarget.class, "target", anchor::setTarget);
        } else if (component instanceof IFrame frame) {
            loadString(componentElement, "resource", frame::setUnsafeSrc);
            loadString(componentElement, "resourceDoc", frame::setSrcdoc);
            loadString(componentElement, "name", frame::setName);
            loadString(componentElement, "allow", frame::setAllow);
            loadEnum(componentElement, IFrame.ImportanceType.class, "importance", frame::setImportance);
            frame.setSandbox(split(loadString(componentElement, "sandbox").orElse("")).stream()
                    .flatMap(name -> Arrays.stream(IFrame.SandboxType.values())
                            .filter(type -> type.name().equals(name)))
                    .toArray(IFrame.SandboxType[]::new));
        } else if (component instanceof Input input) {
            loadString(componentElement, "type", input::setType);
            loadString(componentElement, "name", input::setName);
            loadString(componentElement, "autocomplete", input::setAutocomplete);
        } else if (component instanceof NativeButton button) {
            loadEnum(componentElement, NativeButton.Type.class, "type", button::setType);
        } else if (component instanceof RangeInput input) {
            loadDouble(componentElement, "min", input::setMin);
            loadDouble(componentElement, "max", input::setMax);
            loadDouble(componentElement, "step", input::setStep);
            loadEnum(componentElement, RangeInput.Orientation.class, "orientation", input::setOrientation);
        } else if (component instanceof HtmlObject object) {
            loadString(componentElement, "data", object::setData);
            loadString(componentElement, "type", object::setType);
        } else if (component instanceof Param param) {
            loadString(componentElement, "name", param::setName);
            loadString(componentElement, "value", param::setValue);
        } else if (component instanceof NativeLabel label) {
            loadString(componentElement, "setFor", label::setFor);
        } else if (component instanceof OrderedList list) {
            loadEnum(componentElement, OrderedList.NumberingType.class, "numberingType", list::setType);
        } else if (component instanceof Media media) {
            loadMediaAttributes(media, componentElement);
        } else if (component instanceof Source source) {
            loadString(componentElement, "resource", source::setSrc);
            loadString(componentElement, "type", source::setType);
        } else if (component instanceof NativeForm form) {
            // Submitting the form must not leave the page of the designer
            form.setMethod(NativeForm.Method.DIALOG);
        } else {
            loadTableAttributes(component, componentElement);
        }
        return component;
    }

    protected void loadMediaAttributes(Media media, Element element) {
        // Without "autoplay": a player must not start in the designer
        loadBoolean(element, "controlsVisible", media::setControlsVisible);
        loadBoolean(element, "loop", media::setLoop);
        loadBoolean(element, "muted", media::setMuted);
        skipInvalidValue(() -> loadEnum(element, Media.Preload.class, "preload", media::setPreload));

        if (media instanceof Video video) {
            loadBoolean(element, "playsInline", video::setPlaysInline);
            loadString(element, "poster", video::setPoster);
        }
    }

    protected void loadTableAttributes(Component component, Element element) {
        if (component instanceof Table table) {
            // Unlike its parts, Table is not HasEnabled
            loadBoolean(element, "enabled", table.getElement()::setEnabled);
        } else if (component instanceof TableColumnSpan columnSpan) {
            skipInvalidValue(() -> loadInteger(element, "span", columnSpan::setSpan));
        } else if (component instanceof TableCell cell) {
            skipInvalidValue(() -> loadInteger(element, "colspan", cell::setColspan));
            skipInvalidValue(() -> loadInteger(element, "rowspan", cell::setRowspan));
            loadString(element, "headerIds").ifPresent(headerIds -> cell.setHeaderIds(split(headerIds)));

            if (cell instanceof TableHeaderCell headerCell) {
                skipInvalidValue(() ->
                        loadEnum(element, TableHeaderCell.Scope.class, "scope", headerCell::setScope));
            }
        }
    }

    /**
     * Leaves an attribute unset if its value cannot be parsed or is rejected by the component,
     * e.g. while the value is being typed in Studio.
     */
    private void skipInvalidValue(Runnable attributeLoader) {
        try {
            attributeLoader.run();
        } catch (IllegalArgumentException ignored) {
            // The component is shown without the attribute
        }
    }

    @Nullable
    protected Component loadHtml(Element element) {
        String content = element.elements().stream()
                .filter(child -> StudioXmlElements.CONTENT.equals(child.getName()))
                .findFirst()
                .map(Element::getText)
                .or(() -> loadString(element, "content"))
                .filter(c -> c.trim().startsWith("<"))
                .orElse(null);
        if (content != null) {
            return htmlOrDefault(content.trim());
        }
        // No usable inline content. A `file` attribute points at a project resource that a
        // spring-free kit loader can't read - decline so Studio's PSI-based fallback resolves it.
        if (loadString(element, "file").isPresent()) {
            return null;
        }
        return new Html(DEFAULT_HTML_CONTENT);
    }

    /**
     * {@link Html} requires a single root element; multi-root or unparseable markup throws.
     * Wrap-and-retry, then fall back to a blank span, so user markup never breaks the preview.
     */
    protected Component htmlOrDefault(String content) {
        try {
            return new Html(content);
        } catch (IllegalArgumentException multiRoot) {
            try {
                return new Html("<div>" + content + "</div>");
            } catch (IllegalArgumentException unparseable) {
                return new Html(DEFAULT_HTML_CONTENT);
            }
        }
    }
}
