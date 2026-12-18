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
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.markdown.Markdown;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.popover.Popover;
import com.vaadin.flow.component.popover.PopoverPosition;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.data.selection.SelectionEvent;
import io.jmix.core.MessageTools;
import io.jmix.core.Messages;
import io.jmix.core.MetadataTools;
import io.jmix.core.annotation.Internal;
import io.jmix.core.metamodel.model.MetaClass;
import io.jmix.core.metamodel.model.MetaProperty;
import io.jmix.flowui.component.checkbox.Switch;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.fragment.Fragment;
import io.jmix.flowui.fragment.FragmentDescriptor;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.security.model.EntityPolicyAction;
import io.jmix.securityflowui.view.resourcerole.permission.PermissionState.Kind;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static io.jmix.securityflowui.view.resourcerole.permission.PermissionMarkdownUtils.bold;
import static io.jmix.securityflowui.view.resourcerole.permission.PermissionMarkdownUtils.code;
import static io.jmix.securityflowui.view.resourcerole.permission.PermissionMarkdownUtils.toMarkdown;

/**
 * The Entities tab of the resource role editor: the operations the role grants on each entity and, for the selected
 * entity, the access it grants to the attributes.
 */
@Internal
@FragmentDescriptor("entity-permissions-fragment.xml")
public class EntityPermissionsFragment extends Fragment<VerticalLayout> implements PermissionFragment {

    protected static final String WILDCARD = PermissionState.WILDCARD;
    protected static final String ALL_COLUMN_KEY = "all";
    protected static final List<EntityPolicyAction> OPERATIONS = List.of(EntityPolicyAction.CREATE,
            EntityPolicyAction.READ, EntityPolicyAction.UPDATE, EntityPolicyAction.DELETE);

    @ViewComponent
    protected TypedTextField<String> searchField;
    @ViewComponent
    protected Switch assignedOnlySwitch;
    @ViewComponent
    protected Switch currentProjectOnlySwitch;
    @ViewComponent
    protected DataGrid<EntityRow> entitiesGrid;
    @ViewComponent
    protected DataGrid<AttributeRow> attributesGrid;

    @Autowired
    protected Messages messages;
    @Autowired
    protected MessageTools messageTools;
    @Autowired
    protected MetadataTools metadataTools;
    @Autowired
    protected PermissionCellSupport cellSupport;

    @Nullable
    protected PermissionContext context;
    protected PermissionGridRows<EntityRow> gridRows;
    protected List<EntityRow> rows = List.of();
    protected Set<EntityRow> rowsShownBySwitches = Set.of();

    @Subscribe
    public void onReady(ReadyEvent event) {
        initEntitiesGrid();
        initAttributesGrid();
    }

    @Subscribe("searchField")
    public void onSearchFieldComponentValueChange(
            ComponentValueChangeEvent<TypedTextField<String>, String> event) {
        applyFilters();
    }

    @Subscribe("assignedOnlySwitch")
    public void onAssignedOnlySwitchComponentValueChange(ComponentValueChangeEvent<Switch, Boolean> event) {
        applyFilters();
    }

    @Subscribe("currentProjectOnlySwitch")
    public void onCurrentProjectOnlySwitchComponentValueChange(ComponentValueChangeEvent<Switch, Boolean> event) {
        applyFilters();
    }

    @Subscribe("entitiesGrid")
    public void onEntitiesGridSelection(SelectionEvent<DataGrid<EntityRow>, EntityRow> event) {
        showAttributes(event.getFirstSelectedItem().orElse(null));
    }

    @NullMarked
    @Override
    public void setPermissionContext(PermissionContext context) {
        this.context = context;

        rows = createEntityRows();
        entitiesGrid.deselectAll();
        entitiesGrid.setItems(rows);
        entitiesGrid.getListDataView().setFilter(this::isRowShown);

        // A role defined in code is opened to be read, so it shows what it grants.
        assignedOnlySwitch.setValue(context.readOnly());
        applyFilters();
    }

    @Override
    public void refresh() {
        gridRows.refresh();
        PermissionGridRows.refreshInPlace(attributesGrid, attributesGrid.getListDataView().getItems().toList());
    }

