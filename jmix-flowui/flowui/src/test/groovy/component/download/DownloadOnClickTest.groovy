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

package component.download

import com.vaadin.flow.component.Component
import com.vaadin.flow.component.ComponentUtil
import com.vaadin.flow.component.KeyDownEvent
import com.vaadin.flow.component.UI
import com.vaadin.flow.component.contextmenu.MenuItem
import com.vaadin.flow.component.download.DownloadTarget
import com.vaadin.flow.component.html.Span
import com.vaadin.flow.component.internal.PendingJavaScriptInvocation
import com.vaadin.flow.component.page.ExtendedClientDetails
import com.vaadin.flow.dom.JsFunction
import com.vaadin.flow.server.streams.DownloadHandler
import com.vaadin.flow.server.streams.DownloadResponse
import io.jmix.flowui.UiComponents
import io.jmix.flowui.component.usermenu.UserMenu
import io.jmix.flowui.kit.action.BaseAction
import io.jmix.flowui.kit.component.HasDownloadHandler
import io.jmix.flowui.kit.component.KeyCombination
import io.jmix.flowui.kit.component.button.JmixButton
import io.jmix.flowui.kit.component.combobutton.ComboButton
import io.jmix.flowui.kit.component.dropdownbutton.DropdownButton
import io.jmix.flowui.kit.component.menubar.JmixMenuBar
import io.jmix.flowui.testassist.vaadin.TestUI
import io.jmix.flowui.testassist.vaadin.TestVaadinRequest
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import test_support.spec.FlowuiTestSpecification

@SpringBootTest
class DownloadOnClickTest extends FlowuiTestSpecification {

    @Autowired
    UiComponents uiComponents

    // Vaadin holds the current UI by a weak reference
    protected UI reloadedUi

    def "The download handler and target of #name reach the Vaadin component"() {
        given:
        def handler = createHandler()
        def item = createItem(name)

        when:
        item.setDownloadHandler(handler)
        item.setDownloadTarget(DownloadTarget.NEW_TAB)

        then:
        item instanceof HasDownloadHandler
        item.downloadHandler.is(handler)
        item.downloadTarget == DownloadTarget.NEW_TAB
        getVaadinItem(item).downloadHandler.is(handler)
        getVaadinItem(item).downloadTarget == DownloadTarget.NEW_TAB

        where:
        name << ["comboButton", "dropdownButton.textItem", "dropdownButton.componentItem",
                 "userMenu.textItem", "userMenu.componentItem"]
    }

    def "#name cannot download"() {
        when:
        def item = createItem(name)

        then:
        !(item instanceof HasDownloadHandler)
        item.class.methods.every { it.name != "setDownloadHandler" }

        where:
        name << ["dropdownButton.actionItem", "userMenu.actionItem"]
    }

    def "The shortcut of #type.simpleName clicks it in the browser when there is a handler"() {
        given: "The shortcut is set before the handler, as the loaders do"
        def button = uiComponents.create(type)
        ui.add(button)
        button.setShortcutCombination(KeyCombination.create("ALT-L"))
        button.setDownloadHandler(createHandler())

        def serverClicks = 0
        button.addClickListener { serverClicks++ }
        flushPendingJavaScript()

        when:
        pressShortcut()

        then:
        serverClicks == 0
        countBrowserClicks(button) == 1

        where:
        type << [JmixButton, ComboButton]
    }

    def "The shortcut of #type.simpleName without a handler stays on the server"() {
        given:
        def button = uiComponents.create(type)
        ui.add(button)
        button.setShortcutCombination(KeyCombination.create("ALT-L"))

        def serverClicks = 0
        button.addClickListener { serverClicks++ }
        flushPendingJavaScript()

        when: "There was no handler"
        pressShortcut()

        then:
        serverClicks == 1
        countBrowserClicks(button) == 0

        when: "The handler is removed"
        button.setDownloadHandler(createHandler())
        button.setDownloadHandler(null)
        flushPendingJavaScript()
        pressShortcut()

        then:
        serverClicks == 2
        countBrowserClicks(button) == 0

        where:
        type << [JmixButton, ComboButton]
    }

    def "#name downloads after a move to another UI"() {
        given:
        def (Component component, Object item) = createComponentWithItem(name)
        ui.add(component)
        item.setDownloadHandler(createHandler())

        expect: "The browser gets the URL of a served resource"
        verifyServed(getClickUrls())

        when: "The page is reloaded in Tabbed Mode"
        openUi(2)
        component.element.removeFromTree(false)
        reloadedUi.add(component)

        then:
        verifyServed(getClickUrls())

        where:
        name << ["button", "menuBar"]
    }

