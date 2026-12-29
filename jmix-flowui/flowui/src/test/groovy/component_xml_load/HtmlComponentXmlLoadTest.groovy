/*
 * Copyright 2022 Haulmont.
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

import com.vaadin.flow.component.HasText
import com.vaadin.flow.component.HtmlComponent
import com.vaadin.flow.component.HtmlContainer
import com.vaadin.flow.component.InputMode
import com.vaadin.flow.component.html.AnchorTarget
import com.vaadin.flow.component.html.IFrame
import com.vaadin.flow.component.html.Media
import com.vaadin.flow.component.html.NativeButton
import com.vaadin.flow.component.html.NativeForm
import com.vaadin.flow.component.html.OrderedList
import com.vaadin.flow.component.html.RangeInput
import com.vaadin.flow.component.html.Span
import com.vaadin.flow.data.value.ValueChangeMode
import component_xml_load.screen.HtmlView
import component_xml_load.screen.MediaWrongChildView
import io.jmix.flowui.component.image.JmixImage
import io.jmix.flowui.component.nativeform.JmixNativeForm
import io.jmix.flowui.exception.GuiDevelopmentException
import org.springframework.boot.test.context.SpringBootTest
import test_support.spec.FlowuiTestSpecification

@SpringBootTest
class HtmlComponentXmlLoadTest extends FlowuiTestSpecification {

    @Override
    void setup() {
        registerViewBasePackages("component_xml_load.screen")
    }

    def "Load #container from XML"() {
        when: "Open the HtmlView"
        def htmlView = navigateToView(HtmlView.class)

        then: "#container attributes will be loaded"
        def htmlContainer = htmlView."${container}Id" as HtmlContainer

        verifyAll(htmlContainer) {
            id.get() == "${container}Id"
            classNames.containsAll(["cssClassName1", "cssClassName2"])
            style.get("color") == "red"
            enabled
            height == "50px"
            maxHeight == "55px"
            maxWidth == "120px"
            minHeight == "40px"
            minWidth == "80px"
            title.get() == "${container}Title"
            visible
            whiteSpace == HasText.WhiteSpace.PRE
            width == "100px"
            getElement().getThemeList().containsAll(["badge", "primary", "small"])
            (getChildren().findAny().get() as HtmlContainer).getText() == "${container}Child"
        }

        where:
        container << ["article", "aside", "descriptionList", "term", "description", "div", "emphasis", "footer", "h1",
                      "h2", "h3", "h4", "h5", "h6", "header", "listItem", "p", "pre", "section", "span",
                      "unorderedList", "anchor", "htmlObject", "label", "main", "nav", "orderedList", "nativeForm"]
    }

    def "Load specific anchor attributes from XML"() {
        when: "Open the HtmlView"
        def htmlView = navigateToView(HtmlView.class)

        then: "Specific anchor attributes will be loaded"
        def anchor = htmlView.anchorId

        verifyAll(anchor) {
            href == "anchorHref"
            tabIndex == 3
            target.get() == AnchorTarget.PARENT.value
        }
    }

    def "Load specific htmlObject attributes from XML"() {
        when: "Open the HtmlView"
        def htmlView = navigateToView(HtmlView.class)

        then: "Specific htmlObject attributes will be loaded"
        def htmlObject = htmlView.htmlObjectId

        verifyAll(htmlObject) {
            data == "data"
            tabIndex == 3
            type.get() == "type"
        }
    }

    def "Load specific label attributes from XML"() {
        when: "Open the HtmlView"
        def htmlView = navigateToView(HtmlView.class)

        then: "Specific label attributes will be loaded"
        def label = htmlView.labelId

        label.getFor().orElse("") == "inputId"
    }

    def "Load specific nativeForm attributes from XML"() {
        when: "Open the HtmlView"
        def htmlView = navigateToView(HtmlView.class)

        then: "Specific nativeForm attributes will be loaded"
        verifyAll(htmlView.nativeFormId) {
            it instanceof JmixNativeForm
            action == "formAction"
            method == NativeForm.Method.GET
            enctype == NativeForm.Enctype.MULTIPART
            target.value == AnchorTarget.BLANK.value
        }
    }

    def "Load specific #container attributes from XML"() {
        when: "Open the HtmlView"
        def htmlView = navigateToView(HtmlView.class)

        then: "Specific #container attributes will be loaded"
        htmlView."${container}Id".ariaLabel.get() == "ariaLabelString"

        where:
        container << ["main", "nav"]
    }

    def "Load specific orderedList attributes from XML"() {
        when: "Open the HtmlView"
        def htmlView = navigateToView(HtmlView.class)

        then: "Specific orderedList attributes will be loaded"
        htmlView.orderedListId.type == OrderedList.NumberingType.UPPERCASE_LETTER
    }

    def "Load #component from XML"() {
        when: "Open the HtmlView"
        def htmlView = navigateToView(HtmlView.class)

        then: "Html component attributes will be loaded"
        def htmlComponent = htmlView."${component}Id" as HtmlComponent

        verifyAll(htmlComponent) {
            id.get() == "${component}Id"
            classNames.containsAll(["cssClassName1", "cssClassName2"])
            style.get("color") == "red"
            height == "50px"
            maxHeight == "55px"
            maxWidth == "120px"
            minHeight == "40px"
            minWidth == "80px"
            visible
            width == "100px"
        }

        where:
        component << ["hr", "iframe", "param", "nativeDetails", "video", "audio"]
    }

    def "Load specific hr attributes from XML"() {
        when: "Open the HtmlView"
        def htmlView = navigateToView(HtmlView.class)

        then: "Specific hr attributes will be loaded"
        htmlView.hrId.title.get() == "hrTitle"
    }

    def "Load specific iframe attributes from XML"() {
        when: "Open the HtmlView"
        def htmlView = navigateToView(HtmlView.class)

        then: "Specific iframe attributes will be loaded"
        verifyAll(htmlView.iframeId) {
            allow.get() == "allowString"
            importance.get() == IFrame.ImportanceType.HIGH
            name.get() == "nameString"
            sandbox.get().collect().containsAll([IFrame.SandboxType.ALLOW_SCRIPTS,
                                                 IFrame.SandboxType.ALLOW_TOP_NAVIGATION_BY_USER_ACTIVATION])
            src == "resourceString"
            srcdoc.get() == "resourceDocString"
            title.get() == "iframeTitle"
            ariaLabel.get() == "ariaLabelString"
        }
    }

    def "Load specific section attributes from XML"() {
        when: "Open the HtmlView"
        def htmlView = navigateToView(HtmlView.class)

        then: "Specific section attributes will be loaded"
        verifyAll(htmlView.sectionId) {
            ariaLabel.get() == "ariaLabelString"
        }
    }

    def "Load input attributes from XML"() {
        when: "Open the HtmlView"
        def htmlView = navigateToView(HtmlView.class)

        then: "Input attributes will be loaded"
        verifyAll(htmlView.inputId) {
            id.get() == "inputId"
            ariaLabel.get() == "ariaLabelString"
            classNames.containsAll(["cssClassName1", "cssClassName2"])
            style.get("color") == "red"
            enabled
            height == "50px"
            autocomplete == "section-login current-password"
            inputMode == InputMode.EMAIL
            name == "inputName"
            maxHeight == "55px"
            maxWidth == "120px"
            minHeight == "40px"
            minWidth == "80px"
            placeholder == "placeholderString"
            tabIndex == 3
            type == "password"
            valueChangeMode == ValueChangeMode.ON_CHANGE
            valueChangeTimeout == 50
            visible
            width == "100px"
        }
    }

    def "Load JmixImage from XML"() {
        when: "Open the HtmlView"
        def htmlView = navigateToView(HtmlView.class)

        then: "JmixImage attributes will be loaded"
        def image = htmlView."imageId" as JmixImage

        verifyAll(image) {
            id.get() == "imageId"
            alt.get() == "alternativeTextString"
            ariaLabel.get() == "ariaLabelString"
            classNames.containsAll(["cssClassName1", "cssClassName2"])
            style.get("color") == "red"
            height == "50px"
            maxHeight == "55px"
            maxWidth == "120px"
            minHeight == "40px"
            minWidth == "80px"
            src == "resourceString"
            title.get() == "imageTitle"
            visible
            width == "100px"
            getElement().getThemeList().contains("cover")
        }
    }

    def "Legacy container attributes and nested components of JmixImage are ignored"() {
        when: "Open the HtmlView"
        def htmlView = navigateToView(HtmlView.class)

        then: "Neither the legacy attributes nor the nested component are applied"
        def image = htmlView."legacyImageId" as JmixImage

        verifyAll(image) {
            getChildren().count() == 0
            getElement().isEnabled()
            getElement().getText().isEmpty()
            style.get("white-space") == null
        }
    }

    def "Load specific param attributes from XML"() {
        when: "Open the HtmlView"
        def htmlView = navigateToView(HtmlView.class)

        then: "Specific param attributes will be loaded"
        verifyAll(htmlView.paramId) {
            name == "nameString"
            title.get() == "paramTitle"
            value.get() == "paramValueString"
        }
    }

    def "Load specific nativeButton attributes from XML"() {
        when: "Open the HtmlView"
        def htmlView = navigateToView(HtmlView)

        then: "Specific nativeButton attributes will be loaded"
        htmlView.nativeButtonId.type == NativeButton.Type.BUTTON
    }

    def "Load specific nativeDetails attributes from XML"() {
        when: "Open the HtmlView"
        def htmlView = navigateToView(HtmlView)

        then: "Specific nativeDetails attributes will be loaded"
        verifyAll(htmlView.nativeDetailsId) {
            open
            name == "nativeDetailsGroup"
            summaryText == "detailsSummaryText"
            title.get() == "detailsTitle"
            content instanceof Span
            (content as Span).text == "nativeDetailsContent"
        }
    }

    def "Load rangeInput from XML"() {
        when: "Open the HtmlView"
        def htmlView = navigateToView(HtmlView.class)

        then: "RangeInput attributes will be loaded"
        verifyAll(htmlView.rangeInputId) {
            id.get() == "rangeInputId"
            ariaLabel.get() == "ariaLabelString"
            classNames.containsAll(["cssClassName1", "cssClassName2"])
            style.get("color") == "red"
            enabled
            height == "50px"
            max == 100
            maxHeight == "55px"
            maxWidth == "120px"
            min == 10
            minHeight == "40px"
            minWidth == "80px"
            orientation == RangeInput.Orientation.VERTICAL
            readOnly
            step == 5
            tabIndex == 3
            valueChangeMode == ValueChangeMode.ON_CHANGE
            valueChangeTimeout == 50
            visible
            width == "100px"
        }
    }

    def "Load specific media attributes from XML"() {
        when: "Open the HtmlView"
        def htmlView = navigateToView(HtmlView.class)

        then: "The attributes and the sources of the players are loaded"
        verifyAll(htmlView.videoId) {
            autoplay
            !controlsVisible
            loop
            muted
            playsInline
            poster == "poster.jpg"
            preload == Media.Preload.METADATA
            ariaLabel.get() == "ariaLabelString"
            ariaLabelledBy.get() == "self"
            sources*.src == ["video.webm", "video.mp4"]
            sources*.type == ["video/webm", "video/mp4"]
        }
        htmlView.videoSourceId.is(htmlView.videoId.sources[0])
        htmlView.audioId.controlsVisible
        htmlView.audioId.sources*.src == ["audio.mp3"]
    }

    def "A player accepts only sources"() {
        when: "Open a view with a span in a video"
        navigateToView(MediaWrongChildView)

        then: "The message names both elements"
        def e = thrown(GuiDevelopmentException)
        e.message == "'video' cannot contain 'span'"
    }

    def "Load fieldSetId from XML"() {
        when: "Open the HtmlView"
        def htmlView = navigateToView(HtmlView.class)

        then: "FieldSetId attributes will be loaded"
        verifyAll(htmlView.fieldSetId) {
            id.get() == "fieldSetId"
            ariaLabel.get() == "ariaLabelString"
            ariaLabelledBy.get() == "self"
            classNames.containsAll(["cssClassName1", "cssClassName2"])
            style.get("color") == "red"
            enabled
            height == "50px"
            maxHeight == "55px"
            maxWidth == "120px"
            minHeight == "40px"
            minWidth == "80px"
            element.themeList.containsAll(["badge", "primary", "small"])
            title.get() == "ariaLabelTitle"
            visible
            whiteSpace == HasText.WhiteSpace.PRE
            width == "100px"
            legendText == "Legend Text"
            content.count() == 2
            content.findAny().orElseThrow().getId().get().contains("nestedInput")
        }
    }
}