    @Override
    public int getOwnTargetCount() {
        int count = 0;
        for (EntityRow row : rows) {
            if (hasOwnPolicy(row)) {
                count++;
            }
        }
        return count;
    }

    protected void initEntitiesGrid() {
        gridRows = new PermissionGridRows<>(entitiesGrid, () -> rows, this::isRowShown);
        entitiesGrid.addColumn(new ComponentRenderer<>(this::createEntityCell, (cell, row) -> cell))
                .setKey("entity")
                .setHeader(getMessage("entitiesGrid.entityColumn.header"))
                .setFlexGrow(1)
                .setResizable(true);
        addOperationColumn(ALL_COLUMN_KEY, null);
        for (EntityPolicyAction operation : OPERATIONS) {
            addOperationColumn(operation.getId(), operation);
        }
        entitiesGrid.addColumn(new ComponentRenderer<>(this::createAttributeSummaryCell,
                        this::updateAttributeSummaryCell))
                .setKey("attributes")
                .setHeader(getMessage("entitiesGrid.attributesColumn.header"))
                // Fits the usual summaries; an auto width would only see the header on a new role. Not in em, which
                // header and body cells resolve against different fonts under Lumo.
                .setWidth("11rem")
                .setFlexGrow(0)
                .setResizable(true);
    }

    protected Component createEntityCell(EntityRow row) {
        if (row.isWildcard()) {
            return cellSupport.createTitleCell(getEntityText(row),
                    cellSupport.createInfoIcon(getMessage("entitiesGrid.allEntities.tooltip")));
        }
        return cellSupport.createTitleCell(getEntityText(row));
    }

    /**
     * Creates the cell of the Attributes column: the summary of the access to the attributes of the entity, which
     * opens a popover that lists the attributes, see {@link #getAttributesMarkdown(EntityRow)}. Opening the popover
     * selects the row, so the attributes panel shows the same entity. The cell is empty when the role grants no access
     * to the attributes.
     */
    protected Component createAttributeSummaryCell(EntityRow row) {
        String summary = getAttributeSummaryText(row);
        if (summary.isEmpty()) {
            return uiComponents.create(Span.class);
        }

        // Styled as the target of the framework's popover renderer, but a native button, which takes the focus.
        NativeButton button = uiComponents.create(NativeButton.class);
        button.setText(summary);
        button.addClassNames("jmix-popover-renderer-button", "attributes-summary-button");

        Markdown content = uiComponents.create(Markdown.class);
        content.addClassName("jmix-popover-renderer-content");

        Popover popover = uiComponents.create(Popover.class);
        popover.addClassName("jmix-popover-renderer-popover");
        popover.setAriaLabel(getAriaLabel(getMessage("entitiesGrid.attributesColumn.header"), row.title()));
        popover.setPosition(PopoverPosition.BOTTOM_START);
        // The grid takes an Esc pressed on the summary to leave the cell, so the focus moves into the popover,
        // where one Esc closes it.
        popover.setAutofocus(true);
        popover.add(content);
        popover.setTarget(button);
        popover.addOpenedChangeListener(event -> {
            if (event.isOpened()) {
                // Built on opening, so it shows the changes made in the attributes panel since the cell was created.
                content.setContent(getAttributesMarkdown(row));
                entitiesGrid.select(row);
            }
        });
        // The popover is not added to the cell, where a click inside it would reach the grid as a click on the row;
        // it goes to the UI when the button is attached, and is kept with the button.
        ComponentUtil.setData(button, Popover.class, popover);
        return button;
    }

    /**
     * Updates the cell of the Attributes column when the grid refreshes its row, as it does when the row is selected.
     * The cell is kept, so its popover, which selects the row when it opens, stays open.
     */
    protected Component updateAttributeSummaryCell(Component cell, EntityRow row) {
        String summary = getAttributeSummaryText(row);
        if (cell instanceof NativeButton button && !summary.isEmpty()) {
            button.setText(summary);
            return button;
        }
        return createAttributeSummaryCell(row);
    }

    protected Component createAttributeTitleCell(AttributeRow row) {
        if (row.isWildcard()) {
            return cellSupport.createTitleCell(row.title(),
                    cellSupport.createInfoIcon(getMessage("attributesGrid.allAttributes.tooltip")));
        }
        return cellSupport.createTitleCell(row.title());
    }

