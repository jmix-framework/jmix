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
import io.jmix.security.model.ResourcePolicyModel;
import io.jmix.securityflowui.view.resourcerole.ResourcePolicyTypeProvider;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * A tab of the resource role editor that a policy type provider contributes to show the policies of its types.
 *
 * @see ResourcePolicyTypeProvider#getPermissionTabFragmentClass()
 */
@Internal
@NullMarked
public interface PolicyTypePermissionFragment extends PermissionFragment {

    /**
     * Returns why the tab cannot show a policy of a type its provider supports, or {@code null} if it shows it. The
     * Other tab lists such a policy with the description of the reason, which the tab words itself, see
     * {@link OtherPolicyReason#of(String)}. Called only after {@code setPermissionContext}, and after the fragment's
     * own {@code refresh} when the policies change.
     */
    @Nullable
    OtherPolicyReason getOtherReason(ResourcePolicyModel policy);
}
