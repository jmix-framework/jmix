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

import io.jmix.security.model.ResourceRoleModel;
import io.jmix.security.model.RowLevelBiPredicate;
import io.jmix.security.model.RowLevelPolicyAction;
import io.jmix.security.role.annotation.PredicateRowLevelPolicy;
import io.jmix.security.role.annotation.RowLevelRole;
import org.springframework.context.ApplicationContext;

/**
 * Forbids updating the role {@link #LOCKED_ROLE_CODE}. The code has no test prefix, so the role is not among the test
 * roles whose order the tests check.
 */
@RowLevelRole(name = "Locked role", code = TestLockedRoleRowLevelRole.CODE)
public interface TestLockedRoleRowLevelRole {

    String CODE = "locked-role";
    String LOCKED_ROLE_CODE = "locked";

    @PredicateRowLevelPolicy(entityClass = ResourceRoleModel.class, actions = RowLevelPolicyAction.UPDATE)
    default RowLevelBiPredicate<ResourceRoleModel, ApplicationContext> roleIsNotLocked() {
        return (role, applicationContext) -> !LOCKED_ROLE_CODE.equals(role.getCode());
    }
}