    protected void addOperationColumn(String key, @Nullable EntityPolicyAction operation) {
        String header = getMessage("entitiesGrid." + key + "Column.header");
        entitiesGrid.addColumn(cellSupport.createCheckboxRenderer(
                        (EntityRow row) -> createOperationCell(row, operation, header)))
                .setKey(key)
                .setHeader(header)
                .setAutoWidth(true)
                .setFlexGrow(0)
                .setTextAlign(ColumnTextAlign.CENTER);
    }

    protected void initAttributesGrid() {
        attributesGrid.addColumn(new ComponentRenderer<>(this::createAttributeTitleCell, (cell, row) -> cell))
                .setKey("attribute")
                .setHeader(getMessage("attributesGrid.attributeColumn.header"))
                .setFlexGrow(1)
                .setResizable(true);
        addAttributeColumn("view", AttributeAccess.VIEW);
        addAttributeColumn("modify", AttributeAccess.MODIFY);
    }

    protected void addAttributeColumn(String key, AttributeAccess level) {
        String header = getMessage("attributesGrid." + key + "Column.header");
        attributesGrid.addColumn(cellSupport.createCheckboxRenderer(
                        (AttributeRow row) -> createAttributeCell(row, level, header)))
                .setKey(key)
                .setHeader(header)
                .setAutoWidth(true)
                .setFlexGrow(0)
                .setTextAlign(ColumnTextAlign.CENTER);
    }

    protected List<EntityRow> createEntityRows() {
        List<EntityRow> result = new ArrayList<>();
        result.add(new EntityRow(WILDCARD, cellSupport.getWildcardTitle(WILDCARD), false, true));
        for (EntityTarget target : getContext().targets().getEntityTargets()) {
            result.add(new EntityRow(target.metaClass().getName(), target.title(), target.embeddable(),
                    target.currentProject()));
        }
        return List.copyOf(result);
    }

    protected List<AttributeRow> createAttributeRows(EntityRow entityRow) {
        List<AttributeRow> result = new ArrayList<>();
        String allAttributes = PermissionState.allAttributesOf(entityRow.name());
        result.add(new AttributeRow(entityRow.name(), WILDCARD, cellSupport.getWildcardTitle(allAttributes)));

        MetaClass metaClass = entityRow.isWildcard() ? null : getContext().targets().findMetaClass(entityRow.name());
        if (metaClass != null) {
            for (String attribute : getContext().targets().getAttributeNames(metaClass)) {
                result.add(new AttributeRow(entityRow.name(), attribute, getAttributeText(metaClass, attribute)));
            }
        }
        return result;
    }

    protected void showAttributes(@Nullable EntityRow entityRow) {
        attributesGrid.setItems(entityRow != null ? createAttributeRows(entityRow) : List.of());
    }

    protected Component createOperationCell(EntityRow row, @Nullable EntityPolicyAction operation, String header) {
        if (row.embeddable()) {
            return uiComponents.create(Span.class);
        }
        return cellSupport.createCheckbox(getAriaLabel(header, row.title()),
                () -> getOperationState(row, operation), getContext().readOnly(),
                granted -> getContext().editor().change(() -> setOperation(row, operation, granted)));
    }

    protected Component createAttributeCell(AttributeRow row, AttributeAccess level, String header) {
        return cellSupport.createCheckbox(getAriaLabel(header, row.title()),
                () -> getAttributeState(row, level), getContext().readOnly(),
                granted -> setAttributeAccess(row, level, granted));
    }

    /**
     * Returns the state of an operation, or for the All column a state that is checked when the four operations are
     * granted and can be changed when the role grants any of them itself.
     *
     * @param operation an operation, or {@code null} for the All column
     */
    protected PermissionState getOperationState(EntityRow row, @Nullable EntityPolicyAction operation) {
        if (operation != null) {
            PermissionStates states = getContext().states();
            return row.isWildcard()
                    ? states.entityOperationWildcard(operation)
                    : states.entityOperation(row.name(), operation);
        }

        List<PermissionState> states = new ArrayList<>();
        for (EntityPolicyAction single : OPERATIONS) {
            PermissionState state = getOperationState(row, single);
            if (!state.isChecked()) {
                return new PermissionState(Kind.NOT_GRANTED, List.of(), null);
            }
            states.add(state);
        }
        return states.stream()
                .filter(state -> state.kind() == Kind.OWN)
                .findFirst()
                .orElse(states.get(0));
    }

