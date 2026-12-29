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

import com.vaadin.flow.component.Component
import com.vaadin.flow.component.HasText
import com.vaadin.flow.component.button.Button
import com.vaadin.flow.component.download.DownloadTarget
import com.vaadin.flow.component.html.Span
import com.vaadin.flow.component.icon.VaadinIcon
import com.vaadin.flow.component.progressbar.ProgressBarVariant
import com.vaadin.flow.component.shared.DisableOnClickMode
import com.vaadin.flow.component.shared.SlotUtils
import com.vaadin.flow.component.shared.Tooltip
import com.vaadin.flow.component.upload.UploadCapture
import com.vaadin.flow.component.upload.receivers.MultiFileMemoryBuffer
import com.vaadin.flow.dom.ElementConstants
import component_xml_load.screen.ComponentView
import io.jmix.flowui.component.upload.receiver.FileTemporaryStorageBuffer
import io.jmix.flowui.component.usermenu.ViewUserMenuItem
import io.jmix.flowui.data.items.EnumDataProvider
import io.jmix.flowui.kit.component.KeyCombination
import io.jmix.flowui.kit.component.dropdownbutton.ActionItem
import io.jmix.flowui.kit.component.dropdownbutton.ComponentItem
import io.jmix.flowui.kit.component.dropdownbutton.DropdownButtonVariant
import io.jmix.flowui.kit.component.dropdownbutton.TextItem
import io.jmix.flowui.kit.component.usermenu.ActionUserMenuItem
import io.jmix.flowui.kit.component.usermenu.ComponentUserMenuItem
import io.jmix.flowui.kit.component.usermenu.TextUserMenuItem
import io.jmix.flowui.view.OpenMode
import org.springframework.boot.test.context.SpringBootTest
import test_support.entity.sec.RoleType
import test_support.spec.FlowuiTestSpecification

@SpringBootTest
class ComponentXmlLoadTest extends FlowuiTestSpecification {

    @Override
    void setup() {
        registerViewBasePackages("component_xml_load.screen")
    }

    def "Load avatar component from XML"() {
        when: "Open the ComponentView"
        def componentView = navigateToView(ComponentView.class)

        then: "Avatar attributes will be loaded"
        verifyAll(componentView.avatarId) {
            id.get() == "avatarId"
            abbreviation == "abbreviationString"
            classNames.containsAll(["cssClassName1", "cssClassName2"])
            style.get("color") == "red"
            colorIndex == 50
            height == "50px"
            image == "imageString"
            maxHeight == "55px"
            maxWidth == "120px"
            minHeight == "40px"
            minWidth == "80px"
            name == "nameString"
            themeName == "large"
            visible
            width == "100px"
        }
    }

    def "Load icon component from XML"() {
        when: "Open the ComponentView"
        def componentView = navigateToView(ComponentView.class)

        then: "Icon component will be loaded"
        verifyAll(componentView.iconId) {
            id.get() == "iconId"
            classNames.containsAll(["cssClassName1", "cssClassName2"])
            style.get("background-color") == "red"
            color == "purple"
            getElement().getAttribute("icon") == "vaadin:check"
            getStyle().get(ElementConstants.STYLE_WIDTH) == "2em"
            getStyle().get(ElementConstants.STYLE_HEIGHT) == "2em"
            visible
        }
    }

    def "Load svgIcon component from XML"() {
        when: "Open the ComponentView"
        def componentView = navigateToView(ComponentView.class)

        then: "SvgIcon component will be loaded"
        verifyAll(componentView.svgIconId) {
            id.get() == "svgIconId"
            classNames.containsAll(["cssClassName1", "cssClassName2"])
            style.get("background-color") == "red"
            color == "purple"
            src == "resourceString"
            symbol == "code-branch"
            getStyle().get(ElementConstants.STYLE_WIDTH) == "2em"
            getStyle().get(ElementConstants.STYLE_HEIGHT) == "2em"
            visible
        }
    }

    def "Load fontIcon component from XML"() {
        when: "Open the ComponentView"
        def componentView = navigateToView(ComponentView.class)

        then: "FontIcon component will be loaded"
        verifyAll(componentView.fontIconId) {
            id.get() == "fontIconId"
            charCode == "charCode"
            classNames.containsAll(["cssClassName1", "cssClassName2"])
            style.get("display") == "flex"
            color == "purple"
            fontFamily == "Lumo Icons"
            iconClassNames.toList().containsAll(["iconClassName1", "iconClassName2"])
            ligature == "ligature"
            getStyle().get(ElementConstants.STYLE_WIDTH) == "2em"
            getStyle().get(ElementConstants.STYLE_HEIGHT) == "2em"
            visible
        }
    }

