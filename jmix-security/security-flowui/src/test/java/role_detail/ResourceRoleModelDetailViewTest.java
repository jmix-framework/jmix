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

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.textfield.TextFieldBase;
import com.vaadin.flow.data.provider.SortDirection;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.RouteParameters;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.flowui.component.grid.DataGrid;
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
import io.jmix.security.model.ResourceRoleModel;
import io.jmix.security.model.SecurityScope;
import io.jmix.security.role.ResourceRoleRepository;
import io.jmix.securitydata.entity.ResourceRoleEntity;
import io.jmix.securityflowui.view.resourcerole.ResourceRoleModelDetailView;
import io.jmix.securityflowui.view.resourcerole.ResourceRoleModelListView;
import io.jmix.securityflowui.view.resourcerole.ResourceRoleModelLookupView;
import io.jmix.securityflowui.view.rolelocalization.RoleLocalizedValuesView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import test_support.SecurityFlowuiTestConfiguration;
import test_support.TestPermissionGrids;
import test_support.role.TestAuditorRole;
import test_support.role.TestBookkeeperRole;
import test_support.role.TestManagerRole;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static test_support.TestRoleFieldsTabs.getFieldIdsByTab;
import static test_support.TestRoleFieldsTabs.getSelectedTabId;
import static test_support.TestRoleFieldsTabs.selectTab;
import static test_support.TestRoleGrids.getRoleModel;
import static test_support.TestRoleGrids.getShownBadges;
import static test_support.TestRoleGrids.getShownText;
import static test_support.TestRoleGrids.getTestRoleCodes;
import static test_support.TestRoleGrids.sort;
import static test_support.TestRoleLocalizedValues.clearValue;
import static test_support.TestRoleLocalizedValues.click;
import static test_support.TestRoleLocalizedValues.editLocalizedValues;
import static test_support.TestRoleLocalizedValues.enterValue;
import static test_support.TestRoleLocalizedValues.getCollapsedValue;
import static test_support.TestRoleLocalizedValues.getDialogFields;

/**
 * The test roles are German by default and English for the user of the tests.
 */
