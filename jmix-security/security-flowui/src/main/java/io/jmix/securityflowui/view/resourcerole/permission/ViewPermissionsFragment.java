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

import com.vaadin.flow.component.AbstractField.ComponentValueChangeEvent;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.badge.BadgeVariant;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.shared.Tooltip;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import com.vaadin.flow.shared.Registration;
import io.jmix.core.JmixModules;
import io.jmix.core.Messages;
import io.jmix.core.annotation.Internal;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.component.checkbox.JmixCheckbox;
import io.jmix.flowui.component.checkbox.Switch;
import io.jmix.flowui.component.grid.TreeDataGrid;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.fragment.Fragment;
import io.jmix.flowui.fragment.FragmentDescriptor;
import io.jmix.flowui.icon.Icons;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.kit.icon.JmixFontIcon;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.security.model.ResourcePolicy;
import io.jmix.security.model.ResourcePolicyType;
import io.jmix.securityflowui.view.resourcerole.permission.ViewTargetNode.Kind;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static io.jmix.securityflowui.view.resourcerole.permission.PermissionMarkdownUtils.code;
import static io.jmix.securityflowui.view.resourcerole.permission.PermissionMarkdownUtils.toMarkdown;

/**
 * The Views and menu tab of the resource role editor: the menu items and views that the role allows, in a tree of the
 * main menu followed by the views that no menu item opens.
 */
@Internal
@FragmentDescriptor("view-permissions-fragment.xml")
public class ViewPermissionsFragment extends Fragment<VerticalLayout> implements PermissionFragment {

    protected static final String TARGET_COLUMN_KEY = "target";
    protected static final String IN_MENU_COLUMN_KEY = "inMenu";
    protected static final String OPEN_VIEW_COLUMN_KEY = "openView";
    protected static final String WILDCARD = PermissionState.WILDCARD;
    protected static final String ACTION = ResourcePolicy.DEFAULT_ACTION;
    protected static final int MAX_LISTED_MENU_ITEMS = 5;

    @ViewComponent
    protected TypedTextField<String> searchField;
    @ViewComponent
    protected Switch assignedOnlySwitch;
    @ViewComponent
    protected JmixCheckbox allViewsCheckbox;
    @ViewComponent
    protected JmixCheckbox allMenuItemsCheckbox;
    @ViewComponent
    protected TreeDataGrid<ViewTargetNode> viewsTree;

    @Autowired
    protected Messages messages;
    @Autowired
    protected Notifications notifications;
    @Autowired
    protected Icons icons;
    @Autowired
    protected JmixModules jmixModules;
    @Autowired
    protected PermissionCellSupport cellSupport;

    @Nullable
    protected PermissionContext context;
    @Nullable
    protected ViewTreeRows rows;
    protected List<Registration> wildcardHandlers = List.of();

    /**
     * The badges of a title cell that depend on the permissions.
     *
     * @param menuShownTooltip the tooltip of the badge of a menu group that is shown, or {@code null} without the badge
     * @param broken           whether the row has the warning of a menu item whose view is not allowed
     */
    protected record PermissionBadges(@Nullable String menuShownTooltip, boolean broken) {
    }

    @Subscribe
    public void onReady(ReadyEvent event) {
        initViewsTree();
    }

    @Subscribe("searchField")
    public void onSearchFieldComponentValueChange(
            ComponentValueChangeEvent<TypedTextField<String>, String> event) {
        applyFilters();
        if (rows != null && StringUtils.isNotBlank(searchField.getValue())) {
            rows.expandShown();
        }
    }

    @Subscribe("assignedOnlySwitch")
    public void onAssignedOnlySwitchComponentValueChange(ComponentValueChangeEvent<Switch, Boolean> event) {
        applyFilters();
    }

    @Subscribe(id = "expandAllButton", subject = "clickListener")
    public void onExpandAllButtonClick(ClickEvent<JmixButton> event) {
        // No rows are shown when the role is not found.
        if (rows != null) {
            rows.expandAll();
        }
    }

    @Subscribe(id = "collapseAllButton", subject = "clickListener")
    public void onCollapseAllButtonClick(ClickEvent<JmixButton> event) {
        if (rows != null) {
            rows.collapseAll();
        }
    }

