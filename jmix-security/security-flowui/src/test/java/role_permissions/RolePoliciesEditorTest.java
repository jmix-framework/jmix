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

import io.jmix.core.entity.EntitySystemAccess;
import io.jmix.core.ExtendedEntities;
import io.jmix.core.Metadata;
import io.jmix.flowui.model.CollectionChangeType;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.model.DataComponents;
import io.jmix.flowui.model.DataContext;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.security.model.ResourcePolicyEffect;
import io.jmix.security.model.ResourcePolicyModel;
import io.jmix.security.model.ResourcePolicyType;
import io.jmix.securityflowui.model.DefaultResourcePolicyGroupResolver;
import io.jmix.securityflowui.view.resourcerole.permission.RolePoliciesEditor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import test_support.SecurityFlowuiTestConfiguration;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@UiTest(viewBasePackages = {"io.jmix.securityflowui.view", "test_support.view"})
@SpringBootTest(classes = {SecurityFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
public class RolePoliciesEditorTest {

    static final String UI_COMPONENT = "uiComponent";
    static final String LIST_VIEW = "sec_ResourceRoleModel.list";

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
    void grant_newTarget_addsAllowPolicyWithResolvedGroup() {
        editor.grant(ResourcePolicyType.SCREEN, LIST_VIEW, "access");

        assertThat(container.getItems()).hasSize(1);
        ResourcePolicyModel policy = container.getItems().get(0);
        assertThat(policy.getEffect()).isEqualTo(ResourcePolicyEffect.ALLOW);
        assertThat(policy.getPolicyGroup())
                .isEqualTo(groupResolver.resolvePolicyGroup(ResourcePolicyType.SCREEN, LIST_VIEW));

        editor.grant(ResourcePolicyType.SCREEN, LIST_VIEW, "access");

        assertThat(container.getItems()).containsExactly(policy);
    }

    @Test
    void revoke_anyAction_removesEveryGrantOfTarget() {
        addPolicy(ResourcePolicyType.SCREEN, "X", "access", ResourcePolicyEffect.ALLOW);
        addPolicy(ResourcePolicyType.SCREEN, "X", "foo", ResourcePolicyEffect.ALLOW);
        ResourcePolicyModel deny = addPolicy(ResourcePolicyType.SCREEN, "X", "access", ResourcePolicyEffect.DENY);

        editor.revoke(ResourcePolicyType.SCREEN, "X", null);

        assertThat(container.getItems()).containsExactly(deny);
    }

    @Test
    void setEffect_null_removesEveryEffectOfTheAction() {
        addPolicy(UI_COMPONENT, "[v]a", "visible", ResourcePolicyEffect.ALLOW);
        addPolicy(UI_COMPONENT, "[v]a", "visible", ResourcePolicyEffect.DENY);
        ResourcePolicyModel enabled = addPolicy(UI_COMPONENT, "[v]a", "enabled", ResourcePolicyEffect.DENY);

        editor.setEffect(UI_COMPONENT, "[v]a", "visible", null, "v");

        assertThat(container.getItems()).containsExactly(enabled);
    }

    @Test
    void setEffect_roundTripFromStoredRule_noChanges() {
        ResourcePolicyModel stored = addStoredPolicy(ResourcePolicyEffect.DENY);

        editor.setEffect(UI_COMPONENT, "[v]a", "visible", ResourcePolicyEffect.ALLOW, "v");
        editor.setEffect(UI_COMPONENT, "[v]a", "visible", ResourcePolicyEffect.DENY, "v");

        assertThat(container.getItems()).hasSize(1);
        assertThat(container.getItems().get(0).getId()).isEqualTo(stored.getId());
        assertThat(dataContext.hasChanges()).isFalse();
    }

    @Test
    void setEffect_removedAllow_notRestoredAsDeny() {
        ResourcePolicyModel stored = addStoredPolicy(ResourcePolicyEffect.ALLOW);

        editor.revoke(UI_COMPONENT, "[v]a", "visible");
        editor.setEffect(UI_COMPONENT, "[v]a", "visible", ResourcePolicyEffect.DENY, "v");

        assertThat(container.getItems()).hasSize(1);
        ResourcePolicyModel policy = container.getItems().get(0);
        assertThat(policy.getEffect()).isEqualTo(ResourcePolicyEffect.DENY);
        assertThat(policy.getId()).isNotEqualTo(stored.getId());
    }

    @Test
    void setEffect_otherEffect_replacesPolicyWithOneRefreshEvent() {
        ResourcePolicyModel deny = addPolicy(UI_COMPONENT, "[v]a", "visible", ResourcePolicyEffect.DENY);
        deny.setPolicyGroup("g");
        List<CollectionContainer.CollectionChangeEvent<ResourcePolicyModel>> events = new ArrayList<>();
        container.addCollectionChangeListener(events::add);

        editor.setEffect(UI_COMPONENT, "[v]a", "visible", ResourcePolicyEffect.ALLOW, "v");

        assertThat(container.getItems())
                .extracting(ResourcePolicyModel::getAction, ResourcePolicyModel::getEffect,
                        ResourcePolicyModel::getPolicyGroup)
                .containsExactly(tuple("visible", ResourcePolicyEffect.ALLOW, "v"));
        assertThat(events).hasSize(1);
        assertThat(events.get(0).getChangeType()).isEqualTo(CollectionChangeType.REFRESH);

        editor.setEffect(UI_COMPONENT, "[v]a", "visible", ResourcePolicyEffect.ALLOW, "v");

        assertThat(events).hasSize(1);
    }

    ResourcePolicyModel addStoredPolicy(String effect) {
        ResourcePolicyModel policy = metadata.create(ResourcePolicyModel.class);
        policy.setType(UI_COMPONENT);
        policy.setResource("[v]a");
        policy.setAction("visible");
        policy.setEffect(effect);
        EntitySystemAccess.getEntityEntry(policy).setNew(false);
        ResourcePolicyModel stored = dataContext.merge(policy);
        container.getMutableItems().add(stored);
        dataContext.clearChanges();
        return stored;
    }

    ResourcePolicyModel addPolicy(String type, String resource, String action, String effect) {
        ResourcePolicyModel policy = dataContext.create(ResourcePolicyModel.class);
        policy.setType(type);
        policy.setResource(resource);
        policy.setAction(action);
        policy.setEffect(effect);
        container.getMutableItems().add(policy);
        return policy;
    }
}