    def "Load button component from XML"() {
        when: "Open the ComponentView"
        def componentView = navigateToView(ComponentView.class)

        then: "Button attributes will be loaded"
        verifyAll(componentView.buttonId) {
            id.get() == "buttonId"
            autofocus
            classNames.containsAll(["cssClassName1", "cssClassName2"])
            style.get("color") == "red"
            icon.element.getAttribute("icon") ==
                    VaadinIcon.YOUTUBE.create().element.getAttribute("icon")
            disableOnClick
            downloadTarget == DownloadTarget.NEW_TAB
            enabled
            height == "50px"
            iconAfterText
            shortcutCombination == KeyCombination.create("ALT-L")
            maxHeight == "55px"
            maxWidth == "120px"
            minHeight == "40px"
            minWidth == "80px"
            text == "textString"
            tabIndex == 3
            themeNames.containsAll(["large", "primary"])
            title == "buttonTitle"
            visible
            whiteSpace == HasText.WhiteSpace.PRE
            width == "100px"


            tooltip.text == "tooltipText"
            tooltip.focusDelay == 1
            tooltip.hideDelay == 2
            tooltip.hoverDelay == 3
            tooltip.manual
            tooltip.opened
            tooltip.position == Tooltip.TooltipPosition.BOTTOM
        }
    }

    def "Load button disableOnClickMode from XML"() {
        when: "Open the ComponentView"
        def componentView = navigateToView(ComponentView.class)

        then: "The mode turns disable on click on"
        verifyAll(componentView.buttonWithDisableOnClickModeId) {
            disableOnClick
            disableOnClickMode == DisableOnClickMode.UNTIL_RESPONSE
        }

        and: "The disableOnClick attribute still turns it off"
        verifyAll(componentView.buttonWithDisableOnClickModeTurnedOffId) {
            !disableOnClick
            disableOnClickMode == DisableOnClickMode.UNTIL_RESPONSE
        }
    }

    def "Load tooltip with markdown from XML"() {
        when: "Open the ComponentView"
        def componentView = navigateToView(ComponentView.class)

        then: "Tooltip with markdown=\"true\" is loaded in Markdown mode"
        def markdownTooltip = SlotUtils.getElementsInSlot(componentView.markdownTooltipButtonId, "tooltip")
                .findFirst().get()
        markdownTooltip.getProperty("text") == "**Bold** _italic_"
        markdownTooltip.getProperty("markdown", false)

        and: "Tooltip without markdown attribute stays in plain text mode"
        def plainTooltip = SlotUtils.getElementsInSlot(componentView.buttonId, "tooltip")
                .findFirst().get()
        !plainTooltip.getProperty("markdown", false)
    }

    def "Load button component with Action from XML"() {
        when: "Open the ComponentView"
        def componentView = navigateToView(ComponentView.class)

        then: "Button attributes will be loaded"
        verifyAll(componentView.buttonWithActionId) {
            id.get() == "buttonWithActionId"
            action == componentView.buttonAction
            icon.element.getAttribute("icon")
                    == componentView.buttonAction.icon.element.getAttribute("icon")
            enabled == componentView.buttonAction.enabled
            visible == componentView.buttonAction.visible
            text == componentView.buttonAction.text
            title == componentView.buttonAction.description
            themeNames.containsAll(["primary"])
        }
    }

    def "Load details component from XML"() {
        when: "Open the ComponentView"
        def componentView = navigateToView(ComponentView.class)

        then: "Details attributes will be loaded"
        verifyAll(componentView.detailsId) {
            id.get() == "detailsId"
            classNames.containsAll(["cssClassName1", "cssClassName2"])
            style.get("color") == "red"
            enabled
            height == "50px"
            maxHeight == "55px"
            maxWidth == "120px"
            minHeight == "40px"
            minWidth == "80px"
            summaryText == "summaryTextString"
            themeNames.containsAll(["small", "filled"])
            visible
            width == "100px"
            (getContent().find() as Component).getId().get() == "detailsChild"

            tooltip.text == "tooltipText"
            tooltip.focusDelay == 1
            tooltip.hideDelay == 2
            tooltip.hoverDelay == 3
            tooltip.manual
            tooltip.opened
            tooltip.position == Tooltip.TooltipPosition.BOTTOM
        }
    }

