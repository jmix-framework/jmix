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

package io.jmix.securityflowui.view.resourcerole.permission;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.shared.Tooltip;
import com.vaadin.flow.component.treegrid.HierarchyColumnComponentRenderer;
import com.vaadin.flow.component.treegrid.TreeGrid;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.data.renderer.Renderer;
import com.vaadin.flow.function.SerializableBiFunction;
import com.vaadin.flow.function.SerializableFunction;
import com.vaadin.flow.function.ValueProvider;
import com.vaadin.flow.shared.Registration;
import io.jmix.core.Messages;
import io.jmix.core.annotation.Internal;
import io.jmix.flowui.UiComponents;
import io.jmix.flowui.icon.Icons;
import io.jmix.flowui.kit.icon.JmixFontIcon;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.function.Consumer;
import java.util.function.Supplier;

import static io.jmix.securityflowui.view.resourcerole.permission.PermissionMarkdownUtils.bold;
import static io.jmix.securityflowui.view.resourcerole.permission.PermissionMarkdownUtils.toMarkdown;

/**
 * Creates the permission cells of the tabs of the resource role editor and the texts that explain their state.
 */
@Internal
@NullMarked
@org.springframework.stereotype.Component("sec_PermissionCellSupport")
public class PermissionCellSupport {

    /**
     * The part name of the title cell of a row that has no permission of its own, such as a menu group, by which the
     * theme sets the row apart from the rows that hold permissions.
     */
    public static final String GROUP_CELL_PART_NAME = "permission-group-cell";

    /**
     * The class of the title cell of a row, see {@link #createTitleCell(String, Component...)}.
     */
    protected static final String TITLE_CELL_CLASS_NAME = "permission-title-cell";
    /**
     * The class of the text in a title cell, which the theme cuts with an ellipsis when it does not fit.
     */
    protected static final String TITLE_TEXT_CLASS_NAME = "permission-title-text";
    /**
     * The class of the icon that explains a row, see {@link #createInfoIcon(String)}.
     */
    protected static final String INFO_ICON_CLASS_NAME = "permission-info-icon";

    protected static final String VIA_SEPARATOR = " \u2192 ";
    protected static final String REFRESHER_KEY = "permissionRefresher";
    protected static final String TOOLTIP_SHOWN_KEY = "permissionTooltipShown";

    @Autowired
    protected UiComponents uiComponents;
    @Autowired
    protected Messages messages;
    @Autowired
    protected Icons icons;

    /**
     * Creates the checkbox of a permission. It is checked when the permission is in effect and enabled when the
     * permission can be changed, and its tooltip explains the state, see
     * {@link #getTooltipMarkdown(PermissionState)}. A change of its value calls the handler only if the permission, as
     * it is at that moment, can be changed and differs from the new value, so the checkbox of a read-only role or of a
     * state that has changed since the checkbox was created changes nothing.
     *
     * @param ariaLabel the text that tells assistive technologies what the checkbox grants
     * @param state     returns the current state of the permission
     * @param readOnly  whether the role is read-only
     * @param handler   grants the permission when called with {@code true} and revokes it with {@code false}
     * @return the checkbox
     */
    public Checkbox createCheckbox(String ariaLabel, Supplier<PermissionState> state, boolean readOnly,
                                   Consumer<Boolean> handler) {
        Checkbox checkbox = uiComponents.create(Checkbox.class);
        checkbox.setAriaLabel(ariaLabel);
        Runnable refresher = () -> showStateAndTooltip(checkbox, state.get(), readOnly);
        refresher.run();
        ComponentUtil.setData(checkbox, REFRESHER_KEY, refresher);
        addChangeHandler(checkbox, state, readOnly, handler);
        return checkbox;
    }

    /**
     * Creates the renderer of a column of checkboxes. When the grid refreshes a row, the renderer keeps the checkbox of
     * the row and shows the current state in it, so the checkbox that the user has just changed keeps the focus.
     *
     * @param cellFactory creates the cell of a row: a checkbox created by
     *                    {@link #createCheckbox(String, Supplier, boolean, Consumer)}, or another component for a row
     *                    that does not have the permission, which is kept as it is
     */
    protected <T> ComponentRenderer<Component, T> createCheckboxRenderer(
            SerializableFunction<T, Component> cellFactory) {
        return new ComponentRenderer<>(cellFactory, (cell, row) -> {
            if (ComponentUtil.getData(cell, REFRESHER_KEY) instanceof Runnable refresher) {
                refresher.run();
            }
            return cell;
        });
    }

    /**
     * Creates the renderer of the title column of a tree, like {@link TreeGrid#addComponentHierarchyColumn} does, but
     * one that can keep the cell of a row when the grid refreshes the row.
     *
     * @param cellFactory creates the cell of a row
     * @param cellUpdater returns the cell to show after a refresh of the row: the current one or a new one
     */
    public <T> Renderer<T> createTitleRenderer(TreeGrid<T> tree, ValueProvider<T, Component> cellFactory,
                                                 SerializableBiFunction<Component, T, Component> cellUpdater) {
        return new HierarchyColumnComponentRenderer<>(cellFactory, tree) {
            @Override
            public Component updateComponent(Component currentComponent, T row) {
                return cellUpdater.apply(currentComponent, row);
            }
        };
    }

    protected void showStateAndTooltip(Checkbox checkbox, PermissionState state, boolean readOnly) {
        showState(checkbox, state, readOnly);
        // The tooltip belongs to the checkbox rather than to a tooltip generator of the grid column: the cell tooltip
        // of a grid starts on every cell, even one without text, and then keeps the tooltips of badges and icons in
        // the cells from opening.
        String tooltip = getTooltipMarkdown(state);
        // Most of the checkboxes never need a tooltip, so it is created with the first text.
        if (tooltip != null || ComponentUtil.getData(checkbox, TOOLTIP_SHOWN_KEY) != null) {
            checkbox.setTooltipMarkdown(tooltip);
            ComponentUtil.setData(checkbox, TOOLTIP_SHOWN_KEY, true);
        }
    }

