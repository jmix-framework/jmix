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

package row_level_policy;

import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.router.RouteParameters;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.flowui.DialogWindows;
import io.jmix.flowui.component.checkboxgroup.JmixCheckboxGroup;
import io.jmix.flowui.component.codeeditor.CodeEditor;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.navigation.UrlParamSerializer;
import io.jmix.flowui.view.navigation.ViewNavigationSupport;
import io.jmix.security.model.RowLevelPolicyAction;
import io.jmix.security.model.RowLevelPolicyModel;
import io.jmix.security.model.RowLevelPolicyType;
import io.jmix.security.role.RowLevelRoleRepository;
import io.jmix.securitydata.entity.RowLevelRoleEntity;
import io.jmix.securityflowui.view.rowlevelpolicy.RowLevelPolicyModelDetailView;
import io.jmix.securityflowui.view.rowlevelrole.RowLevelRoleModelDetailView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import test_support.SecurityFlowuiTestConfiguration;
import test_support.TestRestrictedPolicyUiAuthenticator;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The user may not view the where clause and the script of a policy and may not change its action, so security hides
 * the editors and makes the action read-only, and the view must not undo it for the type of the policy.
 */
@UiTest(viewBasePackages = {"io.jmix.securityflowui.view", "test_support.view"},
        authenticator = TestRestrictedPolicyUiAuthenticator.class)
@SpringBootTest(classes = {SecurityFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
class RowLevelPolicyModelDetailViewSecurityTest {

    static final String ROLE_CODE = "database-policies";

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
    DialogWindows dialogWindows;

    @BeforeEach
    void setUp() {
        RowLevelRoleEntity role = dataManager.create(RowLevelRoleEntity.class);
        role.setCode(ROLE_CODE);
        role.setName("Policies");
        dataManager.saveWithoutReload(role);
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("delete from SEC_ROW_LEVEL_ROLE");
        // The repository caches roles by code and does not see a delete through JDBC.
        rowLevelRoleRepository.invalidateCache();
    }

    @Test
    void editorsUserMayNotView_stayHidden() {
        RowLevelPolicyModelDetailView view = openNewPolicy(false);
        CodeEditor joinClauseField = UiTestUtils.getComponent(view, "joinClauseField");
        CodeEditor whereClauseField = UiTestUtils.getComponent(view, "whereClauseField");
        CodeEditor scriptField = UiTestUtils.getComponent(view, "scriptField");

        assertThat(joinClauseField.isVisible()).isTrue();
        assertThat(whereClauseField.isVisible()).isFalse();

        view.getEditedEntity().setType(RowLevelPolicyType.PREDICATE);

        assertThat(scriptField.isVisible()).isFalse();
    }

    @Test
    void actionUserMayNotChange_staysReadOnly() {
        RowLevelPolicyModelDetailView view = openNewPolicy(false);
        Select<RowLevelPolicyAction> actionField = UiTestUtils.getComponent(view, "actionField");

        view.getEditedEntity().setType(RowLevelPolicyType.PREDICATE);

        assertThat(actionField.isReadOnly()).isTrue();
    }

    @Test
    void actionsUserMayNotChange_stayReadOnly() {
        RowLevelPolicyModelDetailView view = openNewPolicy(true);
        JmixCheckboxGroup<RowLevelPolicyAction> actionsField = UiTestUtils.getComponent(view, "actionsField");

        view.getEditedEntity().setType(RowLevelPolicyType.PREDICATE);

        assertThat(actionsField.isVisible()).isTrue();
        assertThat(actionsField.isReadOnly()).isTrue();
    }

    RowLevelPolicyModelDetailView openNewPolicy(boolean multipleActionsAllowed) {
        viewNavigationSupport.navigate(RowLevelRoleModelDetailView.class, new RouteParameters(
                RowLevelRoleModelDetailView.ROUTE_PARAM_NAME, urlParamSerializer.serialize(ROLE_CODE)));
        RowLevelRoleModelDetailView roleView = UiTestUtils.getCurrentView();

        return dialogWindows.detail(roleView, RowLevelPolicyModel.class)
                .withViewClass(RowLevelPolicyModelDetailView.class)
                .withViewConfigurer(view -> view.setMultipleActionsAllowed(multipleActionsAllowed))
                .newEntity()
                .withInitializer(policy -> {
                    policy.setType(RowLevelPolicyType.JPQL);
                    policy.setAction(RowLevelPolicyAction.READ);
                })
                .open()
                .getView();
    }
}
