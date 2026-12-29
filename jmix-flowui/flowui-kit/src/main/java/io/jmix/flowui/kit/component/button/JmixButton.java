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

package io.jmix.flowui.kit.component.button;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.KeyModifier;
import com.vaadin.flow.component.ShortcutRegistration;
import com.vaadin.flow.component.Shortcuts;
import com.vaadin.flow.component.button.Button;
import io.jmix.flowui.kit.action.Action;
import io.jmix.flowui.kit.component.*;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

public class JmixButton extends Button
        implements HasTitle, HasAction, HasShortcutCombination, HasDownloadHandler {

    protected JmixButtonActionSupport actionSupport;
    protected ShortcutRegistration shortcutRegistration;
    protected KeyCombination shortcutCombination;

    @Nullable
    protected Integer attachedUiId;

    @Override
    public void setAction(@Nullable Action action, boolean overrideComponentProperties) {
        getActionSupport().setAction(action, overrideComponentProperties);
    }

    @Nullable
    @Override
    public Action getAction() {
        return getActionSupport().getAction();
    }

    protected JmixButtonActionSupport getActionSupport() {
        if (actionSupport == null) {
            actionSupport = new JmixButtonActionSupport(this);
        }

        return actionSupport;
    }

    @Nullable
    @Override
    public KeyCombination getShortcutCombination() {
        return shortcutCombination;
    }

    @Override
    public void setShortcutCombination(@Nullable KeyCombination shortcutCombination) {
        KeyCombination oldValue = getShortcutCombination();
        if (!Objects.equals(oldValue, shortcutCombination)) {
            this.shortcutCombination = shortcutCombination;

            if (shortcutRegistration != null) {
                shortcutRegistration.remove();
                shortcutRegistration = null;
            }

            if (shortcutCombination != null) {
                shortcutRegistration = ComponentUtils.addClickShortcut(this, shortcutCombination);
            }
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * If a download handler is set, the shortcut also starts the download.
     */
    @Override
    public ShortcutRegistration addClickShortcut(Key key, KeyModifier... keyModifiers) {
        return Shortcuts.addShortcutListener(this, event -> onClickShortcut(), key, keyModifiers)
                .allowBrowserDefault();
    }

    protected void onClickShortcut() {
        if (getDownloadHandler() != null) {
            // Only a click in the browser starts the download.
            clickInClient();
        } else {
            fireEvent(new ClickEvent<>(this));
        }
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);

        int uiId = attachEvent.getUI().getUIId();
        if (!Objects.equals(attachedUiId, uiId)) {
            attachedUiId = uiId;
            renewDownload();
        }
    }

    /**
     * Registers the download handler again. The URL that Vaadin gives to the browser contains the id of the UI that
     * was current when the handler was set, so it is not served after the button is moved to another UI. The first
     * attach may be such a move too.
     */
    protected void renewDownload() {
        if (getDownloadHandler() != null) {
            setDownloadHandler(getDownloadHandler());
        }
    }
}
