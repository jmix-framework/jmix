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

package role_detail;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HasText;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.badge.BadgeVariant;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.contextmenu.GridMenuItem;
import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.markdown.Markdown;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.popover.Popover;
import com.vaadin.flow.component.popover.PopoverPosition;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.treegrid.TreeGrid;
import com.vaadin.flow.data.provider.SortDirection;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.function.SerializableFunction;
import com.vaadin.flow.internal.nodefeature.ElementPropertyMap;
import com.vaadin.flow.internal.nodefeature.PropertyChangeDeniedException;
import com.vaadin.flow.router.RouteParameters;
import io.jmix.core.JmixModules;
import io.jmix.core.MessageTools;
import io.jmix.core.Metadata;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.flowui.action.DialogAction;
import io.jmix.flowui.app.inputdialog.InputDialog;
import io.jmix.flowui.app.inputdialog.InputParameter;
import io.jmix.flowui.component.checkbox.Switch;
import io.jmix.flowui.component.combobox.JmixComboBox;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.component.tabsheet.JmixTabSheet;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.kit.action.Action;
import io.jmix.flowui.kit.component.dropdownbutton.ActionItem;
import io.jmix.flowui.kit.component.dropdownbutton.DropdownButton;
import io.jmix.flowui.kit.component.dropdownbutton.DropdownButtonItem;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.model.DataContext;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.testassist.dialog.DialogInfo;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.flowui.view.navigation.UrlParamSerializer;
import io.jmix.flowui.view.navigation.ViewNavigationSupport;
import io.jmix.security.model.ResourcePolicy;
import io.jmix.security.model.ResourcePolicyEffect;
import io.jmix.security.model.ResourcePolicyModel;
import io.jmix.security.model.ResourcePolicyType;
import io.jmix.security.model.ResourceRoleModel;
import io.jmix.security.model.SecurityScope;
import io.jmix.security.role.ResourceRoleRepository;
import io.jmix.securitydata.entity.ResourcePolicyEntity;
import io.jmix.securitydata.entity.ResourceRoleEntity;
import io.jmix.securityflowui.view.resourcepolicy.ResourcePolicyModelDetailView;
import io.jmix.securityflowui.view.resourcerole.ResourceRoleModelDetailView;
import io.jmix.securityflowui.view.resourcerole.ResourceRoleModelListView;
import io.jmix.securityflowui.view.resourcerole.permission.EntityPermissionsFragment.AttributeRow;
import io.jmix.securityflowui.view.resourcerole.permission.EntityPermissionsFragment.EntityRow;
import io.jmix.securityflowui.view.resourcerole.permission.SpecificPermissionsFragment.SpecificRow;
import io.jmix.securityflowui.view.resourcerole.permission.ViewTargetNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import test_support.SecurityFlowuiTestConfiguration;
import test_support.TestPermissionGrids;
import test_support.role.TestCatalogRole;
import test_support.role.TestOutdatedRole;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

import static io.jmix.securityflowui.view.resourcerole.permission.PermissionMarkdownUtils.toMarkdown;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static test_support.TestPermissionGrids.cell;
import static test_support.TestPermissionGrids.checkbox;
import static test_support.TestPermissionGrids.fragmentComponent;
import static test_support.TestPermissionGrids.hasCellTooltip;
import static test_support.TestPermissionGrids.markdownTooltips;
import static test_support.TestPermissionGrids.popover;
import static test_support.TestPermissionGrids.rendererPopoverMarkdown;
import static test_support.TestPermissionGrids.shownCells;
import static test_support.TestPermissionGrids.shownCheckbox;
import static test_support.TestPermissionGrids.shownItems;
import static test_support.TestPermissionGrids.shownTreeItems;
import static test_support.TestPermissionGrids.tooltip;
import static test_support.TestPermissionGrids.tooltipMarkdown;
import static test_support.TestPermissionGrids.tooltips;
import static test_support.TestPermissionGrids.updateCell;
import static test_support.TestRoleGrids.sort;

