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

import io.jmix.core.Messages;
import io.jmix.core.Metadata;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.security.model.ResourcePolicyEffect;
import io.jmix.security.model.ResourcePolicyModel;
import io.jmix.security.model.ResourcePolicyType;
import io.jmix.securityflowui.view.resourcerole.permission.OtherPolicyClassifier;
import io.jmix.securityflowui.view.resourcerole.permission.OtherPolicyReason;
import io.jmix.securityflowui.view.resourcerole.permission.PermissionTargetsSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import test_support.SecurityFlowuiTestConfiguration;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@UiTest(viewBasePackages = {"io.jmix.securityflowui.view", "test_support.view"})
@SpringBootTest(classes = {SecurityFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
public class OtherPolicyClassifierTest {

    @Autowired
    PermissionTargetsSupport targetsSupport;
    @Autowired
    Messages messages;
    @Autowired
    Metadata metadata;

    OtherPolicyClassifier classifier;

    @BeforeEach
    void setUp() {
        classifier = new OtherPolicyClassifier(targetsSupport, messages, List.of());
    }

    @Test
    void classify_screenWithOddAction_isNull() {
        ResourcePolicyModel policy = policy(ResourcePolicyType.SCREEN, "sec_ResourceRoleModel.list", "foo",
                ResourcePolicyEffect.ALLOW);

        assertThat(classifier.classify(policy)).isNull();
    }

    @Test
    void classify_missingEntityDeny_notApplied() {
        ResourcePolicyModel policy = policy(ResourcePolicyType.ENTITY, "test_Missing", "read",
                ResourcePolicyEffect.DENY);

        // The effect is told before the missing entity.
        assertThat(classifier.classify(policy)).isEqualTo(new OtherPolicyReason(
                "Not applied: only Allow policies grant access",
                "Not applied\\: only Allow policies grant access"));
    }

    @Test
    void classify_entityWithUnknownAction_notAnEntityAction() {
        ResourcePolicyModel policy = policy(ResourcePolicyType.ENTITY, "test_User", "my_action",
                ResourcePolicyEffect.ALLOW);

        assertThat(classifier.classify(policy)).isEqualTo(new OtherPolicyReason(
                "Not applied: my_action is not an entity action (create, read, update, delete, all)",
                "Not applied\\: `my_action` is not an entity action "
                        + "\\(create\\, read\\, update\\, delete\\, all\\)"));
    }

    @Test
    void classify_attributeWithUnknownAction_notAnAttributeAction() {
        ResourcePolicyModel policy = policy(ResourcePolicyType.ENTITY_ATTRIBUTE, "test_User.username", "my_action",
                ResourcePolicyEffect.ALLOW);

        assertThat(classifier.classify(policy)).isEqualTo(new OtherPolicyReason(
                "Not applied: my_action is not an attribute action (view, modify)",
                "Not applied\\: `my_action` is not an attribute action \\(view\\, modify\\)"));
    }

    @Test
    void classify_entityPolicyOnEmbeddable_embeddable() {
        ResourcePolicyModel entityPolicy = policy(ResourcePolicyType.ENTITY, "test_Address", "read",
                ResourcePolicyEffect.ALLOW);
        ResourcePolicyModel attributePolicy = policy(ResourcePolicyType.ENTITY_ATTRIBUTE, "test_Address.city", "view",
                ResourcePolicyEffect.ALLOW);

        assertThat(classifier.classify(entityPolicy)).isEqualTo(new OtherPolicyReason(
                "Not applied: test_Address is embeddable and gets its access from the entity that holds it",
                "Not applied\\: **test\\_Address** is embeddable and gets its access from the entity "
                        + "that holds it"));
        assertThat(classifier.classify(attributePolicy)).isNull();
    }

    @Test
    void classify_policiesOnMappedSuperclass_mappedSuperclass() {
        ResourcePolicyModel entityPolicy = policy(ResourcePolicyType.ENTITY, "test_MappedBase", "read",
                ResourcePolicyEffect.ALLOW);
        ResourcePolicyModel attributePolicy = policy(ResourcePolicyType.ENTITY_ATTRIBUTE, "test_MappedBase.name",
                "view", ResourcePolicyEffect.ALLOW);
        OtherPolicyReason expected = new OtherPolicyReason(
                "Not applied: test_MappedBase is a mapped superclass; grant access to its entities instead",
                "Not applied\\: **test\\_MappedBase** is a mapped superclass\\; grant access to its entities instead");

        assertThat(classifier.classify(entityPolicy)).isEqualTo(expected);
        assertThat(classifier.classify(attributePolicy)).isEqualTo(expected);
    }

    @Test
    void classify_missingEntity_isNotFound() {
        ResourcePolicyModel policy = policy(ResourcePolicyType.ENTITY, "test_Missing", "read",
                ResourcePolicyEffect.ALLOW);

        assertThat(classifier.classify(policy)).isEqualTo(new OtherPolicyReason(
                "Not found: test_Missing", "Not found\\: **test\\_Missing**"));
    }

    @Test
    void classify_missingAttribute_isNotFound() {
        ResourcePolicyModel policy = policy(ResourcePolicyType.ENTITY_ATTRIBUTE, "test_User.missing", "view",
                ResourcePolicyEffect.ALLOW);

        assertThat(text(policy)).isEqualTo("Not found: test_User.missing");
    }

    @Test
    void classify_wildcardsAndUnregisteredSpecificName_areCells() {
        assertThat(classifier.classify(policy(ResourcePolicyType.ENTITY, "*", "read", ResourcePolicyEffect.ALLOW)))
                .isNull();
        assertThat(classifier.classify(policy(ResourcePolicyType.ENTITY_ATTRIBUTE, "test_User.*", "modify",
                ResourcePolicyEffect.ALLOW))).isNull();
        assertThat(classifier.classify(policy(ResourcePolicyType.ENTITY_ATTRIBUTE, "*.*", "view",
                ResourcePolicyEffect.ALLOW))).isNull();
        assertThat(classifier.classify(policy(ResourcePolicyType.SCREEN, "*", "access", ResourcePolicyEffect.ALLOW)))
                .isNull();
        assertThat(classifier.classify(policy(ResourcePolicyType.MENU, "*", "access", ResourcePolicyEffect.ALLOW)))
                .isNull();
        assertThat(classifier.classify(policy(ResourcePolicyType.SPECIFIC, "*", "access", ResourcePolicyEffect.ALLOW)))
                .isNull();
        assertThat(classifier.classify(policy(ResourcePolicyType.SPECIFIC, "custom.unregistered", "access",
                ResourcePolicyEffect.ALLOW))).isNull();
    }

    String text(ResourcePolicyModel policy) {
        OtherPolicyReason reason = classifier.classify(policy);
        assertThat(reason).isNotNull();
        return reason.text();
    }

    ResourcePolicyModel policy(String type, String resource, String action, String effect) {
        ResourcePolicyModel policy = metadata.create(ResourcePolicyModel.class);
        policy.setType(type);
        policy.setResource(resource);
        policy.setAction(action);
        policy.setEffect(effect);
        return policy;
    }
}