    def "Load progressBar component from XML"() {
        when: "Open the ComponentView"
        def componentView = navigateToView(ComponentView.class)

        then: "ProgressBar attributes will be loaded"
        verifyAll(componentView.progressBarId) {
            id.get() == "progressBarId"
            classNames.containsAll(["cssClassName1", "cssClassName2"])
            style.get("color") == "red"
            height == "50px"
            !indeterminate
            max == 95
            maxHeight == "55px"
            maxWidth == "120px"
            min == 5
            minHeight == "40px"
            minWidth == "80px"
            themeNames.containsAll([ProgressBarVariant.LUMO_ERROR.getVariantName()])
            value == 67
            visible
            width == "100px"
        }
    }

    def "Load userMenu component from XML"() {
        when: "Open the ComponentView"
        def componentView = navigateToView(ComponentView.class)

        then: "UserMenu attributes will be loaded"
        verifyAll(componentView.userMenu) {
            id.get() == "userMenu"
            classNames.containsAll(["cssClassName1", "cssClassName2"])
            style.get("color") == "red"
            enabled
            openOnHover
            tabIndex == 3
            themeNames.containsAll([DropdownButtonVariant.LUMO_SMALL.getVariantName(),
                                    DropdownButtonVariant.LUMO_PRIMARY.getVariantName()])
            title == "dropdownButtonTitle"
            visible
            getItems().size() == 5
            (getItem("firstActionItem") as ActionUserMenuItem).getAction().getId() == "action2"
            (getItem("secondActionItem") as ActionUserMenuItem).getAction().getText() == "Action Text"
            ((getItem("componentItem") as ComponentUserMenuItem).getContent() as Span).getText() == "content"
            (getItem("textItem") as TextUserMenuItem).getText() == "textItemContent"
            (getItem("textItem") as TextUserMenuItem).getIcon().element.getAttribute("icon") ==
                    VaadinIcon.FILE.create().element.getAttribute("icon")
            (getItem("viewItem") as ViewUserMenuItem).getText() == "viewItemText"
            (getItem("viewItem") as ViewUserMenuItem).getViewClass() == ComponentView
            (getItem("viewItem") as ViewUserMenuItem).getOpenMode() == OpenMode.DIALOG
            (getItem("componentItem") as ComponentUserMenuItem).downloadTarget == DownloadTarget.NEW_TAB
            (getItem("textItem") as TextUserMenuItem).downloadTarget == DownloadTarget.NEW_TAB
            getItem("secondActionItem").item.element.getProperty("tooltip") == "Action Description"
        }
    }

    def "Load dropdownButton component from XML"() {
        when: "Open the ComponentView"
        def componentView = navigateToView(ComponentView.class)

        then: "DropdownButton attributes will be loaded"
        verifyAll(componentView.dropdownButtonId) {
            id.get() == "dropdownButtonId"
            classNames.containsAll(["cssClassName1", "cssClassName2"])
            style.get("color") == "red"
            (!dropdownIndicatorVisible)
            enabled
            height == "50px"
            icon.element.getAttribute("icon") ==
                    VaadinIcon.GAMEPAD.create().element.getAttribute("icon")
            maxHeight == "55px"
            maxWidth == "120px"
            minHeight == "40px"
            minWidth == "80px"
            openOnHover
            tabIndex == 3
            text == "dropdownButtonText"
            themeNames.containsAll([DropdownButtonVariant.LUMO_SMALL.getVariantName(),
                                    DropdownButtonVariant.LUMO_PRIMARY.getVariantName()])
            title == "dropdownButtonTitle"
            visible
            whiteSpace == HasText.WhiteSpace.PRE
            width == "100px"
            getItems().size() == 4
            (getItem("firstActionItem") as ActionItem).getAction().getId() == "action2"
            (getItem("secondActionItem") as ActionItem).getAction().getText() == "Action Text"
            ((getItem("componentItem") as ComponentItem).getContent() as Span).getText() == "content"
            (getItem("textItem") as TextItem).getText() == "textItemContent"
            (getItem("componentItem") as ComponentItem).downloadTarget == DownloadTarget.NEW_TAB
            (getItem("textItem") as TextItem).downloadTarget == DownloadTarget.NEW_TAB
            getItem("secondActionItem").item.element.getProperty("tooltip") == "Action Description"
        }
    }