    @NullMarked
    @Override
    public void setPermissionContext(PermissionContext context) {
        this.context = context;

        rows = new ViewTreeRows(viewsTree, context.targets().getViewTree(), this::isAssigned);
        rows.expandDefault(jmixModules.getLast().getId());

        addWildcardHandlers();
        // A role defined in code is opened to be read, so it shows what it grants.
        assignedOnlySwitch.setValue(context.readOnly());
        applyFilters();
        refreshWildcards();
    }

    @Override
    public void refresh() {
        if (rows != null) {
            rows.refresh();
        }
        refreshWildcards();
    }

    @Override
    public int getOwnTargetCount() {
        RolePoliciesEditor editor = getContext().editor();
        // Menu items and views are counted by their ids, as several menu items may share an id or open one view.
        Set<String> menuIds = new LinkedHashSet<>();
        Set<String> viewIds = new LinkedHashSet<>();
        for (ViewTargetNode node : getRows().getTargets()) {
            String menuId = getMenuItemId(node);
            if (menuId != null && editor.isGranted(ResourcePolicyType.MENU, menuId, null)) {
                menuIds.add(menuId);
            }
            String viewId = node.getViewId();
            if (viewId != null && editor.isGranted(ResourcePolicyType.SCREEN, viewId, null)) {
                viewIds.add(viewId);
            }
        }

        int count = menuIds.size() + viewIds.size();
        if (editor.isGranted(ResourcePolicyType.SCREEN, WILDCARD, null)) {
            count++;
        }
        if (editor.isGranted(ResourcePolicyType.MENU, WILDCARD, null)) {
            count++;
        }
        return count;
    }

    protected void initViewsTree() {
        viewsTree.addColumn(cellSupport.createTitleRenderer(viewsTree, this::createTargetCell,
                        this::updateTargetCell))
                .setKey(TARGET_COLUMN_KEY)
                .setHeader(getMessage("viewsTree.targetColumn.header"))
                .setFlexGrow(1)
                .setResizable(true)
                .setPartNameGenerator(node -> ViewTreeRows.isTarget(node)
                        ? null : PermissionCellSupport.GROUP_CELL_PART_NAME);

        String inMenuHeader = getMessage("viewsTree.inMenuColumn.header");
        viewsTree.addColumn(cellSupport.createCheckboxRenderer(node -> createInMenuCell(node, inMenuHeader)))
                .setKey(IN_MENU_COLUMN_KEY)
                .setHeader(inMenuHeader)
                .setAutoWidth(true)
                .setFlexGrow(0)
                .setTextAlign(ColumnTextAlign.CENTER);

        String openViewHeader = getMessage("viewsTree.openViewColumn.header");
        viewsTree.addColumn(cellSupport.createCheckboxRenderer(node -> createOpenViewCell(node, openViewHeader)))
                .setKey(OPEN_VIEW_COLUMN_KEY)
                .setHeader(openViewHeader)
                .setAutoWidth(true)
                .setFlexGrow(0)
                .setTextAlign(ColumnTextAlign.CENTER);
    }

    protected Component createTargetCell(ViewTargetNode node) {
        PermissionBadges permissionBadges = getPermissionBadges(node);
        List<Component> badges = new ArrayList<>();
        if (permissionBadges.menuShownTooltip() != null) {
            Badge shown = createBadge(getMessage("viewsTree.menuShown.badge"), BadgeVariant.SUCCESS);
            Tooltip.forComponent(shown).setMarkdown(permissionBadges.menuShownTooltip());
            badges.add(shown);
        }
        String accessKey = getAccessMessageKey(node);
        if (accessKey != null) {
            Badge access = createBadge("@" + node.getAccessAnnotation());
            Tooltip.forComponent(access).setMarkdown(getAccessTooltipMarkdown(node, accessKey));
            badges.add(access);
        }
        if (permissionBadges.broken()) {
            Badge warning = createBadge(getMessage("viewsTree.brokenMenuItem.tooltip"), BadgeVariant.WARNING,
                    BadgeVariant.ICON_ONLY);
            warning.setIcon(icons.get(JmixFontIcon.WARNING));
            Tooltip.forComponent(warning).setText(getMessage("viewsTree.brokenMenuItem.tooltip"));
            badges.add(warning);
        }
        Component cell = cellSupport.createTitleCell(getTargetText(node), badges.toArray(new Component[0]));
        ComponentUtil.setData(cell, PermissionBadges.class, permissionBadges);
        return cell;
    }

