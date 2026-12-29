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

package io.jmix.flowui.kit.component.combobutton;

import com.vaadin.flow.component.*;
import com.vaadin.flow.component.contextmenu.MenuItem;
import com.vaadin.flow.component.download.DownloadTarget;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.shared.HasThemeVariant;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.shared.Registration;
import io.jmix.flowui.kit.action.Action;
import io.jmix.flowui.kit.component.ComponentUtils;
import io.jmix.flowui.kit.component.HasAction;
import io.jmix.flowui.kit.component.HasDownloadHandler;
import io.jmix.flowui.kit.component.HasShortcutCombination;
import io.jmix.flowui.kit.component.KeyCombination;
import io.jmix.flowui.kit.component.dropdownbutton.AbstractDropdownButton;
import io.jmix.flowui.kit.component.menubar.JmixMenuBar;
import io.jmix.flowui.kit.component.menubar.JmixMenuItem;
import io.jmix.flowui.kit.icon.JmixFontIcon;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * ComboButton is a UI component that provides a combination of a button and a dropdown menu,
 * allowing users to trigger an action or open a menu of options.
 */
public class ComboButton extends AbstractDropdownButton
        implements ClickNotifier<MenuItem>, HasAction, HasShortcutCombination, HasDownloadHandler,
        HasThemeVariant<ComboButtonVariant> {

    protected static final String ATTRIBUTE_JMIX_ROLE_VALUE = "jmix-combo-button-icon";

    protected JmixMenuItem buttonItem;
    protected Component dropdownIcon = JmixFontIcon.COMBO_BUTTON_DROPDOWN.create();

    protected ComboButtonActionSupport actionSupport;
    protected ShortcutRegistration shortcutRegistration;
    protected KeyCombination shortcutCombination;

    public ComboButton() {
        buttonItem = createButtonItem();
        dropdownItem = createDropdownItem();
    }

    protected JmixMenuItem createButtonItem() {
        return getContent().addItem("");
    }

    protected JmixMenuItem createDropdownItem() {
        return getContent().addItem(dropdownIcon);
    }

    @Override
    protected JmixMenuBar initContent() {
        JmixMenuBar content = super.initContent();
        content.getElement().setAttribute(ATTRIBUTE_JMIX_ROLE_NAME, ATTRIBUTE_JMIX_ROLE_VALUE);

        return content;
    }

    protected JmixMenuItem getButtonItem() {
        return buttonItem;
    }

    @Override
    protected JmixMenuItem getDropdownItem() {
        return dropdownItem;
    }

    @Override
    public void setText(String text) {
        getButtonItem().setText(text);
        updateIconSlot();
    }

    @Override
    public String getText() {
        return getButtonItem().getText();
    }

    @Override
    public void setWhiteSpace(WhiteSpace value) {
        getButtonItem().setWhiteSpace(value);
    }

    @Override
    public WhiteSpace getWhiteSpace() {
        return getButtonItem().getWhiteSpace();
    }

    @Deprecated(since = "3.0", forRemoval = true)
    @Override
    public void setIconComponent(@Nullable Component icon) {
        if (icon != null && icon.getElement().isTextNode()) {
            throw new IllegalArgumentException(
                    "Text node can't be used as an icon.");
        }
        if (iconComponent != null) {
            getButtonItem().remove(iconComponent);
        }
        iconComponent = icon;

        updateIconSlot();
    }

    protected void updateIconSlot() {
        if (iconComponent != null) {
            getButtonItem().addComponentAsFirst(iconComponent);
        }
    }

    @Override
    public Registration addClickListener(ComponentEventListener<ClickEvent<MenuItem>> listener) {
        return getButtonItem().addClickListener(listener);
    }

    /**
     * {@inheritDoc}
     * <p>
     * If a download handler is set, the shortcut also starts the download.
     */
    @Override
    public ShortcutRegistration addClickShortcut(Key key, KeyModifier... keyModifiers) {
        return Shortcuts.addShortcutListener(getButtonItem(), event -> onClickShortcut(), key, keyModifiers)
                .allowBrowserDefault();
    }

    protected void onClickShortcut() {
        if (getDownloadHandler() != null) {
            // Only a click in the browser starts the download.
            getButtonItem().getElement().callJsFunction("click");
        } else {
            ComponentUtil.fireEvent(getButtonItem(), new ClickEvent<>(getButtonItem()));
        }
    }

    @Override
    public void setAction(@Nullable Action action, boolean overrideComponentProperties) {
        getActionSupport().setAction(action, overrideComponentProperties);
    }

    @Nullable
    @Override
    public Action getAction() {
        return getActionSupport().getAction();
    }

    /**
     * Returns the icon to be displayed in the dropdown area of the component.
     *
     * @return the icon to be displayed in the dropdown area of the component
     */
    @Nullable
    public Component getDropdownIcon() {
        return getDropdownIconComponent();
    }

    /**
     * Sets the icon to be displayed in the dropdown area of the component.
     *
     * @param icon the icon to be set, or {@code null} to remove the dropdown icon
     */
    public void setDropdownIcon(@Nullable Component icon) {
        setDropdownIconComponent(icon);
    }

    /**
     * Returns the component representing the icon displayed in the dropdown area.
     *
     * @return the component representing the dropdown icon, or {@code null} if no icon is set
     * @deprecated use {@link #getDropdownIcon()} instead
     */
    @Deprecated(since = "3.0", forRemoval = true)
    @Nullable
    public Component getDropdownIconComponent() {
        return dropdownIcon;
    }

    /**
     * Sets the icon to be displayed in the dropdown area of the component.
     *
     * @param icon the icon to be set, or {@code null} to remove the dropdown icon
     * @deprecated use {@link #setDropdownIcon(Component)} instead
     */
    @Deprecated(since = "3.0", forRemoval = true)
    public void setDropdownIconComponent(@Nullable Component icon) {
        if (dropdownIcon != null) {
            dropdownIcon.getParent()
                    .ifPresent(component -> dropdownIcon.getElement().removeFromParent());
        }

        dropdownIcon = icon;

        if (dropdownIcon != null) {
            getDropdownItem().add(dropdownIcon);
        }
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

    @Nullable
    @Override
    public KeyCombination getShortcutCombination() {
        return shortcutCombination;
    }

    @Nullable
    @Override
    public DownloadHandler getDownloadHandler() {
        return getButtonItem().getDownloadHandler();
    }

    @Override
    public void setDownloadHandler(@Nullable DownloadHandler downloadHandler) {
        getButtonItem().setDownloadHandler(downloadHandler);
    }

    @Override
    public DownloadTarget getDownloadTarget() {
        return getButtonItem().getDownloadTarget();
    }

    @Override
    public void setDownloadTarget(DownloadTarget downloadTarget) {
        getButtonItem().setDownloadTarget(downloadTarget);
    }

    protected ComboButtonActionSupport getActionSupport() {
        if (actionSupport == null) {
            actionSupport = new ComboButtonActionSupport(this);
        }

        return actionSupport;
    }
}