    def "Load comboButton component from XML"() {
        when: "Open the ComponentView"
        def componentView = navigateToView(ComponentView.class)

        then: "ComboButton attributes will be loaded"
        verifyAll(componentView.comboButtonId) {
            id.get() == "comboButtonId"
            action.getText() == "Action Text"
            classNames.containsAll(["cssClassName1", "cssClassName2"])
            style.get("color") == "red"
            getDropdownIcon().element.getAttribute("icon")
                    == VaadinIcon.CHECK.create().element.getAttribute("icon")
            enabled
            height == "50px"
            icon.element.getAttribute("icon") ==
                    VaadinIcon.GAMEPAD.create().element.getAttribute("icon")
            shortcutCombination == KeyCombination.create("ALT-L")
            maxHeight == "55px"
            maxWidth == "120px"
            minHeight == "40px"
            minWidth == "80px"
            openOnHover
            tabIndex == 3
            text == "comboButtonText"
            themeNames.containsAll([DropdownButtonVariant.LUMO_PRIMARY.getVariantName()])
            title == "comboButtonTitle"
            visible
            whiteSpace == HasText.WhiteSpace.PRE
            width == "100px"
            getItems().size() == 4
            (getItem("firstActionItem") as ActionItem).getAction().getId() == "action2"
            (getItem("secondActionItem") as ActionItem).getAction().getText() == "Action Text"
            ((getItem("componentItem") as ComponentItem).getContent() as Span).getText() == "content"
            (getItem("textItem") as TextItem).getText() == "textItemContent"
            downloadTarget == DownloadTarget.NEW_TAB
            (getItem("textItem") as TextItem).downloadTarget == DownloadTarget.SAVE_AS_FILE
            getItem("secondActionItem").item.element.getProperty("tooltip") == "Action Description"
        }
    }

    def "Load upload component from XML"() {
        when: "Open the ComponentView"
        def componentView = navigateToView(ComponentView.class)

        then: "Upload attributes will be loaded"
        verifyAll(componentView.uploadId) {
            id.get() == "uploadId"
            acceptedFileTypes.containsAll([".jpg"])
            !autoUpload
            capture == UploadCapture.ENVIRONMENT
            classNames.containsAll(["cssClassName1", "cssClassName2"])
            style.get("color") == "red"
            dropAllowed
            (dropLabel as HasText).getText() == "dropLabelString"
            dropLabelIcon.element.getAttribute("icon") ==
                    VaadinIcon.UPLOAD.create().element.getAttribute("icon")
            enabled
            height == "50px"
            maxFiles == 5
            maxFileSize == 10480000
            maxHeight == "55px"
            maxWidth == "120px"
            minHeight == "40px"
            minWidth == "80px"
            receiver instanceof MultiFileMemoryBuffer
            (uploadButton as Button).getIcon().element.getAttribute("icon") ==
                    VaadinIcon.UPLOAD_ALT.create().element.getAttribute("icon")
            (uploadButton as Button).getText() == "uploadTextString"
            !visible
            width == "100px"
        }
    }

    def "Load upload component with receiver fqn from XML"() {
        when: "Open the ComponentView"
        def componentView = navigateToView(ComponentView.class)

        then: "Upload with receiver fqn will be loaded"
        verifyAll(componentView.uploadWithReceiverFqn) {
            id.get() == "uploadWithReceiverFqn"
            receiver instanceof FileTemporaryStorageBuffer
        }
    }

    def "Load upload component with accepted MIME types and file extensions from XML"() {
        when: "Open the ComponentView"
        def componentView = navigateToView(ComponentView.class)

        then: "Accepted MIME types and file extensions will be loaded"
        verifyAll(componentView.acceptedTypesUpload) {
            id.get() == "acceptedTypesUpload"
            acceptedMimeTypes == ["image/png", "image/jpeg"]
            acceptedFileExtensions == [".pdf", ".doc"]
        }
    }

    def "Load virtualList component from XML"() {
        when: "Open the ComponentView"
        def componentView = navigateToView(ComponentView.class)

        then: "VirtualList attributes will be loaded"
        verifyAll(componentView.virtualListId) {
            id.get() == "virtualListId"
            classNames.containsAll(["cssClassName1", "cssClassName2"])
            style.get("color") == "red"
            enabled
            height == "50px"
            maxHeight == "55px"
            maxWidth == "120px"
            minHeight == "40px"
            minWidth == "80px"
            tabIndex == 3
            !visible
            width == "100px"
        }
    }

    def "Load virtualList with itemsEnum from XML"() {
        when: "Open the ComponentView"
        def componentView = navigateToView(ComponentView.class)

        then: "ItemsEnum should be loaded"
        verifyAll(componentView.virtualListItemsEnumId) {
            id.get() == "virtualListItemsEnumId"
            (dataProvider as EnumDataProvider<RoleType>).getEnumClass() == RoleType.class
        }
    }
}
