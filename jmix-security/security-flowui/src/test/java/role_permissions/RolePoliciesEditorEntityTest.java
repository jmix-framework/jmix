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
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.model.DataComponents;
import io.jmix.flowui.model.DataContext;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.security.model.EntityPolicyAction;
import io.jmix.security.model.ResourcePolicyEffect;
import io.jmix.security.model.ResourcePolicyModel;
import io.jmix.security.model.ResourcePolicyType;
import io.jmix.securityflowui.model.DefaultResourcePolicyGroupResolver;
import io.jmix.securityflowui.view.resourcerole.permission.AttributeAccess;
import io.jmix.securityflowui.view.resourcerole.permission.RolePoliciesEditor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import test_support.SecurityFlowuiTestConfiguration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@UiTest(viewBasePackages = {"io.jmix.securityflowui.view", "test_support.view"})
@SpringBootTest(classes = {SecurityFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
public class RolePoliciesEditorEntityTest {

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

    CollectionContainer<ResourcePolicyModel> container;
    DataContext dataContext;
    RolePoliciesEditor editor;

    @BeforeEach
    void setUp() {
        container = dataComponents.createCollectionContainer(ResourcePolicyModel.class);
        dataContext = dataComponents.createDataContext();
        editor = new RolePoliciesEditor(container, dataContext, metadata, groupResolver, extendedEntities);
    }

    @Test
    void setEntityOperation_revokeOneOfStoredAll_splitsAll() {
        addPolicy(ResourcePolicyType.ENTITY, USER, "all", "g");
        addPolicy(ResourcePolicyType.ENTITY, USER, "read", null);

        assertThat(editor.isEntityOperationGranted(USER, EntityPolicyAction.CREATE)).isTrue();
        assertThat(editor.isEntityOperationGranted(USER, EntityPolicyAction.DELETE)).isTrue();

        editor.setEntityOperation(USER, EntityPolicyAction.READ, false);

        assertThat(container.getItems())
                .extracting(ResourcePolicyModel::getAction)
                .containsExactlyInAnyOrder("create", "update", "delete");
        assertThat(container.getItems())
                .extracting(ResourcePolicyModel::getPolicyGroup)
                .containsOnly("g");
        assertThat(editor.isEntityOperationGranted(USER, EntityPolicyAction.READ)).isFalse();
    }

    @Test
    void setAttributeAccess_policyOnReplacedOriginal_replacedOnEffective() {
        addPolicy(ResourcePolicyType.ENTITY_ATTRIBUTE, "test_BaseItem.name", "view", null);

        editor.setAttributeAccess("test_ExtItem", "name", AttributeAccess.MODIFY, false);

        assertThat(container.getItems())
                .extracting(ResourcePolicyModel::getResource, ResourcePolicyModel::getAction)
                .containsExactly(tuple("test_ExtItem.name", "modify"));
    }

    @Test
    void setAttributeAccess_modifyToView_leavesOneViewPolicy() {
        addPolicy(ResourcePolicyType.ENTITY_ATTRIBUTE, USER_NAME, "view", "g1");
        addPolicy(ResourcePolicyType.ENTITY_ATTRIBUTE, USER_NAME, "modify", "g2");

        assertThat(editor.getAttributeAccess(USER, "username")).isEqualTo(AttributeAccess.MODIFY);

        editor.setAttributeAccess(USER, "username", AttributeAccess.VIEW, false);

        assertThat(container.getItems()).hasSize(1);
        assertThat(container.getItems().get(0).getAction()).isEqualTo("view");
    }

    @Test
    void setAttributeAccess_onlyModifyToView_viewTakesGroupOfModify() {
        addPolicy(ResourcePolicyType.ENTITY_ATTRIBUTE, USER_NAME, "modify", "g2");

        editor.setAttributeAccess(USER, "username", AttributeAccess.VIEW, false);

        assertThat(container.getItems()).hasSize(1);
        assertThat(container.getItems().get(0).getAction()).isEqualTo("view");
        assertThat(container.getItems().get(0).getPolicyGroup()).isEqualTo("g2");
    }

    @Test
    void setAttributeAccess_none_removesAll() {
        addPolicy(ResourcePolicyType.ENTITY_ATTRIBUTE, USER_NAME, "view", null);
        addPolicy(ResourcePolicyType.ENTITY_ATTRIBUTE, USER_NAME, "modify", null);
        addPolicy(ResourcePolicyType.ENTITY_ATTRIBUTE, "test_User.password", "view", null);

        editor.setAttributeAccess(USER, "username", AttributeAccess.NONE, false);

        assertThat(container.getItems())
                .extracting(ResourcePolicyModel::getResource)
                .containsExactly("test_User.password");
    }

    ResourcePolicyModel addPolicy(String type, String resource, String action, String group) {
        ResourcePolicyModel policy = dataContext.create(ResourcePolicyModel.class);
        policy.setType(type);
        policy.setResource(resource);
        policy.setAction(action);
        policy.setEffect(ResourcePolicyEffect.ALLOW);
        policy.setPolicyGroup(group);
        container.getMutableItems().add(policy);
        return policy;
    }
}