@UiTest(viewBasePackages = {"io.jmix.securityflowui.view", "test_support.view"})
@SpringBootTest(classes = {SecurityFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
public class ResourceRoleModelDetailViewTest {

    static final String PARENT_ROLE_CODE = "database-parent";
    static final String TRANSLATED_ROLE_CODE = "database-translated";
    // Stored in an order other than that of the available locales, with an entry of a locale that is not available and,
    // among the descriptions, a blank one, as an import or an edit outside the views may store it.
    static final String LOCALIZED_NAMES = "fr=Comptabilité\nen=Accounting\nde=Buchhaltungsrolle";
    static final String LOCALIZED_DESCRIPTIONS = "fr=Tient les comptes\nen=Keeps the books\nde=";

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

    @BeforeEach
    void setUp() {
        ResourceRoleEntity parentRole = dataManager.create(ResourceRoleEntity.class);
        parentRole.setCode(PARENT_ROLE_CODE);
        parentRole.setName("Übergeordnete Rolle");
        parentRole.setChildRoles(Set.of(TestAuditorRole.CODE, TestBookkeeperRole.CODE, TestManagerRole.CODE));

        ResourceRoleEntity translatedRole = dataManager.create(ResourceRoleEntity.class);
        translatedRole.setCode(TRANSLATED_ROLE_CODE);
        translatedRole.setName("Buchhaltung");
        // The detail view requires a scope to save the role.
        translatedRole.setScopes(Set.of(SecurityScope.UI));
        translatedRole.setLocalizedNames(LOCALIZED_NAMES);
        translatedRole.setLocalizedDescriptions(LOCALIZED_DESCRIPTIONS);

        dataManager.save(parentRole, translatedRole);
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("delete from SEC_RESOURCE_ROLE");
        // The repository caches roles by code and does not see a delete through JDBC.
        resourceRoleRepository.invalidateCache();
    }

    @Test
    void fieldsTabSheet_generalHoldsRequiredFields_descriptionHoldsTexts() {
        ResourceRoleModelDetailView view = openView(TRANSLATED_ROLE_CODE);

        assertThat(getFieldIdsByTab(view)).containsExactly(
                entry("General", List.of("nameField", "codeField", "scopesField")),
                entry("Description", List.of("localizedNamesField", "localizedDescriptionsField", "descriptionField")));
        assertThat(getSelectedTabId(view)).isEqualTo("generalTab");
    }

    @Test
    void pageTitle_databaseRole_namesSource() {
        ResourceRoleModelDetailView view = openView(TRANSLATED_ROLE_CODE);

        assertThat(view.getPageTitle()).isEqualTo("Resource role (Database)");
        assertThat(UI.getCurrent().getInternals().getTitle()).isEqualTo("Resource role (Database)");
        assertThat(getNameField(view).getSuffixComponent()).isNull();
    }

    @Test
    void pageTitle_newRole_namesDatabase() {
        ResourceRoleModelDetailView view = openView(StandardDetailView.NEW_ENTITY_ID);

        assertThat(view.getPageTitle()).isEqualTo("Resource role (Database)");
    }

    @Test
    void pageTitle_roleNotFound_namesNoSource() {
        ResourceRoleModelDetailView view = openView("missing-role");

        assertThat(view.getPageTitle()).isEqualTo("Resource role");
    }

    @Test
    void codeField_isEditableForNewRoleOnly() {
        assertThat(getCodeField(openView(StandardDetailView.NEW_ENTITY_ID)).isReadOnly()).isFalse();
        // The view is left first, since the next role would be opened in the same instance.
        viewNavigationSupport.navigate(ResourceRoleModelListView.class);
        assertThat(getCodeField(openView(TRANSLATED_ROLE_CODE)).isReadOnly()).isTrue();
    }

    @Test
    void databaseRole_openedInReadOnlyMode_staysReadOnly() {
        viewNavigationSupport.navigate(ResourceRoleModelDetailView.class,
                new RouteParameters(ResourceRoleModelDetailView.ROUTE_PARAM_NAME,
                        urlParamSerializer.serialize(TRANSLATED_ROLE_CODE)),
                QueryParameters.of(StandardDetailView.MODE_PARAM, StandardDetailView.MODE_READONLY));
        ResourceRoleModelDetailView view = UiTestUtils.getCurrentView();

        assertThat(view.isReadOnly()).isTrue();
        assertThat(UiTestUtils.<TypedTextField<String>>getComponent(view, "nameField").isReadOnly()).isTrue();
        assertThat(TestPermissionGrids.<Checkbox>fragmentComponent(view, "viewPermissionsFragment",
                "allViewsCheckbox").isEnabled()).isFalse();
    }

    @Test
    void save_nameAndCodeLongerThanColumns_failsOnBothFields() {
        ResourceRoleModelDetailView view = openView(StandardDetailView.NEW_ENTITY_ID);
        TypedTextField<String> nameField = getNameField(view);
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
        ResourceRoleModelDetailView view = openView(TRANSLATED_ROLE_CODE);
        selectTab(view, "descriptionTab");
        TypedTextField<String> nameField = UiTestUtils.getComponent(view, "nameField");
        nameField.setValue("");

        OperationResult result = view.save();

        assertThat(result.getStatus()).isEqualTo(OperationResult.Status.FAIL);
        assertThat(getSelectedTabId(view)).isEqualTo("generalTab");
    }

    @Test
    void childRolesTable_showsAndSortsByTranslatedName() {
        ResourceRoleModelDetailView view = openView(PARENT_ROLE_CODE);
        DataGrid<ResourceRoleModel> childRolesTable = getChildRolesTable(view);
        ResourceRoleModel bookkeeper = getRoleModel(getChildRolesDc(view).getItems(), TestBookkeeperRole.CODE);

        assertThat(getShownText(childRolesTable, "name", bookkeeper)).isEqualTo("Bookkeeper");
        assertThat(getTestRoleCodes(getChildRolesDc(view).getItems()))
                .containsExactly(TestAuditorRole.CODE, TestBookkeeperRole.CODE, TestManagerRole.CODE);

        sort(childRolesTable, "name", SortDirection.DESCENDING);

        assertThat(getTestRoleCodes(getChildRolesDc(view).getItems()))
                .containsExactly(TestManagerRole.CODE, TestBookkeeperRole.CODE, TestAuditorRole.CODE);
        assertThat(view.hasUnsavedChanges()).isFalse();
    }

    @Test
    void childRolesTable_showsSourceAsBadge() {
        ResourceRoleModelDetailView view = openView(PARENT_ROLE_CODE);
        ResourceRoleModel bookkeeper = getRoleModel(getChildRolesDc(view).getItems(), TestBookkeeperRole.CODE);

        assertThat(getShownBadges(getChildRolesTable(view), "source", bookkeeper))
                .extracting(Badge::getText)
                .containsExactly("Annotated class");
    }

    @Test
    void childRolesTable_add_lookupExcludesRoleAndItsBaseRoles() {
        ResourceRoleModelDetailView view = openView(PARENT_ROLE_CODE);
        showChildRolesTab(view);

        performAction(getChildRolesTable(view), "add");

        ResourceRoleModelLookupView lookupView = UiTestUtils.getLastOpenedViewDialog();
        CollectionContainer<ResourceRoleModel> roleModelsDc =
                ViewControllerUtils.getViewData(lookupView).getContainer("roleModelsDc");
        assertThat(roleModelsDc.getItems())
                .extracting(ResourceRoleModel::getCode)
                .contains(TRANSLATED_ROLE_CODE)
                .doesNotContain(PARENT_ROLE_CODE, TestAuditorRole.CODE, TestBookkeeperRole.CODE,
                        TestManagerRole.CODE);
    }

    @Test
    void childRolesTable_remove_removesBaseRoleOnceConfirmed() {
        ResourceRoleModelDetailView view = openView(PARENT_ROLE_CODE);
        DataGrid<ResourceRoleModel> childRolesTable = getChildRolesTable(view);
        showChildRolesTab(view);
        childRolesTable.select(getRoleModel(getChildRolesDc(view).getItems(), TestBookkeeperRole.CODE));

        performAction(childRolesTable, "remove");

        assertThat(getChildRolesDc(view).getItems()).hasSize(3);

        UiTestUtils.getLastOpenedDialog().getButtons().get(0).click();

        assertThat(getTestRoleCodes(getChildRolesDc(view).getItems()))
                .containsExactlyInAnyOrder(TestAuditorRole.CODE, TestManagerRole.CODE);
        assertThat(view.getEditedEntity().getChildRoles())
                .containsExactlyInAnyOrder(TestAuditorRole.CODE, TestManagerRole.CODE);
        assertThat(view.hasUnsavedChanges()).isTrue();
    }

    @Test
    void localizedValueFields_databaseRole_showLocalesThatHaveValue() {
        ResourceRoleModelDetailView view = openView(TRANSLATED_ROLE_CODE);

        assertThat(getLocalizedNamesField(view).isVisible()).isTrue();
        assertThat(getCollapsedValue(getLocalizedNamesField(view))).isEqualTo("de, en");
        assertThat(getLocalizedDescriptionsField(view).isVisible()).isTrue();
        assertThat(getCollapsedValue(getLocalizedDescriptionsField(view))).isEqualTo("en");
    }

    @Test
    void nameAndDescriptionFields_designTimeRole_showTranslation() {
        ResourceRoleModelDetailView view = openView(TestBookkeeperRole.CODE);

        assertThat(getNameField(view).getValue()).isEqualTo("Bookkeeper");
        assertThat(getDescriptionField(view).getValue()).isEqualTo("Keeps the books");
    }

    @Test
    void nameField_databaseRole_showsStoredText() {
        ResourceRoleModelDetailView view = openView(TRANSLATED_ROLE_CODE);

        assertThat(getNameField(view).getValue()).isEqualTo("Buchhaltung");
    }

    @Test
    void localizedValueFields_designTimeRole_areHidden() {
        ResourceRoleModelDetailView view = openView(TestBookkeeperRole.CODE);

        assertThat(getLocalizedNamesField(view).isVisible()).isFalse();
        assertThat(getLocalizedDescriptionsField(view).isVisible()).isFalse();
        // The tab still shows the description.
        assertThat(UiTestUtils.<Tab>getComponent(view, "descriptionTab").isEnabled()).isTrue();
    }

    @Test
    void localizedValueFields_unreadableBundle_showNoLocales() {
        ResourceRoleEntity brokenRole = dataManager.create(ResourceRoleEntity.class);
        brokenRole.setCode("database-broken");
        brokenRole.setName("Kaputt");
        brokenRole.setLocalizedNames("en=Broken\nru=\\u00");
        dataManager.save(brokenRole);

        ResourceRoleModelDetailView view = openView("database-broken");

        assertThat(getCollapsedValue(getLocalizedNamesField(view))).isEmpty();
    }

    @Test
    void editLocalizedNames_save_setsFieldValueAndViewStoresIt() {
        ResourceRoleModelDetailView view = openView(TRANSLATED_ROLE_CODE);
        selectTab(view, "descriptionTab");
        JmixValuePicker<String> localizedNamesField = getLocalizedNamesField(view);
        Map<String, String> editedEntries = Map.of("de", "Buchhaltungsrolle", "en", "Bookkeeping",
                "fr", "Comptabilité");

        RoleLocalizedValuesView dialog = editLocalizedValues(localizedNamesField);

        assertThat(dialog.getPageTitle()).isEqualTo(localizedNamesField.getLabel());
        assertThat(getDialogFields(dialog))
                .allMatch(TypedTextField.class::isInstance)
                .extracting(TextFieldBase::getValue)
                .containsExactly("Buchhaltungsrolle", "Accounting");

        enterValue(getDialogFields(dialog).get(1), "Bookkeeping");
        click(dialog, "saveAndCloseBtn");

        assertThat(RoleLocalizedValuesUtils.read(localizedNamesField.getValue())).isEqualTo(editedEntries);

        // Saved without closing: closing navigates to the parent layout, which the tests do not have.
        view.save();

        assertThat(RoleLocalizedValuesUtils.read(loadTranslatedRoleEntity().getLocalizedNames()))
                .isEqualTo(editedEntries);
        // General is selected only while the view is validated.
        assertThat(getSelectedTabId(view)).isEqualTo("descriptionTab");
    }

    @Test
    void editLocalizedDescriptions_opensMultilineDialog() {
        ResourceRoleModelDetailView view = openView(TRANSLATED_ROLE_CODE);
        selectTab(view, "descriptionTab");

        RoleLocalizedValuesView dialog = editLocalizedValues(getLocalizedDescriptionsField(view));

        assertThat(getDialogFields(dialog))
                .allMatch(JmixTextArea.class::isInstance)
                .extracting(TextFieldBase::getValue)
                .containsExactly("", "Keeps the books");
    }

    @Test
    void clearLocalizedValues_save_viewStoresNone() {
        ResourceRoleModelDetailView view = openView(TRANSLATED_ROLE_CODE);

        clearValue(getLocalizedNamesField(view));
        clearValue(getLocalizedDescriptionsField(view));

        assertThat(getCollapsedValue(getLocalizedNamesField(view))).isEmpty();

        // Saved without closing: closing navigates to the parent layout, which the tests do not have.
        view.save();

        ResourceRoleEntity role = loadTranslatedRoleEntity();
        assertThat(role.getLocalizedNames()).isNull();
        assertThat(role.getLocalizedDescriptions()).isNull();
    }

    ResourceRoleModelDetailView openView(String roleCode) {
        viewNavigationSupport.navigate(ResourceRoleModelDetailView.class, new RouteParameters(
                ResourceRoleModelDetailView.ROUTE_PARAM_NAME, urlParamSerializer.serialize(roleCode)));
        return UiTestUtils.getCurrentView();
    }

    TypedTextField<String> getNameField(ResourceRoleModelDetailView view) {
        return UiTestUtils.getComponent(view, "nameField");
    }

    TypedTextField<String> getCodeField(ResourceRoleModelDetailView view) {
        return UiTestUtils.getComponent(view, "codeField");
    }

    JmixTextArea getDescriptionField(ResourceRoleModelDetailView view) {
        return UiTestUtils.getComponent(view, "descriptionField");
    }

    JmixValuePicker<String> getLocalizedNamesField(ResourceRoleModelDetailView view) {
        return UiTestUtils.getComponent(view, "localizedNamesField");
    }

    JmixValuePicker<String> getLocalizedDescriptionsField(ResourceRoleModelDetailView view) {
        return UiTestUtils.getComponent(view, "localizedDescriptionsField");
    }

    ResourceRoleEntity loadTranslatedRoleEntity() {
        return dataManager.load(ResourceRoleEntity.class)
                .query("e.code = :code")
                .parameter("code", TRANSLATED_ROLE_CODE)
                .one();
    }

    /**
     * Selects the Base roles tab and attaches its content, as the response to the browser does: its actions open their
     * dialogs from an attached table.
     */
    void showChildRolesTab(ResourceRoleModelDetailView view) {
        JmixTabSheet tabSheet = UiTestUtils.getComponent(view, "tabSheet");
        tabSheet.setSelectedTab(UiTestUtils.getComponent(view, "childRolesTab"));
        UI.getCurrent().getInternals().getStateTree().runExecutionsBeforeClientResponse();
    }

    void performAction(DataGrid<?> dataGrid, String actionId) {
        Action action = dataGrid.getAction(actionId);
        assertThat(action).isNotNull();
        action.perform(new Action.Context(dataGrid));
    }

    DataGrid<ResourceRoleModel> getChildRolesTable(ResourceRoleModelDetailView view) {
        return UiTestUtils.getComponent(view, "childRolesTable");
    }

    CollectionContainer<ResourceRoleModel> getChildRolesDc(ResourceRoleModelDetailView view) {
        return ViewControllerUtils.getViewData(view).getContainer("childRolesDc");
    }
}