@UiTest(viewBasePackages = {"io.jmix.securityflowui.view", "io.jmix.flowui.app.inputdialog", "test_support.view"})
@SpringBootTest(classes = {SecurityFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
public class ResourceRoleModelPermissionTabsTest {

    static final String ROLE_CODE = "database-permissions";
    static final String BASE_ROLE_CODE = "database-base";
    static final String ENTITY_FRAGMENT = "entityPermissionsFragment";
    static final String ALL_ENTITIES = "*";
    static final String USER = "test_User";
    static final String EXT_ITEM = "test_ExtItem";
    static final List<String> OPERATION_COLUMNS = List.of("all", "create", "read", "update", "delete");
    static final List<String> ATTRIBUTE_COLUMNS = List.of("view", "modify");
    static final String VIEWS_FRAGMENT = "viewPermissionsFragment";
    static final String SPECIFIC_FRAGMENT = "specificPermissionsFragment";
    static final String ALLOWED = "allowed";
    static final String LOGIN_TO_UI = "ui.loginToUi";
    static final String UNREGISTERED = "custom.unregistered";
    static final String NOT_REGISTERED_GROUP = "notRegistered";
    static final String VIEW_ONLY_ROLE_CODE = "view-only";
    static final String TARGET = "target";
    static final String IN_MENU = "inMenu";
    static final String OPEN_VIEW = "openView";
    /**
     * The part name of a title cell of a row that has no permission of its own.
     */
    static final String GROUP_CELL_PART = "permission-group-cell";
    static final String MENU_SECTION = "menu";
    static final String OTHER_SECTION = "other";
    static final String SECURITY_GROUP = "menu/security";
    static final String TEST_GROUP = "menu/testGroup";
    static final String ROLES_ITEM = "menu/security/0";
    static final String ROW_LEVEL_ROLES_ITEM = "menu/security/1";
    static final String PERMIT_ALL_ITEM = "menu/testGroup/0";
    static final String BEAN_ITEM = "menu/testGroup/2";
    static final String USERS_ITEM = "menu/testGroup/3";
    static final String OTHER_USERS_ITEM = "menu/testGroup/4";
    static final String ROLES_LIST = "sec_ResourceRoleModel.list";
    static final String ROW_LEVEL_ROLES_LIST = "sec_RowLevelRoleModel.list";
    static final String USER_LIST = "test_User.list";
    static final String BROKEN_ITEM_TOOLTIP = "Shown in the menu, but the view it opens is not allowed, so the item "
            + "fails when clicked. Tick Open view or untick In menu.";
    static final String OTHER_FRAGMENT = "otherPoliciesFragment";
    static final String CUSTOM_TYPE = "myType";
    static final String DESCRIPTION = "description";
    static final String ROLES_ALLOWED_VIEW = "test_RolesAllowedView";

    @Autowired
    ViewNavigationSupport viewNavigationSupport;
    @Autowired
    UrlParamSerializer urlParamSerializer;
    @Autowired
    UnconstrainedDataManager dataManager;
    @Autowired
    JdbcTemplate jdbcTemplate;
    @Autowired
    ResourceRoleRepository resourceRoleRepository;
    @Autowired
    MessageTools messageTools;
    @Autowired
    Metadata metadata;
    @Autowired
    JmixModules jmixModules;

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("delete from SEC_RESOURCE_POLICY");
        jdbcTemplate.update("delete from SEC_RESOURCE_ROLE");
        // The repository caches roles by code and does not see a delete through JDBC.
        resourceRoleRepository.invalidateCache();
    }

    @Test
    void entitiesTab_tickCreate_savesPolicy() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        Tab entitiesTab = UiTestUtils.getComponent(view, "entitiesTab");

        assertTab(entitiesTab, "Entities", 0);

        checkbox(entitiesGrid(view), "create", entityRow(view, USER)).setValue(true);

        assertTab(entitiesTab, "Entities", 1);

        // Saved without closing: closing navigates to the parent layout, which the tests do not have.
        view.save();

        assertThat(resourceRoleRepository.findRoleByCode(ROLE_CODE).getResourcePolicies())
                .extracting(ResourcePolicy::getType, ResourcePolicy::getResource, ResourcePolicy::getAction)
                .containsExactly(tuple("entity", USER, "create"));
    }

    @Test
    void entitiesTab_retickAfterSave_savesPolicyAgain() {
        saveRole(ROLE_CODE, Set.of(), "entity", USER, "read");
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        Grid<EntityRow> grid = entitiesGrid(view);

        // An application can add a button that saves the role without closing the editor.
        checkbox(grid, "read", entityRow(view, USER)).setValue(false);
        view.save();

        assertThat(resourceRoleRepository.findRoleByCode(ROLE_CODE).getResourcePolicies()).isEmpty();

        checkbox(grid, "read", entityRow(view, USER)).setValue(true);
        view.save();

        assertThat(resourceRoleRepository.findRoleByCode(ROLE_CODE).getResourcePolicies())
                .extracting(ResourcePolicy::getType, ResourcePolicy::getResource, ResourcePolicy::getAction)
                .containsExactly(tuple("entity", USER, "read"));
    }

    @Test
    void permissionTabs_tickOfSeveralPolicies_refreshedOnce() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        List<Integer> policyCounts = new ArrayList<>();
        getResourcePoliciesDc(view).addCollectionChangeListener(event ->
                policyCounts.add(event.getSource().getItems().size()));

        checkbox(entitiesGrid(view), "all", entityRow(view, USER)).setValue(true);

        assertThat(policyCounts).containsExactly(4);

        checkbox(entitiesGrid(view), "all", entityRow(view, USER)).setValue(false);

        assertThat(policyCounts).containsExactly(4, 0);

        selectTab(view, "viewsTab");
        // The menu permission and the view of the menu item.
        checkbox(viewsTree(view), IN_MENU, node(view, ROLES_ITEM)).setValue(true);

        assertThat(policyCounts).containsExactly(4, 0, 2);

        checkbox(viewsTree(view), OPEN_VIEW, node(view, ROLES_ITEM)).setValue(false);

        assertThat(policyCounts).containsExactly(4, 0, 2, 0);

        TestPermissionGrids.<Checkbox>fragmentComponent(view, VIEWS_FRAGMENT, "allMenuItemsCheckbox").setValue(true);

        assertThat(policyCounts).containsExactly(4, 0, 2, 0, 2);

        TestPermissionGrids.<Checkbox>fragmentComponent(view, VIEWS_FRAGMENT, "allViewsCheckbox").setValue(false);

        assertThat(policyCounts).containsExactly(4, 0, 2, 0, 2, 0);
    }

    @Test
    void equalPoliciesAddedAtOnce_oneIsKeptNextToPolicyOfOtherEffect() {
        savePolicy(saveRole(ROLE_CODE, Set.of()), "entity", USER, "read", ResourcePolicyEffect.DENY);
        ResourceRoleModelDetailView view = openView(ROLE_CODE);

        getResourcePoliciesDc(view).getMutableItems().addAll(List.of(
                createPolicyModel("entity", USER, "read"), createPolicyModel("entity", USER, "read")));

        assertThat(getResourcePoliciesDc(view).getItems())
                .extracting(ResourcePolicyModel::getResource, ResourcePolicyModel::getAction,
                        ResourcePolicyModel::getEffect)
                .containsExactlyInAnyOrder(tuple(USER, "read", ResourcePolicyEffect.DENY),
                        tuple(USER, "read", ResourcePolicyEffect.ALLOW));
    }

    @Test
    void entitiesTab_currentProjectOnly_keepsGrantedEntityOfOtherModule() {
        saveRole(ROLE_CODE, Set.of(), "entity", "sec_ResourceRoleEntity", "read");
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        Switch currentProjectOnlySwitch = fragmentComponent(view, ENTITY_FRAGMENT, "currentProjectOnlySwitch");

        assertThat(currentProjectOnlySwitch.getValue()).isTrue();
        assertThat(shownEntityNames(view))
                .contains("sec_ResourceRoleEntity", USER)
                .doesNotContain("sec_RoleAssignmentEntity");

        currentProjectOnlySwitch.setValue(false);

        assertThat(shownEntityNames(view)).contains("sec_ResourceRoleEntity", "sec_RoleAssignmentEntity");
    }

    @Test
    void entitiesTab_assignedOnly_keepsInheritedRowsUnderOwnWildcard() {
        saveRole(BASE_ROLE_CODE, Set.of(),
                "entity", USER, "read",
                "entity", "sec_ResourceRoleEntity", "read");
        saveRole(ROLE_CODE, Set.of(BASE_ROLE_CODE), "entity", ALL_ENTITIES, "read");
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        Switch assignedOnlySwitch = fragmentComponent(view, ENTITY_FRAGMENT, "assignedOnlySwitch");

        assignedOnlySwitch.setValue(true);

        // "Current project only" is on as well, and keeps the inherited framework entity.
        assertThat(shownEntityNames(view))
                .containsExactlyInAnyOrder(ALL_ENTITIES, USER, "sec_ResourceRoleEntity");
    }

    @Test
    void entitiesTab_filters_ignoreInheritedWildcards() {
        saveRole(BASE_ROLE_CODE, Set.of(),
                "entity", ALL_ENTITIES, "read",
                "entityAttribute", "*.*", "view");
        saveRole(ROLE_CODE, Set.of(BASE_ROLE_CODE));
        ResourceRoleModelDetailView view = openView(ROLE_CODE);

        // "Current project only" is on by default and hides framework entities that only a wildcard grants.
        assertThat(shownEntityNames(view))
                .contains(ALL_ENTITIES, USER)
                .doesNotContain("sec_ResourceRoleEntity");
        assertCheckbox(checkbox(entitiesGrid(view), "read", entityRow(view, USER)), true, false);

        TestPermissionGrids.<Switch>fragmentComponent(view, ENTITY_FRAGMENT, "assignedOnlySwitch").setValue(true);

        assertThat(shownEntityNames(view)).containsExactly(ALL_ENTITIES);
    }

    @Test
    void entitiesTab_search_filtersByTitle() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        TypedTextField<String> searchField = fragmentComponent(view, ENTITY_FRAGMENT, "searchField");
        String title = messageTools.getEntityCaption(metadata.getClass(USER));

        searchField.setValue(title.toUpperCase());

        assertThat(shownEntityNames(view))
                .contains(USER)
                .doesNotContain(EXT_ITEM, "test_Address");
    }

    @Test
    void entitiesTab_wildcardRead_coversRowsAndRestoresOnUntick() {
        saveRole(ROLE_CODE, Set.of(), "entity", USER, "read");
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        Grid<EntityRow> grid = entitiesGrid(view);

        checkbox(grid, "read", entityRow(view, ALL_ENTITIES)).setValue(true);

        assertCheckbox(checkbox(grid, "read", entityRow(view, USER)), true, false);
        assertCheckbox(checkbox(grid, "read", entityRow(view, EXT_ITEM)), true, false);
        assertThat(tooltip(grid, "read", entityRow(view, USER))).isEqualTo("Granted by All entities.");

        // A disabled checkbox can still be set on the server, so its handler must change nothing.
        checkbox(grid, "read", entityRow(view, USER)).setValue(false);

        // The role's own policy is covered, not gone, so "Assigned only" keeps its row.
        Switch assignedOnlySwitch = fragmentComponent(view, ENTITY_FRAGMENT, "assignedOnlySwitch");
        assignedOnlySwitch.setValue(true);
        assertThat(shownEntityNames(view)).containsExactly(ALL_ENTITIES, USER);
        assignedOnlySwitch.setValue(false);

        Checkbox wildcardRead = checkbox(grid, "read", entityRow(view, ALL_ENTITIES));
        assertCheckbox(wildcardRead, true, true);

        wildcardRead.setValue(false);

        assertCheckbox(checkbox(grid, "read", entityRow(view, USER)), true, true);
        assertCheckbox(checkbox(grid, "read", entityRow(view, EXT_ITEM)), false, true);
        assertThat(tooltip(grid, "read", entityRow(view, USER))).isNull();
    }

    @Test
    void entitiesTab_attributesColumn_opensPopoverWithAttributeLists() {
        ResourceRoleEntity baseRole = saveRole(BASE_ROLE_CODE, Set.of(),
                "entityAttribute", USER + ".version", "view");
        renameRole(baseRole, "Sales_manager*");
        saveRole(ROLE_CODE, Set.of(BASE_ROLE_CODE), "entityAttribute", USER + ".username", "modify");
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        Grid<EntityRow> grid = entitiesGrid(view);
        EntityRow userRow = entityRow(view, USER);
        Component cell = cell(grid, "attributes", userRow);

        // Sized for the usual summaries, not by its header, which is all an auto width sees on a new role; in rem, as
        // em would resolve against the smaller font of the header cells under Lumo and misalign the header.
        Grid.Column<EntityRow> column = grid.getColumnByKey("attributes");
        assertThat(column.getWidth()).isEqualTo("11rem");
        assertThat(column.isAutoWidth()).isFalse();
        assertThat(column.isResizable()).isTrue();

        // The summary opens the popover, so it is a button, which takes the keyboard focus, and has no tooltip.
        assertThat(cell).isInstanceOf(NativeButton.class);
        assertThat(((NativeButton) cell).getText()).isEqualTo("1 modify, 1 view");
        assertThat(cell.getElement().getClassList()).contains("jmix-popover-renderer-button");
        assertThat(tooltips(cell)).isEmpty();
        Popover popover = popover(cell);
        assertThat(popover).isNotNull();
        assertThat(popover.getTarget()).isSameAs(cell);
        assertThat(popover.getPosition()).isEqualTo(PopoverPosition.BOTTOM_START);
        assertThat(popover.getClassNames()).contains("jmix-popover-renderer-popover");
        // The focus moves into the popover, where one Esc closes it: the grid takes an Esc pressed on the summary.
        assertThat(popover.isAutofocus()).isTrue();
        assertThat(grid.getSelectedItems()).isEmpty();

        popover.setOpened(true);

        // Opening selects the row, so the attributes panel shows the same entity.
        assertThat(grid.getSelectedItems()).containsExactly(userRow);
        assertThat(shownItems(attributesGrid(view))).extracting(AttributeRow::entityName).containsOnly(USER);
        // An attribute is listed once, at its strongest access; one granted only by a base role names that role.
        assertThat(popoverMarkdown(popover)).isEqualTo("**View**\n\n- " + attributeItem("version")
                + " \\(from **Sales\\_manager\\***\\)\n\n**Modify**\n\n- " + attributeItem("username"));
        // Selecting a row refreshes it, which keeps the cell, so the popover stays open.
        assertThat(updateCell(grid, "attributes", cell, userRow)).isSameAs(cell);

        Component emptyCell = cell(grid, "attributes", entityRow(view, EXT_ITEM));
        assertThat(emptyCell).isNotInstanceOf(NativeButton.class);
        assertThat(popover(emptyCell)).isNull();
    }

    @Test
    void entitiesTab_attributesPopover_allAttributesAtViewListsModifiedAttributes() {
        saveRole(ROLE_CODE, Set.of(),
                "entityAttribute", USER + ".*", "view",
                "entityAttribute", USER + ".username", "modify");
        ResourceRoleModelDetailView view = openView(ROLE_CODE);

        assertThat(openAttributesPopover(view, USER))
                .isEqualTo("**View**\n\n- All attributes\n\n**Modify**\n\n- " + attributeItem("username"));
    }

    @Test
    void entitiesTab_attributesPopover_wholeEntityGrantsNamed() {
        saveRole(BASE_ROLE_CODE, Set.of(), "entityAttribute", USER + ".*", "modify");
        saveRole(ROLE_CODE, Set.of(BASE_ROLE_CODE), "entityAttribute", "*.*", "view");
        ResourceRoleModelDetailView view = openView(ROLE_CODE);

        // A whole-entity grant is the single item of its list, and at Modify nothing else is listed.
        assertThat(openAttributesPopover(view, USER))
                .isEqualTo("**Modify**\n\n- All attributes \\(from **database\\-base**\\)");
        assertThat(openAttributesPopover(view, EXT_ITEM)).isEqualTo("**View**\n\n- All attributes of all entities");
        assertThat(openAttributesPopover(view, ALL_ENTITIES))
                .isEqualTo("**View**\n\n- All attributes of all entities");
    }

    @Test
    void entitiesTab_allColumn_changesOnlyOperationsOfRole() {
        saveRole(ROLE_CODE, Set.of(TestCatalogRole.CODE), "entity", USER, "create");
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        Grid<EntityRow> grid = entitiesGrid(view);
        Checkbox all = checkbox(grid, "all", entityRow(view, USER));

        assertCheckbox(all, false, true);

        all.setValue(true);

        // Read is inherited, so only the operations that were not granted get own policies.
        assertThat(getResourcePoliciesDc(view).getItems())
                .extracting(ResourcePolicyModel::getResource, ResourcePolicyModel::getAction)
                .containsExactlyInAnyOrder(tuple(USER, "create"), tuple(USER, "update"), tuple(USER, "delete"));
        all = checkbox(grid, "all", entityRow(view, USER));
        assertCheckbox(all, true, true);

        all.setValue(false);

        assertThat(getResourcePoliciesDc(view).getItems()).isEmpty();
        assertCheckbox(checkbox(grid, "read", entityRow(view, USER)), true, false);
        assertCheckbox(checkbox(grid, "all", entityRow(view, USER)), false, true);
    }

    @Test
    void permissionTooltips_markdown_marksInsertedValuesAndEscapesText() {
        ResourceRoleEntity baseRole = saveRole(BASE_ROLE_CODE, Set.of(),
                "entity", USER, "read",
                "entity", USER, "create");
        renameRole(baseRole, "Sales_manager*");
        saveRole("database-middle", Set.of(BASE_ROLE_CODE));
        saveRole(ROLE_CODE, Set.of(BASE_ROLE_CODE),
                "entity", USER, "create",
                "entity", ALL_ENTITIES, "delete");
        saveRole(VIEW_ONLY_ROLE_CODE, Set.of("database-middle"));
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        Grid<EntityRow> grid = entitiesGrid(view);
        EntityRow userRow = entityRow(view, USER);

        // Names are bold and everything else shows as typed: every ASCII punctuation character is escaped, in a name
        // and in the message alike.
        assertThat(tooltipMarkdown(grid, "read", userRow)).isEqualTo("Inherited from base role "
                + "**Sales\\_manager\\***\\. To remove it\\, change that role or remove it on the Base roles tab\\.");
        assertThat(tooltip(grid, "read", userRow)).isEqualTo("Inherited from base role Sales_manager*. "
                + "To remove it, change that role or remove it on the Base roles tab.");
        assertThat(tooltipMarkdown(grid, "create", userRow))
                .isEqualTo("Granted by this role\\. Base role **Sales\\_manager\\*** grants it too\\.");
        assertThat(tooltipMarkdown(grid, "delete", userRow)).isEqualTo("Granted by **All entities**\\.");

        // Leaves the detail view, which would otherwise be reused for the next role and fail to lock it by its code.
        viewNavigationSupport.navigate(ResourceRoleModelListView.class);
        view = openView(VIEW_ONLY_ROLE_CODE);

        assertThat(tooltipMarkdown(entitiesGrid(view), "read", entityRow(view, USER)))
                .isEqualTo("Inherited from base role **Sales\\_manager\\*** through **database\\-middle**\\. "
                        + "To remove it\\, change those roles or remove them on the Base roles tab\\.");
    }

    @Test
    void inherited_removeBaseRole_recomputesBeforeSave() {
        saveRole(ROLE_CODE, Set.of(TestCatalogRole.CODE));
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        Tab childRolesTab = UiTestUtils.getComponent(view, "childRolesTab");
        Grid<EntityRow> grid = entitiesGrid(view);
        assertCheckbox(checkbox(grid, "read", entityRow(view, USER)), true, false);
        assertTab(childRolesTab, "Base roles", 1);

        // The list_remove action of the table needs a data context it does not get in a test, so remove the item
        // from the container it acts on.
        CollectionContainer<ResourceRoleModel> childRolesDc = ViewControllerUtils.getViewData(view)
                .getContainer("childRolesDc");
        childRolesDc.setItems(childRolesDc.getItems().stream()
                .filter(role -> !TestCatalogRole.CODE.equals(role.getCode()))
                .toList());

        assertCheckbox(checkbox(grid, "read", entityRow(view, USER)), false, true);
        assertTab(childRolesTab, "Base roles", 0);
        assertThat(resourceRoleRepository.findRoleByCode(ROLE_CODE).getChildRoles())
                .contains(TestCatalogRole.CODE);
    }

    @Test
    void entitiesTab_codeRole_noControlChangesPolicies() {
        ResourceRoleModelDetailView view = openView(TestCatalogRole.CODE);
        CollectionContainer<ResourcePolicyModel> resourcePoliciesDc = getResourcePoliciesDc(view);
        List<ResourcePolicyModel> policies = new ArrayList<>(resourcePoliciesDc.getItems());
        Grid<EntityRow> grid = entitiesGrid(view);
        Grid<AttributeRow> attributesGrid = attributesGrid(view);

        Switch assignedOnlySwitch = fragmentComponent(view, ENTITY_FRAGMENT, "assignedOnlySwitch");
        Switch currentProjectOnlySwitch = fragmentComponent(view, ENTITY_FRAGMENT, "currentProjectOnlySwitch");

        assertThat(assignedOnlySwitch.getValue()).isTrue();
        assertThat(shownEntityNames(view)).containsExactly(ALL_ENTITIES, USER);

        // The switches only filter rows, so they work for a role defined in code too.
        assertThat(assignedOnlySwitch.isEnabled()).isTrue();
        assertThat(assignedOnlySwitch.isReadOnly()).isFalse();
        assignedOnlySwitch.setValue(false);
        currentProjectOnlySwitch.setValue(false);

        for (EntityRow row : shownItems(grid)) {
            if (!row.embeddable()) {
                for (String columnKey : OPERATION_COLUMNS) {
                    toggle(checkbox(grid, columnKey, row));
                }
            }
            grid.select(row);
            for (AttributeRow attributeRow : shownItems(attributesGrid)) {
                for (String columnKey : ATTRIBUTE_COLUMNS) {
                    toggle(checkbox(attributesGrid, columnKey, attributeRow));
                }
            }
        }

        assertThat(resourcePoliciesDc.getItems()).containsExactlyElementsOf(policies);
        assertThat(ViewControllerUtils.getViewData(view).getDataContext().hasChanges()).isFalse();
    }

    @Test
    void attributesPanel_entityHiddenByFilter_becomesEmpty() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        TypedTextField<String> searchField = fragmentComponent(view, ENTITY_FRAGMENT, "searchField");
        entitiesGrid(view).select(entityRow(view, USER));

        // The entity is still listed, so its attributes stay.
        searchField.setValue(USER);

        assertThat(shownItems(attributesGrid(view))).extracting(AttributeRow::entityName).containsOnly(USER);

        searchField.setValue(EXT_ITEM);

        assertThat(shownEntityNames(view)).doesNotContain(USER);
        assertThat(entitiesGrid(view).getSelectedItems()).isEmpty();
        assertThat(shownItems(attributesGrid(view))).isEmpty();
        assertThat(attributesGrid(view).getEmptyStateText()).isEqualTo("Select an entity to see its attributes.");
    }

    @Test
    void entitiesTab_policyOnReplacedOriginal_untickRemovesAndRetickRestoresIt() {
        saveRole(ROLE_CODE, Set.of(),
                "entity", "test_BaseItem", "read",
                "entityAttribute", "test_BaseItem.name", "view");
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        DataContext dataContext = ViewControllerUtils.getViewData(view).getDataContext();
        List<ResourcePolicyModel> stored = List.copyOf(getResourcePoliciesDc(view).getItems());
        Tab entitiesTab = UiTestUtils.getComponent(view, "entitiesTab");
        Grid<EntityRow> grid = entitiesGrid(view);
        grid.select(entityRow(view, EXT_ITEM));

        assertThat(dataContext.hasChanges()).isFalse();
        assertCheckbox(checkbox(grid, "read", entityRow(view, EXT_ITEM)), true, true);
        assertCheckbox(checkbox(attributesGrid(view), "view", attributeRow(view, "name")), true, true);

        checkbox(grid, "read", entityRow(view, EXT_ITEM)).setValue(false);

        // The attribute policy alone counts too.
        assertTab(entitiesTab, "Entities", 1);

        checkbox(attributesGrid(view), "view", attributeRow(view, "name")).setValue(false);

        assertThat(getResourcePoliciesDc(view).getItems()).isEmpty();
        assertTab(entitiesTab, "Entities", 0);
        assertThat(dataContext.hasChanges()).isTrue();

        checkbox(grid, "read", entityRow(view, EXT_ITEM)).setValue(true);
        checkbox(attributesGrid(view), "view", attributeRow(view, "name")).setValue(true);

        assertThat(getResourcePoliciesDc(view).getItems())
                .extracting(ResourcePolicyModel::getId, ResourcePolicyModel::getResource)
                .containsExactlyInAnyOrderElementsOf(stored.stream()
                        .map(policy -> tuple(policy.getId(), policy.getResource()))
                        .toList());
        assertThat(dataContext.hasChanges()).isFalse();
    }

    @Test
    void attributesPanel_untickOwnWildcardModifyWithInheritedView_writesNoViewPolicy() {
        saveRole(BASE_ROLE_CODE, Set.of(), "entityAttribute", USER + ".*", "view");
        saveRole(ROLE_CODE, Set.of(BASE_ROLE_CODE), "entityAttribute", USER + ".*", "modify");
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        Grid<AttributeRow> attributesGrid = attributesGrid(view);

        entitiesGrid(view).select(entityRow(view, USER));
        AttributeRow allAttributes = attributeRow(view, "*");

        assertCheckbox(checkbox(attributesGrid, "view", allAttributes), true, true);
        assertThat(tooltip(attributesGrid, "view", allAttributes))
                .isEqualTo("Granted by this role. Base role " + BASE_ROLE_CODE + " grants it too.");

        checkbox(attributesGrid, "modify", allAttributes).setValue(false);

        assertThat(getResourcePoliciesDc(view).getItems()).isEmpty();
        assertCheckbox(checkbox(attributesGrid, "view", allAttributes), true, false);
        assertCheckbox(checkbox(attributesGrid, "modify", allAttributes), false, true);
    }

    @Test
    void attributesPanel_untickOwnWildcardModifyCoveredByAllEntities_writesNoViewPolicy() {
        saveRole(ROLE_CODE, Set.of(),
                "entityAttribute", "*.*", "view",
                "entityAttribute", USER + ".*", "modify");
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        Grid<AttributeRow> attributesGrid = attributesGrid(view);

        entitiesGrid(view).select(entityRow(view, USER));
        AttributeRow allAttributes = attributeRow(view, "*");

        assertCheckbox(checkbox(attributesGrid, "view", allAttributes), true, false);
        assertThat(tooltip(attributesGrid, "view", allAttributes))
                .isEqualTo("Granted by All attributes of all entities.");

        checkbox(attributesGrid, "modify", allAttributes).setValue(false);

        assertThat(getResourcePoliciesDc(view).getItems())
                .extracting(ResourcePolicyModel::getResource, ResourcePolicyModel::getAction)
                .containsExactly(tuple("*.*", "view"));
    }

    @Test
    void viewsTab_untickInMenu_keepsView() {
        saveRole(ROLE_CODE, Set.of(),
                "menu", ROLES_LIST, "access",
                "screen", ROLES_LIST, "access");
        ResourceRoleModelDetailView view = openViewsTab(ROLE_CODE);
        TreeGrid<ViewTargetNode> tree = viewsTree(view);
        Tab viewsTab = UiTestUtils.getComponent(view, "viewsTab");

        assertThat(tabCount(viewsTab)).isEqualTo(2);

        checkbox(tree, IN_MENU, node(view, ROLES_ITEM)).setValue(false);

        assertThat(getResourcePoliciesDc(view).getItems())
                .extracting(ResourcePolicyModel::getType, ResourcePolicyModel::getResource)
                .containsExactly(tuple("screen", ROLES_LIST));
        assertCheckbox(checkbox(tree, OPEN_VIEW, node(view, ROLES_ITEM)), true, true);
        assertThat(tabCount(viewsTab)).isEqualTo(1);
    }

    @Test
    void viewsTab_untickView_revokesMenuOfEveryItemOpeningIt() {
        saveRole(ROLE_CODE, Set.of(),
                "menu", USER_LIST, "access",
                "screen", USER_LIST, "access");
        ResourceRoleModelDetailView view = openViewsTab(ROLE_CODE);
        TreeGrid<ViewTargetNode> tree = viewsTree(view);
        int notificationCount = UiTestUtils.getOpenedNotifications().size();

        checkbox(tree, OPEN_VIEW, node(view, USERS_ITEM)).setValue(false);

        assertThat(getResourcePoliciesDc(view).getItems()).isEmpty();
        assertCheckbox(checkbox(tree, IN_MENU, node(view, OTHER_USERS_ITEM)), false, true);
        // Both menu items are in sight, so the change needs no notification.
        assertThat(UiTestUtils.getOpenedNotifications()).hasSize(notificationCount);

        checkbox(tree, IN_MENU, node(view, USERS_ITEM)).setValue(true);
        tree.collapse(node(view, TEST_GROUP));
        checkbox(tree, OPEN_VIEW, node(view, USERS_ITEM)).setValue(false);

        assertThat(getResourcePoliciesDc(view).getItems()).isEmpty();
        assertThat(UiTestUtils.getOpenedNotifications()).hasSize(notificationCount + 1);
        assertThat(UiTestUtils.getLastOpenedNotification().getText())
                .isEqualTo("Menu items that open this view are no longer allowed in the menu: 2.");
    }

    @Test
    void viewsTab_untickViewThatBaseRoleAllowsToo_revokesMenu() {
        saveRole(BASE_ROLE_CODE, Set.of(), "screen", ROLES_LIST, "access");
        saveRole(ROLE_CODE, Set.of(BASE_ROLE_CODE),
                "menu", ROLES_LIST, "access",
                "screen", ROLES_LIST, "access");
        ResourceRoleModelDetailView view = openViewsTab(ROLE_CODE);
        TreeGrid<ViewTargetNode> tree = viewsTree(view);

        checkbox(tree, OPEN_VIEW, node(view, ROLES_ITEM)).setValue(false);

        // A menu item of the role has a view policy of the role, so it does not break when the base role is removed.
        assertThat(getResourcePoliciesDc(view).getItems()).isEmpty();
        assertCheckbox(checkbox(tree, IN_MENU, node(view, ROLES_ITEM)), false, true);
        assertCheckbox(checkbox(tree, OPEN_VIEW, node(view, ROLES_ITEM)), true, false);
    }

    @Test
    void viewsTab_tickInMenu_viewHeldWithOtherAction_addsNoSecondViewPolicy() {
        saveRole(ROLE_CODE, Set.of(), "screen", ROLES_LIST, "custom");
        ResourceRoleModelDetailView view = openViewsTab(ROLE_CODE);

        checkbox(viewsTree(view), IN_MENU, node(view, ROLES_ITEM)).setValue(true);

        assertThat(getResourcePoliciesDc(view).getItems())
                .extracting(ResourcePolicyModel::getType, ResourcePolicyModel::getResource,
                        ResourcePolicyModel::getAction)
                .containsExactlyInAnyOrder(tuple("menu", ROLES_LIST, "access"), tuple("screen", ROLES_LIST, "custom"));
    }

    @Test
    void viewsTab_sharedMenuId_tickedTogether() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openViewsTab(ROLE_CODE);
        TreeGrid<ViewTargetNode> tree = viewsTree(view);

        checkbox(tree, IN_MENU, node(view, USERS_ITEM)).setValue(true);

        assertCheckbox(checkbox(tree, IN_MENU, node(view, OTHER_USERS_ITEM)), true, true);
        assertThat(getResourcePoliciesDc(view).getItems())
                .extracting(ResourcePolicyModel::getType, ResourcePolicyModel::getResource)
                .containsExactlyInAnyOrder(tuple("menu", USER_LIST), tuple("screen", USER_LIST));
    }

    @Test
    void viewsTab_beanItem_hasNoViewCheckbox() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openViewsTab(ROLE_CODE);
        TreeGrid<ViewTargetNode> tree = viewsTree(view);
        ViewTargetNode beanItem = node(view, BEAN_ITEM);

        assertThat(cell(tree, OPEN_VIEW, beanItem)).isNotInstanceOf(Checkbox.class);

        checkbox(tree, IN_MENU, beanItem).setValue(true);

        assertThat(getResourcePoliciesDc(view).getItems())
                .extracting(ResourcePolicyModel::getType, ResourcePolicyModel::getResource)
                .containsExactly(tuple("menu", beanItem.getMenuId()));
    }

    @Test
    void viewsTab_allMenuItems_ticksAllViews() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openViewsTab(ROLE_CODE);
        TreeGrid<ViewTargetNode> tree = viewsTree(view);
        Checkbox allViews = fragmentComponent(view, VIEWS_FRAGMENT, "allViewsCheckbox");
        Checkbox allMenuItems = fragmentComponent(view, VIEWS_FRAGMENT, "allMenuItemsCheckbox");
        ViewTargetNode rolesItem = node(view, ROLES_ITEM);

        assertThat(allViews.getLabel()).isEqualTo("All views");
        assertThat(allMenuItems.getLabel()).isEqualTo("All menu items");

        allMenuItems.setValue(true);

        assertThat(getResourcePoliciesDc(view).getItems())
                .extracting(ResourcePolicyModel::getType, ResourcePolicyModel::getResource)
                .containsExactlyInAnyOrder(tuple("menu", "*"), tuple("screen", "*"));
        assertCheckbox(allViews, true, true);
        assertCheckbox(checkbox(tree, OPEN_VIEW, rolesItem), true, false);
        assertCheckbox(checkbox(tree, IN_MENU, rolesItem), true, false);
        assertThat(tooltip(tree, OPEN_VIEW, rolesItem)).isEqualTo("Granted by All views.");
        assertThat(tooltip(tree, IN_MENU, rolesItem)).isEqualTo("Granted by All menu items.");
        assertTab(UiTestUtils.<Tab>getComponent(view, "viewsTab"), "Views and menu", 2);
    }

    @Test
    void viewsTab_untickAllMenuItems_keepsAllViews() {
        saveRole(ROLE_CODE, Set.of(),
                "menu", "*", "access",
                "screen", "*", "access");
        ResourceRoleModelDetailView view = openViewsTab(ROLE_CODE);
        Checkbox allViews = fragmentComponent(view, VIEWS_FRAGMENT, "allViewsCheckbox");
        Checkbox allMenuItems = fragmentComponent(view, VIEWS_FRAGMENT, "allMenuItemsCheckbox");

        allMenuItems.setValue(false);

        assertThat(getResourcePoliciesDc(view).getItems())
                .extracting(ResourcePolicyModel::getType, ResourcePolicyModel::getResource)
                .containsExactly(tuple("screen", "*"));
        assertCheckbox(allViews, true, true);
        assertCheckbox(allMenuItems, false, true);
    }

    @Test
    void viewsTab_shownGroup_hasBadgeNamingAllowedItems() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openViewsTab(ROLE_CODE);
        TreeGrid<ViewTargetNode> tree = viewsTree(view);
        ViewTargetNode securityGroup = node(view, SECURITY_GROUP);
        ViewTargetNode rolesItem = node(view, ROLES_ITEM);

        checkbox(tree, IN_MENU, rolesItem).setValue(true);

        String expected = "Shown in the menu because these items inside it are allowed in the menu: "
                + rolesItem.getTitle() + ". A menu group has no permission of its own.";
        assertThat(badgeTexts(cell(tree, TARGET, securityGroup))).containsExactly("Shown");
        assertThat(tooltips(cell(tree, TARGET, securityGroup))).containsExactly(expected);
        assertThat(markdownTooltips(cell(tree, TARGET, securityGroup))).containsExactly("Shown in the menu because "
                + "these items inside it are allowed in the menu\\: **" + toMarkdown(rolesItem.getTitle())
                + "**\\. A menu group has no permission of its own\\.");
        // A menu group has no permission of its own.
        assertThat(cell(tree, IN_MENU, securityGroup)).isNotInstanceOf(Checkbox.class);
        // A group that is not shown has no badge and no tooltip, in any of its cells.
        ViewTargetNode testGroup = node(view, TEST_GROUP);
        assertThat(badgeTexts(cell(tree, TARGET, testGroup))).isEmpty();
        assertThat(tooltips(cell(tree, TARGET, testGroup))).isEmpty();
        for (String columnKey : List.of(TARGET, IN_MENU, OPEN_VIEW)) {
            assertThat(tooltip(tree, columnKey, securityGroup)).isNull();
            assertThat(tooltip(tree, columnKey, testGroup)).isNull();
        }
    }

    @Test
    void viewsTab_brokenItem_showsWarning() {
        saveRole(ROLE_CODE, Set.of(), "menu", ROLES_LIST, "access");
        ResourceRoleModelDetailView view = openViewsTab(ROLE_CODE);
        TreeGrid<ViewTargetNode> tree = viewsTree(view);
        ViewTargetNode rolesItem = node(view, ROLES_ITEM);

        assertThat(badgeTexts(cell(tree, TARGET, rolesItem))).containsExactly(BROKEN_ITEM_TOOLTIP);
        assertThat(tooltips(cell(tree, TARGET, rolesItem))).containsExactly(BROKEN_ITEM_TOOLTIP);
        assertThat(tooltip(tree, TARGET, rolesItem)).isNull();
        assertThat(badgeTexts(cell(tree, TARGET, node(view, ROW_LEVEL_ROLES_ITEM)))).isEmpty();
        // The editor shows the broken item but does not fix it.
        assertThat(ViewControllerUtils.getViewData(view).getDataContext().hasChanges()).isFalse();

        checkbox(tree, OPEN_VIEW, rolesItem).setValue(true);

        assertThat(badgeTexts(cell(tree, TARGET, rolesItem))).isEmpty();
        assertThat(tooltips(cell(tree, TARGET, rolesItem))).isEmpty();
    }

    @Test
    void viewsTab_permitAllView_hasBadge() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openViewsTab(ROLE_CODE);
        TreeGrid<ViewTargetNode> tree = viewsTree(view);
        ViewTargetNode permitAllItem = node(view, PERMIT_ALL_ITEM);

        assertThat(badgeTexts(cell(tree, TARGET, permitAllItem))).containsExactly("@PermitAll");
        assertThat(tooltips(cell(tree, TARGET, permitAllItem))).containsExactly(
                "This view does not depend on this role: any logged-in user can open it (@PermitAll).");
        assertThat(markdownTooltips(cell(tree, TARGET, permitAllItem))).containsExactly("This view does not depend "
                + "on this role\\: any logged\\-in user can open it \\(`@PermitAll`\\)\\.");
        assertThat(tooltip(tree, TARGET, permitAllItem)).isNull();

        // The annotation may be removed later, so the view can be granted all the same.
        checkbox(tree, OPEN_VIEW, permitAllItem).setValue(true);

        assertThat(getResourcePoliciesDc(view).getItems())
                .extracting(ResourcePolicyModel::getType, ResourcePolicyModel::getResource)
                .containsExactly(tuple("screen", permitAllItem.getViewId()));
    }

    @Test
    void viewsTab_rolesAllowedView_badgeNamesRolesInBold() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openViewsTab(ROLE_CODE);
        TreeGrid<ViewTargetNode> tree = viewsTree(view);
        ViewTargetNode rolesAllowedView = shownTreeItems(tree).stream()
                .filter(node -> ROLES_ALLOWED_VIEW.equals(node.getViewId()))
                .findFirst()
                .orElseThrow();

        assertThat(badgeTexts(cell(tree, TARGET, rolesAllowedView))).containsExactly("@RolesAllowed");
        assertThat(markdownTooltips(cell(tree, TARGET, rolesAllowedView))).containsExactly("This view does not "
                + "depend on this role for users with any of the roles **sales\\_manager**\\: they can open it "
                + "anyway \\(`@RolesAllowed`\\)\\.");
    }

    @Test
    void viewsTab_tickInMenu_viewInherited_writesOwnViewPolicy() {
        saveRole(VIEW_ONLY_ROLE_CODE, Set.of(), "screen", ROW_LEVEL_ROLES_LIST, "access");
        saveRole(ROLE_CODE, Set.of(VIEW_ONLY_ROLE_CODE));
        ResourceRoleModelDetailView view = openViewsTab(ROLE_CODE);
        TreeGrid<ViewTargetNode> tree = viewsTree(view);
        ViewTargetNode rowLevelRolesItem = node(view, ROW_LEVEL_ROLES_ITEM);

        assertCheckbox(checkbox(tree, OPEN_VIEW, rowLevelRolesItem), true, false);

        checkbox(tree, IN_MENU, rowLevelRolesItem).setValue(true);

        assertThat(getResourcePoliciesDc(view).getItems())
                .extracting(ResourcePolicyModel::getType, ResourcePolicyModel::getResource)
                .containsExactlyInAnyOrder(tuple("menu", ROW_LEVEL_ROLES_LIST), tuple("screen", ROW_LEVEL_ROLES_LIST));
        assertCheckbox(checkbox(tree, OPEN_VIEW, rowLevelRolesItem), true, true);
        assertThat(tooltip(tree, OPEN_VIEW, rowLevelRolesItem))
                .isEqualTo("Granted by this role. Base role " + VIEW_ONLY_ROLE_CODE + " grants it too.");
    }

    @Test
    void viewsTab_codeRole_noControlChangesPolicies() {
        ResourceRoleModelDetailView view = openViewsTab(TestCatalogRole.CODE);
        CollectionContainer<ResourcePolicyModel> resourcePoliciesDc = getResourcePoliciesDc(view);
        List<ResourcePolicyModel> policies = new ArrayList<>(resourcePoliciesDc.getItems());
        TreeGrid<ViewTargetNode> tree = viewsTree(view);
        Switch assignedOnlySwitch = fragmentComponent(view, VIEWS_FRAGMENT, "assignedOnlySwitch");
        Checkbox allViews = fragmentComponent(view, VIEWS_FRAGMENT, "allViewsCheckbox");
        Checkbox allMenuItems = fragmentComponent(view, VIEWS_FRAGMENT, "allMenuItemsCheckbox");

        assertCheckbox(allViews, false, false);
        assertCheckbox(allMenuItems, false, false);

        // The switch only filters rows, so it works for a role defined in code too.
        assignedOnlySwitch.setValue(false);

        for (ViewTargetNode node : shownTreeItems(tree)) {
            for (String columnKey : List.of(IN_MENU, OPEN_VIEW)) {
                if (cell(tree, columnKey, node) instanceof Checkbox checkbox) {
                    toggle(checkbox);
                }
            }
        }
        toggle(allViews);
        toggle(allMenuItems);

        assertThat(resourcePoliciesDc.getItems()).containsExactlyElementsOf(policies);
        assertThat(ViewControllerUtils.getViewData(view).getDataContext().hasChanges()).isFalse();
    }

    @Test
    void viewsTab_open_expandsMenuAndApplicationModule() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openViewsTab(ROLE_CODE);
        TreeGrid<ViewTargetNode> tree = viewsTree(view);
        ViewTargetNode otherSection = node(view, OTHER_SECTION);
        ViewTargetNode applicationModule = node(view, OTHER_SECTION + "/" + jmixModules.getLast().getId());
        List<ViewTargetNode> otherModules = otherSection.getChildren().stream()
                .filter(node -> node.getKind() == ViewTargetNode.Kind.MODULE && node != applicationModule)
                .toList();

        assertThat(Stream.of(node(view, MENU_SECTION), node(view, SECURITY_GROUP), node(view, TEST_GROUP),
                otherSection, applicationModule)).allMatch(tree::isExpanded);
        assertThat(otherModules).isNotEmpty().noneMatch(tree::isExpanded);

        TestPermissionGrids.<Button>fragmentComponent(view, VIEWS_FRAGMENT, "collapseAllButton").click();

        assertThat(Stream.of(node(view, MENU_SECTION), node(view, SECURITY_GROUP), otherSection, applicationModule))
                .noneMatch(tree::isExpanded);

        TestPermissionGrids.<Button>fragmentComponent(view, VIEWS_FRAGMENT, "expandAllButton").click();

        assertThat(otherModules).allMatch(tree::isExpanded);
    }

    @Test
    void viewsTab_toolbar_iconButtonsAndWildcardsInColumnOrder() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openViewsTab(ROLE_CODE);
        HorizontalLayout wildcardsPanel = fragmentComponent(view, VIEWS_FRAGMENT, "wildcardsPanel");

        assertIconButton(fragmentComponent(view, VIEWS_FRAGMENT, "expandAllButton"), "Expand all");
        assertIconButton(fragmentComponent(view, VIEWS_FRAGMENT, "collapseAllButton"), "Collapse all");
        // The wildcards come in the order of the columns: In menu, then Open view.
        assertThat(wildcardsPanel.getChildren().toList()).containsExactly(
                fragmentComponent(view, VIEWS_FRAGMENT, "allMenuItemsCheckbox"),
                fragmentComponent(view, VIEWS_FRAGMENT, "allViewsCheckbox"));
    }

    /**
     * Asserts that the button shows only its icon, with its text as the tooltip and the accessible name.
     */
    void assertIconButton(Button button, String text) {
        assertThat(button.getText()).isEmpty();
        assertThat(button.getIcon()).isNotNull();
        assertThat(button.hasThemeName("icon")).isTrue();
        assertThat(button.hasThemeName("tertiary")).isTrue();
        assertThat(tooltips(button)).containsExactly(text);
        assertThat(button.getAriaLabel()).contains(text);
    }

    @Test
    void viewsTab_rowsWithoutPermission_markedForTheme() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openViewsTab(ROLE_CODE);
        TreeGrid<ViewTargetNode> tree = viewsTree(view);
        Set<ViewTargetNode.Kind> groupKinds = Set.of(ViewTargetNode.Kind.MENU_SECTION,
                ViewTargetNode.Kind.OTHER_SECTION, ViewTargetNode.Kind.MENU_GROUP, ViewTargetNode.Kind.MODULE,
                ViewTargetNode.Kind.ENTITY);
        List<ViewTargetNode> nodes = shownTreeItems(tree);

        assertThat(nodes).extracting(ViewTargetNode::getKind).containsAll(groupKinds)
                .contains(ViewTargetNode.Kind.MENU_ITEM, ViewTargetNode.Kind.VIEW);
        // The theme sets the title of a row that has no checkbox in semibold.
        for (ViewTargetNode node : nodes) {
            assertThat(groupCellPart(tree, "target", node))
                    .as(node.getPath())
                    .isEqualTo(groupKinds.contains(node.getKind()) ? GROUP_CELL_PART : null);
        }
    }

    /**
     * Returns the part name of the cell of the row in the column, by which the theme marks a row that has no permission
     * of its own, or {@code null} if the cell has none.
     */
    <T> String groupCellPart(Grid<T> grid, String columnKey, T item) {
        SerializableFunction<T, String> generator = grid.getColumnByKey(columnKey).getPartNameGenerator();
        return generator == null ? null : generator.apply(item);
    }

    @Test
    void viewsTab_filters_keepAncestorsOfShownRows() {
        ResourceRoleModelDetailView view = openViewsTab(TestCatalogRole.CODE);
        TreeGrid<ViewTargetNode> tree = viewsTree(view);
        Switch assignedOnlySwitch = fragmentComponent(view, VIEWS_FRAGMENT, "assignedOnlySwitch");
        TypedTextField<String> searchField = fragmentComponent(view, VIEWS_FRAGMENT, "searchField");

        // "Assigned only" is on for a role defined in code.
        assertThat(shownPaths(tree)).containsExactly(MENU_SECTION, SECURITY_GROUP, ROLES_ITEM);

        assignedOnlySwitch.setValue(false);
        tree.collapse(node(view, SECURITY_GROUP));
        searchField.setValue(ROW_LEVEL_ROLES_LIST.toUpperCase());

        assertThat(shownPaths(tree)).containsExactly(MENU_SECTION, SECURITY_GROUP, ROW_LEVEL_ROLES_ITEM);
        assertThat(tree.isExpanded(node(view, SECURITY_GROUP))).isTrue();

        // A group that matches shows its menu items.
        searchField.setValue("testGroup");

        assertThat(shownPaths(tree)).containsExactly(MENU_SECTION, TEST_GROUP, PERMIT_ALL_ITEM, BEAN_ITEM, USERS_ITEM,
                OTHER_USERS_ITEM);
    }

    @Test
    void viewsTab_assignedOnly_ignoresInheritedWildcards() {
        saveRole(BASE_ROLE_CODE, Set.of(),
                "screen", "*", "access",
                "menu", "*", "access",
                "screen", ROLES_LIST, "access");
        saveRole(ROLE_CODE, Set.of(BASE_ROLE_CODE));
        ResourceRoleModelDetailView view = openViewsTab(ROLE_CODE);

        TestPermissionGrids.<Switch>fragmentComponent(view, VIEWS_FRAGMENT, "assignedOnlySwitch").setValue(true);

        assertThat(shownPaths(viewsTree(view))).containsExactly(MENU_SECTION, SECURITY_GROUP, ROLES_ITEM);
    }

    @Test
    void entitiesTab_tickAll_keepsShownCheckboxes() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        Grid<EntityRow> grid = entitiesGrid(view);
        EntityRow row = entityRow(view, USER);
        List<Checkbox> checkboxes = shownCheckboxes(grid, OPERATION_COLUMNS, row);

        checkboxes.get(0).setValue(true);

        assertThat(shownCheckboxes(grid, OPERATION_COLUMNS, row)).isEqualTo(checkboxes);
        checkboxes.forEach(checkbox -> assertCheckbox(checkbox, true, true));

        // The All checkbox follows the operations.
        checkboxes.get(1).setValue(false);

        assertThat(shownCheckboxes(grid, OPERATION_COLUMNS, row)).isEqualTo(checkboxes);
        assertThat(checkboxes).extracting(Checkbox::getValue).containsExactly(false, false, true, true, true);
    }

    @Test
    void entitiesTab_assignedOnly_grantedEntityAppears() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        Grid<EntityRow> grid = entitiesGrid(view);
        TestPermissionGrids.<Switch>fragmentComponent(view, ENTITY_FRAGMENT, "assignedOnlySwitch").setValue(true);

        assertThat(shownCells(grid, "read")).hasSize(1);

        addPolicyModel(view, "entity", USER, "read");

        assertThat(shownCells(grid, "read")).hasSize(2);
        assertCheckbox(shownCheckbox(grid, "read", entityRow(view, USER)), true, true);
    }

    @Test
    void entitiesTab_tick_createsNoCellsOfRowsOutOfSight() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        Grid<EntityRow> grid = entitiesGrid(view);
        // The browser asks for a page of rows at a time, so it has only the first row.
        grid.setPageSize(1);

        assertThat(shownItems(grid)).hasSizeGreaterThan(1);
        assertThat(shownCells(grid, "read")).hasSize(1);

        shownCheckbox(grid, "read", entityRow(view, ALL_ENTITIES)).setValue(true);

        assertThat(shownCells(grid, "read")).hasSize(1);
    }

    @Test
    void attributesPanel_tickModify_keepsShownCheckboxesAndUpdatesSummary() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        Grid<EntityRow> entitiesGrid = entitiesGrid(view);
        Grid<AttributeRow> attributesGrid = attributesGrid(view);
        entitiesGrid.select(entityRow(view, USER));

        assertThat(shownItems(attributesGrid).get(0).attribute()).isEqualTo("*");
        // The attributes grid has no title above it, so it lines up with the entities grid.
        assertThat(TestPermissionGrids.<VerticalLayout>fragmentComponent(view, ENTITY_FRAGMENT, "attributesPanel")
                .getChildren().toList()).containsExactly(attributesGrid);

        AttributeRow row = attributeRow(view, "username");
        List<Checkbox> checkboxes = shownCheckboxes(attributesGrid, ATTRIBUTE_COLUMNS, row);
        Checkbox readCheckbox = shownCheckbox(entitiesGrid, "read", entityRow(view, USER));

        assertThat(shownCells(entitiesGrid, "attributes")).noneMatch(NativeButton.class::isInstance);

        checkboxes.get(1).setValue(true);

        assertThat(shownCheckboxes(attributesGrid, ATTRIBUTE_COLUMNS, row)).isEqualTo(checkboxes);
        // Modify includes View, so one policy is enough.
        checkboxes.forEach(checkbox -> assertCheckbox(checkbox, true, true));
        assertThat(getResourcePoliciesDc(view).getItems())
                .extracting(ResourcePolicyModel::getType, ResourcePolicyModel::getResource,
                        ResourcePolicyModel::getAction)
                .containsExactly(tuple("entityAttribute", USER + ".username", "modify"));
        assertThat(shownCells(entitiesGrid, "attributes")).filteredOn(NativeButton.class::isInstance).hasSize(1);
        assertThat(shownCheckbox(entitiesGrid, "read", entityRow(view, USER))).isSameAs(readCheckbox);
    }

    @Test
    void viewsTab_tickInMenu_keepsShownCheckboxesAndUpdatesGroupBadge() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openViewsTab(ROLE_CODE);
        TreeGrid<ViewTargetNode> tree = viewsTree(view);
        List<String> columnKeys = List.of(IN_MENU, OPEN_VIEW);
        List<Checkbox> checkboxes = shownCheckboxes(tree, columnKeys, node(view, ROLES_ITEM));

        assertThat(shownBadgeTexts(tree)).doesNotContain("Shown");

        checkboxes.get(0).setValue(true);

        assertThat(shownCheckboxes(tree, columnKeys, node(view, ROLES_ITEM))).isEqualTo(checkboxes);
        checkboxes.forEach(checkbox -> assertCheckbox(checkbox, true, true));
        assertThat(shownBadgeTexts(tree)).containsOnlyOnce("Shown");

        checkboxes.get(1).setValue(false);

        assertThat(shownCheckboxes(tree, columnKeys, node(view, ROLES_ITEM))).isEqualTo(checkboxes);
        checkboxes.forEach(checkbox -> assertCheckbox(checkbox, false, true));
        assertThat(shownBadgeTexts(tree)).doesNotContain("Shown");
    }

    @Test
    void viewsTab_assignedOnly_otherItemOfGrantedViewAppears() {
        saveRole(ROLE_CODE, Set.of(), "screen", ROLES_LIST, "access");
        ResourceRoleModelDetailView view = openViewsTab(ROLE_CODE);
        TreeGrid<ViewTargetNode> tree = viewsTree(view);
        TestPermissionGrids.<Switch>fragmentComponent(view, VIEWS_FRAGMENT, "assignedOnlySwitch").setValue(true);

        assertThat(shownCells(tree, OPEN_VIEW)).filteredOn(Checkbox.class::isInstance).hasSize(1);

        addPolicyModel(view, "screen", USER_LIST, "access");

        // Two menu items open the view.
        assertThat(shownPaths(tree)).contains(USERS_ITEM, OTHER_USERS_ITEM);
        assertThat(shownCells(tree, OPEN_VIEW)).filteredOn(Checkbox.class::isInstance).hasSize(3);
    }

    @Test
    void permissionGrids_tick_keepsUnchangedTitles() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        entitiesGrid(view).select(entityRow(view, USER));

        // Creating the titles anew would make the answer to every tick many times larger.
        assertTickKeepsCells(entitiesGrid(view), "entity", "read", entityRow(view, USER));
        assertTickKeepsCells(attributesGrid(view), "attribute", "view", attributeRow(view, "username"));

        selectTab(view, "viewsTab");
        // Only the group changes: it gets its badge.
        List<Component> titles = shownCells(viewsTree(view), TARGET);
        checkbox(viewsTree(view), IN_MENU, node(view, ROLES_ITEM)).setValue(true);
        List<Component> changedTitles = new ArrayList<>(shownCells(viewsTree(view), TARGET));
        changedTitles.removeAll(titles);
        assertThat(changedTitles).extracting(this::badgeTexts)
                .containsExactly(List.of("Shown"));

        selectTab(view, "specificTab");
        assertTickKeepsCells(specificTree(view), TARGET, ALLOWED, specificRow(view, LOGIN_TO_UI));
    }

    @Test
    void specificTab_tickAndUntick_changesPolicyAndKeepsShownCheckbox() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openSpecificTab(ROLE_CODE);
        Tab specificTab = UiTestUtils.getComponent(view, "specificTab");
        TreeGrid<SpecificRow> tree = specificTree(view);
        SpecificRow row = specificRow(view, LOGIN_TO_UI);
        Checkbox checkbox = shownCheckbox(tree, ALLOWED, row);

        // The focus is on the checkbox that is ticked, and a new checkbox in its place would not have it.
        checkbox.setValue(true);

        assertThat(shownCheckbox(tree, ALLOWED, row)).isSameAs(checkbox);
        assertCheckbox(checkbox, true, true);
        assertThat(getResourcePoliciesDc(view).getItems())
                .extracting(ResourcePolicyModel::getType, ResourcePolicyModel::getResource,
                        ResourcePolicyModel::getAction)
                .containsExactly(tuple("specific", LOGIN_TO_UI, "access"));
        assertTab(specificTab, "Specific", 1);

        checkbox.setValue(false);

        assertThat(shownCheckbox(tree, ALLOWED, row)).isSameAs(checkbox);
        assertCheckbox(checkbox, false, true);
        assertThat(getResourcePoliciesDc(view).getItems()).isEmpty();
        assertTab(specificTab, "Specific", 0);
    }

    @Test
    void specificTab_allSpecific_updatesShownCheckboxes() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openSpecificTab(ROLE_CODE);
        TreeGrid<SpecificRow> tree = specificTree(view);
        Checkbox allSpecific = fragmentComponent(view, SPECIFIC_FRAGMENT, "allSpecificCheckbox");
        Checkbox checkbox = shownCheckbox(tree, ALLOWED, specificRow(view, LOGIN_TO_UI));

        assertThat(allSpecific.getLabel()).isEqualTo("All specific permissions");
        assertThat(tooltip(checkbox)).isNull();

        allSpecific.setValue(true);

        assertThat(shownCheckbox(tree, ALLOWED, specificRow(view, LOGIN_TO_UI))).isSameAs(checkbox);
        assertCheckbox(checkbox, true, false);
        assertThat(tooltip(checkbox)).isEqualTo("Granted by All specific permissions.");
        assertTab(UiTestUtils.<Tab>getComponent(view, "specificTab"), "Specific", 1);

        allSpecific.setValue(false);

        assertThat(shownCheckbox(tree, ALLOWED, specificRow(view, LOGIN_TO_UI))).isSameAs(checkbox);
        assertCheckbox(checkbox, false, true);
        assertThat(tooltip(checkbox)).isNull();
    }

    @Test
    void specificTab_untickGrantedByBaseRoleToo_shownCheckboxStaysChecked() {
        saveRole(BASE_ROLE_CODE, Set.of(), "specific", LOGIN_TO_UI, "access");
        saveRole(ROLE_CODE, Set.of(BASE_ROLE_CODE), "specific", LOGIN_TO_UI, "access");
        ResourceRoleModelDetailView view = openSpecificTab(ROLE_CODE);
        TreeGrid<SpecificRow> tree = specificTree(view);
        Checkbox checkbox = shownCheckbox(tree, ALLOWED, specificRow(view, LOGIN_TO_UI));

        assertCheckbox(checkbox, true, true);

        checkbox.setValue(false);

        // The base role still grants the permission, so the value the user has unticked is put back.
        assertThat(shownCheckbox(tree, ALLOWED, specificRow(view, LOGIN_TO_UI))).isSameAs(checkbox);
        assertCheckbox(checkbox, true, false);
        assertThat(tooltip(checkbox)).contains(BASE_ROLE_CODE);
    }

    @Test
    void specificTab_assignedOnly_addRegisteredByName_showsRow() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openSpecificTab(ROLE_CODE);
        TreeGrid<SpecificRow> tree = specificTree(view);
        TestPermissionGrids.<Switch>fragmentComponent(view, SPECIFIC_FRAGMENT, "assignedOnlySwitch").setValue(true);

        assertThat(shownCells(tree, ALLOWED)).isEmpty();

        addByName(view, LOGIN_TO_UI);

        assertCheckbox(shownCheckbox(tree, ALLOWED, specificRow(view, LOGIN_TO_UI)), true, true);
    }

    @Test
    void permissionGrids_haveNoCellTooltip() {
        saveRole(ROLE_CODE, Set.of());

        // A cell tooltip of a grid would keep the tooltips of the badges, icons and checkboxes in its cells from
        // opening, so each of them carries its own tooltip instead.
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        JmixTabSheet tabSheet = UiTestUtils.getComponent(view, "tabSheet");
        assertThat(hasCellTooltip(entitiesGrid(view))).isFalse();
        assertThat(hasCellTooltip(attributesGrid(view))).isFalse();
        tabSheet.setSelectedTab(UiTestUtils.getComponent(view, "viewsTab"));
        assertThat(hasCellTooltip(viewsTree(view))).isFalse();
        tabSheet.setSelectedTab(UiTestUtils.getComponent(view, "specificTab"));
        assertThat(hasCellTooltip(specificTree(view))).isFalse();
        tabSheet.setSelectedTab(UiTestUtils.getComponent(view, "otherTab"));
        assertThat(hasCellTooltip(otherPoliciesGrid(view))).isFalse();
    }

    @Test
    void entitiesTab_allEntitiesRow_hasInfoIconAfterTitle() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        Grid<EntityRow> grid = entitiesGrid(view);

        assertThat(tooltips(cell(grid, "entity", entityRow(view, ALL_ENTITIES))))
                .containsExactly("Also covers entities added later.");
        assertThat(tooltips(cell(grid, "entity", entityRow(view, USER)))).isEmpty();
        assertThat(tooltip(grid, "entity", entityRow(view, ALL_ENTITIES))).isNull();
        assertThat(cell(grid, "entity", entityRow(view, USER)).getChildren().count()).isEqualTo(1);

        // The look of the cell and its content is left to the theme.
        Component titleCell = cell(grid, "entity", entityRow(view, ALL_ENTITIES));
        assertThat(titleCell.getElement().getClassList()).containsExactly("permission-title-cell");
        List<Component> content = titleCell.getChildren().toList();
        assertThat(content).hasSize(2);
        assertThat(content.get(0).getElement().getClassList()).containsExactly("permission-title-text");
        assertThat(content.get(1).getElement().getClassList()).contains("permission-info-icon");
        assertThat(Stream.concat(Stream.of(titleCell), content.stream()))
                .allSatisfy(component -> assertThat(component.getElement().getStyle().getNames()).isEmpty());
    }

    @Test
    void attributesPanel_allAttributesRow_hasInfoIconAfterTitle() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openView(ROLE_CODE);
        Grid<AttributeRow> attributesGrid = attributesGrid(view);

        entitiesGrid(view).select(entityRow(view, USER));

        assertThat(tooltips(cell(attributesGrid, "attribute", attributeRow(view, "*"))))
                .containsExactly("Also covers attributes added later.");
        assertThat(tooltips(cell(attributesGrid, "attribute", attributeRow(view, "username")))).isEmpty();
        assertThat(tooltip(attributesGrid, "attribute", attributeRow(view, "*"))).isNull();

        entitiesGrid(view).select(entityRow(view, ALL_ENTITIES));

        assertThat(tooltips(cell(attributesGrid, "attribute", attributeRow(view, "*"))))
                .containsExactly("Also covers attributes added later.");
    }

    @Test
    void specificTab_notRegisteredGroup_hasInfoIconAfterTitle() {
        saveRole(ROLE_CODE, Set.of(), "specific", UNREGISTERED, "access");
        ResourceRoleModelDetailView view = openSpecificTab(ROLE_CODE);
        TreeGrid<SpecificRow> tree = specificTree(view);

        assertThat(tooltips(cell(tree, "target", specificRow(view, NOT_REGISTERED_GROUP))))
                .containsExactly("The application does not declare this specific permission. It is kept as it is.");
        assertThat(tooltips(cell(tree, "target", specificRow(view, UNREGISTERED)))).isEmpty();
        assertThat(tooltips(cell(tree, "target", specificRow(view, "group:ui")))).isEmpty();
        assertThat(tooltip(tree, "target", specificRow(view, NOT_REGISTERED_GROUP))).isNull();
    }

    @Test
    void specificTab_groupRows_markedForTheme() {
        saveRole(ROLE_CODE, Set.of(), "specific", UNREGISTERED, "access");
        ResourceRoleModelDetailView view = openSpecificTab(ROLE_CODE);
        TreeGrid<SpecificRow> tree = specificTree(view);
        List<SpecificRow> rows = shownTreeItems(tree);

        assertThat(rows).extracting(SpecificRow::isGroup).contains(true, false);
        assertThat(rows).contains(specificRow(view, NOT_REGISTERED_GROUP));
        // The theme sets the title of a group, which has no checkbox, in semibold.
        for (SpecificRow row : rows) {
            assertThat(groupCellPart(tree, "target", row))
                    .as(row.id())
                    .isEqualTo(row.isGroup() ? GROUP_CELL_PART : null);
        }
    }

    @Test
    void specificTab_unregisteredName_listedUnderNotRegistered_andUntickRemovesIt() {
        saveRole(ROLE_CODE, Set.of(), "specific", UNREGISTERED, "access");
        ResourceRoleModelDetailView view = openSpecificTab(ROLE_CODE);
        TreeGrid<SpecificRow> tree = specificTree(view);

        assertThat(specificRows(view)).extracting(SpecificRow::id).contains(NOT_REGISTERED_GROUP, UNREGISTERED);
        assertCheckbox(checkbox(tree, ALLOWED, specificRow(view, UNREGISTERED)), true, true);

        checkbox(tree, ALLOWED, specificRow(view, UNREGISTERED)).setValue(false);

        assertThat(getResourcePoliciesDc(view).getItems()).isEmpty();
        // The row stays until a filter changes, so that the permission can be granted again.
        assertThat(specificRows(view)).extracting(SpecificRow::id).contains(UNREGISTERED);

        Switch assignedOnlySwitch = fragmentComponent(view, SPECIFIC_FRAGMENT, "assignedOnlySwitch");
        assignedOnlySwitch.setValue(true);
        assignedOnlySwitch.setValue(false);

        assertThat(specificRows(view)).extracting(SpecificRow::id)
                .doesNotContain(NOT_REGISTERED_GROUP, UNREGISTERED);
    }

    @Test
    void specificTab_addByName_unregisteredNameAppearsUnderNotRegistered() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openSpecificTab(ROLE_CODE);

        assertThat(specificRows(view)).extracting(SpecificRow::id).doesNotContain(NOT_REGISTERED_GROUP);

        InputDialog dialog = openAddByNameDialog(view);
        TypedTextField<String> nameField = nameField(dialog);

        assertThat(dialog.getParameters())
                .extracting(InputParameter::getId, InputParameter::getLabel)
                .containsExactly(tuple("name", "Name"));
        assertThat(nameField.isRequired()).isTrue();
        assertThat(nameField.getValueChangeMode()).isEqualTo(ValueChangeMode.TIMEOUT);

        // The value comes from the client while the user types, so its spaces are kept until OK.
        setValueFromClient(nameField, "  " + UNREGISTERED + " ");

        assertThat(nameField.getValue()).isEqualTo("  " + UNREGISTERED + " ");

        clickOk(dialog);

        assertThat(getResourcePoliciesDc(view).getItems())
                .extracting(ResourcePolicyModel::getType, ResourcePolicyModel::getResource)
                .containsExactly(tuple("specific", UNREGISTERED));
        assertThat(specificRows(view)).extracting(SpecificRow::id).contains(NOT_REGISTERED_GROUP, UNREGISTERED);
        assertCheckbox(checkbox(specificTree(view), ALLOWED, specificRow(view, UNREGISTERED)), true, true);

        addByName(view, "   ");

        assertThat(getResourcePoliciesDc(view).getItems()).hasSize(1);
    }

    @Test
    void specificTab_notRegisteredNames_areSorted() {
        saveRole(ROLE_CODE, Set.of(),
                "specific", "custom.second", "access",
                "specific", "custom.third", "access",
                "specific", "custom.first", "access");

        ResourceRoleModelDetailView view = openSpecificTab(ROLE_CODE);

        assertThat(specificRows(view)).extracting(SpecificRow::id)
                .endsWith(NOT_REGISTERED_GROUP, "custom.first", "custom.second", "custom.third");
    }

    @Test
    void specificTab_search_showsMatchingNamesInExpandedGroup() {
        saveRole(ROLE_CODE, Set.of(), "specific", UNREGISTERED, "access");
        ResourceRoleModelDetailView view = openSpecificTab(ROLE_CODE);
        specificTree(view).collapse(specificRow(view, "group:ui"));

        TestPermissionGrids.<TypedTextField<String>>fragmentComponent(view, SPECIFIC_FRAGMENT, "searchField")
                .setValue("LOGINTOUI");

        assertThat(specificRows(view)).extracting(SpecificRow::id).containsExactly("group:ui", LOGIN_TO_UI);
        assertThat(specificTree(view).isExpanded(specificRow(view, "group:ui"))).isTrue();
    }

    @Test
    void specificTab_filterChange_keepsCollapsedGroup() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openSpecificTab(ROLE_CODE);
        TreeGrid<SpecificRow> tree = specificTree(view);
        SpecificRow uiGroup = specificRow(view, "group:ui");

        assertThat(tree.isExpanded(uiGroup)).isTrue();

        tree.collapse(uiGroup);
        TestPermissionGrids.<Switch>fragmentComponent(view, SPECIFIC_FRAGMENT, "assignedOnlySwitch").setValue(true);

        assertThat(tree.isExpanded(uiGroup)).isFalse();
    }

    @Test
    void specificTab_assignedOnly_ignoresInheritedWildcard() {
        saveRole(BASE_ROLE_CODE, Set.of(),
                "specific", "*", "access",
                "specific", LOGIN_TO_UI, "access");
        saveRole(ROLE_CODE, Set.of(BASE_ROLE_CODE));
        ResourceRoleModelDetailView view = openSpecificTab(ROLE_CODE);

        TestPermissionGrids.<Switch>fragmentComponent(view, SPECIFIC_FRAGMENT, "assignedOnlySwitch").setValue(true);

        assertThat(specificRows(view)).extracting(SpecificRow::id).containsExactly("group:ui", LOGIN_TO_UI);
    }

    @Test
    void specificTab_codeRole_addByNameDisabled_noChanges() {
        ResourceRoleModelDetailView view = openSpecificTab(TestCatalogRole.CODE);
        CollectionContainer<ResourcePolicyModel> resourcePoliciesDc = getResourcePoliciesDc(view);
        List<ResourcePolicyModel> policies = new ArrayList<>(resourcePoliciesDc.getItems());
        TreeGrid<SpecificRow> tree = specificTree(view);
        Button addByNameButton = fragmentComponent(view, SPECIFIC_FRAGMENT, "addByNameButton");
        Switch assignedOnlySwitch = fragmentComponent(view, SPECIFIC_FRAGMENT, "assignedOnlySwitch");
        Checkbox allSpecific = fragmentComponent(view, SPECIFIC_FRAGMENT, "allSpecificCheckbox");

        assertShownDisabled(addByNameButton);
        assertThat(assignedOnlySwitch.getValue()).isTrue();
        assertThat(specificRows(view)).extracting(SpecificRow::id).contains(LOGIN_TO_UI)
                .doesNotContain("ui.showExceptionDetails");
        assertCheckbox(checkbox(tree, ALLOWED, specificRow(view, LOGIN_TO_UI)), true, false);
        assertCheckbox(allSpecific, false, false);

        assignedOnlySwitch.setValue(false);

        for (SpecificRow row : shownTreeItems(tree)) {
            if (cell(tree, ALLOWED, row) instanceof Checkbox checkbox) {
                toggle(checkbox);
            }
        }
        toggle(allSpecific);
        addByNameButton.click();

        assertThat(UiTestUtils.getOpenedViewDialogs()).isEmpty();
        assertThat(resourcePoliciesDc.getItems()).containsExactlyElementsOf(policies);
        assertThat(ViewControllerUtils.getViewData(view).getDataContext().hasChanges()).isFalse();
    }

    @Test
    void otherTab_customTypeDeny_listedWithDescription_andSavedUnchanged() {
        ResourceRoleEntity role = saveRole(ROLE_CODE, Set.of());
        ResourcePolicyEntity stored = savePolicy(role, CUSTOM_TYPE, "X", ResourcePolicy.DEFAULT_ACTION,
                ResourcePolicyEffect.DENY);
        ResourceRoleModelDetailView view = openOtherTab(ROLE_CODE);
        Grid<ResourcePolicyModel> grid = otherPoliciesGrid(view);
        Grid.Column<ResourcePolicyModel> descriptionColumn = grid.getColumnByKey(DESCRIPTION);

        assertTab(UiTestUtils.<Tab>getComponent(view, "otherTab"), "Other", 1);
        assertThat(descriptionColumn.getHeaderText()).isEqualTo("Description");
        assertThat(descriptionColumn.getFlexGrow()).isEqualTo(2);
        assertThat(shownItems(grid))
                .extracting(ResourcePolicyModel::getType, ResourcePolicyModel::getResource,
                        ResourcePolicyModel::getAction, ResourcePolicyModel::getEffect,
                        policy -> description(grid, policy))
                .containsExactly(tuple(CUSTOM_TYPE, "X", "access", "deny", "No category for this type"));
        // The cell cuts a long description, and its popover shows it in full.
        Component cell = cell(grid, DESCRIPTION, otherPolicy(view, CUSTOM_TYPE));
        assertThat(cell.getElement().getClassList()).contains("jmix-popover-renderer-button");
        assertThat(rendererPopoverMarkdown(cell)).isEqualTo("No category for this type");

        // Saves the role with a change elsewhere, so that its policies are saved too.
        UiTestUtils.<TypedTextField<String>>getComponent(view, "nameField").setValue("Changed");
        view.save();

        assertThat(dataManager.load(ResourcePolicyEntity.class).all().list())
                .extracting(ResourcePolicyEntity::getId, ResourcePolicyEntity::getType,
                        ResourcePolicyEntity::getResource, ResourcePolicyEntity::getAction,
                        ResourcePolicyEntity::getEffect)
                .containsExactly(tuple(stored.getId(), CUSTOM_TYPE, "X", "access", "deny"));
    }

    @Test
    void otherTab_codeRoleWithoutOtherPolicies_tabEnabled_actionsDisabled() {
        ResourceRoleModelDetailView view = openOtherTab(TestCatalogRole.CODE);
        Tab otherTab = UiTestUtils.getComponent(view, "otherTab");
        DataGrid<ResourcePolicyModel> grid = fragmentComponent(view, OTHER_FRAGMENT, "otherPoliciesGrid");
        Button createButton = fragmentComponent(view, OTHER_FRAGMENT, "createButton");
        Button editButton = fragmentComponent(view, OTHER_FRAGMENT, "editButton");
        Button removeButton = fragmentComponent(view, OTHER_FRAGMENT, "removeButton");

        assertThat(otherTab.isEnabled()).isTrue();
        assertTab(otherTab, "Other", 0);
        assertThat(shownItems(grid)).isEmpty();
        assertShownDisabled(createButton);
        assertShownDisabled(editButton);
        assertShownDisabled(removeButton);
    }

    @Test
    void otherTab_codeRoleWithOtherPolicies_actionsDisabled() {
        ResourceRoleModelDetailView view = openOtherTab(TestOutdatedRole.CODE);
        CollectionContainer<ResourcePolicyModel> resourcePoliciesDc = getResourcePoliciesDc(view);
        List<ResourcePolicyModel> policies = new ArrayList<>(resourcePoliciesDc.getItems());
        Tab otherTab = UiTestUtils.getComponent(view, "otherTab");
        DataGrid<ResourcePolicyModel> grid = fragmentComponent(view, OTHER_FRAGMENT, "otherPoliciesGrid");
        Button createButton = fragmentComponent(view, OTHER_FRAGMENT, "createButton");
        DropdownButton createMenuButton = fragmentComponent(view, OTHER_FRAGMENT, "createMenuButton");
        Button editButton = fragmentComponent(view, OTHER_FRAGMENT, "editButton");
        Button removeButton = fragmentComponent(view, OTHER_FRAGMENT, "removeButton");

        assertThat(otherTab.isEnabled()).isTrue();
        assertTab(otherTab, "Other", 2);
        assertThat(shownItems(grid))
                .extracting(ResourcePolicyModel::getResource, policy -> description(grid, policy))
                .containsExactlyInAnyOrder(
                        tuple(TestOutdatedRole.MISSING_VIEW, "Not found: " + TestOutdatedRole.MISSING_VIEW),
                        tuple(TestOutdatedRole.MENU_GROUP, "Menu groups need no permission"));
        assertThat(rendererPopoverMarkdown(cell(grid, DESCRIPTION, otherPolicy(view, ResourcePolicyType.SCREEN))))
                .isEqualTo("Not found\\: **test\\_Gone\\.list**");
        grid.select(shownItems(grid).get(0));
        assertShownDisabled(createButton);
        assertShownDisabled(editButton);
        assertShownDisabled(removeButton);
        // The context menu keeps its place too, with its items disabled.
        assertThat(grid.getContextMenu().isVisible()).isTrue();
        assertThat(grid.getContextMenu().getItems()).hasSize(2).noneMatch(GridMenuItem::isEnabled)
                .allMatch(GridMenuItem::isVisible);

        // A disabled control can still be triggered on the server, so its handler must change nothing.
        createButton.click();
        for (DropdownButtonItem item : createMenuButton.getItems()) {
            ((ActionItem) item).getAction().perform(new Action.Context(createMenuButton));
        }
        grid.select(shownItems(grid).get(0));
        editButton.click();
        for (ResourcePolicyModel policy : shownItems(grid)) {
            grid.select(policy);
        }
        removeButton.click();

        assertThat(UiTestUtils.getOpenedViewDialogs()).isEmpty();
        assertThat(UiTestUtils.getOpenedDialogs()).isEmpty();
        assertThat(resourcePoliciesDc.getItems()).containsExactlyElementsOf(policies);
        assertThat(ViewControllerUtils.getViewData(view).getDataContext().hasChanges()).isFalse();
    }

    @Test
    void otherTab_grid_sortsByColumnsExceptDescription() {
        saveRole(ROLE_CODE, Set.of(), CUSTOM_TYPE, "B", "access", CUSTOM_TYPE, "C", "access",
                CUSTOM_TYPE, "A", "access");
        ResourceRoleModelDetailView view = openOtherTab(ROLE_CODE);
        DataGrid<ResourcePolicyModel> grid = (DataGrid<ResourcePolicyModel>) otherPoliciesGrid(view);

        assertThat(grid.getColumns())
                .filteredOn(Grid.Column::isSortable)
                .extracting(Grid.Column::getKey)
                .containsExactly("type", "resource", "action", "effect");

        sort(grid, "resource", SortDirection.DESCENDING);

        assertThat(shownItems(grid)).extracting(ResourcePolicyModel::getResource).containsExactly("C", "B", "A");
        assertThat(view.hasUnsavedChanges()).isFalse();

        // A change of the policies lists them again, in the order the user has chosen.
        createGenericPolicy(view, CUSTOM_TYPE, "BB");

        assertThat(shownItems(grid)).extracting(ResourcePolicyModel::getResource)
                .containsExactly("C", "BB", "B", "A");
    }

    @Test
    void otherTab_editNeedsOneSelectedPolicy_removeNeedsAny() {
        saveRole(ROLE_CODE, Set.of(), CUSTOM_TYPE, "A", "access", CUSTOM_TYPE, "B", "access");
        ResourceRoleModelDetailView view = openOtherTab(ROLE_CODE);
        DataGrid<ResourcePolicyModel> grid = (DataGrid<ResourcePolicyModel>) otherPoliciesGrid(view);
        List<ResourcePolicyModel> policies = shownItems(grid);

        assertThat(getEnabledActionIds(grid)).isEmpty();

        grid.select(policies.get(0));

        assertThat(getEnabledActionIds(grid)).containsExactly("edit", "remove");

        grid.select(policies.get(1));

        assertThat(getEnabledActionIds(grid)).containsExactly("remove");
    }

    @Test
    void otherTab_remove_removesPolicy() {
        ResourceRoleEntity role = saveRole(ROLE_CODE, Set.of(), "screen", TestOutdatedRole.MISSING_VIEW, "access");
        savePolicy(role, CUSTOM_TYPE, "X", ResourcePolicy.DEFAULT_ACTION, ResourcePolicyEffect.DENY);
        ResourceRoleModelDetailView view = openOtherTab(ROLE_CODE);
        Tab otherTab = UiTestUtils.getComponent(view, "otherTab");
        Grid<ResourcePolicyModel> grid = otherPoliciesGrid(view);

        assertTab(otherTab, "Other", 2);

        Button removeButton = fragmentComponent(view, OTHER_FRAGMENT, "removeButton");
        assertThat(removeButton.hasThemeName("error")).isTrue();

        grid.select(otherPolicy(view, CUSTOM_TYPE));
        removeButton.click();

        // The framework's remove confirmation asks first.
        DialogInfo confirmation = UiTestUtils.getLastOpenedDialog();
        assertThat(confirmation).isNotNull();
        assertThat(((HasText) confirmation.getContent()).getText())
                .isEqualTo("Are you sure you want to delete selected elements?");
        assertThat(shownItems(grid)).hasSize(2);

        confirmation.getButtons().stream()
                .filter(button -> "Yes".equals(button.getText()))
                .findFirst()
                .orElseThrow()
                .click();

        assertThat(shownItems(grid)).extracting(ResourcePolicyModel::getType).containsExactly("screen");
        assertTab(otherTab, "Other", 1);
        assertThat(getResourcePoliciesDc(view).getItems()).extracting(ResourcePolicyModel::getType)
                .containsExactly("screen");

        view.save();

        assertThat(resourceRoleRepository.findRoleByCode(ROLE_CODE).getResourcePolicies())
                .extracting(ResourcePolicy::getType, ResourcePolicy::getResource)
                .containsExactly(tuple("screen", TestOutdatedRole.MISSING_VIEW));
    }

    @Test
    void otherTab_createGenericPolicy_addsPolicy() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openOtherTab(ROLE_CODE);
        Tab otherTab = UiTestUtils.getComponent(view, "otherTab");
        Button createButton = fragmentComponent(view, OTHER_FRAGMENT, "createButton");

        assertThat(otherTab.isEnabled()).isTrue();
        assertTab(otherTab, "Other", 0);
        // With no policy type provider to offer, Create is a plain button that opens the generic policy.
        assertThat(createButton.isVisible()).isTrue();
        assertThat(createButton.isEnabled()).isTrue();
        assertThat(TestPermissionGrids.<DropdownButton>fragmentComponent(view, OTHER_FRAGMENT, "createMenuButton")
                .isVisible()).isFalse();

        createButton.click();
        ResourcePolicyModelDetailView dialog = UiTestUtils.getLastOpenedViewDialog();

        assertThat(UiTestUtils.<TypedTextField<String>>getComponent(dialog, "actionField").getValue())
                .isEqualTo("access");
        JmixComboBox<String> effectField = UiTestUtils.getComponent(dialog, "effectField");
        assertThat(effectField.getValue()).isEqualTo("allow");
        assertThat(effectField.getListDataView().getItems()).containsExactly("allow", "deny");
        assertThat(effectField.getListDataView().getItems().map(effectField.getItemLabelGenerator()))
                .containsExactly("Allow", "Deny");

        UiTestUtils.<TypedTextField<String>>getComponent(dialog, "typeField").setValue(CUSTOM_TYPE);
        UiTestUtils.<TypedTextField<String>>getComponent(dialog, "resourceField").setValue("X");
        UiTestUtils.<Button>getComponent(dialog, "saveAndCloseBtn").click();

        assertThat(shownItems(otherPoliciesGrid(view)))
                .extracting(ResourcePolicyModel::getType, ResourcePolicyModel::getResource)
                .containsExactly(tuple(CUSTOM_TYPE, "X"));
        assertTab(otherTab, "Other", 1);

        view.save();

        assertThat(resourceRoleRepository.findRoleByCode(ROLE_CODE).getResourcePolicies())
                .extracting(ResourcePolicy::getType, ResourcePolicy::getResource, ResourcePolicy::getAction,
                        ResourcePolicy::getEffect)
                .containsExactly(tuple(CUSTOM_TYPE, "X", "access", "allow"));
    }

    @Test
    void otherTab_createGenericPolicyWithoutEffect_failsInDialog() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openOtherTab(ROLE_CODE);

        TestPermissionGrids.<Button>fragmentComponent(view, OTHER_FRAGMENT, "createButton").click();
        ResourcePolicyModelDetailView dialog = UiTestUtils.getLastOpenedViewDialog();
        UiTestUtils.<TypedTextField<String>>getComponent(dialog, "typeField").setValue(CUSTOM_TYPE);
        UiTestUtils.<TypedTextField<String>>getComponent(dialog, "resourceField").setValue("X");
        UiTestUtils.<HasValue<?, String>>getComponent(dialog, "effectField").clear();
        UiTestUtils.<Button>getComponent(dialog, "saveAndCloseBtn").click();

        assertThat(UiTestUtils.getOpenedViewDialogs()).hasSize(1);
        assertThat(getResourcePoliciesDc(view).getItems()).isEmpty();
    }

    @Test
    void otherTab_createGenericPolicyLongerThanColumns_failsInDialog() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openOtherTab(ROLE_CODE);

        TestPermissionGrids.<Button>fragmentComponent(view, OTHER_FRAGMENT, "createButton").click();
        ResourcePolicyModelDetailView dialog = UiTestUtils.getLastOpenedViewDialog();
        TypedTextField<String> typeField = UiTestUtils.getComponent(dialog, "typeField");
        TypedTextField<String> resourceField = UiTestUtils.getComponent(dialog, "resourceField");
        TypedTextField<String> actionField = UiTestUtils.getComponent(dialog, "actionField");
        typeField.setValue("t".repeat(256));
        resourceField.setValue("r".repeat(1001));
        actionField.setValue("a".repeat(256));
        UiTestUtils.<Button>getComponent(dialog, "saveAndCloseBtn").click();

        assertThat(List.of(typeField, resourceField, actionField)).allMatch(TypedTextField::isInvalid);
        assertThat(getResourcePoliciesDc(view).getItems()).isEmpty();
    }

    @Test
    void otherTab_editPolicyWithUnknownEffect_showsAndKeepsIt() {
        savePolicy(saveRole(ROLE_CODE, Set.of()), CUSTOM_TYPE, "X", ResourcePolicy.DEFAULT_ACTION, "maybe");
        ResourceRoleModelDetailView view = openOtherTab(ROLE_CODE);
        Grid<ResourcePolicyModel> grid = otherPoliciesGrid(view);

        grid.select(otherPolicy(view, CUSTOM_TYPE));
        TestPermissionGrids.<Button>fragmentComponent(view, OTHER_FRAGMENT, "editButton").click();
        ResourcePolicyModelDetailView dialog = UiTestUtils.getLastOpenedViewDialog();
        JmixComboBox<String> effectField = UiTestUtils.getComponent(dialog, "effectField");

        assertThat(effectField.getItemLabelGenerator().apply(effectField.getValue())).isEqualTo("maybe");

        UiTestUtils.<TypedTextField<String>>getComponent(dialog, "resourceField").setValue("Y");
        UiTestUtils.<Button>getComponent(dialog, "saveAndCloseBtn").click();

        assertThat(shownItems(grid))
                .extracting(ResourcePolicyModel::getResource, ResourcePolicyModel::getEffect)
                .containsExactly(tuple("Y", "maybe"));
    }

    @Test
    void otherTab_createGenericViewPolicy_takesGroupOfResolver() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openOtherTab(ROLE_CODE);

        createGenericPolicy(view, "screen", USER_LIST);

        assertThat(getResourcePoliciesDc(view).getItems())
                .extracting(ResourcePolicyModel::getType, ResourcePolicyModel::getResource,
                        ResourcePolicyModel::getPolicyGroup)
                .containsExactly(tuple("screen", USER_LIST, USER));
    }

    @Test
    void otherTab_createGenericDuplicate_noChanges() {
        saveRole(ROLE_CODE, Set.of(), "screen", ROLES_LIST, "access");
        ResourceRoleModelDetailView view = openOtherTab(ROLE_CODE);
        DataContext dataContext = ViewControllerUtils.getViewData(view).getDataContext();

        createGenericPolicy(view, "screen", ROLES_LIST);

        assertThat(getResourcePoliciesDc(view).getItems()).hasSize(1);
        assertThat(dataContext.hasChanges()).isFalse();
    }

    @Test
    void permissionTabs_roleNotFound_actionsThatNeedRoleDisabled() {
        ResourceRoleModelDetailView view = openOtherTab("missing-role");

        assertShownDisabled(TestPermissionGrids.<Button>fragmentComponent(view, OTHER_FRAGMENT, "createButton"));

        selectTab(view, "specificTab");

        assertShownDisabled(TestPermissionGrids.<Button>fragmentComponent(view, SPECIFIC_FRAGMENT,
                "addByNameButton"));
    }

    @Test
    void otherTab_changeOnAnotherTab_keepsShownCellsAndSelection() {
        saveRole(ROLE_CODE, Set.of(), CUSTOM_TYPE, "A", "access", CUSTOM_TYPE, "B", "access");
        ResourceRoleModelDetailView view = openOtherTab(ROLE_CODE);
        Grid<ResourcePolicyModel> grid = otherPoliciesGrid(view);
        ResourcePolicyModel selected = shownItems(grid).get(1);
        grid.select(selected);
        List<Component> cells = shownCells(grid, DESCRIPTION);

        assertThat(cells).hasSize(2);

        // Creating the cells anew would send the whole grid to the browser on every tick.
        checkbox(entitiesGrid(view), "create", entityRow(view, USER)).setValue(true);

        assertThat(shownCells(grid, DESCRIPTION)).isEqualTo(cells);
        assertThat(grid.getSelectedItems()).containsExactly(selected);
    }

    @Test
    void otherTab_tickReplacesPolicyWithUnknownAction_policyLeaves() {
        saveRole(ROLE_CODE, Set.of(), CUSTOM_TYPE, "A", "access", "entityAttribute", USER + ".username", "foo");
        ResourceRoleModelDetailView view = openOtherTab(ROLE_CODE);
        Grid<ResourcePolicyModel> grid = otherPoliciesGrid(view);

        assertThat(shownCells(grid, DESCRIPTION)).hasSize(2);

        // The access to an attribute is set by one policy, so the tick removes the other ones of the attribute.
        entitiesGrid(view).select(entityRow(view, USER));
        checkbox(attributesGrid(view), "modify", attributeRow(view, "username")).setValue(true);

        assertThat(shownItems(grid)).extracting(ResourcePolicyModel::getResource).containsExactly("A");
        assertThat(shownCells(grid, DESCRIPTION)).hasSize(1);
        assertTab(UiTestUtils.<Tab>getComponent(view, "otherTab"), "Other", 1);
    }

    @Test
    void otherTab_editInPlace_movesRowToItsPlaceInSortOrder() {
        saveRole(ROLE_CODE, Set.of(), CUSTOM_TYPE, "A", "access", CUSTOM_TYPE, "B", "access");
        ResourceRoleModelDetailView view = openOtherTab(ROLE_CODE);
        DataGrid<ResourcePolicyModel> grid = (DataGrid<ResourcePolicyModel>) otherPoliciesGrid(view);
        sort(grid, "resource", SortDirection.ASCENDING);

        grid.select(shownItems(grid).get(0));
        TestPermissionGrids.<Button>fragmentComponent(view, OTHER_FRAGMENT, "editButton").click();
        ResourcePolicyModelDetailView dialog = UiTestUtils.getLastOpenedViewDialog();
        UiTestUtils.<TypedTextField<String>>getComponent(dialog, "resourceField").setValue("C");
        UiTestUtils.<Button>getComponent(dialog, "saveAndCloseBtn").click();

        assertThat(shownItems(grid)).extracting(ResourcePolicyModel::getResource).containsExactly("B", "C");
    }

    @Test
    void otherTab_editInPlace_movesPolicyToItsTab() {
        saveRole(ROLE_CODE, Set.of(), "screen", TestOutdatedRole.MISSING_VIEW, "access");
        ResourceRoleModelDetailView view = openOtherTab(ROLE_CODE);
        Grid<ResourcePolicyModel> grid = otherPoliciesGrid(view);

        grid.select(otherPolicy(view, "screen"));
        TestPermissionGrids.<Button>fragmentComponent(view, OTHER_FRAGMENT, "editButton").click();
        ResourcePolicyModelDetailView dialog = UiTestUtils.getLastOpenedViewDialog();
        UiTestUtils.<TypedTextField<String>>getComponent(dialog, "resourceField").setValue(ROLES_LIST);
        UiTestUtils.<Button>getComponent(dialog, "saveAndCloseBtn").click();

        assertThat(shownItems(grid)).isEmpty();
        assertTab(UiTestUtils.<Tab>getComponent(view, "otherTab"), "Other", 0);
        assertTab(UiTestUtils.<Tab>getComponent(view, "viewsTab"), "Views and menu", 1);
    }

    @Test
    void otherTab_editChangesType_replacesPolicyAndMovesItToItsTab() {
        ResourceRoleEntity role = saveRole(ROLE_CODE, Set.of());
        ResourcePolicyEntity stored = savePolicy(role, CUSTOM_TYPE, ROLES_LIST, ResourcePolicy.DEFAULT_ACTION,
                ResourcePolicyEffect.ALLOW);
        ResourceRoleModelDetailView view = openOtherTab(ROLE_CODE);
        Grid<ResourcePolicyModel> grid = otherPoliciesGrid(view);

        grid.select(otherPolicy(view, CUSTOM_TYPE));
        TestPermissionGrids.<Button>fragmentComponent(view, OTHER_FRAGMENT, "editButton").click();
        ResourcePolicyModelDetailView dialog = UiTestUtils.getLastOpenedViewDialog();
        UiTestUtils.<TypedTextField<String>>getComponent(dialog, "typeField").setValue("screen");
        UiTestUtils.<Button>getComponent(dialog, "saveAndCloseBtn").click();

        assertThat(shownItems(grid)).isEmpty();
        assertTab(UiTestUtils.<Tab>getComponent(view, "otherTab"), "Other", 0);
        assertTab(UiTestUtils.<Tab>getComponent(view, "viewsTab"), "Views and menu", 1);
        // A role stored in the database does not save a change of the type of a stored policy, so the policy is
        // replaced with a new one.
        assertThat(getResourcePoliciesDc(view).getItems())
                .extracting(ResourcePolicyModel::getType, ResourcePolicyModel::getResource)
                .containsExactly(tuple("screen", ROLES_LIST));
        assertThat(getResourcePoliciesDc(view).getItems().get(0).getId()).isNotEqualTo(stored.getId());

        view.save();

        assertThat(resourceRoleRepository.findRoleByCode(ROLE_CODE).getResourcePolicies())
                .extracting(ResourcePolicy::getType, ResourcePolicy::getResource, ResourcePolicy::getAction)
                .containsExactly(tuple("screen", ROLES_LIST, "access"));
    }

    /**
     * Creates a generic policy through the Create button of the Other tab, with its default action and effect.
     */
    void createGenericPolicy(ResourceRoleModelDetailView view, String type, String resource) {
        TestPermissionGrids.<Button>fragmentComponent(view, OTHER_FRAGMENT, "createButton").click();
        ResourcePolicyModelDetailView dialog = UiTestUtils.getLastOpenedViewDialog();
        UiTestUtils.<TypedTextField<String>>getComponent(dialog, "typeField").setValue(type);
        UiTestUtils.<TypedTextField<String>>getComponent(dialog, "resourceField").setValue(resource);
        UiTestUtils.<Button>getComponent(dialog, "saveAndCloseBtn").click();
    }

    ResourceRoleModelDetailView openOtherTab(String roleCode) {
        return openView(roleCode, "otherTab");
    }

    Grid<ResourcePolicyModel> otherPoliciesGrid(ResourceRoleModelDetailView view) {
        return fragmentComponent(view, OTHER_FRAGMENT, "otherPoliciesGrid");
    }

    ResourcePolicyModel otherPolicy(ResourceRoleModelDetailView view, String type) {
        return shownItems(otherPoliciesGrid(view)).stream()
                .filter(policy -> type.equals(policy.getType()))
                .findFirst()
                .orElseThrow();
    }

    List<String> getEnabledActionIds(DataGrid<?> grid) {
        return grid.getActions().stream()
                .filter(Action::isEnabled)
                .map(Action::getId)
                .toList();
    }

    String description(Grid<ResourcePolicyModel> grid, ResourcePolicyModel policy) {
        return cell(grid, DESCRIPTION, policy).getElement().getText();
    }

    void addByName(ResourceRoleModelDetailView view, String name) {
        InputDialog dialog = openAddByNameDialog(view);
        nameField(dialog).setValue(name);
        clickOk(dialog);
    }

    InputDialog openAddByNameDialog(ResourceRoleModelDetailView view) {
        TestPermissionGrids.<Button>fragmentComponent(view, SPECIFIC_FRAGMENT, "addByNameButton").click();
        return Objects.requireNonNull(UiTestUtils.getLastOpenedViewDialog());
    }

    @SuppressWarnings("unchecked")
    TypedTextField<String> nameField(InputDialog dialog) {
        return (TypedTextField<String>) valueFields(dialog.getFormLayout()).get(0);
    }

    void clickOk(InputDialog dialog) {
        ViewControllerUtils.getViewActions(dialog).getActions().stream()
                .filter(action -> action instanceof DialogAction dialogAction
                        && dialogAction.getType() == DialogAction.Type.OK)
                .findFirst()
                .orElseThrow()
                .perform(new Action.Context(dialog));
    }

    void setValueFromClient(Component field, String value) {
        try {
            field.getElement().getNode().getFeature(ElementPropertyMap.class)
                    .deferredUpdateFromClient("value", value)
                    .run();
        } catch (PropertyChangeDeniedException e) {
            throw new IllegalStateException(e);
        }
    }

    List<Component> valueFields(Component component) {
        List<Component> fields = new ArrayList<>();
        component.getChildren().forEach(child -> {
            if (child instanceof HasValue<?, ?>) {
                fields.add(child);
            } else {
                fields.addAll(valueFields(child));
            }
        });
        return fields;
    }

    ResourceRoleModelDetailView openSpecificTab(String roleCode) {
        return openView(roleCode, "specificTab");
    }

    TreeGrid<SpecificRow> specificTree(ResourceRoleModelDetailView view) {
        return fragmentComponent(view, SPECIFIC_FRAGMENT, "specificTree");
    }

    List<SpecificRow> specificRows(ResourceRoleModelDetailView view) {
        return shownTreeItems(specificTree(view));
    }

    SpecificRow specificRow(ResourceRoleModelDetailView view, String id) {
        return specificRows(view).stream()
                .filter(row -> id.equals(row.id()))
                .findFirst()
                .orElseThrow();
    }

    /**
     * Asserts that a tick in the row creates no cell of another column anew.
     */
    void assertTickKeepsCells(Grid<?> grid, String cellColumnKey, String checkboxColumnKey, Object item) {
        List<Component> cells = shownCells(grid, cellColumnKey);
        assertThat(cells).isNotEmpty();

        shownCheckbox(grid, checkboxColumnKey, item).setValue(true);

        assertThat(shownCells(grid, cellColumnKey)).isEqualTo(cells);
    }

    void selectTab(ResourceRoleModelDetailView view, String tabId) {
        JmixTabSheet tabSheet = UiTestUtils.getComponent(view, "tabSheet");
        tabSheet.setSelectedTab(UiTestUtils.getComponent(view, tabId));
    }

    List<Checkbox> shownCheckboxes(Grid<?> grid, List<String> columnKeys, Object item) {
        return columnKeys.stream()
                .map(columnKey -> shownCheckbox(grid, columnKey, item))
                .toList();
    }

    List<String> shownBadgeTexts(TreeGrid<ViewTargetNode> tree) {
        return shownCells(tree, TARGET).stream()
                .flatMap(cell -> badgeTexts(cell).stream())
                .toList();
    }

    /**
     * Adds a policy to the role, as the dialog of the Other tab does.
     */
    void addPolicyModel(ResourceRoleModelDetailView view, String type, String resource, String action) {
        getResourcePoliciesDc(view).getMutableItems().add(createPolicyModel(type, resource, action));
    }

    ResourcePolicyModel createPolicyModel(String type, String resource, String action) {
        ResourcePolicyModel policy = metadata.create(ResourcePolicyModel.class);
        policy.setType(type);
        policy.setResource(resource);
        policy.setAction(action);
        policy.setEffect(ResourcePolicyEffect.ALLOW);
        return policy;
    }

    /**
     * What the user may not do stays in its place and is disabled, so that the layout does not depend on the rights.
     */
    <C extends Component & HasEnabled> void assertShownDisabled(C component) {
        assertThat(component.isVisible()).isTrue();
        assertThat(component.isEnabled()).isFalse();
    }

    void assertCheckbox(Checkbox checkbox, boolean checked, boolean enabled) {
        assertThat(checkbox.getValue()).as("checked").isEqualTo(checked);
        assertThat(checkbox.isEnabled()).as("enabled").isEqualTo(enabled);
    }

    void toggle(Checkbox checkbox) {
        checkbox.setValue(!checkbox.getValue());
    }

    /**
     * Saves a database role named after its code.
     *
     * @param policies the type, resource and action of each {@code ALLOW} policy of the role, in a row
     */
    ResourceRoleEntity saveRole(String code, Set<String> childRoles, String... policies) {
        ResourceRoleEntity role = dataManager.create(ResourceRoleEntity.class);
        role.setCode(code);
        role.setName(code);
        // The detail view requires a scope to save the role.
        role.setScopes(Set.of(SecurityScope.UI));
        role.setChildRoles(childRoles);
        ResourceRoleEntity savedRole = dataManager.save(role);

        for (int i = 0; i < policies.length; i += 3) {
            savePolicy(savedRole, policies[i], policies[i + 1], policies[i + 2], ResourcePolicyEffect.ALLOW);
        }
        resourceRoleRepository.invalidateCache();
        return savedRole;
    }

    void renameRole(ResourceRoleEntity role, String name) {
        role.setName(name);
        dataManager.save(role);
        resourceRoleRepository.invalidateCache();
    }

    /**
     * Opens the popover of the Attributes cell of the entity and returns its Markdown.
     */
    String openAttributesPopover(ResourceRoleModelDetailView view, String entityName) {
        Component cell = cell(entitiesGrid(view), "attributes", entityRow(view, entityName));
        Popover popover = popover(cell);
        assertThat(popover).isNotNull();
        popover.setOpened(true);
        return popoverMarkdown(popover);
    }

    String popoverMarkdown(Popover popover) {
        List<Component> content = popover.getChildren().toList();
        assertThat(content).hasSize(1).first().isInstanceOf(Markdown.class);
        assertThat(content.get(0).getElement().getClassList()).contains("jmix-popover-renderer-content");
        return ((Markdown) content.get(0)).getContent();
    }

    /**
     * Returns how the popover of the Attributes column lists an attribute of the user entity.
     */
    String attributeItem(String attribute) {
        String title = messageTools.getPropertyCaption(metadata.getClass(USER), attribute);
        return title.equals(attribute) ? "`" + attribute + "`" : toMarkdown(title) + " \\(`" + attribute + "`\\)";
    }

    ResourcePolicyEntity savePolicy(ResourceRoleEntity role, String type, String resource, String action,
                                    String effect) {
        ResourcePolicyEntity policy = dataManager.create(ResourcePolicyEntity.class);
        policy.setRole(role);
        policy.setType(type);
        policy.setResource(resource);
        policy.setAction(action);
        policy.setEffect(effect);
        ResourcePolicyEntity savedPolicy = dataManager.save(policy);
        resourceRoleRepository.invalidateCache();
        return savedPolicy;
    }

    ResourceRoleModelDetailView openView(String roleCode) {
        return openView(roleCode, "entitiesTab");
    }

    /**
     * Opens the editor of the role on the tab. The tab sheet disables the content of the other tabs.
     */
    ResourceRoleModelDetailView openView(String roleCode, String tabId) {
        viewNavigationSupport.navigate(ResourceRoleModelDetailView.class, new RouteParameters(
                ResourceRoleModelDetailView.ROUTE_PARAM_NAME, urlParamSerializer.serialize(roleCode)));
        ResourceRoleModelDetailView view = UiTestUtils.getCurrentView();
        JmixTabSheet tabSheet = UiTestUtils.getComponent(view, "tabSheet");
        tabSheet.setSelectedTab(UiTestUtils.getComponent(view, tabId));
        return view;
    }

    ResourceRoleModelDetailView openViewsTab(String roleCode) {
        return openView(roleCode, "viewsTab");
    }

    Grid<EntityRow> entitiesGrid(ResourceRoleModelDetailView view) {
        return fragmentComponent(view, ENTITY_FRAGMENT, "entitiesGrid");
    }

    Grid<AttributeRow> attributesGrid(ResourceRoleModelDetailView view) {
        return fragmentComponent(view, ENTITY_FRAGMENT, "attributesGrid");
    }

    EntityRow entityRow(ResourceRoleModelDetailView view, String name) {
        return shownItems(entitiesGrid(view)).stream()
                .filter(row -> name.equals(row.name()))
                .findFirst()
                .orElseThrow();
    }

    AttributeRow attributeRow(ResourceRoleModelDetailView view, String attribute) {
        return shownItems(attributesGrid(view)).stream()
                .filter(row -> attribute.equals(row.attribute()))
                .findFirst()
                .orElseThrow();
    }

    List<String> shownEntityNames(ResourceRoleModelDetailView view) {
        return shownItems(entitiesGrid(view)).stream()
                .map(EntityRow::name)
                .toList();
    }

    TreeGrid<ViewTargetNode> viewsTree(ResourceRoleModelDetailView view) {
        return fragmentComponent(view, VIEWS_FRAGMENT, "viewsTree");
    }

    ViewTargetNode node(ResourceRoleModelDetailView view, String path) {
        return shownTreeItems(viewsTree(view)).stream()
                .filter(node -> path.equals(node.getPath()))
                .findFirst()
                .orElseThrow();
    }

    List<String> shownPaths(TreeGrid<ViewTargetNode> tree) {
        return shownTreeItems(tree).stream()
                .map(ViewTargetNode::getPath)
                .toList();
    }

    /**
     * Returns the texts of the badges inside the component.
     */
    /**
     * Asserts the label of the tab and the number of its counter badge.
     */
    void assertTab(Tab tab, String label, int count) {
        assertThat(tab.getLabel()).isEqualTo(label);
        assertThat(tabCount(tab)).isEqualTo(count);
    }

    int tabCount(Tab tab) {
        List<Badge> badges = tab.getChildren()
                .filter(Badge.class::isInstance)
                .map(Badge.class::cast)
                .toList();
        assertThat(badges).hasSize(1);
        assertThat(badges.get(0).hasThemeName(BadgeVariant.SMALL.getVariantName())).isTrue();
        return badges.get(0).getNumber();
    }

    List<String> badgeTexts(Component component) {
        if (component instanceof Badge badge) {
            return List.of(badge.getText());
        }
        return component.getChildren()
                .flatMap(child -> badgeTexts(child).stream())
                .toList();
    }

    CollectionContainer<ResourcePolicyModel> getResourcePoliciesDc(ResourceRoleModelDetailView view) {
        return ViewControllerUtils.getViewData(view).getContainer("resourcePoliciesDc");
    }
}