    /**
     * Updates the title cell when the grid refreshes its row: the cell is kept unless the permissions have changed
     * its badges.
     */
    protected Component updateTargetCell(Component cell, ViewTargetNode node) {
        return getPermissionBadges(node).equals(ComponentUtil.getData(cell, PermissionBadges.class))
                ? cell
                : createTargetCell(node);
    }

    protected PermissionBadges getPermissionBadges(ViewTargetNode node) {
        boolean menuShown = node.getKind() == Kind.MENU_GROUP && getContext().states().isMenuShown(node);
        return new PermissionBadges(menuShown ? getMenuShownTooltipMarkdown(node) : null, isBroken(node));
    }

    protected Badge createBadge(String text, BadgeVariant... variants) {
        Badge badge = uiComponents.create(Badge.class);
        badge.setText(text);
        badge.addThemeVariants(BadgeVariant.SMALL);
        badge.addThemeVariants(variants);
        return badge;
    }

    protected Component createInMenuCell(ViewTargetNode node, String header) {
        String menuId = getMenuItemId(node);
        if (menuId == null) {
            return uiComponents.create(Span.class);
        }
        return cellSupport.createCheckbox(getAriaLabel(header, node),
                () -> getContext().states().menuItem(menuId), getContext().readOnly(),
                granted -> getContext().editor().change(() -> setInMenu(menuId, granted)));
    }

    protected Component createOpenViewCell(ViewTargetNode node, String header) {
        String viewId = getOpenedViewId(node);
        if (viewId == null) {
            return uiComponents.create(Span.class);
        }
        return cellSupport.createCheckbox(getAriaLabel(header, node),
                () -> getContext().states().view(viewId), getContext().readOnly(),
                granted -> getContext().editor().change(() -> setOpenView(viewId, granted)));
    }

    /**
     * Grants or revokes the menu permission shared by the menu items with the id. Granting it grants the views these
     * menu items open as well, by own policies even where a wildcard or a base role grants a view, so that the menu
     * items keep their views when the wildcard or the base role is removed. A view that the role has an own policy
     * for, whatever its action, gets no other one.
     */
    protected void setInMenu(String menuId, boolean granted) {
        RolePoliciesEditor editor = getContext().editor();
        if (granted) {
            editor.grant(ResourcePolicyType.MENU, menuId, ACTION);
            for (ViewTargetNode node : getRows().getTargets()) {
                String viewId = node.getViewId();
                if (menuId.equals(getMenuItemId(node)) && viewId != null
                        && !editor.isGranted(ResourcePolicyType.SCREEN, viewId, null)) {
                    editor.grant(ResourcePolicyType.SCREEN, viewId, ACTION);
                }
            }
        } else {
            editor.revoke(ResourcePolicyType.MENU, menuId, null);
        }
    }

    protected void setOpenView(String viewId, boolean granted) {
        RolePoliciesEditor editor = getContext().editor();
        if (granted) {
            editor.grant(ResourcePolicyType.SCREEN, viewId, ACTION);
        } else {
            revokeMenuItemsOpening(viewId);
            editor.revoke(ResourcePolicyType.SCREEN, viewId, null);
        }
    }

    /**
     * Revokes the menu permissions of the menu items that open the view, so that no menu item is left in the menu
     * without its view. If some of the menu items that lose the permission are out of sight, a notification tells how
     * many they are.
     */
    protected void revokeMenuItemsOpening(String viewId) {
        RolePoliciesEditor editor = getContext().editor();
        List<ViewTargetNode> targets = getRows().getTargets();
        Set<String> menuIds = new LinkedHashSet<>();
        for (ViewTargetNode node : targets) {
            String menuId = getMenuItemId(node);
            if (menuId != null && viewId.equals(node.getViewId())
                    && editor.isGranted(ResourcePolicyType.MENU, menuId, null)) {
                menuIds.add(menuId);
            }
        }
        if (menuIds.isEmpty()) {
            return;
        }

        List<ViewTargetNode> revokedItems = targets.stream()
                .filter(node -> menuIds.contains(getMenuItemId(node)))
                .toList();
        boolean outOfSight = revokedItems.stream().anyMatch(node -> !getRows().isVisible(node));
        for (String menuId : menuIds) {
            editor.revoke(ResourcePolicyType.MENU, menuId, null);
        }

        if (outOfSight) {
            notifications.create(formatMessage("menuItemsRevoked.notification", revokedItems.size()))
                    .withType(Notifications.Type.WARNING)
                    .show();
        }
    }

