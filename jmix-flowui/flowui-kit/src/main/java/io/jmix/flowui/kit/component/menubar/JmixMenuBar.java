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

package io.jmix.flowui.kit.component.menubar;

import com.vaadin.flow.component.*;
import com.vaadin.flow.component.contextmenu.MenuDownloadManager;
import com.vaadin.flow.component.contextmenu.MenuItem;
import com.vaadin.flow.component.contextmenu.MenuItemsArrayGenerator;
import com.vaadin.flow.component.contextmenu.SubMenu;
import com.vaadin.flow.component.menubar.MenuBar;
import com.vaadin.flow.component.shared.HasTooltip;
import com.vaadin.flow.component.shared.SlotUtils;
import com.vaadin.flow.component.shared.internal.BeforeClientResponseAction;
import com.vaadin.flow.dom.Element;
import com.vaadin.flow.function.SerializableConsumer;
import com.vaadin.flow.function.SerializableRunnable;
import com.vaadin.flow.server.streams.DownloadHandler;
import io.jmix.flowui.kit.component.contextmenu.JmixMenuManager;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

// CAUTION: copied from com.vaadin.flow.component.menubar.MenuBar [last update Vaadin 25.4.0]
public class JmixMenuBar extends MenuBar
        implements HasMenuItemsEnhanced, Focusable<JmixMenuBar>, HasTooltip {

    protected JmixMenuManager<MenuBar, MenuItem, SubMenu> menuManager;
    protected MenuItemsArrayGenerator<MenuItem> menuItemsArrayGenerator;

    protected final MenuDownloadManager downloadManager = new MenuDownloadManager(
            this, this::getItems, item -> item);

    // When calling `generateItems` without arguments, it will use
    // the previously generated items tree, re-filtering hidden items and
    // re-rendering the root items = the menu bar buttons, which snapshot the
    // item properties on render.
    protected final BeforeClientResponseAction buttonsUpdate = new BeforeClientResponseAction(
            this, () -> getElement().callJsFunction("$connector.generateItems"));

    @Nullable
    protected Integer attachedUiId;

    public JmixMenuBar() {
        initComponent();
    }

    protected void initComponent() {
        menuItemsArrayGenerator = new MenuItemsArrayGenerator<>(this);

        // Not a lambda because of UI serialization purposes
        SerializableRunnable resetContent = new SerializableRunnable() {
            @Override
            public void run() {
                resetContent();
                downloadManager.update();
            }
        };
        menuManager = new JmixMenuManager<>(this, resetContent,
                (menu, contentReset) -> new JmixMenuBarRootItem(this, contentReset),
                MenuItem.class, null);

        addAttachListener(this::attachListener);
    }

    @Override
    public JmixMenuItem addItem(String text) {
        return (JmixMenuItem) menuManager.addItem(text);
    }

    @Override
    public JmixMenuItem addItem(Component component) {
        return (JmixMenuItem) menuManager.addItem(component);
    }

    @Override
    public JmixMenuItem addItem(String text,
                                ComponentEventListener<ClickEvent<MenuItem>> clickListener) {
        return (JmixMenuItem) menuManager.addItem(text, clickListener);
    }

    public JmixMenuItem addItem(Component component,
                                ComponentEventListener<ClickEvent<MenuItem>> clickListener) {
        return (JmixMenuItem) menuManager.addItem(component, clickListener);
    }

    @Override
    public JmixMenuItem addItem(String text, String tooltipText) {
        return (JmixMenuItem) menuManager.addItem(text, tooltipText);
    }

    @Override
    public JmixMenuItem addItem(Component component, String tooltipText) {
        return (JmixMenuItem) menuManager.addItem(component, tooltipText);
    }

    @Override
    public JmixMenuItem addItem(String text, String tooltipText,
                                ComponentEventListener<ClickEvent<MenuItem>> clickListener) {
        return (JmixMenuItem) menuManager.addItem(text, tooltipText, clickListener);
    }

    @Override
    public JmixMenuItem addItem(Component component, String tooltipText,
                                ComponentEventListener<ClickEvent<MenuItem>> clickListener) {
        return (JmixMenuItem) menuManager.addItem(component, tooltipText, clickListener);
    }

    public JmixMenuItem addItemAtIndex(int index, String text) {
        return (JmixMenuItem) menuManager.addItemAtIndex(index, text);
    }

    public JmixMenuItem addItemAtIndex(int index, Component component) {
        return (JmixMenuItem) menuManager.addItemAtIndex(index, component);
    }

    @Override
    public JmixMenuItem addItemAtIndex(int index, String text,
                                       ComponentEventListener<ClickEvent<MenuItem>> clickListener) {
        return (JmixMenuItem) menuManager.addItemAtIndex(index, text, clickListener);
    }

    @Override
    public JmixMenuItem addItemAtIndex(int index, Component component,
                                       ComponentEventListener<ClickEvent<MenuItem>> clickListener) {
        return (JmixMenuItem) menuManager.addItemAtIndex(index, component, clickListener);
    }

    @Override
    public List<MenuItem> getItems() {
        return menuManager.getItems();
    }

    @Override
    public void remove(MenuItem... items) {
        menuManager.remove(items);
    }

    @Override
    public void removeAll() {
        menuManager.removeAll();
    }

    @Override
    public Stream<Component> getChildren() {
        return menuManager.getChildren();
    }

    protected void resetContent() {
        menuItemsArrayGenerator.generate();
        updateButtons();
    }

    protected void updateButtons() {
        buttonsUpdate.schedule();
    }

    protected MenuDownloadManager getDownloadManager() {
        return downloadManager;
    }

    protected void ensureTooltipElement() {
        if (SlotUtils.getElementsInSlot(this, "tooltip").count() == 0) {
            SlotUtils.addToSlot(this, "tooltip", new Element("vaadin-tooltip"));
        }
    }

    protected void attachListener(AttachEvent attachEvent) {
        String appId = attachEvent.getUI().getInternals().getAppId();
        initConnector(appId);
        resetContent();

        int uiId = attachEvent.getUI().getUIId();
        if (!Objects.equals(attachedUiId, uiId)) {
            attachedUiId = uiId;
            renewDownloads(getItems());
        }
    }

    /**
     * Registers the download handlers of the items again. The URL that Vaadin gives to the browser contains the id of
     * the UI that was current when the handler was set, so it is not served after the menu bar is moved to another UI.
     * The first attach may be such a move too.
     */
    protected void renewDownloads(List<MenuItem> items) {
        for (MenuItem item : items) {
            DownloadHandler downloadHandler = item.getDownloadHandler();
            if (downloadHandler != null) {
                // The download manager skips an item whose handler did not change.
                item.setDownloadHandler(null);
                item.setDownloadHandler(downloadHandler);
            }

            if (item.isParentItem()) {
                renewDownloads(item.getSubMenu().getItems());
            }
        }
    }

    protected void initConnector(String appId) {
        getElement().executeJs("window.Vaadin.Flow.menubarConnector.initLazy(this)");
    }

    /**
     * @deprecated not used by the menu bar anymore
     */
    @Deprecated(since = "3.2", forRemoval = true)
    protected void runBeforeClientResponse(SerializableConsumer<UI> command) {
        getElement().getNode().runWhenAttached(ui -> ui
                .beforeClientResponse(this, context -> command.accept(ui)));
    }
}
