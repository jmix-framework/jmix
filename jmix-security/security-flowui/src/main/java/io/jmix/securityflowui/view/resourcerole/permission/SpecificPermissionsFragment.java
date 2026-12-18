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
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.provider.hierarchy.HierarchicalDataProvider.HierarchyFormat;
import com.vaadin.flow.data.provider.hierarchy.TreeData;
import com.vaadin.flow.data.provider.hierarchy.TreeDataProvider;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.shared.Registration;
import io.jmix.core.Messages;
import io.jmix.core.annotation.Internal;
import io.jmix.flowui.Dialogs;
import io.jmix.flowui.app.inputdialog.DialogActions;
import io.jmix.flowui.app.inputdialog.DialogOutcome;
import io.jmix.flowui.app.inputdialog.InputParameter;
import io.jmix.flowui.component.UiComponentUtils;
import io.jmix.flowui.component.checkbox.JmixCheckbox;
import io.jmix.flowui.component.checkbox.Switch;
import io.jmix.flowui.component.grid.TreeDataGrid;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.fragment.Fragment;
import io.jmix.flowui.fragment.FragmentDescriptor;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.security.model.ResourcePolicy;
import io.jmix.security.model.ResourcePolicyType;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * The Specific tab of the resource role editor: the specific permissions that the application declares, grouped by the
 * part of the name before the first dot, followed by the specific permissions of the role that the application does not
 * declare.
 */
@Internal
@FragmentDescriptor("specific-permissions-fragment.xml")
public class SpecificPermissionsFragment extends Fragment<VerticalLayout> implements PermissionFragment {

    protected static final String TARGET_COLUMN_KEY = "target";
    protected static final String ALLOWED_COLUMN_KEY = "allowed";
    protected static final String ACTION = ResourcePolicy.DEFAULT_ACTION;
    protected static final String NAME_PARAMETER = "name";
    protected static final String GROUP_ID_PREFIX = "group:";
    protected static final String NOT_REGISTERED_ID = "notRegistered";

    @ViewComponent
    protected TypedTextField<String> searchField;
    @ViewComponent
    protected Switch assignedOnlySwitch;
    @ViewComponent
    protected JmixButton addByNameButton;
    @ViewComponent
    protected JmixCheckbox allSpecificCheckbox;
    @ViewComponent
    protected TreeDataGrid<SpecificRow> specificTree;

    @Autowired
    protected Messages messages;
    @Autowired
    protected Dialogs dialogs;
    @Autowired
    protected PermissionCellSupport cellSupport;

    protected final TreeData<SpecificRow> treeData = new TreeData<>();
    protected SpecificRow notRegisteredGroup;
    protected PermissionGridRows<SpecificRow> gridRows;

    @Nullable
    protected PermissionContext context;
    protected Registration wildcardHandler = () -> {
    };
    protected String search = "";
    protected boolean assignedOnly;
    protected Set<String> rowsShownBySwitches = Set.of();
    protected final Set<String> notRegistered = new TreeSet<>();

    /**
     * A row of the tree: a group of names or a specific permission.
     *
     * @param id      the name of the permission, or the id of the group
     * @param name    the name of the permission, or {@code null} for a group
     * @param title   the text of the row
     */
    @Internal
    @NullMarked
    public record SpecificRow(String id, @Nullable String name, String title) {

        public boolean isGroup() {
            return name == null;
        }
    }

    @Subscribe
    public void onReady(ReadyEvent event) {
        initSpecificTree();
    }

    @Subscribe("searchField")
    public void onSearchFieldComponentValueChange(
            ComponentValueChangeEvent<TypedTextField<String>, String> event) {
        applyFilters();
        if (!search.isEmpty()) {
            expandShown();
        }
    }

    @Subscribe("assignedOnlySwitch")
    public void onAssignedOnlySwitchComponentValueChange(ComponentValueChangeEvent<Switch, Boolean> event) {
        applyFilters();
    }

    @Subscribe(id = "addByNameButton", subject = "clickListener")
    public void onAddByNameButtonClick(ClickEvent<JmixButton> event) {
        openAddByNameDialog();
    }

    @NullMarked
    @Override
    public void setPermissionContext(PermissionContext context) {
        this.context = context;

        wildcardHandler.remove();
        wildcardHandler = cellSupport.addChangeHandler(allSpecificCheckbox,
                () -> getContext().states().wildcard(ResourcePolicyType.SPECIFIC), context.readOnly(),
                this::setAllSpecific);
        addByNameButton.setEnabled(!context.readOnly());
        addRegisteredRows();

        // A role defined in code is opened to be read, so it shows what it grants.
        assignedOnlySwitch.setValue(context.readOnly());
        applyFilters();
        specificTree.expand(treeData.getRootItems());
        refreshWildcard();
    }

