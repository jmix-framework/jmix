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
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.badge.BadgeVariant;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.data.provider.SortDirection;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.RouteParameters;
import io.jmix.core.Metadata;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.component.grid.DataGridColumn;
import io.jmix.flowui.component.grid.renderer.PopoverRenderer;
import io.jmix.flowui.component.tabsheet.JmixTabSheet;
import io.jmix.flowui.component.textarea.JmixTextArea;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.component.valuepicker.JmixValuePicker;
import io.jmix.flowui.kit.action.Action;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.util.OperationResult;
import io.jmix.flowui.view.StandardDetailView;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.flowui.view.navigation.UrlParamSerializer;
import io.jmix.flowui.view.navigation.ViewNavigationSupport;
import io.jmix.security.impl.role.RoleLocalizedValuesUtils;
import io.jmix.security.model.RowLevelPolicyAction;
import io.jmix.security.model.RowLevelPolicyModel;
import io.jmix.security.model.RowLevelPolicyType;
import io.jmix.security.model.RowLevelRoleModel;
import io.jmix.security.role.RowLevelRoleRepository;
import io.jmix.securitydata.entity.RowLevelPolicyEntity;
import io.jmix.securitydata.entity.RowLevelRoleEntity;
import io.jmix.securityflowui.view.rolelocalization.RoleLocalizedValuesView;
import io.jmix.securityflowui.view.rowlevelpolicy.RowLevelPolicyModelDetailView;
import io.jmix.securityflowui.view.rowlevelrole.RowLevelPolicyScriptRenderer;
import io.jmix.securityflowui.view.rowlevelrole.RowLevelRoleModelDetailView;
import io.jmix.securityflowui.view.rowlevelrole.RowLevelRoleModelListView;
import io.jmix.securityflowui.view.rowlevelrole.RowLevelRoleModelLookupView;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import test_support.SecurityFlowuiTestConfiguration;
import test_support.role.TestArchiveRowLevelRole;
import test_support.role.TestBranchRowLevelRole;
import test_support.role.TestPartnerRowLevelRole;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.assertj.core.api.Assertions.tuple;
import static test_support.TestPermissionGrids.rendererPopoverMarkdown;
import static test_support.TestRoleFieldsTabs.getFieldIdsByTab;
import static test_support.TestRoleFieldsTabs.getSelectedTabId;
import static test_support.TestRoleFieldsTabs.selectTab;
import static test_support.TestRoleGrids.getRoleModel;
import static test_support.TestRoleGrids.getShownBadges;
import static test_support.TestRoleGrids.getShownPopoverText;
import static test_support.TestRoleGrids.getShownText;
import static test_support.TestRoleGrids.getTestRoleCodes;
import static test_support.TestRoleGrids.sort;
import static test_support.TestRoleLocalizedValues.clearValue;
import static test_support.TestRoleLocalizedValues.click;
import static test_support.TestRoleLocalizedValues.editLocalizedValues;
import static test_support.TestRoleLocalizedValues.enterValue;
import static test_support.TestRoleLocalizedValues.getDialogFields;

/**
 * The test roles are German by default and English for the user of the tests. What the fields of the localized values
 * show, the dialog and the stored name of a database role are tested on the resource role detail view, which declares
 * and installs them the same way.
 */
