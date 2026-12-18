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

import com.vaadin.flow.component.treegrid.TreeGrid;
import com.vaadin.flow.data.provider.hierarchy.HierarchicalDataProvider.HierarchyFormat;
import com.vaadin.flow.data.provider.hierarchy.TreeData;
import com.vaadin.flow.data.provider.hierarchy.TreeDataProvider;
import io.jmix.core.annotation.Internal;
import io.jmix.securityflowui.view.resourcerole.permission.ViewTargetNode.Kind;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * The rows of the tree of menu items and views on the Views and menu tab of the resource role editor: which rows the
 * filters show and which rows are expanded. The filters match the menu items and the views; the tree shows a row that
 * holds them when a row below it is shown.
 */
@Internal
@NullMarked
public class ViewTreeRows {

    protected final TreeGrid<ViewTargetNode> tree;
    protected final List<ViewTargetNode> roots;
    protected final Predicate<ViewTargetNode> assigned;
    protected final Map<ViewTargetNode, ViewTargetNode> parents = new HashMap<>();
    protected final List<ViewTargetNode> nodes = new ArrayList<>();
    protected final List<ViewTargetNode> targets = new ArrayList<>();
    protected final PermissionGridRows<ViewTargetNode> gridRows;

    protected String search = "";
    protected boolean assignedOnly;
    protected Set<ViewTargetNode> rowsShownBySwitches = Set.of();

    /**
     * Shows the nodes in the tree grid, with no filter set.
     *
     * @param roots    the nodes at the top of the tree
     * @param assigned returns whether the role or one of its base roles has a policy for a menu item or a view
     *                 itself, for the "Assigned only" filter
     */
    public ViewTreeRows(TreeGrid<ViewTargetNode> tree, List<ViewTargetNode> roots,
                        Predicate<ViewTargetNode> assigned) {
        this.tree = tree;
        this.roots = List.copyOf(roots);
        this.assigned = assigned;
        for (ViewTargetNode root : this.roots) {
            index(root);
        }

        TreeData<ViewTargetNode> treeData = new TreeData<>();
        treeData.addItems(this.roots, ViewTargetNode::getChildren);
        TreeDataProvider<ViewTargetNode> dataProvider = new TreeDataProvider<>(treeData, HierarchyFormat.NESTED);
        dataProvider.setFilter(this::isShown);
        tree.setDataProvider(dataProvider);
        gridRows = new PermissionGridRows<>(tree, () -> nodes, node -> !isTarget(node) || isShown(node));
    }

    /**
     * Returns whether the node is a menu item or a view, the rows that hold permissions.
     */
    public static boolean isTarget(ViewTargetNode node) {
        return node.getKind() == Kind.MENU_ITEM || node.getKind() == Kind.VIEW;
    }

    /**
     * Returns the menu items and the views of the tree, in tree order.
     */
    public List<ViewTargetNode> getTargets() {
        return targets;
    }

    /**
     * Sets the filters. A row that "Assigned only" showed stays shown after its permissions are removed, until a
     * filter changes, so that a permission removed by mistake can be granted again.
     *
     * @param search       the text to look for in the titles and the ids, or an empty string
     * @param assignedOnly whether to show only the menu items and views that the role grants or inherits
     */
    public void setFilters(String search, boolean assignedOnly) {
        this.search = search.trim();
        this.assignedOnly = assignedOnly;
        rowsShownBySwitches = targets.stream()
                .filter(this::passesSwitches)
                .collect(Collectors.toSet());
        gridRows.refreshAll();
    }

    /**
     * Shows the changed permissions, see {@link PermissionGridRows#refresh()}.
     */
    protected void refresh() {
        gridRows.refresh();
    }

    /**
     * Returns whether a menu item or a view passes the filters.
     */
    public boolean isShown(ViewTargetNode node) {
        return isTarget(node)
                && matchesSearch(node)
                && (rowsShownBySwitches.contains(node) || passesSwitches(node));
    }

    /**
     * Returns whether a menu item or a view is in sight: it passes the filters and the rows that hold it are expanded.
     */
    public boolean isVisible(ViewTargetNode node) {
        if (!isShown(node)) {
            return false;
        }
        for (ViewTargetNode parent = parents.get(node); parent != null; parent = parents.get(parent)) {
            if (!tree.isExpanded(parent)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Expands the main menu and, among the views not in the menu, those of the application module. The views of
     * add-ons and of the framework stay collapsed.
     *
     * @param applicationModuleId the id of the Jmix module of the application
     */
    public void expandDefault(String applicationModuleId) {
        for (ViewTargetNode root : roots) {
            if (root.getKind() == Kind.MENU_SECTION) {
                tree.expandRecursively(List.of(root), Integer.MAX_VALUE);
            } else if (root.getKind() == Kind.OTHER_SECTION) {
                tree.expand(List.of(root));
                String applicationModulePath = root.getPath() + "/" + applicationModuleId;
                for (ViewTargetNode child : root.getChildren()) {
                    if (child.getKind() == Kind.MODULE && child.getPath().equals(applicationModulePath)) {
                        tree.expandRecursively(List.of(child), Integer.MAX_VALUE);
                    }
                }
            }
        }
    }

    public void expandAll() {
        tree.expandRecursively(roots, Integer.MAX_VALUE);
    }

    public void collapseAll() {
        tree.collapseRecursively(roots, Integer.MAX_VALUE);
    }

    /**
     * Expands the rows that hold the shown menu items and views, so that the rows a search finds are in sight.
     */
    public void expandShown() {
        Set<ViewTargetNode> ancestors = new LinkedHashSet<>();
        for (ViewTargetNode node : targets) {
            if (isShown(node)) {
                ViewTargetNode parent = parents.get(node);
                while (parent != null && ancestors.add(parent)) {
                    parent = parents.get(parent);
                }
            }
        }
        tree.expand(ancestors);
    }

    protected void index(ViewTargetNode node) {
        nodes.add(node);
        if (isTarget(node)) {
            targets.add(node);
        }
        for (ViewTargetNode child : node.getChildren()) {
            parents.put(child, node);
            index(child);
        }
    }

    /**
     * Returns whether the row or a menu group, a module or an entity that holds it matches the search, so that a
     * matching group shows all its menu items.
     */
    protected boolean matchesSearch(ViewTargetNode node) {
        if (search.isEmpty()) {
            return true;
        }
        for (ViewTargetNode current = node; current != null && !isSection(current); current = parents.get(current)) {
            if (StringUtils.containsIgnoreCase(current.getTitle(), search)
                    || StringUtils.containsIgnoreCase(current.getViewId(), search)
                    || StringUtils.containsIgnoreCase(current.getMenuId(), search)) {
                return true;
            }
        }
        return false;
    }

    protected boolean passesSwitches(ViewTargetNode node) {
        return !assignedOnly || assigned.test(node);
    }

    protected boolean isSection(ViewTargetNode node) {
        return node.getKind() == Kind.MENU_SECTION || node.getKind() == Kind.OTHER_SECTION;
    }
}