    protected PermissionState getAttributeState(AttributeRow row, AttributeAccess level) {
        PermissionStates states = getContext().states();
        return row.isWildcard()
                ? states.attributeWildcard(row.entityName(), level)
                : states.attribute(row.entityName(), row.attribute(), level);
    }

    protected void setOperation(EntityRow row, @Nullable EntityPolicyAction operation, boolean granted) {
        RolePoliciesEditor editor = getContext().editor();
        if (operation != null) {
            editor.setEntityOperation(row.name(), operation, granted);
        } else {
            // Only the operations that the role can change itself: an inherited or covered one stays as it is.
            for (EntityPolicyAction single : OPERATIONS) {
                Kind kind = getOperationState(row, single).kind();
                if (granted ? kind == Kind.NOT_GRANTED : kind == Kind.OWN) {
                    editor.setEntityOperation(row.name(), single, granted);
                }
            }
        }
    }

    protected void setAttributeAccess(AttributeRow row, AttributeAccess level, boolean granted) {
        AttributeAccess access = granted ? level : (level == AttributeAccess.MODIFY ? AttributeAccess.VIEW
                : AttributeAccess.NONE);
        getContext().editor().setAttributeAccess(row.entityName(), row.attribute(), access,
                access == AttributeAccess.VIEW && isViewGrantedElsewhere(row));
    }

    /**
     * Returns whether a base role or a wildcard grants viewing the attribute, so that it needs no own policy.
     */
    protected boolean isViewGrantedElsewhere(AttributeRow row) {
        PermissionState state = getAttributeState(row, AttributeAccess.VIEW);
        return state.kind() == Kind.WILDCARD || !state.inheritedFrom().isEmpty();
    }

    protected void applyFilters() {
        if (context == null) {
            return;
        }
        rowsShownBySwitches = rows.stream()
                .filter(this::passesSwitches)
                .collect(Collectors.toSet());
        gridRows.refreshAll();
        deselectHiddenRow();
    }

    /**
     * Deselects the selected entity if the filters hide it. The attributes panel has no title, so it must not show, and
     * change, the attributes of an entity that is not listed.
     */
    protected void deselectHiddenRow() {
        for (EntityRow selected : List.copyOf(entitiesGrid.getSelectedItems())) {
            if (!isRowShown(selected)) {
                entitiesGrid.deselect(selected);
            }
        }
    }

    /**
     * Returns whether the row is shown. A row that the switches showed stays shown after its permissions are
     * removed, until a filter changes, so that a permission removed by mistake can be granted again.
     */
    protected boolean isRowShown(EntityRow row) {
        return matchesSearch(row) && (rowsShownBySwitches.contains(row) || passesSwitches(row));
    }

    protected boolean matchesSearch(EntityRow row) {
        String search = StringUtils.trimToEmpty(searchField.getValue());
        return search.isEmpty()
                || StringUtils.containsIgnoreCase(row.name(), search)
                || StringUtils.containsIgnoreCase(row.title(), search);
    }

    protected boolean passesSwitches(EntityRow row) {
        if (row.isWildcard() || isAssigned(row)) {
            return true;
        }
        return !Boolean.TRUE.equals(assignedOnlySwitch.getValue())
                && (row.currentProject() || !Boolean.TRUE.equals(currentProjectOnlySwitch.getValue()));
    }

    /**
     * Returns whether the role or one of its base roles has a policy for the entity or its attributes, named after the
     * entity or after an entity it replaces, even if a wildcard of the role covers it. A grant by {@code *} or
     * {@code *.*} alone does not count.
     */
    protected boolean isAssigned(EntityRow row) {
        if (hasOwnPolicy(row)) {
            return true;
        }

        PermissionStates states = getContext().states();
        if (!row.embeddable()) {
            for (EntityPolicyAction operation : OPERATIONS) {
                if (states.isEntityOperationInherited(row.name(), operation)) {
                    return true;
                }
            }
        }

        AttributeSummary summary = states.attributeSummary(row.name());
        if (summary.modifyCount() + summary.viewCount() > 0) {
            return true;
        }
        return states.isAttributeInherited(row.name(), WILDCARD, AttributeAccess.VIEW);
    }

