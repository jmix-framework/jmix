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

import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.contextmenu.MenuDownloadManager;
import com.vaadin.flow.function.SerializableRunnable;

// CAUTION: copied from com.vaadin.flow.component.menubar.MenuBarItem [last update Vaadin 25.4.0]
@Tag("vaadin-menu-bar-item")
public class JmixMenuBarItem extends JmixMenuItem {

    protected final JmixMenuBar menuBar;

    public JmixMenuBarItem(JmixMenuBar menuBar, SerializableRunnable contentReset) {
        super(null, contentReset);
        this.menuBar = menuBar;
    }

    @Override
    protected void ensureTooltipElement() {
        menuBar.ensureTooltipElement();
    }

    @Override
    protected MenuDownloadManager getMenuDownloadManager() {
        return menuBar.getDownloadManager();
    }

    @Override
    public JmixMenuBarSubMenu getSubMenu() {
        return ((JmixMenuBarSubMenu) super.getSubMenu());
    }

    @Override
    protected JmixMenuBarSubMenu createSubMenu() {
        return new JmixMenuBarSubMenu(this, contentReset);
    }
}
