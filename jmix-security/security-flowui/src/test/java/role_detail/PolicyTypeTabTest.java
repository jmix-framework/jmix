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

import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.badge.BadgeVariant;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.router.RouteParameters;
import io.jmix.core.Metadata;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.flowui.component.tabsheet.JmixTabSheet;
import io.jmix.flowui.kit.component.dropdownbutton.DropdownButton;
import io.jmix.flowui.kit.component.dropdownbutton.DropdownButtonItem;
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
import io.jmix.security.model.SecurityScope;
import io.jmix.security.role.ResourceRoleRepository;
import io.jmix.securitydata.entity.ResourcePolicyEntity;
import io.jmix.securitydata.entity.ResourceRoleEntity;
import io.jmix.securityflowui.view.resourcerole.ResourceRoleModelDetailView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import test_support.SecurityFlowuiTestConfiguration;
import test_support.TestPermissionGrids;
import test_support.permission.TestNoteDetailView;
import test_support.permission.TestNotePolicyTypeProvider;
import test_support.permission.TestPlainPolicyTypeProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static test_support.TestPermissionGrids.cell;
import static test_support.TestPermissionGrids.fragmentComponent;
import static test_support.TestPermissionGrids.rendererPopoverMarkdown;
import static test_support.TestPermissionGrids.shownItems;

/**
 * A permission tab that a policy type provider contributes to the resource role editor.
 */
@UiTest(viewBasePackages = {"io.jmix.securityflowui.view", "io.jmix.flowui.app.inputdialog", "test_support.view",
        "test_support.permission"})
@SpringBootTest(classes = {SecurityFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class,
        PolicyTypeTabTest.PolicyTypeTabTestConfiguration.class})
public class PolicyTypeTabTest {

    static final String ROLE_CODE = "database-policy-type-tab";
    static final String NOTE_TYPE = TestNotePolicyTypeProvider.TYPE;
    static final String NOTE_TAB = "testNotePermissionsFragmentTab";
    static final String OTHER_TAB = "otherTab";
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
    Metadata metadata;

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("delete from SEC_RESOURCE_POLICY");
        jdbcTemplate.update("delete from SEC_RESOURCE_ROLE");
        // The repository caches roles by code and does not see a delete through JDBC.
        resourceRoleRepository.invalidateCache();
    }

    @Test
    void providerWithTab_tabAfterSpecificBeforeOtherWithBadge_baseRolesLast() {
        saveNoteRole();
        ResourceRoleModelDetailView view = openView(ROLE_CODE, NOTE_TAB);
        Tab noteTab = UiTestUtils.getComponent(view, NOTE_TAB);

        assertThat(tabLabels(UiTestUtils.getComponent(view, "tabSheet")))
                .containsExactly("Entities", "Views and menu", "Specific", "Test notes", "Other", "Base roles");
        assertTab(noteTab, "Test notes", 1);

        ResourcePolicyModel policy = metadata.create(ResourcePolicyModel.class);
        policy.setType(NOTE_TYPE);
        policy.setResource("Z");
        policy.setAction(ResourcePolicy.DEFAULT_ACTION);
        policy.setEffect(ResourcePolicyEffect.ALLOW);
        getResourcePoliciesDc(view).getMutableItems()
                .add(ViewControllerUtils.getViewData(view).getDataContext().merge(policy));

        assertTab(noteTab, "Test notes", 2);
    }

    @Test
    void providerWithTab_otherListsWhatTheFragmentRejects_editOpensProviderEditView() {
        saveNoteRole();
        ResourceRoleModelDetailView view = openView(ROLE_CODE, OTHER_TAB);
        Grid<ResourcePolicyModel> grid = otherPoliciesGrid(view);
        List<ResourcePolicyModel> rows = shownItems(grid);

        // The description is the fragment's own.
        assertThat(rows)
                .extracting(ResourcePolicyModel::getType, ResourcePolicyModel::getResource,
                        policy -> cell(grid, "description", policy).getElement().getText())
                .containsExactly(tuple(NOTE_TYPE, "Y", "Not applied: note Y is not allowed"));
        assertThat(rendererPopoverMarkdown(cell(grid, "description", rows.get(0))))
                .isEqualTo("Not applied\\: note **Y** is not allowed");

        grid.select(rows.get(0));
        TestPermissionGrids.<Button>fragmentComponent(view, OTHER_FRAGMENT, "editButton").click();

        assertThat(UiTestUtils.<View<?>>getLastOpenedViewDialog()).isInstanceOf(TestNoteDetailView.class);
    }

    @Test
    void providerWithTab_leavesCreateMenu() {
        saveRole(ROLE_CODE, Set.of());
        ResourceRoleModelDetailView view = openView(ROLE_CODE, OTHER_TAB);
        DropdownButton createMenuButton = fragmentComponent(view, OTHER_FRAGMENT, "createMenuButton");

        // A provider without a tab offers its policies, so Create is a menu instead of a plain button.
        assertThat(createMenuButton.isVisible()).isTrue();
        assertThat(TestPermissionGrids.<Button>fragmentComponent(view, OTHER_FRAGMENT, "createButton").isVisible())
                .isFalse();
        assertThat(createMenuButton.getItems())
                .extracting(DropdownButtonItem::getId)
                .containsExactly("createPolicy_TestPlainCreateView", "genericPolicy")
                .doesNotContain("createPolicy_TestNoteCreateView");
    }

    /**
     * Saves a database role with an own {@code testNote X access ALLOW} and an own {@code testNote Y access DENY}.
     */
    void saveNoteRole() {
        ResourceRoleEntity role = saveRole(ROLE_CODE, Set.of());
        savePolicy(role, NOTE_TYPE, "X", ResourcePolicy.DEFAULT_ACTION, ResourcePolicyEffect.ALLOW);
        savePolicy(role, NOTE_TYPE, "Y", ResourcePolicy.DEFAULT_ACTION, ResourcePolicyEffect.DENY);
    }

    Grid<ResourcePolicyModel> otherPoliciesGrid(ResourceRoleModelDetailView view) {
        return fragmentComponent(view, OTHER_FRAGMENT, "otherPoliciesGrid");
    }

    List<String> tabLabels(JmixTabSheet tabSheet) {
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < tabSheet.getTabCount(); i++) {
            labels.add(tabSheet.getTabAt(i).getLabel());
        }
        return labels;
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

    CollectionContainer<ResourcePolicyModel> getResourcePoliciesDc(ResourceRoleModelDetailView view) {
        return ViewControllerUtils.getViewData(view).getContainer("resourcePoliciesDc");
    }

    @TestConfiguration
    static class PolicyTypeTabTestConfiguration {

        @Bean
        TestNotePolicyTypeProvider testNotePolicyTypeProvider() {
            return new TestNotePolicyTypeProvider();
        }

        @Bean
        TestPlainPolicyTypeProvider testPlainPolicyTypeProvider() {
            return new TestPlainPolicyTypeProvider();
        }
    }
}
