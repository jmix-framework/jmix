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

package io.jmix.securityflowui.view.resourcerole.permission;

import io.jmix.core.annotation.Internal;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * What a permission tab of the resource role editor works with.
 *
 * @param editor         changes the policies of the edited role
 * @param states         resolves the state of each permission of the role
 * @param targets        lists the targets that the role can be granted permissions to
 * @param policyAccess   what the user may do with the policies of the role: nothing if the role is read-only, as a role
 *                       defined in code is
 * @param onChange       to run after the tab has changed a policy of the role in place, so that every tab shows the
 *                       change; adding or removing a policy refreshes the tabs by itself
 * @param policyTypeTabs the tabs that policy type providers contribute, in tab order
 */
@Internal
@NullMarked
public record PermissionContext(RolePoliciesEditor editor,
                                PermissionStates states,
                                PermissionTargetsSupport targets,
                                PolicyAccess policyAccess,
                                Runnable onChange,
                                List<PolicyTypeTab> policyTypeTabs) {

    /**
     * Returns whether a tab that grants and revokes permissions must change nothing. A change there may both add and
     * remove policies, as when one policy replaces another, and a permission granted by mistake is revoked in the same
     * way, so the user needs both rights.
     */
    public boolean readOnly() {
        return !policyAccess.create() || !policyAccess.delete();
    }
}