    protected void setAllViews(boolean granted) {
        RolePoliciesEditor editor = getContext().editor();
        if (granted) {
            editor.grant(ResourcePolicyType.SCREEN, WILDCARD, ACTION);
        } else {
            // No menu item is left in the menu without its view.
            editor.revoke(ResourcePolicyType.SCREEN, WILDCARD, null);
            editor.revoke(ResourcePolicyType.MENU, WILDCARD, null);
        }
    }

    protected void setAllMenuItems(boolean granted) {
        RolePoliciesEditor editor = getContext().editor();
        if (granted) {
            editor.grant(ResourcePolicyType.MENU, WILDCARD, ACTION);
            if (!editor.isGranted(ResourcePolicyType.SCREEN, WILDCARD, null)) {
                editor.grant(ResourcePolicyType.SCREEN, WILDCARD, ACTION);
            }
        } else {
            editor.revoke(ResourcePolicyType.MENU, WILDCARD, null);
        }
    }

    protected void addWildcardHandlers() {
        wildcardHandlers.forEach(Registration::remove);
        boolean readOnly = getContext().readOnly();
        wildcardHandlers = List.of(
                cellSupport.addChangeHandler(allViewsCheckbox,
                        () -> getContext().states().wildcard(ResourcePolicyType.SCREEN), readOnly,
                        granted -> getContext().editor().change(() -> setAllViews(granted))),
                cellSupport.addChangeHandler(allMenuItemsCheckbox,
                        () -> getContext().states().wildcard(ResourcePolicyType.MENU), readOnly,
                        granted -> getContext().editor().change(() -> setAllMenuItems(granted))));
    }

    protected void refreshWildcards() {
        if (context == null) {
            return;
        }
        cellSupport.showStateAndTooltip(allViewsCheckbox,
                context.states().wildcard(ResourcePolicyType.SCREEN), context.readOnly());
        cellSupport.showStateAndTooltip(allMenuItemsCheckbox,
                context.states().wildcard(ResourcePolicyType.MENU), context.readOnly());
    }

    protected void applyFilters() {
        if (rows != null) {
            rows.setFilters(StringUtils.trimToEmpty(searchField.getValue()),
                    Boolean.TRUE.equals(assignedOnlySwitch.getValue()));
        }
    }

    /**
     * Returns whether the role or one of its base roles has a policy for the menu item or the view itself, even if a
     * wildcard of the role covers it. A grant by {@code screen *} or {@code menu *} alone does not count.
     */
    protected boolean isAssigned(ViewTargetNode node) {
        if (hasOwnPolicy(node)) {
            return true;
        }
        PermissionStates states = getContext().states();
        String menuId = getMenuItemId(node);
        String viewId = node.getViewId();
        return (menuId != null && states.isInherited(ResourcePolicyType.MENU, menuId))
                || (viewId != null && states.isInherited(ResourcePolicyType.SCREEN, viewId));
    }

    protected boolean hasOwnPolicy(ViewTargetNode node) {
        RolePoliciesEditor editor = getContext().editor();
        String menuId = getMenuItemId(node);
        String viewId = node.getViewId();
        return (menuId != null && editor.isGranted(ResourcePolicyType.MENU, menuId, null))
                || (viewId != null && editor.isGranted(ResourcePolicyType.SCREEN, viewId, null));
    }

    /**
     * Returns whether the menu item is shown in the menu but fails when clicked, as the role does not allow its view.
     * A view that any logged-in user or anyone can open never fails.
     */
    protected boolean isBroken(ViewTargetNode node) {
        String annotation = node.getAccessAnnotation();
        boolean opensWithoutPolicy = PermitAll.class.getSimpleName().equals(annotation)
                || AnonymousAllowed.class.getSimpleName().equals(annotation);
        return !opensWithoutPolicy && getContext().states().isMenuItemBroken(node);
    }

    /**
     * Returns the id of the menu item of the row, or {@code null} if the row is not a menu item.
     */
    @Nullable
    protected String getMenuItemId(ViewTargetNode node) {
        return node.getKind() == Kind.MENU_ITEM ? node.getMenuId() : null;
    }

