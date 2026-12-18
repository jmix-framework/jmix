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

import io.jmix.core.EntityStates;
import io.jmix.core.Metadata;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.security.model.ResourceRoleModel;
import io.jmix.securityflowui.impl.role.RoleEditorAccessSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import test_support.SecurityFlowuiTestConfiguration;
import test_support.TestLockedRoleUiAuthenticator;
import test_support.role.TestLockedRoleRowLevelRole;

import static org.assertj.core.api.Assertions.assertThat;

@UiTest(viewBasePackages = {"io.jmix.securityflowui.view", "test_support.view"},
        authenticator = TestLockedRoleUiAuthenticator.class)
@SpringBootTest(classes = {SecurityFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
public class RoleEditorAccessSupportTest {

    @Autowired
    RoleEditorAccessSupport roleEditorAccessSupport;
    @Autowired
    Metadata metadata;
    @Autowired
    EntityStates entityStates;

    @Test
    void isUpdatePermitted_rowLevelPolicyForbidsOneRole_onlyThatRoleIsNotPermitted() {
        assertThat(roleEditorAccessSupport.isUpdatePermitted(createStoredRole(
                TestLockedRoleRowLevelRole.LOCKED_ROLE_CODE))).isFalse();
        assertThat(roleEditorAccessSupport.isUpdatePermitted(createStoredRole("other"))).isTrue();
    }

    ResourceRoleModel createStoredRole(String code) {
        ResourceRoleModel roleModel = metadata.create(ResourceRoleModel.class);
        roleModel.setCode(code);
        entityStates.setNew(roleModel, false);
        return roleModel;
    }
}
