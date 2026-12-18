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

package test_support.role;

import io.jmix.security.model.EntityAttributePolicyAction;
import io.jmix.security.model.EntityPolicyAction;
import io.jmix.security.role.annotation.EntityAttributePolicy;
import io.jmix.security.role.annotation.EntityPolicy;
import io.jmix.security.role.annotation.ResourceRole;
import io.jmix.security.role.annotation.SpecificPolicy;
import io.jmix.securityflowui.role.annotation.MenuPolicy;
import io.jmix.securityflowui.role.annotation.ViewPolicy;

/**
 * Grants all that the role editors need, the stored entities and all the attributes included, but updating and deleting
 * the policies of a role. The code has no test prefix, so the role is not among the test roles whose order the
 * tests check.
 */
@ResourceRole(name = "Policy creator", code = TestPolicyCreatorRole.CODE)
public interface TestPolicyCreatorRole {

    String CODE = "policy-creator";

    @EntityPolicy(entityName = "sec_ResourceRoleModel", actions = EntityPolicyAction.ALL)
    @EntityPolicy(entityName = "sec_ResourcePolicyModel",
            actions = {EntityPolicyAction.CREATE, EntityPolicyAction.READ})
    @EntityPolicy(entityName = "sec_RowLevelRoleModel", actions = EntityPolicyAction.ALL)
    @EntityPolicy(entityName = "sec_RowLevelPolicyModel",
            actions = {EntityPolicyAction.CREATE, EntityPolicyAction.READ})
    @EntityPolicy(entityName = "sec_ResourceRoleEntity", actions = EntityPolicyAction.ALL)
    @EntityPolicy(entityName = "sec_ResourcePolicyEntity", actions = EntityPolicyAction.ALL)
    @EntityPolicy(entityName = "sec_RowLevelRoleEntity", actions = EntityPolicyAction.ALL)
    @EntityPolicy(entityName = "sec_RowLevelPolicyEntity", actions = EntityPolicyAction.ALL)
    @EntityAttributePolicy(entityName = "*", attributes = "*", action = EntityAttributePolicyAction.MODIFY)
    @ViewPolicy(viewIds = "*")
    @MenuPolicy(menuIds = "*")
    @SpecificPolicy(resources = "*")
    void access();
}