    /**
     * Shows the changed permissions. A permission that the tree does not list yet, such as an unregistered name
     * created on another tab, is added to the rows.
     */
    @Override
    public void refresh() {
        if (notRegistered.containsAll(getOwnNotRegisteredNames())) {
            gridRows.refresh();
        } else {
            applyFilters(false);
        }
        refreshWildcard();
    }

    @Override
    public int getOwnTargetCount() {
        return getContext().editor().getGrantedResources(ResourcePolicyType.SPECIFIC).size();
    }

    protected void initSpecificTree() {
        specificTree.addColumn(cellSupport.createTitleRenderer(specificTree, this::createTargetCell,
                        (cell, row) -> cell))
                .setKey(TARGET_COLUMN_KEY)
                .setHeader(getMessage("specificTree.targetColumn.header"))
                .setFlexGrow(1)
                .setResizable(true)
                .setPartNameGenerator(row -> row.isGroup() ? PermissionCellSupport.GROUP_CELL_PART_NAME : null);

        String allowedHeader = getMessage("specificTree.allowedColumn.header");
        specificTree.addColumn(cellSupport.createCheckboxRenderer(row -> createAllowedCell(row, allowedHeader)))
                .setKey(ALLOWED_COLUMN_KEY)
                .setHeader(allowedHeader)
                .setAutoWidth(true)
                .setFlexGrow(0)
                .setTextAlign(ColumnTextAlign.CENTER);

        TreeDataProvider<SpecificRow> dataProvider = new TreeDataProvider<>(treeData, HierarchyFormat.NESTED);
        dataProvider.setFilter(this::isShown);
        specificTree.setDataProvider(dataProvider);
        gridRows = new PermissionGridRows<>(specificTree, this::getRows, row -> row.isGroup() || isShown(row));
        notRegisteredGroup = new SpecificRow(NOT_REGISTERED_ID, null, getMessage("specificTree.notRegistered.group"));
    }

    protected Component createTargetCell(SpecificRow row) {
        if (row.isGroup() && row.id().equals(NOT_REGISTERED_ID)) {
            return cellSupport.createTitleCell(row.title(),
                    cellSupport.createInfoIcon(getMessage("specificTree.notRegistered.tooltip")));
        }
        return cellSupport.createTitleCell(row.title());
    }

    protected Component createAllowedCell(SpecificRow row, String header) {
        String name = row.name();
        if (name == null) {
            return uiComponents.create(Span.class);
        }
        return cellSupport.createCheckbox(formatMessage("permissionCheckbox.ariaLabel", header, name),
                () -> getContext().states().specific(name), getContext().readOnly(),
                granted -> setSpecific(name, granted));
    }

    protected void setSpecific(String name, boolean granted) {
        RolePoliciesEditor editor = getContext().editor();
        if (granted) {
            editor.grant(ResourcePolicyType.SPECIFIC, name, ACTION);
        } else {
            editor.revoke(ResourcePolicyType.SPECIFIC, name, null);
        }
    }

    protected void setAllSpecific(boolean granted) {
        setSpecific(PermissionState.WILDCARD, granted);
    }

    protected void openAddByNameDialog() {
        if (getContext().readOnly()) {
            return;
        }
        dialogs.createInputDialog(UiComponentUtils.getView(this))
                .withHeader(getMessage("addByName.dialog.header"))
                .withParameter(InputParameter.stringParameter(NAME_PARAMETER)
                        .withLabel(getMessage("addByName.dialog.nameField.label"))
                        .withField(this::createNameField))
                .withActions(DialogActions.OK_CANCEL)
                .withCloseListener(event -> {
                    if (event.closedWith(DialogOutcome.OK)) {
                        addByName(event.getValue(NAME_PARAMETER));
                    }
                })
                .open();
    }

    /**
     * Creates the Name field of the Add by name dialog.
     */
    @SuppressWarnings("unchecked")
    protected TypedTextField<String> createNameField() {
        TypedTextField<String> field = uiComponents.create(TypedTextField.class);
        field.setRequired(true);
        field.setWidthFull();
        field.setValueChangeMode(ValueChangeMode.TIMEOUT);
        // Trimming would drop the spaces of a value sent while the user types; the value is trimmed on OK instead.
        field.setTrimEnabled(false);
        return field;
    }

    /**
     * Grants the specific permission with the name. A blank name is ignored. An unregistered name is listed under
     * "Not registered" when the tab is refreshed after the change.
     */
    protected void addByName(@Nullable String input) {
        String name = StringUtils.trimToNull(input);
        if (name == null || getContext().readOnly()) {
            return;
        }
        getContext().editor().grant(ResourcePolicyType.SPECIFIC, name, ACTION);
    }

    protected void refreshWildcard() {
        if (context == null) {
            return;
        }
        cellSupport.showStateAndTooltip(allSpecificCheckbox,
                context.states().wildcard(ResourcePolicyType.SPECIFIC), context.readOnly());
    }

    protected void applyFilters() {
        applyFilters(true);
    }