    /**
     * Shows the state of a permission in a checkbox: checked when the permission is in effect and enabled when it can
     * be changed.
     *
     * @param readOnly whether the role is read-only
     */
    public void showState(Checkbox checkbox, PermissionState state, boolean readOnly) {
        checkbox.setValue(state.isChecked());
        checkbox.setEnabled(state.isEditable(readOnly));
    }

    /**
     * Makes a change of the checkbox value grant or revoke a permission. The handler is called only if the permission,
     * as it is at that moment, can be changed and differs from the new value, so the checkbox of a read-only role, of
     * a state that has changed in the meantime, or a value set to show the current state changes nothing.
     *
     * @param state    returns the current state of the permission
     * @param readOnly whether the role is read-only
     * @param handler  grants the permission when called with {@code true} and revokes it with {@code false}
     * @return the registration that removes the handler
     */
    public Registration addChangeHandler(Checkbox checkbox, Supplier<PermissionState> state, boolean readOnly,
                                         Consumer<Boolean> handler) {
        return checkbox.addValueChangeListener(event -> {
            PermissionState currentState = state.get();
            boolean granted = Boolean.TRUE.equals(event.getValue());
            if (currentState.isEditable(readOnly) && granted != currentState.isChecked()) {
                handler.accept(granted);
            }
        });
    }

    /**
     * Creates the title cell of a row: the title, which the theme cuts with an ellipsis when it does not fit, followed
     * by the trailing components, such as badges and icons, which keep their size.
     *
     * @param title    the text of the title
     * @param trailing the components shown after the title
     * @return the cell
     */
    public Component createTitleCell(String title, Component... trailing) {
        Span cell = uiComponents.create(Span.class);
        cell.addClassName(TITLE_CELL_CLASS_NAME);

        Span titleSpan = uiComponents.create(Span.class);
        titleSpan.setText(title);
        titleSpan.addClassName(TITLE_TEXT_CLASS_NAME);
        cell.add(titleSpan);
        cell.add(trailing);
        return cell;
    }

    /**
     * Creates a small information icon that explains a row. It is meant to follow the title of the row, see
     * {@link #createTitleCell(String, Component...)}. The text is shown as a tooltip of the icon and is read out
     * by assistive technologies.
     *
     * @param text the explanation
     * @return the icon
     */
    public Component createInfoIcon(String text) {
        Component icon = icons.get(JmixFontIcon.INFO_CIRCLE_O);
        icon.getElement().getClassList().add(INFO_ICON_CLASS_NAME);
        icon.getElement().setAttribute("aria-label", text);
        Tooltip.forComponent(icon).setText(text);
        return icon;
    }

    /**
     * Returns the Markdown text that explains the state of a permission: where an inherited permission comes from and
     * how to remove it, which wildcard covers the permission, or which base role also grants a permission of the role.
     * The names of the roles and of the wildcard are bold, see {@link PermissionMarkdownUtils}.
     *
     * @return the Markdown, or {@code null} if the state needs no explanation
     */
    @Nullable
    public String getTooltipMarkdown(PermissionState state) {
        String text = switch (state.kind()) {
            case NOT_GRANTED -> null;
            case OWN -> state.inheritedFrom().isEmpty()
                    ? null
                    : formatMessage("ownAndInherited.tooltip", bold(state.inheritedFrom().get(0).roleName()));
            case INHERITED -> state.inheritedFrom().isEmpty()
                    ? null
                    : getInheritedTooltip(state.inheritedFrom().get(0));
            case WILDCARD -> state.wildcard() == null
                    ? null
                    : formatMessage("wildcard.tooltip", bold(getWildcardTitle(state.wildcard())));
        };
        return text == null ? null : toMarkdown(text);
    }

    /**
     * Returns the title of the row or the checkbox of a wildcard, such as "All entities" for {@code *} or
     * "All attributes" for {@code <entity>.*}.
     *
     * @param wildcard a wildcard as {@link PermissionState#wildcard()} holds it
     * @return the title, or the wildcard itself if it is not a known one
     */
    public String getWildcardTitle(String wildcard) {
        @Nullable String key = switch (wildcard) {
            case PermissionState.WILDCARD -> "wildcard.allEntities";
            case PermissionState.ALL_ATTRIBUTES_OF_ALL_ENTITIES -> "wildcard.allAttributesOfAllEntities";
            case PermissionState.ALL_VIEWS -> "wildcard.allViews";
            case PermissionState.ALL_MENU_ITEMS -> "wildcard.allMenuItems";
            case PermissionState.ALL_SPECIFIC_PERMISSIONS -> "wildcard.allSpecificPermissions";
            default -> PermissionState.isAllAttributes(wildcard) ? "wildcard.allAttributes" : null;
        };
        return key == null ? wildcard : messages.getMessage(PermissionCellSupport.class, key);
    }

    /**
     * Returns the text that tells where an inherited permission comes from, with the role names marked, see
     * {@link PermissionMarkdownUtils}.
     */
    protected String getInheritedTooltip(InheritedGrant grant) {
        if (grant.via().isEmpty()) {
            return formatMessage("inherited.tooltip", bold(grant.roleName()));
        }
        return formatMessage("inheritedVia.tooltip", bold(grant.roleName()),
                bold(String.join(VIA_SEPARATOR, grant.via())));
    }

    protected String formatMessage(String key, Object... params) {
        return messages.formatMessage(PermissionCellSupport.class, key, params);
    }
}
