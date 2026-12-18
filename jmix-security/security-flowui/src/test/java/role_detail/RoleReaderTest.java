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

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.router.RouteParameters;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.kit.action.Action;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.StandardDetailView;
import io.jmix.flowui.view.View;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.flowui.view.navigation.UrlParamSerializer;
import io.jmix.flowui.view.navigation.ViewNavigationSupport;
import io.jmix.security.model.SecurityScope;
import io.jmix.security.role.ResourceRoleRepository;
import io.jmix.security.role.RowLevelRoleRepository;
import io.jmix.securitydata.entity.ResourceRoleEntity;
import io.jmix.securitydata.entity.RowLevelRoleEntity;
import io.jmix.securityflowui.view.resourcerole.ResourceRoleModelDetailView;
import io.jmix.securityflowui.view.resourcerole.permission.EntityPermissionsFragment.EntityRow;
import io.jmix.securityflowui.view.rowlevelrole.RowLevelRoleModelDetailView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import test_support.SecurityFlowuiTestConfiguration;
import test_support.TestRoleReaderUiAuthenticator;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static test_support.TestPermissionGrids.checkbox;
import static test_support.TestPermissionGrids.fragmentComponent;
import static test_support.TestPermissionGrids.shownItems;

/**
 * The user may view roles but not update them, though nothing else would keep them from it: they may change the
 * attributes and the policies of a role and the stored entities.
 */
@UiTest(viewBasePackages = {"io.jmix.securityflowui.view", "test_support.view"},
        authenticator = TestRoleReaderUiAuthenticator.class)
@SpringBootTest(classes = {SecurityFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
public class RoleReaderTest {

    static final String ROLE_CODE = "database-read";
    static final String ROLE_NAME = "Database role";
    static final String CUSTOM_SCOPE = "CUSTOM";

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

    @BeforeEach
    void setUp() {
        ResourceRoleEntity resourceRole = dataManager.create(ResourceRoleEntity.class);
        resourceRole.setCode(ROLE_CODE);
        resourceRole.setName(ROLE_NAME);
        resourceRole.setScopes(Set.of(SecurityScope.UI, CUSTOM_SCOPE));

        RowLevelRoleEntity rowLevelRole = dataManager.create(RowLevelRoleEntity.class);
        rowLevelRole.setCode(ROLE_CODE);
        rowLevelRole.setName(ROLE_NAME);

        dataManager.save(resourceRole, rowLevelRole);
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("delete from SEC_RESOURCE_ROLE");
        jdbcTemplate.update("delete from SEC_ROW_LEVEL_ROLE");
        // The repositories cache roles by code and do not see a delete through JDBC.
        resourceRoleRepository.invalidateCache();
        rowLevelRoleRepository.invalidateCache();
    }

    @Test
    void resourceRole_isOpenedReadOnly() {
        ResourceRoleModelDetailView view = openView(ResourceRoleModelDetailView.class, ROLE_CODE);

        assertReadOnly(view);

        Grid<EntityRow> entitiesGrid = fragmentComponent(view, "entityPermissionsFragment", "entitiesGrid");
        Checkbox allEntitiesRead = checkbox(entitiesGrid, "read", shownItems(entitiesGrid).get(0));
        assertThat(allEntitiesRead.isEnabled()).isFalse();
        assertThat(UiTestUtils.<Tab>getComponent(view, "otherTab").isEnabled()).isTrue();
    }

    @Test
    void resourceRole_save_storesNothing() {
        ResourceRoleModelDetailView view = openView(ResourceRoleModelDetailView.class, ROLE_CODE);
        // The Scopes field has dropped the scope that it does not support.
        assertThat(ViewControllerUtils.getViewData(view).getDataContext().hasChanges()).isTrue();

        view.save();

        assertThat(resourceRoleRepository.findRoleByCode(ROLE_CODE).getScopes())
                .containsExactlyInAnyOrder(SecurityScope.UI, CUSTOM_SCOPE);
    }

    @Test
    void rowLevelRole_isOpenedReadOnly() {
        RowLevelRoleModelDetailView view = openView(RowLevelRoleModelDetailView.class, ROLE_CODE);

        assertReadOnly(view);
        assertThat(UiTestUtils.<DataGrid<?>>getComponent(view, "rowLevelPoliciesTable").getActions())
                .filteredOn(Action::isVisible)
                .extracting(Action::getId)
                .containsExactly("create", "read", "remove");
        assertThat(UiTestUtils.<DataGrid<?>>getComponent(view, "rowLevelPoliciesTable").getAction("create").isEnabled())
                .isFalse();
    }

    @Test
    void rowLevelRole_save_storesNothing() {
        RowLevelRoleModelDetailView view = openView(RowLevelRoleModelDetailView.class, ROLE_CODE);
        view.getEditedEntity().setName("Changed");

        view.save();

        assertThat(rowLevelRoleRepository.findRoleByCode(ROLE_CODE).getName()).isEqualTo(ROLE_NAME);
    }

    @Test
    void newRole_isEditable() {
        // As in any detail view: only an existing entity is checked for the permission to update it.
        assertThat(openView(ResourceRoleModelDetailView.class, StandardDetailView.NEW_ENTITY_ID).isReadOnly())
                .isFalse();
        assertThat(openView(RowLevelRoleModelDetailView.class, StandardDetailView.NEW_ENTITY_ID).isReadOnly())
                .isFalse();
    }

    void assertReadOnly(StandardDetailView<?> view) {
        assertThat(view.isReadOnly()).isTrue();
        assertThat(UiTestUtils.<TypedTextField<String>>getComponent(view, "nameField").isReadOnly()).isTrue();
        assertThat(UiTestUtils.<DataGrid<?>>getComponent(view, "childRolesTable").getActions())
                .noneMatch(Action::isEnabled);
    }

    <V extends View<?>> V openView(Class<V> viewClass, String roleCode) {
        viewNavigationSupport.navigate(viewClass, new RouteParameters(ResourceRoleModelDetailView.ROUTE_PARAM_NAME,
                urlParamSerializer.serialize(roleCode)));
        return UiTestUtils.getCurrentView();
    }
}