    def "#name downloads when it is attached for the first time to another UI"() {
        given:
        def (Component component, Object item) = createComponentWithItem(name)
        item.setDownloadHandler(createHandler())

        when:
        openUi(2)
        reloadedUi.add(component)

        then:
        verifyServed(getClickUrls())

        where:
        name << ["button", "menuBar"]
    }

    def "#name keeps the URL when it is attached to the same UI again"() {
        given:
        def (Component component, Object item) = createComponentWithItem(name)
        ui.add(component)
        item.setDownloadHandler(createHandler())
        def urls = getClickUrls()

        when:
        ui.remove(component)
        ui.add(component)

        then:
        verifyServed(urls)
        getClickUrls() == urls

        where:
        name << ["button", "menuBar"]
    }

    protected List<Object> createComponentWithItem(String name) {
        if (name == "button") {
            def button = uiComponents.create(JmixButton)
            return [button, button]
        }

        def menuBar = new JmixMenuBar()
        def nestedItem = menuBar.addItem("Root").subMenu.addItem("Parent").subMenu.addItem("Item")
        return [menuBar, nestedItem]
    }

    /**
     * Makes a new UI of the same session current, as a page reload does.
     */
    protected void openUi(int uiId) {
        reloadedUi = new TestUI()
        reloadedUi.internals.setSession(vaadinSession)

        def clientDetails = Mockito.mock(ExtendedClientDetails)
        Mockito.when(clientDetails.getWindowName()).thenReturn("windowName")
        reloadedUi.internals.setExtendedClientDetails(clientDetails)

        reloadedUi.doInit(new TestVaadinRequest(springServlet.getService()), uiId, "testFlowuiAppId" + uiId)
        UI.setCurrent(reloadedUi)
    }

    protected void pressShortcut() {
        ComponentUtil.fireEvent(ui, new KeyDownEvent(ui, "l"))
    }

    protected int countBrowserClicks(Component button) {
        def element = button instanceof ComboButton ? button.buttonItem.element : button.element
        return flushPendingJavaScript().count {
            def call = it.invocation.jsCall
            it.owner == element.node && call?.methodName() == "callFunction" && call.arguments()[0] == "click"
        }
    }

    protected void verifyServed(Set<String> urls) {
        assert urls.size() == 1
        assert vaadinSession.resourceRegistry.getResource(URI.create(urls[0])).isPresent()
    }

    /**
     * Returns the URLs that the browser loads on a click. They are taken from the scripts, because Vaadin updates
     * the attribute of the element with the same URL by itself. A script that is disposed of in the same response
     * is left out.
     */
    protected Set<String> getClickUrls() {
        Map<List<Object>, Set<String>> urlsByScript = [:]
        flushPendingJavaScript().each {
            def call = it.invocation.jsCall
            if (call?.methodName() == "init") {
                def urls = new HashSet<String>()
                collectUrls(call.arguments()[1], urls)
                urlsByScript[[it.owner, call.arguments()[0]]] = urls
            } else if (call?.methodName() == "dispose") {
                urlsByScript.remove([it.owner, call.arguments()[0]])
            }
        }
        return urlsByScript.values().flatten() as Set
    }

    protected void collectUrls(Object value, Set<String> urls) {
        if (value instanceof JsFunction) {
            collectUrls(value.captures, urls)
        } else if (value instanceof Collection) {
            value.each { collectUrls(it, urls) }
        } else if (value instanceof String && value.startsWith("VAADIN/dynamic/resource/")) {
            urls << value
        }
    }

    protected List<PendingJavaScriptInvocation> flushPendingJavaScript() {
        def internals = UI.current.internals
        internals.stateTree.runExecutionsBeforeClientResponse()
        return internals.dumpPendingJavaScriptInvocations()
    }

    protected Object createItem(String name) {
        def action = new BaseAction("action")
        switch (name) {
            case "comboButton": return uiComponents.create(ComboButton)
            case "dropdownButton.textItem": return uiComponents.create(DropdownButton).addItem("item", "Text")
            case "dropdownButton.componentItem": return uiComponents.create(DropdownButton).addItem("item", new Span())
            case "dropdownButton.actionItem": return uiComponents.create(DropdownButton).addItem("item", action)
            case "userMenu.textItem": return uiComponents.create(UserMenu).addTextItem("item", "Text")
            case "userMenu.componentItem": return uiComponents.create(UserMenu).addComponentItem("item", new Span())
            case "userMenu.actionItem": return uiComponents.create(UserMenu).addActionItem("item", action)
            default: throw new IllegalArgumentException(name)
        }
    }

    protected MenuItem getVaadinItem(Object item) {
        return item instanceof ComboButton ? item.buttonItem : item.item
    }

    protected DownloadHandler createHandler() {
        return DownloadHandler.fromInputStream(event ->
                new DownloadResponse(new ByteArrayInputStream([1] as byte[]), "a.txt", "text/plain", 1))
    }
}
