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

import io.jmix.core.ExtendedEntities;
import io.jmix.core.Metadata;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.model.DataComponents;
import io.jmix.flowui.model.DataContext;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.security.model.EntityPolicyAction;
import io.jmix.security.model.ResourcePolicyEffect;
import io.jmix.security.model.ResourcePolicyType;
import io.jmix.security.model.SecurityScope;
import io.jmix.security.role.ResourceRoleRepository;
import io.jmix.security.model.ResourcePolicyModel;
import io.jmix.securitydata.entity.ResourcePolicyEntity;
import io.jmix.securitydata.entity.ResourceRoleEntity;
import io.jmix.securityflowui.model.DefaultResourcePolicyGroupResolver;
import io.jmix.securityflowui.view.resourcerole.permission.AttributeAccess;
import io.jmix.securityflowui.view.resourcerole.permission.AttributeSummary;
import io.jmix.securityflowui.view.resourcerole.permission.InheritedPolicies;
import io.jmix.securityflowui.view.resourcerole.permission.PermissionState;
import io.jmix.securityflowui.view.resourcerole.permission.PermissionState.Kind;
import io.jmix.securityflowui.view.resourcerole.permission.PermissionStates;
import io.jmix.securityflowui.view.resourcerole.permission.PermissionTargetsSupport;
import io.jmix.securityflowui.view.resourcerole.permission.RoleInheritanceSupport;
import io.jmix.securityflowui.view.resourcerole.permission.RolePoliciesEditor;
import io.jmix.securityflowui.view.resourcerole.permission.ViewTargetNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import test_support.SecurityFlowuiTestConfiguration;
import test_support.role.TestCatalogRole;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@UiTest(viewBasePackages = {"io.jmix.securityflowui.view", "test_support.view"})
@SpringBootTest(classes = {SecurityFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
public class PermissionStatesTest {

    static final String USER = "test_User";
    static final String USER_NAME = "test_User.username";

    @Autowired
    DataComponents dataComponents;
    @Autowired
    Metadata metadata;
    @Autowired
    ExtendedEntities extendedEntities;
    @Autowired
    DefaultResourcePolicyGroupResolver groupResolver;
    @Autowired
    RoleInheritanceSupport roleInheritanceSupport;
    @Autowired
    PermissionTargetsSupport targets;
    @Autowired
    UnconstrainedDataManager dataManager;
    @Autowired
    JdbcTemplate jdbcTemplate;
    @Autowired
    ResourceRoleRepository resourceRoleRepository;

    CollectionContainer<ResourcePolicyModel> container;
    DataContext dataContext;
    RolePoliciesEditor editor;
    PermissionStates states;

    @BeforeEach
    void setUp() {
        container = dataComponents.createCollectionContainer(ResourcePolicyModel.class);
        dataContext = dataComponents.createDataContext();
        editor = new RolePoliciesEditor(container, dataContext, metadata, groupResolver, extendedEntities);
        states = new PermissionStates(editor, InheritedPolicies.empty(), targets);
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("delete from SEC_RESOURCE_POLICY");
        jdbcTemplate.update("delete from SEC_RESOURCE_ROLE");
        resourceRoleRepository.invalidateCache();
    }

    @Test
    void view_inheritedWildcard_isInherited() {
        saveBaseRole("wild-view", ResourcePolicyType.SCREEN, "*", "access");
        states.setInherited(roleInheritanceSupport.collect(null, Set.of("wild-view")));

        PermissionState state = states.view("any");

        assertThat(state.kind()).isEqualTo(Kind.INHERITED);
        assertThat(state.inheritedFrom()).hasSize(1);
    }

    @Test
    void attribute_viewLevel_satisfiedByEntityWildcardModify() {
        editor.grant(ResourcePolicyType.ENTITY_ATTRIBUTE, USER + ".*", "modify");

        PermissionState view = states.attribute(USER, "username", AttributeAccess.VIEW);
        PermissionState modify = states.attribute(USER, "username", AttributeAccess.MODIFY);

        assertThat(view.kind()).isEqualTo(Kind.WILDCARD);
        assertThat(view.wildcard()).isEqualTo("test_User.*");
        assertThat(modify.kind()).isEqualTo(Kind.WILDCARD);
    }

    @Test
    void attribute_globalWildcardView_doesNotSatisfyModify() {
        editor.grant(ResourcePolicyType.ENTITY_ATTRIBUTE, "*.*", "view");

        assertThat(states.attribute(USER, "username", AttributeAccess.VIEW).wildcard()).isEqualTo("*.*");
        assertThat(states.attribute(USER, "username", AttributeAccess.MODIFY).kind()).isEqualTo(Kind.NOT_GRANTED);
        // The row of all attributes of all entities is the role's own policy, not covered by itself.
        assertThat(states.attributeWildcard("*", AttributeAccess.VIEW).kind()).isEqualTo(Kind.OWN);
        assertThat(states.attributeSummary(USER).all()).isEqualTo(AttributeAccess.VIEW);
    }

    @Test
    void attribute_inheritedOnReplacedOriginal_isInheritedOnEffective() {
        saveBaseRole("base-item", ResourcePolicyType.ENTITY_ATTRIBUTE, "test_BaseItem.name", "view");
        states.setInherited(roleInheritanceSupport.collect(null, Set.of("base-item")));

        assertThat(states.attribute("test_ExtItem", "name", AttributeAccess.VIEW).kind())
                .isEqualTo(Kind.INHERITED);
        assertThat(states.attribute("test_ExtItem", "name", AttributeAccess.MODIFY).kind())
                .isEqualTo(Kind.NOT_GRANTED);
        assertThat(states.isAttributeInherited("test_ExtItem", "name", AttributeAccess.VIEW)).isTrue();
        assertThat(states.attributeSummary("test_ExtItem"))
                .isEqualTo(new AttributeSummary(AttributeAccess.NONE, 0, 1));
    }

    @Test
    void attributeWildcard_inheritedOnReplacedOriginal_isInheritedOnEffective() {
        saveBaseRole("base-item", ResourcePolicyType.ENTITY_ATTRIBUTE, "test_BaseItem.*", "modify");
        states.setInherited(roleInheritanceSupport.collect(null, Set.of("base-item")));

        assertThat(states.attributeWildcard("test_ExtItem", AttributeAccess.MODIFY).kind())
                .isEqualTo(Kind.INHERITED);
        assertThat(states.attribute("test_ExtItem", "description", AttributeAccess.MODIFY).kind())
                .isEqualTo(Kind.INHERITED);
        assertThat(states.attributeSummary("test_ExtItem").all()).isEqualTo(AttributeAccess.MODIFY);
    }

    @Test
    void entityOperationWildcard_ownAndInherited_isOwnWithInheritedFrom() {
        saveBaseRole("wild-entity", ResourcePolicyType.ENTITY, "*", "read");
        states.setInherited(roleInheritanceSupport.collect(null, Set.of("wild-entity")));

        assertThat(states.entityOperationWildcard(EntityPolicyAction.READ).kind()).isEqualTo(Kind.INHERITED);
        assertThat(states.entityOperationWildcard(EntityPolicyAction.DELETE).kind()).isEqualTo(Kind.NOT_GRANTED);

        editor.grant(ResourcePolicyType.ENTITY, "*", "read");
        PermissionState state = states.entityOperationWildcard(EntityPolicyAction.READ);

        assertThat(state.kind()).isEqualTo(Kind.OWN);
        assertThat(state.inheritedFrom()).hasSize(1);
        assertThat(state.isEditable(false)).isTrue();
    }

    @Test
    void attributeSummary_countsOwnAndInherited() {
        states.setInherited(roleInheritanceSupport.collect(null, Set.of(TestCatalogRole.CODE)));
        editor.grant(ResourcePolicyType.ENTITY_ATTRIBUTE, USER + ".password", "modify");
        editor.grant(ResourcePolicyType.ENTITY_ATTRIBUTE, USER_NAME, "modify");
        editor.grant(ResourcePolicyType.ENTITY_ATTRIBUTE, USER + ".*", "view");

        AttributeSummary summary = states.attributeSummary(USER);

        assertThat(summary.all()).isEqualTo(AttributeAccess.VIEW);
        assertThat(summary.modifyCount()).isEqualTo(2);
        assertThat(summary.viewCount()).isEqualTo(0);
    }

    @Test
    void isMenuShown_group_byInheritedItem() {
        ViewTargetNode group = findNode(targets.getViewTree(), ViewTargetNode.Kind.MENU_GROUP, "security");
        assertThat(states.isMenuShown(group)).isFalse();

        states.setInherited(roleInheritanceSupport.collect(null, Set.of(TestCatalogRole.CODE)));

        assertThat(states.isMenuShown(group)).isTrue();
    }

    ViewTargetNode findNode(List<ViewTargetNode> nodes, ViewTargetNode.Kind kind, String menuId) {
        List<ViewTargetNode> queue = new ArrayList<>(nodes);
        while (!queue.isEmpty()) {
            ViewTargetNode node = queue.remove(0);
            if (node.getKind() == kind && menuId.equals(node.getMenuId())) {
                return node;
            }
            queue.addAll(node.getChildren());
        }
        throw new AssertionError("No node " + kind + " " + menuId);
    }

    void saveBaseRole(String code, String type, String resource, String action) {
        ResourceRoleEntity role = dataManager.create(ResourceRoleEntity.class);
        role.setCode(code);
        role.setName(code);
        role.setScopes(Set.of(SecurityScope.UI));
        dataManager.save(role);
        ResourcePolicyEntity policy = dataManager.create(ResourcePolicyEntity.class);
        policy.setRole(role);
        policy.setType(type);
        policy.setResource(resource);
        policy.setAction(action);
        policy.setEffect(ResourcePolicyEffect.ALLOW);
        dataManager.save(policy);
        resourceRoleRepository.invalidateCache();
    }
}
