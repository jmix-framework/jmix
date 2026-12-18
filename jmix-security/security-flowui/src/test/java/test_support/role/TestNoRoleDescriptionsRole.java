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
 * Grants every view, menu item, specific resource and entity operation, but of the attributes only views the code,
 * the name, the source and the scopes of a resource role model, so the resource role list loses its description
 * column, and the code, the name and the source of a row-level role model. The code has no test prefix, so the role is
 * not among the test roles whose order the tests check.
 */
@ResourceRole(name = "No role descriptions", code = TestNoRoleDescriptionsRole.CODE)
public interface TestNoRoleDescriptionsRole {

    String CODE = "no-role-descriptions";

    @EntityPolicy(entityName = "*", actions = EntityPolicyAction.ALL)
    @EntityAttributePolicy(entityName = "sec_ResourceRoleModel", attributes = {"code", "name", "source", "scopes"},
            action = EntityAttributePolicyAction.VIEW)
    @EntityAttributePolicy(entityName = "sec_RowLevelRoleModel", attributes = {"code", "name", "source"},
            action = EntityAttributePolicyAction.VIEW)
    @ViewPolicy(viewIds = "*")
    @MenuPolicy(menuIds = "*")
    @SpecificPolicy(resources = "*")
    void access();
}