@UiTest(viewBasePackages = {"io.jmix.securityflowui.view", "test_support.view"})
@SpringBootTest(classes = {SecurityFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
public class RowLevelRoleModelDetailViewTest {

    static final String PARENT_ROLE_CODE = "database-parent";
    static final String TRANSLATED_ROLE_CODE = "database-translated";

    @Autowired
    ViewNavigationSupport viewNavigationSupport;
    @Autowired
    UrlParamSerializer urlParamSerializer;
    @Autowired
    UnconstrainedDataManager dataManager;
    @Autowired
    JdbcTemplate jdbcTemplate;
    @Autowired
    RowLevelRoleRepository rowLevelRoleRepository;
    @Autowired
    Metadata metadata;

    @BeforeEach
    void setUp() {
        RowLevelRoleEntity parentRole = dataManager.create(RowLevelRoleEntity.class);
        parentRole.setCode(PARENT_ROLE_CODE);
        parentRole.setName("Übergeordnete Zeilenrolle");
        parentRole.setChildRoles(Set.of(TestArchiveRowLevelRole.CODE, TestBranchRowLevelRole.CODE));

        RowLevelPolicyEntity parentPolicy = dataManager.create(RowLevelPolicyEntity.class);
        parentPolicy.setRole(parentRole);
        parentPolicy.setType(RowLevelPolicyType.JPQL);
        parentPolicy.setAction(RowLevelPolicyAction.READ);
        parentPolicy.setEntityName("test_BaseItem");
        parentPolicy.setWhereClause("{E}.name is not null");

        RowLevelRoleEntity translatedRole = dataManager.create(RowLevelRoleEntity.class);
        translatedRole.setCode(TRANSLATED_ROLE_CODE);
        translatedRole.setName("Archiv");
        translatedRole.setLocalizedNames("en=Archive\nde=Archivrolle");
        translatedRole.setLocalizedDescriptions("en=Sees the archive");

        dataManager.save(parentRole, parentPolicy, translatedRole);
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("delete from SEC_ROW_LEVEL_POLICY");
        jdbcTemplate.update("delete from SEC_ROW_LEVEL_ROLE");
        // The repository caches roles by code and does not see a delete through JDBC.
        rowLevelRoleRepository.invalidateCache();
    }

    @Test
    void fieldsTabSheet_generalHoldsRequiredFields_descriptionHoldsTexts() {
        RowLevelRoleModelDetailView view = openView(TRANSLATED_ROLE_CODE);

        assertThat(getFieldIdsByTab(view)).containsExactly(
                entry("General", List.of("nameField", "codeField")),
                entry("Description", List.of("localizedNamesField", "localizedDescriptionsField", "descriptionField")));
        assertThat(getSelectedTabId(view)).isEqualTo("generalTab");
    }

    @Test
    void pageTitle_roleInCode_namesSource() {
        RowLevelRoleModelDetailView view = openView(TestBranchRowLevelRole.CODE);

        assertThat(view.getPageTitle()).isEqualTo("Row-level role (Annotated class)");
        assertThat(UI.getCurrent().getInternals().getTitle()).isEqualTo("Row-level role (Annotated class)");
        assertThat(UiTestUtils.<TypedTextField<String>>getComponent(view, "nameField").getSuffixComponent())
                .isNull();
    }

    @Test
    void pageTitle_newRole_namesDatabase() {
        RowLevelRoleModelDetailView view = openView(StandardDetailView.NEW_ENTITY_ID);

        assertThat(view.getPageTitle()).isEqualTo("Row-level role (Database)");
    }

    @Test
    void pageTitle_roleNotFound_namesNoSource() {
        RowLevelRoleModelDetailView view = openView("missing-role");

        assertThat(view.getPageTitle()).isEqualTo("Row-level role");
    }

    @Test
    void codeField_isEditableForNewRoleOnly() {
        assertThat(getCodeField(openView(StandardDetailView.NEW_ENTITY_ID)).isReadOnly()).isFalse();
        // The view is left first, since the next role would be opened in the same instance.
        viewNavigationSupport.navigate(RowLevelRoleModelListView.class);
        assertThat(getCodeField(openView(TRANSLATED_ROLE_CODE)).isReadOnly()).isTrue();
    }

    @Test
    void save_nameAndCodeLongerThanColumns_failsOnBothFields() {
        RowLevelRoleModelDetailView view = openView(StandardDetailView.NEW_ENTITY_ID);
        TypedTextField<String> nameField = UiTestUtils.getComponent(view, "nameField");
        TypedTextField<String> codeField = getCodeField(view);
        nameField.setValue("n".repeat(256));
        codeField.setValue("c".repeat(256));

        OperationResult result = view.save();

        assertThat(result.getStatus()).isEqualTo(OperationResult.Status.FAIL);
        assertThat(nameField.isInvalid()).isTrue();
        assertThat(codeField.isInvalid()).isTrue();
    }

    @Test
    void save_blankNameWhileDescriptionTabSelected_selectsGeneralTab() {
        RowLevelRoleModelDetailView view = openView(TRANSLATED_ROLE_CODE);
        selectTab(view, "descriptionTab");
        TypedTextField<String> nameField = UiTestUtils.getComponent(view, "nameField");
        nameField.setValue("");

        OperationResult result = view.save();

        assertThat(result.getStatus()).isEqualTo(OperationResult.Status.FAIL);
        assertThat(getSelectedTabId(view)).isEqualTo("generalTab");
    }

    @Test
    void childRolesTable_showsAndSortsByTranslatedName() {
        RowLevelRoleEntity role = dataManager.create(RowLevelRoleEntity.class);
        role.setCode("database-three-base-roles");
        role.setName("Drei Basisrollen");
        role.setChildRoles(Set.of(
                TestArchiveRowLevelRole.CODE, TestBranchRowLevelRole.CODE, TestPartnerRowLevelRole.CODE));
        dataManager.save(role);

        RowLevelRoleModelDetailView view = openView("database-three-base-roles");
        DataGrid<RowLevelRoleModel> childRolesTable = getChildRolesTable(view);
        RowLevelRoleModel branch = getRoleModel(getChildRolesDc(view).getItems(), TestBranchRowLevelRole.CODE);

        assertThat(getShownText(childRolesTable, "name", branch)).isEqualTo("Branch records");
        assertThat(getTestRoleCodes(getChildRolesDc(view).getItems()))
                .containsExactly(TestArchiveRowLevelRole.CODE, TestPartnerRowLevelRole.CODE,
                        TestBranchRowLevelRole.CODE);

        sort(childRolesTable, "name", SortDirection.DESCENDING);

        assertThat(getTestRoleCodes(getChildRolesDc(view).getItems()))
                .containsExactly(TestBranchRowLevelRole.CODE, TestPartnerRowLevelRole.CODE,
                        TestArchiveRowLevelRole.CODE);
        assertThat(view.hasUnsavedChanges()).isFalse();
    }

    @Test
    void childRolesTable_showsSourceAsBadge() {
        RowLevelRoleModelDetailView view = openView(PARENT_ROLE_CODE);
        RowLevelRoleModel branch = getRoleModel(getChildRolesDc(view).getItems(), TestBranchRowLevelRole.CODE);

        assertThat(getShownBadges(getChildRolesTable(view), "source", branch))
                .extracting(Badge::getText)
                .containsExactly("Annotated class");
    }

    @Test
    void nameAndDescriptionFields_designTimeRole_showTranslation() {
        RowLevelRoleModelDetailView view = openView(TestBranchRowLevelRole.CODE);
        TypedTextField<String> nameField = UiTestUtils.getComponent(view, "nameField");
        JmixTextArea descriptionField = UiTestUtils.getComponent(view, "descriptionField");

        assertThat(nameField.getValue()).isEqualTo("Branch records");
        assertThat(descriptionField.getValue()).isEqualTo("data of one branch");
    }

    @Test
    void localizedValueFields_designTimeRole_areHidden() {
        RowLevelRoleModelDetailView view = openView(TestBranchRowLevelRole.CODE);

        assertThat(getLocalizedNamesField(view).isVisible()).isFalse();
        assertThat(getLocalizedDescriptionsField(view).isVisible()).isFalse();
        // The tab still shows the description.
        assertThat(UiTestUtils.<Tab>getComponent(view, "descriptionTab").isEnabled()).isTrue();
    }

    @Test
    void editLocalizedNamesAndClearDescriptions_save_viewStoresThem() {
        RowLevelRoleModelDetailView view = openView(TRANSLATED_ROLE_CODE);
        selectTab(view, "descriptionTab");
        JmixValuePicker<String> localizedNamesField = getLocalizedNamesField(view);
        assertThat(localizedNamesField.isVisible()).isTrue();

        RoleLocalizedValuesView dialog = editLocalizedValues(localizedNamesField);
        enterValue(getDialogFields(dialog).get(1), "Records");
        click(dialog, "saveAndCloseBtn");
        clearValue(getLocalizedDescriptionsField(view));

        // Saved without closing: closing navigates to the parent layout, which the tests do not have.
        view.save();

        RowLevelRoleEntity role = dataManager.load(RowLevelRoleEntity.class)
                .query("e.code = :code")
                .parameter("code", TRANSLATED_ROLE_CODE)
                .one();
        assertThat(RoleLocalizedValuesUtils.read(role.getLocalizedNames()))
                .isEqualTo(Map.of("de", "Archivrolle", "en", "Records"));
        assertThat(role.getLocalizedDescriptions()).isNull();
        // General is selected only while the view is validated.
        assertThat(getSelectedTabId(view)).isEqualTo("descriptionTab");
    }

    @Test
    void tabCounters_showRowsOnOpeningAndFollowChanges() {
        RowLevelRoleModelDetailView view = openView(PARENT_ROLE_CODE);
        Tab rowLevelPoliciesTab = UiTestUtils.getComponent(view, "rowLevelPoliciesTab");
        Tab childRolesTab = UiTestUtils.getComponent(view, "childRolesTab");
        CollectionContainer<RowLevelPolicyModel> rowLevelPoliciesDc =
                ViewControllerUtils.getViewData(view).getContainer("rowLevelPoliciesDc");
        CollectionContainer<RowLevelRoleModel> childRolesDc =
                ViewControllerUtils.getViewData(view).getContainer("childRolesDc");

        assertTab(rowLevelPoliciesTab, "Row-level policies", 1);
        assertTab(childRolesTab, "Base roles", 2);

        rowLevelPoliciesDc.getMutableItems().add(metadata.create(RowLevelPolicyModel.class));
        assertTab(rowLevelPoliciesTab, "Row-level policies", 2);

        rowLevelPoliciesDc.getMutableItems().clear();
        assertTab(rowLevelPoliciesTab, "Row-level policies", 0);

        // The remove action of the Base roles tab cannot run in a UI test, as it needs a data context it does not get
        // there.
        childRolesDc.getMutableItems().remove(getRoleModel(childRolesDc.getItems(), TestArchiveRowLevelRole.CODE));
        assertTab(childRolesTab, "Base roles", 1);
    }

    @Test
    void databaseRole_showsEditingActionsWithoutRead() {
        RowLevelRoleModelDetailView view = openView(PARENT_ROLE_CODE);

        assertThat(getVisibleActionIds(getRowLevelPoliciesTable(view))).containsExactly("create", "edit", "remove");
    }

    @Test
    void roleInCode_policiesCanOnlyBeRead() {
        RowLevelRoleModelDetailView view = openView(TestBranchRowLevelRole.CODE);
        DataGrid<RowLevelPolicyModel> rowLevelPoliciesTable = getRowLevelPoliciesTable(view);
        CollectionContainer<RowLevelPolicyModel> rowLevelPoliciesDc =
                ViewControllerUtils.getViewData(view).getContainer("rowLevelPoliciesDc");
        RowLevelPolicyModel policy = createPredicatePolicy(null);
        rowLevelPoliciesDc.getMutableItems().add(policy);

        rowLevelPoliciesTable.select(policy);

        // Read takes the place of Edit, and the other actions stay in theirs.
        assertThat(getVisibleActionIds(rowLevelPoliciesTable)).containsExactly("create", "read", "remove");
        assertThat(rowLevelPoliciesTable.getActions())
                .filteredOn(Action::isEnabled)
                .extracting(Action::getId)
                .containsExactly("read");

        performAction(rowLevelPoliciesTable, "read");

        RowLevelPolicyModelDetailView policyView = UiTestUtils.getLastOpenedViewDialog();
        assertThat(policyView.isReadOnly()).isTrue();
    }

    @Test
    void databaseRole_openedInReadOnlyMode_staysReadOnly() {
        viewNavigationSupport.navigate(RowLevelRoleModelDetailView.class,
                new RouteParameters(RowLevelRoleModelDetailView.ROUTE_PARAM_NAME,
                        urlParamSerializer.serialize(PARENT_ROLE_CODE)),
                QueryParameters.of(StandardDetailView.MODE_PARAM, StandardDetailView.MODE_READONLY));
        RowLevelRoleModelDetailView view = UiTestUtils.getCurrentView();
        DataGrid<RowLevelRoleModel> childRolesTable = UiTestUtils.getComponent(view, "childRolesTable");

        assertThat(view.isReadOnly()).isTrue();
        assertThat(getVisibleActionIds(getRowLevelPoliciesTable(view))).containsExactly("create", "read", "remove");
        assertThat(getRowLevelPoliciesTable(view).getAction("create").isEnabled()).isFalse();
        assertThat(childRolesTable.getActions()).noneMatch(Action::isEnabled);
    }

    @Test
    void childRolesTable_add_lookupExcludesRoleAndItsBaseRoles() {
        RowLevelRoleModelDetailView view = openView(PARENT_ROLE_CODE);
        showChildRolesTab(view);

        performAction(getChildRolesTable(view), "add");

        RowLevelRoleModelLookupView lookupView = UiTestUtils.getLastOpenedViewDialog();
        CollectionContainer<RowLevelRoleModel> roleModelsDc =
                ViewControllerUtils.getViewData(lookupView).getContainer("roleModelsDc");
        assertThat(roleModelsDc.getItems())
                .extracting(RowLevelRoleModel::getCode)
                .contains(TRANSLATED_ROLE_CODE)
                .doesNotContain(PARENT_ROLE_CODE, TestArchiveRowLevelRole.CODE, TestBranchRowLevelRole.CODE);
    }

    @Test
    void childRolesTable_remove_removesBaseRoleOnceConfirmed() {
        RowLevelRoleModelDetailView view = openView(PARENT_ROLE_CODE);
        DataGrid<RowLevelRoleModel> childRolesTable = getChildRolesTable(view);
        showChildRolesTab(view);
        childRolesTable.select(getRoleModel(getChildRolesDc(view).getItems(), TestArchiveRowLevelRole.CODE));

        performAction(childRolesTable, "remove");

        assertThat(getChildRolesDc(view).getItems()).hasSize(2);

        UiTestUtils.getLastOpenedDialog().getButtons().get(0).click();

        assertThat(getTestRoleCodes(getChildRolesDc(view).getItems())).containsExactly(TestBranchRowLevelRole.CODE);
        assertThat(view.getEditedEntity().getChildRoles()).containsExactly(TestBranchRowLevelRole.CODE);
        assertThat(view.hasUnsavedChanges()).isTrue();
    }

    @Test
    void rowLevelPoliciesTable_showsActionsAsBadges() {
        RowLevelRoleModelDetailView view = openView(PARENT_ROLE_CODE);
        DataGrid<RowLevelPolicyModel> rowLevelPoliciesTable = getRowLevelPoliciesTable(view);

        assertThat(List.of(RowLevelPolicyAction.values()))
                .flatExtracting(action -> getShownBadges(rowLevelPoliciesTable, "action", createPolicy(action)))
                .extracting(Badge::getText, Badge::getThemeName)
                .containsExactly(
                        tuple("Create", "success"),
                        tuple("Read", null),
                        tuple("Update", "warning"),
                        tuple("Delete", "error"));
    }

    @Test
    void rowLevelPoliciesTable_whereAndJoinClauses_showPopovers() {
        RowLevelRoleModelDetailView view = openView(PARENT_ROLE_CODE);
        DataGrid<RowLevelPolicyModel> rowLevelPoliciesTable = getRowLevelPoliciesTable(view);
        RowLevelPolicyModel policy = createPolicy(RowLevelPolicyAction.READ);
        policy.setWhereClause("{E}.name is not null");
        policy.setJoinClause("join {E}.items i");

        assertThat(rowLevelPoliciesTable.getColumnByKey("whereClause").getRenderer())
                .isInstanceOf(PopoverRenderer.class);
        assertThat(rowLevelPoliciesTable.getColumnByKey("joinClause").getRenderer())
                .isInstanceOf(PopoverRenderer.class);
        assertThat(getShownPopoverText(rowLevelPoliciesTable, "whereClause", policy))
                .isEqualTo("{E}.name is not null");
        assertThat(getShownPopoverText(rowLevelPoliciesTable, "joinClause", policy))
                .isEqualTo("join {E}.items i");
    }

    @Test
    void rowLevelPoliciesTable_scriptColumn_fitsContentNotSortable() {
        RowLevelRoleModelDetailView view = openView(PARENT_ROLE_CODE);
        DataGridColumn<RowLevelPolicyModel> column = getRowLevelPoliciesTable(view).getColumnByKey("script");

        assertThat(column).isNotNull();
        assertThat(column.getRenderer()).isInstanceOf(RowLevelPolicyScriptRenderer.class);
        assertThat(column.getFlexGrow()).isZero();
        assertThat(column.isAutoWidth()).isTrue();
        assertThat(column.isSortable()).isFalse();
    }

    @Test
    void rowLevelPoliciesTable_predicatePolicy_showsScriptPopover() {
        RowLevelRoleModelDetailView view = openView(PARENT_ROLE_CODE);
        DataGrid<RowLevelPolicyModel> rowLevelPoliciesTable = getRowLevelPoliciesTable(view);

        Component cell = createScriptCell(rowLevelPoliciesTable,
                createPredicatePolicy("\n \n  {E}.total > 0\n    && {E}.total < 10  \n\n"));
        assertThat(cell).isNotNull();
        assertThat(cell.getElement().getText()).isEqualTo("Show");
        assertThat(cell.getElement().getClassList()).contains("jmix-popover-renderer-button");
        assertThat(rendererPopoverMarkdown(cell))
                .isEqualTo("```groovy\n  {E}.total > 0\n    && {E}.total < 10\n```");

        Component cellWithBackticks = createScriptCell(rowLevelPoliciesTable,
                createPredicatePolicy("{E}.note != '```'"));
        assertThat(cellWithBackticks).isNotNull();
        assertThat(rendererPopoverMarkdown(cellWithBackticks))
                .isEqualTo("````groovy\n{E}.note != '```'\n````");
    }

    @Test
    void rowLevelPoliciesTable_policyWithoutScript_showsNoScriptCell() {
        RowLevelRoleModelDetailView view = openView(PARENT_ROLE_CODE);
        DataGrid<RowLevelPolicyModel> rowLevelPoliciesTable = getRowLevelPoliciesTable(view);

        assertThat(createScriptCell(rowLevelPoliciesTable, createPolicy(RowLevelPolicyAction.READ))).isNull();
        assertThat(createScriptCell(rowLevelPoliciesTable, createPredicatePolicy(null))).isNull();
        assertThat(createScriptCell(rowLevelPoliciesTable, createPredicatePolicy(" \n\t"))).isNull();
    }

    @Test
    void rowLevelPoliciesTable_predicatePolicyOfRoleInCode_showsHint() {
        RowLevelRoleModelDetailView view = openView(TestBranchRowLevelRole.CODE);
        DataGrid<RowLevelPolicyModel> rowLevelPoliciesTable = getRowLevelPoliciesTable(view);

        Component cell = createScriptCell(rowLevelPoliciesTable, createPredicatePolicy(null));
        assertThat(cell).isNotNull();
        assertThat(cell.getElement().getText()).isEqualTo("Defined in code");
        assertThat(cell.getElement().getClassList())
                .contains("row-level-policy-script-hint")
                .doesNotContain("jmix-popover-renderer-button");
        assertThat(rendererPopoverMarkdown(cell)).isNull();
        assertThat(createScriptCell(rowLevelPoliciesTable, createPolicy(RowLevelPolicyAction.READ))).isNull();
    }

    /**
     * Asserts the label of the tab and the number of its counter badge.
     */
    void assertTab(Tab tab, String label, int count) {
        assertThat(tab.getLabel()).isEqualTo(label);
        List<Badge> badges = tab.getChildren()
                .filter(Badge.class::isInstance)
                .map(Badge.class::cast)
                .toList();
        assertThat(badges).hasSize(1);
        assertThat(badges.get(0).hasThemeName(BadgeVariant.SMALL.getVariantName())).isTrue();
        assertThat(badges.get(0).getNumber()).isEqualTo(count);
    }

    RowLevelRoleModelDetailView openView(String roleCode) {
        viewNavigationSupport.navigate(RowLevelRoleModelDetailView.class, new RouteParameters(
                RowLevelRoleModelDetailView.ROUTE_PARAM_NAME, urlParamSerializer.serialize(roleCode)));
        return UiTestUtils.getCurrentView();
    }

    /**
     * Selects the Base roles tab and attaches its content, as the response to the browser does: its actions open their
     * dialogs from an attached table.
     */
    void showChildRolesTab(RowLevelRoleModelDetailView view) {
        JmixTabSheet tabSheet = UiTestUtils.getComponent(view, "tabSheet");
        tabSheet.setSelectedTab(UiTestUtils.getComponent(view, "childRolesTab"));
        UI.getCurrent().getInternals().getStateTree().runExecutionsBeforeClientResponse();
    }

    DataGrid<RowLevelRoleModel> getChildRolesTable(RowLevelRoleModelDetailView view) {
        return UiTestUtils.getComponent(view, "childRolesTable");
    }

    CollectionContainer<RowLevelRoleModel> getChildRolesDc(RowLevelRoleModelDetailView view) {
        return ViewControllerUtils.getViewData(view).getContainer("childRolesDc");
    }

    List<String> getVisibleActionIds(DataGrid<?> dataGrid) {
        return dataGrid.getActions().stream()
                .filter(Action::isVisible)
                .map(Action::getId)
                .toList();
    }

    void performAction(DataGrid<?> dataGrid, String actionId) {
        Action action = dataGrid.getAction(actionId);
        assertThat(action).isNotNull();
        action.perform(new Action.Context(dataGrid));
    }

    DataGrid<RowLevelPolicyModel> getRowLevelPoliciesTable(RowLevelRoleModelDetailView view) {
        return UiTestUtils.getComponent(view, "rowLevelPoliciesTable");
    }

    RowLevelPolicyModel createPolicy(RowLevelPolicyAction action) {
        RowLevelPolicyModel policy = metadata.create(RowLevelPolicyModel.class);
        policy.setType(RowLevelPolicyType.JPQL);
        policy.setAction(action);
        policy.setEntityName("test_BaseItem");
        return policy;
    }

    RowLevelPolicyModel createPredicatePolicy(@Nullable String script) {
        RowLevelPolicyModel policy = createPolicy(RowLevelPolicyAction.UPDATE);
        policy.setType(RowLevelPolicyType.PREDICATE);
        policy.setScript(script);
        return policy;
    }

    @Nullable
    Component createScriptCell(DataGrid<RowLevelPolicyModel> rowLevelPoliciesTable, RowLevelPolicyModel policy) {
        @SuppressWarnings("unchecked")
        ComponentRenderer<?, RowLevelPolicyModel> renderer = (ComponentRenderer<?, RowLevelPolicyModel>)
                rowLevelPoliciesTable.getColumnByKey("script").getRenderer();
        return renderer.createComponent(policy);
    }

    TypedTextField<String> getCodeField(RowLevelRoleModelDetailView view) {
        return UiTestUtils.getComponent(view, "codeField");
    }

    JmixValuePicker<String> getLocalizedNamesField(RowLevelRoleModelDetailView view) {
        return UiTestUtils.getComponent(view, "localizedNamesField");
    }

    JmixValuePicker<String> getLocalizedDescriptionsField(RowLevelRoleModelDetailView view) {
        return UiTestUtils.getComponent(view, "localizedDescriptionsField");
    }
}
