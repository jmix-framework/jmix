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
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.router.RouteParameters;
import io.jmix.core.Metadata;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.component.tabsheet.JmixTabSheet;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.kit.action.Action;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.View;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.flowui.view.navigation.UrlParamSerializer;
import io.jmix.flowui.view.navigation.ViewNavigationSupport;
import io.jmix.security.model.ResourcePolicy;
import io.jmix.security.model.ResourcePolicyEffect;
import io.jmix.security.model.ResourcePolicyModel;
import io.jmix.security.model.ResourceRole;
import io.jmix.security.model.RowLevelPolicyAction;
import io.jmix.security.model.RowLevelPolicyModel;
import io.jmix.security.model.RowLevelPolicyType;
import io.jmix.security.model.SecurityScope;
import io.jmix.security.role.ResourceRoleRepository;
import io.jmix.security.role.RowLevelRoleRepository;
import io.jmix.securitydata.entity.ResourcePolicyEntity;
import io.jmix.securitydata.entity.ResourceRoleEntity;
import io.jmix.securitydata.entity.RowLevelRoleEntity;
import io.jmix.securityflowui.view.resourcerole.ResourceRoleModelDetailView;
import io.jmix.securityflowui.view.resourcerole.permission.EntityPermissionsFragment.EntityRow;
import io.jmix.securityflowui.view.rowlevelpolicy.RowLevelPolicyModelDetailView;
import io.jmix.securityflowui.view.rowlevelrole.RowLevelRoleModelDetailView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import test_support.SecurityFlowuiTestConfiguration;
import test_support.TestPolicyCreatorUiAuthenticator;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static test_support.TestPermissionGrids.checkbox;
import static test_support.TestPermissionGrids.fragmentComponent;
import static test_support.TestPermissionGrids.shownItems;

/**
 * The user may update a role and create its policies, but neither update nor delete them. A tick in the resource role
 * editor both creates and deletes policies, so its permission tabs can only be read, while the role itself can be edited.
 */
@UiTest(viewBasePackages = {"io.jmix.securityflowui.view", "test_support.view"},
        authenticator = TestPolicyCreatorUiAuthenticator.class)
