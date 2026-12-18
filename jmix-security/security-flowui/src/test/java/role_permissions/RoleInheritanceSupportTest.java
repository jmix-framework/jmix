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
package role_permissions;

import io.jmix.core.UnconstrainedDataManager;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.security.model.ResourcePolicy;
import io.jmix.security.model.ResourcePolicyEffect;
import io.jmix.security.model.ResourcePolicyType;
import io.jmix.security.model.ResourceRole;
import io.jmix.security.model.SecurityScope;
import io.jmix.security.role.ResourceRoleRepository;
import io.jmix.security.role.RoleLocalizationSupport;
import io.jmix.securitydata.entity.ResourcePolicyEntity;
import io.jmix.securitydata.entity.ResourceRoleEntity;
import io.jmix.securityflowui.view.resourcerole.permission.InheritedGrant;
import io.jmix.securityflowui.view.resourcerole.permission.InheritedPolicies;
import io.jmix.securityflowui.view.resourcerole.permission.InheritedRule;
import io.jmix.securityflowui.view.resourcerole.permission.PermissionStates;
import io.jmix.securityflowui.view.resourcerole.permission.RoleInheritanceSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import test_support.SecurityFlowuiTestConfiguration;
import test_support.role.TestCatalogExtRole;
import test_support.role.TestCatalogRole;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@UiTest(viewBasePackages = {"io.jmix.securityflowui.view", "test_support.view"})
@SpringBootTest(classes = {SecurityFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
public class RoleInheritanceSupportTest {

    @Autowired
    RoleInheritanceSupport roleInheritanceSupport;
    @Autowired
    UnconstrainedDataManager dataManager;
    @Autowired
    JdbcTemplate jdbcTemplate;
    @Autowired
    ResourceRoleRepository resourceRoleRepository;
    @Autowired
    RoleLocalizationSupport roleLocalizationSupport;

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("delete from SEC_RESOURCE_POLICY");
        jdbcTemplate.update("delete from SEC_RESOURCE_ROLE");
        resourceRoleRepository.invalidateCache();
    }

    @Test
    void collect_directBaseRoleAlsoReachableThroughAnother_reportedAsDirect() {
        saveRole("diamond-a", "Diamond A", Set.of(TestCatalogRole.CODE));

        InheritedPolicies policies = roleInheritanceSupport.collect("edited",
                List.of("diamond-a", TestCatalogRole.CODE));

        assertThat(policies.getGrants(ResourcePolicyType.ENTITY, "test_User", "read"))
                .containsExactly(new InheritedGrant("Catalog", List.of()));
    }

    @Test
    void collect_annotatedRoleExtendingAnother_attributedOnce() {
        InheritedPolicies policies = roleInheritanceSupport.collect(null, Set.of(TestCatalogExtRole.CODE));

        assertThat(policies.getGrants(ResourcePolicyType.ENTITY, "test_User", "read"))
                .containsExactly(new InheritedGrant("Catalog extended", List.of()));
        assertThat(policies.getGrants(ResourcePolicyType.SPECIFIC, "ui.showExceptionDetails", null)).hasSize(1);
    }

    @Test
    void collect_cycleAndMissingCode_skipped() {
        saveRole("cycle-a", "Cycle A", Set.of("cycle-b", TestCatalogRole.CODE));
        saveRole("cycle-b", "Cycle B", Set.of("cycle-a"));

        InheritedPolicies policies = roleInheritanceSupport.collect(null, Set.of("cycle-a", "missing-role"));

        assertThat(policies.getGrants(ResourcePolicyType.ENTITY, "test_User", "read"))
                .containsExactly(new InheritedGrant("Catalog", List.of("Cycle A")));
    }

    @Test
    void collect_roleOfOtherProviderWithoutChildRoles_collected() {
        // A role provider of an application may leave the base roles of its role unset.
        ResourceRole role = new ResourceRole();
        role.setCode("external");
        role.setName("External");
        role.setSource("external");
        role.setResourcePolicies(List.of(ResourcePolicy.builder(ResourcePolicyType.SCREEN, "X").build()));
        ResourceRoleRepository repository = mock(ResourceRoleRepository.class);
        when(repository.findRoleByCode("external")).thenReturn(role);
        RoleInheritanceSupport support = new RoleInheritanceSupport();
        ReflectionTestUtils.setField(support, "resourceRoleRepository", repository);
        ReflectionTestUtils.setField(support, "roleLocalizationSupport", roleLocalizationSupport);

        InheritedPolicies policies = support.collect(null, Set.of("external"));

        assertThat(policies.getGrants(ResourcePolicyType.SCREEN, "X", null))
                .containsExactly(new InheritedGrant("External", List.of()));
    }

    @Test
    void collect_cycleBackToEditedRole_excluded() {
        ResourceRoleEntity edited = saveRole("edited", "Edited", Set.of("back"));
        addPolicy(edited, ResourcePolicyType.SCREEN, "X", "access");
        saveRole("back", "Back", Set.of("edited"));

        InheritedPolicies policies = roleInheritanceSupport.collect("edited", Set.of("back"));

        assertThat(policies.getGrants(ResourcePolicyType.SCREEN, "X", null)).isEmpty();
    }

    @Test
    void getGrants_attributeModify_matchesView() {
        ResourceRoleEntity role = saveRole("modifier", "Modifier", Set.of());
        addPolicy(role, ResourcePolicyType.ENTITY_ATTRIBUTE, "test_User.username", "modify");
        addPolicy(role, ResourcePolicyType.ENTITY, "test_User", "all");

        InheritedPolicies policies = roleInheritanceSupport.collect(null, Set.of("modifier"));

        assertThat(policies.getGrants(ResourcePolicyType.ENTITY_ATTRIBUTE, "test_User.username", "view")).hasSize(1);
        assertThat(policies.getGrants(ResourcePolicyType.ENTITY_ATTRIBUTE, "test_User.username", "modify")).hasSize(1);
        assertThat(policies.getGrants(ResourcePolicyType.ENTITY, "test_User", "delete")).hasSize(1);
        assertThat(policies.getGrants(ResourcePolicyType.ENTITY, "test_User.other", "read")).isEmpty();
    }

    @Test
    void collect_denyPolicy_inRulesNotInGrants() {
        ResourceRoleEntity role = saveRole("deny-base", "Deny base", Set.of());
        addPolicy(role, "myType", "X", "visible", ResourcePolicyEffect.DENY);
        addPolicy(role, "myType", "X", "enabled", ResourcePolicyEffect.ALLOW);
        ResourceRoleEntity denyOnly = saveRole("deny-only", "Deny only", Set.of());
        addPolicy(denyOnly, "myType", "X", "visible", ResourcePolicyEffect.DENY);

        InheritedPolicies policies = roleInheritanceSupport.collect(null, Set.of("deny-base"));

        InheritedGrant grant = new InheritedGrant("Deny base", List.of());
        assertThat(policies.getRules("myType")).containsExactlyInAnyOrder(
                new InheritedRule("X", "visible", ResourcePolicyEffect.DENY, grant),
                new InheritedRule("X", "enabled", ResourcePolicyEffect.ALLOW, grant));
        assertThat(policies.getGrants("myType", "X", null)).hasSize(1);
        assertThat(policies.getGrants("myType", "X", "visible")).isEmpty();
        assertThat(new PermissionStates(null, policies, null).isInherited("myType", "X")).isTrue();
        InheritedPolicies denyOnlyPolicies = roleInheritanceSupport.collect(null, Set.of("deny-only"));
        assertThat(new PermissionStates(null, denyOnlyPolicies, null).isInherited("myType", "X")).isFalse();
    }

    ResourceRoleEntity saveRole(String code, String name, Set<String> childRoles) {
        ResourceRoleEntity role = dataManager.create(ResourceRoleEntity.class);
        role.setCode(code);
        role.setName(name);
        role.setScopes(Set.of(SecurityScope.UI));
        role.setChildRoles(childRoles);
        dataManager.save(role);
        resourceRoleRepository.invalidateCache();
        return role;
    }

    void addPolicy(ResourceRoleEntity role, String type, String resource, String action) {
        addPolicy(role, type, resource, action, ResourcePolicyEffect.ALLOW);
    }

    void addPolicy(ResourceRoleEntity role, String type, String resource, String action, String effect) {
        ResourcePolicyEntity policy = dataManager.create(ResourcePolicyEntity.class);
        policy.setRole(role);
        policy.setType(type);
        policy.setResource(resource);
        policy.setAction(action);
        policy.setEffect(effect);
        dataManager.save(policy);
        resourceRoleRepository.invalidateCache();
    }
}