    /**
     * Sets the filters and lists the unregistered names of the role again. A row that "Assigned only" showed stays
     * shown after its permission is removed, until a filter changes, so that a permission removed by mistake can be
     * granted again.
     *
     * @param filtersChanged whether a filter has changed, which drops the rows kept for removed permissions; a change
     *                       of the permissions keeps them
     */
    protected void applyFilters(boolean filtersChanged) {
        if (context == null) {
            return;
        }
        search = StringUtils.trimToEmpty(searchField.getValue());
        assignedOnly = Boolean.TRUE.equals(assignedOnlySwitch.getValue());

        if (filtersChanged) {
            notRegistered.clear();
        }
        notRegistered.addAll(getOwnNotRegisteredNames());
        updateNotRegisteredRows();

        Set<String> shown = new HashSet<>();
        if (!filtersChanged) {
            shown.addAll(rowsShownBySwitches);
        }
        for (SpecificRow group : treeData.getRootItems()) {
            for (SpecificRow leaf : treeData.getChildren(group)) {
                if (leaf.name() != null && passesSwitches(leaf.name())) {
                    shown.add(leaf.name());
                }
            }
        }
        rowsShownBySwitches = shown;
        gridRows.refreshAll();
    }

    /**
     * Returns the rows of all the groups, including those that the filters hide.
     */
    protected List<SpecificRow> getRows() {
        List<SpecificRow> rows = new ArrayList<>();
        for (SpecificRow group : treeData.getRootItems()) {
            rows.add(group);
            rows.addAll(treeData.getChildren(group));
        }
        return rows;
    }

    protected void addRegisteredRows() {
        treeData.clear();
        for (SpecificTargetGroup group : getContext().targets().getSpecificGroups()) {
            SpecificRow groupRow = new SpecificRow(GROUP_ID_PREFIX + group.name(), null, group.name());
            treeData.addItem(null, groupRow);
            for (String name : group.policyNames()) {
                treeData.addItem(groupRow, new SpecificRow(name, name, name));
            }
        }
    }

    /**
     * Lists the names of {@link #notRegistered} in the last group, which is there only when it has names.
     */
    protected void updateNotRegisteredRows() {
        List<SpecificRow> leaves = new ArrayList<>();
        for (String name : notRegistered) {
            leaves.add(new SpecificRow(name, name, name));
        }
        boolean present = treeData.contains(notRegisteredGroup);
        if (present && treeData.getChildren(notRegisteredGroup).equals(leaves)) {
            return;
        }

        boolean expanded = !present || specificTree.isExpanded(notRegisteredGroup);
        if (present) {
            treeData.removeItem(notRegisteredGroup);
        }
        if (!leaves.isEmpty()) {
            treeData.addItem(null, notRegisteredGroup);
            treeData.addItems(notRegisteredGroup, leaves);
            if (expanded) {
                specificTree.expand(notRegisteredGroup);
            }
        }
    }

    /**
     * Returns the names of the specific permissions that the role grants by its own policies and the application does
     * not declare.
     */
    protected List<String> getOwnNotRegisteredNames() {
        List<String> names = new ArrayList<>();
        for (String name : getContext().editor().getGrantedResources(ResourcePolicyType.SPECIFIC)) {
            if (!PermissionState.WILDCARD.equals(name) && !getContext().targets().isRegisteredSpecific(name)) {
                names.add(name);
            }
        }
        return names;
    }

    /**
     * Expands the groups that hold shown rows, so that the rows a search finds are in sight.
     */
    protected void expandShown() {
        List<SpecificRow> groups = new ArrayList<>();
        for (SpecificRow group : treeData.getRootItems()) {
            if (treeData.getChildren(group).stream().anyMatch(this::isShown)) {
                groups.add(group);
            }
        }
        specificTree.expand(groups);
    }

    protected boolean isShown(SpecificRow row) {
        String name = row.name();
        return name != null
                && StringUtils.containsIgnoreCase(name, search)
                && (rowsShownBySwitches.contains(name) || passesSwitches(name));
    }

    /**
     * Returns whether the row passes "Assigned only": the role or one of its base roles has a policy for the permission
     * itself, even if the wildcard of the role covers it. A grant by {@code specific *} alone does not count.
     */
    protected boolean passesSwitches(String name) {
        return !assignedOnly
                || getContext().editor().isGranted(ResourcePolicyType.SPECIFIC, name, null)
                || getContext().states().isInherited(ResourcePolicyType.SPECIFIC, name);
    }

    protected String getMessage(String key) {
        return messages.getMessage(SpecificPermissionsFragment.class, key);
    }

    protected String formatMessage(String key, Object... params) {
        return messages.formatMessage(SpecificPermissionsFragment.class, key, params);
    }

    protected PermissionContext getContext() {
        if (context == null) {
            throw new IllegalStateException(PermissionContext.class.getSimpleName() + " is not set");
        }
        return context;
    }
}