@SpringBootTest(classes = {SecurityFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
public class PolicyCreatorTest {

    static final String ROLE_CODE = "database-policies";
    static final String USER = "test_User";
    static final String OTHER_FRAGMENT = "otherPoliciesFragment";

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
    RowLevelRoleRepository rowLevelRoleRepository;
    @Autowired
    Metadata metadata;

    @BeforeEach
    void setUp() {
        ResourceRoleEntity role = dataManager.create(ResourceRoleEntity.class);
        role.setCode(ROLE_CODE);
        role.setName("Database role");
        role.setScopes(Set.of(SecurityScope.UI));
        dataManager.save(role, createPolicy(role, "entity", USER, "read"),
                createPolicy(role, "myType", "my.resource", "access"));

        RowLevelRoleEntity rowLevelRole = dataManager.create(RowLevelRoleEntity.class);
        rowLevelRole.setCode(ROLE_CODE);
        rowLevelRole.setName("Database role");
        dataManager.save(rowLevelRole);
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("delete from SEC_RESOURCE_POLICY");
        jdbcTemplate.update("delete from SEC_RESOURCE_ROLE");
        jdbcTemplate.update("delete from SEC_ROW_LEVEL_ROLE");
        // The repositories cache roles by code and do not see a delete through JDBC.
        resourceRoleRepository.invalidateCache();
        rowLevelRoleRepository.invalidateCache();
    }

    @Test
    void permissionTabs_changeNothing_whileRoleIsSaved() {
        ResourceRoleModelDetailView view = openView();
        Grid<EntityRow> entitiesGrid = fragmentComponent(view, "entityPermissionsFragment", "entitiesGrid");
        EntityRow user = shownItems(entitiesGrid).stream()
                .filter(row -> USER.equals(row.name()))
                .findFirst()
                .orElseThrow();
        Checkbox granted = checkbox(entitiesGrid, "read", user);
        Checkbox notGranted = checkbox(entitiesGrid, "create", user);

        assertThat(granted.isEnabled()).isFalse();
        assertThat(notGranted.isEnabled()).isFalse();

        // A disabled checkbox can still be set on the server.
        granted.setValue(false);
        notGranted.setValue(true);
        UiTestUtils.<TypedTextField<String>>getComponent(view, "nameField").setValue("Renamed");
        view.save();

        ResourceRole role = resourceRoleRepository.findRoleByCode(ROLE_CODE);
        assertThat(role.getName()).isEqualTo("Renamed");
        assertThat(role.getResourcePolicies())
                .extracting(ResourcePolicy::getAction)
                .containsExactlyInAnyOrder("read", "access");
    }

    @Test
    void specificTab_addByName_isDisabled() {
        ResourceRoleModelDetailView view = openView();
        selectTab(view, "specificTab");
        JmixButton addByNameButton = getComponent(view, "specificPermissionsFragment", "addByNameButton");

        assertThat(addByNameButton.isVisible()).isTrue();
        assertThat(addByNameButton.isEnabled()).isFalse();
    }

    @Test
    void otherTab_onlyCreates() {
        ResourceRoleModelDetailView view = openView();
        selectTab(view, "otherTab");
        DataGrid<ResourcePolicyModel> otherPoliciesGrid = getComponent(view, OTHER_FRAGMENT, "otherPoliciesGrid");

        otherPoliciesGrid.select(shownItems(otherPoliciesGrid).get(0));

        assertThat(this.<JmixButton>getComponent(view, OTHER_FRAGMENT, "createButton").isEnabled()).isTrue();
        assertThat(otherPoliciesGrid.getActions()).allMatch(Action::isVisible).noneMatch(Action::isEnabled);
        // The standard action would call itself Read for this user, but there is nothing more to read.
        assertThat(otherPoliciesGrid.getAction("edit").getText()).isEqualTo("Edit");
        assertThat(otherPoliciesGrid.getContextMenu().isVisible()).isTrue();

        // A disabled action can still be run on the server.
        for (Action action : otherPoliciesGrid.getActions()) {
            action.actionPerform(otherPoliciesGrid);
        }

        assertThat(UiTestUtils.getOpenedViewDialogs()).isEmpty();
        assertThat(UiTestUtils.getOpenedDialogs()).isEmpty();
        CollectionContainer<ResourcePolicyModel> resourcePoliciesDc =
                ViewControllerUtils.getViewData(view).getContainer("resourcePoliciesDc");
        assertThat(resourcePoliciesDc.getItems()).hasSize(2);
    }

    @Test
    void rowLevelPolicies_areReadInsteadOfEdited() {
        RowLevelRoleModelDetailView view = openView(RowLevelRoleModelDetailView.class);
        DataGrid<RowLevelPolicyModel> rowLevelPoliciesTable =
                UiTestUtils.getComponent(view, "rowLevelPoliciesTable");
        CollectionContainer<RowLevelPolicyModel> rowLevelPoliciesDc =
                ViewControllerUtils.getViewData(view).getContainer("rowLevelPoliciesDc");
        RowLevelPolicyModel policy = metadata.create(RowLevelPolicyModel.class);
        policy.setType(RowLevelPolicyType.PREDICATE);
        policy.setAction(RowLevelPolicyAction.UPDATE);
        policy.setEntityName(USER);
        rowLevelPoliciesDc.getMutableItems().add(policy);
        rowLevelPoliciesTable.select(policy);

        assertThat(view.isReadOnly()).isFalse();
        assertThat(rowLevelPoliciesTable.getActions())
                .filteredOn(Action::isVisible)
                .extracting(Action::getId)
                .containsExactly("create", "read", "remove");
        // A double click runs Edit even when it is hidden.
        assertThat(rowLevelPoliciesTable.getAction("edit").isEnabled()).isFalse();

        rowLevelPoliciesTable.getAction("read").actionPerform(rowLevelPoliciesTable);

        assertThat(UiTestUtils.<RowLevelPolicyModelDetailView>getLastOpenedViewDialog().isReadOnly()).isTrue();
    }

    ResourcePolicyEntity createPolicy(ResourceRoleEntity role, String type, String resource, String action) {
        ResourcePolicyEntity policy = dataManager.create(ResourcePolicyEntity.class);
        policy.setRole(role);
        policy.setType(type);
        policy.setResource(resource);
        policy.setAction(action);
        policy.setEffect(ResourcePolicyEffect.ALLOW);
        return policy;
    }

    <C extends Component> C getComponent(ResourceRoleModelDetailView view, String fragmentId, String componentId) {
        return fragmentComponent(view, fragmentId, componentId);
    }

    /**
     * Selects a permission tab: the content of the other tabs is disabled as a whole.
     */
    void selectTab(ResourceRoleModelDetailView view, String tabId) {
        UiTestUtils.<JmixTabSheet>getComponent(view, "tabSheet").setSelectedTab(UiTestUtils.getComponent(view, tabId));
    }

    ResourceRoleModelDetailView openView() {
        return openView(ResourceRoleModelDetailView.class);
    }

    <V extends View<?>> V openView(Class<V> viewClass) {
        viewNavigationSupport.navigate(viewClass, new RouteParameters(ResourceRoleModelDetailView.ROUTE_PARAM_NAME,
                urlParamSerializer.serialize(ROLE_CODE)));
        return UiTestUtils.getCurrentView();
    }
}