    /**
     * Returns the id of the view that the row opens, or {@code null} if the row has no Open view cell.
     */
    @Nullable
    protected String getOpenedViewId(ViewTargetNode node) {
        return ViewTreeRows.isTarget(node) ? node.getViewId() : null;
    }

    /**
     * Returns the message key part of the access annotation of the view, or {@code null} if the view has none.
     */
    @Nullable
    protected String getAccessMessageKey(ViewTargetNode node) {
        String annotation = node.getAccessAnnotation();
        if (PermitAll.class.getSimpleName().equals(annotation)) {
            return "permitAll";
        }
        if (AnonymousAllowed.class.getSimpleName().equals(annotation)) {
            return "anonymousAllowed";
        }
        if (RolesAllowed.class.getSimpleName().equals(annotation)) {
            return "rolesAllowed";
        }
        return null;
    }

    /**
     * Returns the Markdown tooltip of the Shown badge of a menu group. It names the allowed items that make the group
     * shown, the first {@link #MAX_LISTED_MENU_ITEMS} of them, in bold.
     */
    protected String getMenuShownTooltipMarkdown(ViewTargetNode group) {
        PermissionStates states = getContext().states();
        List<String> titles = new ArrayList<>();
        collectShownMenuItemTitles(group, states, titles);
        String items = titles.subList(0, Math.min(titles.size(), MAX_LISTED_MENU_ITEMS)).stream()
                .map(PermissionMarkdownUtils::bold)
                .collect(Collectors.joining(", "));
        if (titles.size() > MAX_LISTED_MENU_ITEMS) {
            items = formatMessage("viewsTree.menuShown.more", items, titles.size() - MAX_LISTED_MENU_ITEMS);
        }
        return toMarkdown(formatMessage("viewsTree.menuShown.tooltip", items));
    }

    /**
     * Returns the Markdown tooltip of the badge that tells who can open a view whatever the role grants: the
     * annotation of the view as code and, for {@link RolesAllowed}, the roles in bold.
     *
     * @param accessKey the message key part of the annotation, see {@link #getAccessMessageKey(ViewTargetNode)}
     */
    protected String getAccessTooltipMarkdown(ViewTargetNode node, String accessKey) {
        String key = "viewsTree." + accessKey + ".tooltip";
        String annotation = code("@" + node.getAccessAnnotation());
        if (RolesAllowed.class.getSimpleName().equals(node.getAccessAnnotation())) {
            String roles = node.getAllowedRoles().stream()
                    .map(PermissionMarkdownUtils::bold)
                    .collect(Collectors.joining(", "));
            return toMarkdown(formatMessage(key, roles, annotation));
        }
        return toMarkdown(formatMessage(key, annotation));
    }

    protected void collectShownMenuItemTitles(ViewTargetNode node, PermissionStates states, List<String> titles) {
        for (ViewTargetNode child : node.getChildren()) {
            if (child.getKind() == Kind.MENU_ITEM) {
                String menuId = child.getMenuId();
                if (menuId != null && states.menuItem(menuId).isChecked()) {
                    titles.add(child.getTitle());
                }
            }
            collectShownMenuItemTitles(child, states, titles);
        }
    }

    protected String getTargetText(ViewTargetNode node) {
        String id = switch (node.getKind()) {
            case MENU_GROUP, MENU_ITEM -> node.getMenuId();
            case VIEW -> node.getViewId();
            default -> null;
        };
        return id == null || id.equals(node.getTitle()) ? node.getTitle() : node.getTitle() + " (" + id + ")";
    }

    protected String getAriaLabel(String header, ViewTargetNode node) {
        return formatMessage("permissionCheckbox.ariaLabel", header, node.getTitle());
    }

    protected String getMessage(String key) {
        return messages.getMessage(ViewPermissionsFragment.class, key);
    }

    protected String formatMessage(String key, Object... params) {
        return messages.formatMessage(ViewPermissionsFragment.class, key, params);
    }

    protected ViewTreeRows getRows() {
        if (rows == null) {
            throw new IllegalStateException(PermissionContext.class.getSimpleName() + " is not set");
        }
        return rows;
    }

    protected PermissionContext getContext() {
        if (context == null) {
            throw new IllegalStateException(PermissionContext.class.getSimpleName() + " is not set");
        }
        return context;
    }
}