    protected boolean hasOwnPolicy(EntityRow row) {
        RolePoliciesEditor editor = getContext().editor();
        if (!row.embeddable()) {
            for (EntityPolicyAction operation : OPERATIONS) {
                if (editor.isEntityOperationGranted(row.name(), operation)) {
                    return true;
                }
            }
        }
        if (editor.getAttributeAccess(row.name(), WILDCARD) != AttributeAccess.NONE) {
            return true;
        }

        MetaClass metaClass = row.isWildcard() ? null : getContext().targets().findMetaClass(row.name());
        if (metaClass != null) {
            for (String attribute : getContext().targets().getAttributeNames(metaClass)) {
                if (editor.getAttributeAccess(row.name(), attribute) != AttributeAccess.NONE) {
                    return true;
                }
            }
        }
        return false;
    }

    protected String getEntityText(EntityRow row) {
        return row.isWildcard() ? row.title() : getTargetText(row.title(), row.name());
    }

    protected String getAttributeText(MetaClass metaClass, String attribute) {
        return getTargetText(getAttributeTitle(metaClass, attribute), attribute);
    }

    protected String getAttributeTitle(MetaClass metaClass, String attribute) {
        MetaProperty property = metaClass.findProperty(attribute);
        if (property == null) {
            property = metadataTools.getAdditionalProperties(metaClass).stream()
                    .filter(additional -> attribute.equals(additional.getName()))
                    .findFirst()
                    .orElse(null);
        }
        return property == null ? attribute : messageTools.getPropertyCaption(property);
    }

    protected String getTargetText(String title, String name) {
        return title.equals(name) ? name : title + " (" + name + ")";
    }

    protected String getAttributeSummaryText(EntityRow row) {
        AttributeSummary summary = getContext().states().attributeSummary(row.name());
        if (summary.all() == AttributeAccess.MODIFY) {
            return getMessage("attributeSummary.allModify");
        }

        List<String> parts = new ArrayList<>();
        if (summary.all() == AttributeAccess.VIEW) {
            parts.add(getMessage("attributeSummary.allView"));
        }
        if (summary.modifyCount() > 0) {
            parts.add(messages.formatMessage(EntityPermissionsFragment.class, "attributeSummary.modify",
                    summary.modifyCount()));
        }
        if (summary.all() == AttributeAccess.NONE && summary.viewCount() > 0) {
            parts.add(messages.formatMessage(EntityPermissionsFragment.class, "attributeSummary.view",
                    summary.viewCount()));
        }
        return String.join(", ", parts);
    }

    /**
     * Returns the Markdown of the popover of the Attributes column: what the role and its base roles grant on the
     * attributes of the entity, a list for each access level, View and then Modify. As in the summary, an attribute is
     * listed once, at its strongest access, and a grant to all attributes is the single item of its list, with nothing
     * else listed when it is Modify. An item granted only by a base role names that role.
     */
    protected String getAttributesMarkdown(EntityRow row) {
        AttributeSummary summary = getContext().states().attributeSummary(row.name());
        List<String> viewItems = new ArrayList<>();
        List<String> modifyItems = new ArrayList<>();
        if (summary.all() != AttributeAccess.NONE) {
            List<String> items = summary.all() == AttributeAccess.MODIFY ? modifyItems : viewItems;
            items.add(getAllAttributesItem(row, summary.all()));
        }

        MetaClass metaClass = row.isWildcard() ? null : getContext().targets().findMetaClass(row.name());
        if (metaClass != null && summary.all() != AttributeAccess.MODIFY) {
            for (String attribute : getContext().targets().getAttributeNames(metaClass)) {
                AttributeAccess access = getContext().states().attributeAccess(row.name(), attribute);
                if (access == AttributeAccess.MODIFY) {
                    modifyItems.add(getAttributeItem(row, metaClass, attribute, access));
                } else if (access == AttributeAccess.VIEW && summary.all() == AttributeAccess.NONE) {
                    viewItems.add(getAttributeItem(row, metaClass, attribute, access));
                }
            }
        }

        StringBuilder markdown = new StringBuilder();
        appendAttributeList(markdown, getMessage("attributesGrid.viewColumn.header"), viewItems);
        appendAttributeList(markdown, getMessage("attributesGrid.modifyColumn.header"), modifyItems);
        return markdown.toString();
    }

    /**
     * Returns the item of the popover of the Attributes column for a grant to all attributes of the entity: All
     * attributes, or All attributes of all entities when only {@code *.*} grants the access. The text has the values
     * marked, see {@link PermissionMarkdownUtils}.
     */
    protected String getAllAttributesItem(EntityRow row, AttributeAccess level) {
        PermissionStates states = getContext().states();
        PermissionState state = states.attributeWildcard(row.name(), level);
        String wildcard;
        if (state.kind() == Kind.WILDCARD && state.wildcard() != null) {
            wildcard = state.wildcard();
        } else if (state.kind() == Kind.OWN || states.isAttributeInherited(row.name(), WILDCARD, level)) {
            wildcard = PermissionState.allAttributesOf(row.name());
        } else {
            wildcard = PermissionState.ALL_ATTRIBUTES_OF_ALL_ENTITIES;
        }
        return cellSupport.getWildcardTitle(wildcard) + getInheritedMark(state);
    }

    /**
     * Returns the item of the popover of the Attributes column for an attribute: its title and its name as code.
     * The text has the values marked, see {@link PermissionMarkdownUtils}.
     */
    protected String getAttributeItem(EntityRow row, MetaClass metaClass, String attribute, AttributeAccess level) {
        String title = getAttributeTitle(metaClass, attribute);
        String text = title.equals(attribute) ? code(attribute) : title + " (" + code(attribute) + ")";
        return text + getInheritedMark(getContext().states().attribute(row.name(), attribute, level));
    }

    /**
     * Returns the mark of an item of the popover of the Attributes column that only a base role grants, which names
     * the role in bold, or an empty string.
     */
    protected String getInheritedMark(PermissionState state) {
        if (state.kind() != Kind.INHERITED || state.inheritedFrom().isEmpty()) {
            return "";
        }
        return " " + messages.formatMessage(EntityPermissionsFragment.class, "attributesPopover.inherited",
                bold(state.inheritedFrom().get(0).roleName()));
    }

    protected void appendAttributeList(StringBuilder markdown, String header, List<String> items) {
        if (items.isEmpty()) {
            return;
        }
        if (!markdown.isEmpty()) {
            markdown.append("\n\n");
        }
        markdown.append(toMarkdown(bold(header))).append('\n');
        for (String item : items) {
            markdown.append("\n- ").append(toMarkdown(item));
        }
    }

    protected String getAriaLabel(String header, String title) {
        return messages.formatMessage(EntityPermissionsFragment.class, "permissionCheckbox.ariaLabel", header,
                title);
    }

    protected String getMessage(String key) {
        return messages.getMessage(EntityPermissionsFragment.class, key);
    }

    protected PermissionContext getContext() {
        if (context == null) {
            throw new IllegalStateException(PermissionContext.class.getSimpleName() + " is not set");
        }
        return context;
    }

    /**
     * A row of the entities grid.
     *
     * @param name           the name of the entity, or {@code *} for the row of all entities
     * @param title          the title of the entity
     * @param embeddable     whether the entity is embeddable, so the row has no operations
     * @param currentProject whether the entity belongs to the application rather than to the framework or an add-on
     */
    @NullMarked
    public record EntityRow(String name, String title, boolean embeddable, boolean currentProject) {

        /**
         * Returns whether the row stands for all entities.
         */
        public boolean isWildcard() {
            return WILDCARD.equals(name);
        }
    }

    /**
     * A row of the attributes grid.
     *
     * @param entityName the name of the entity, or {@code *} for all entities
     * @param attribute  the name of the attribute, or {@code *} for the row of all attributes
     * @param title      the text the row shows
     */
    @NullMarked
    public record AttributeRow(String entityName, String attribute, String title) {

        /**
         * Returns whether the row stands for all attributes of the entity.
         */
        public boolean isWildcard() {
            return WILDCARD.equals(attribute);
        }
    }
}
