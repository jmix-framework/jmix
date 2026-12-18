/*
 * Copyright 2024 Haulmont.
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

package io.jmix.securityflowui.view.resourcerole;

import io.jmix.core.annotation.Internal;
import io.jmix.flowui.fragment.Fragment;
import io.jmix.flowui.view.StandardDetailView;
import io.jmix.security.model.ResourcePolicyModel;
import io.jmix.securityflowui.view.resourcepolicy.MultipleResourcePolicyModelCreateView;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Interface for supporting additional resource policy types (e.g. that come from add-ons) in the resource role details
 * view. Implementations of this interface provide necessary information for creating and editing resource policies of
 * specific types.
 */
@NullMarked
public interface ResourcePolicyTypeProvider {

    /**
     * Returns the class of the view used for creating new resource policies of the specific type.
     *
     * @return the class of the view for creating new resource policies
     */
    Class<? extends MultipleResourcePolicyModelCreateView> getCreatePolicyViewClass();

    /**
     * Returns the class of the detail view used for editing resource policies of the specific type.
     *
     * @return the class of the detail view for editing resource policies
     */
    Class<? extends StandardDetailView<ResourcePolicyModel>> getEditPolicyViewClass();

    /**
     * Has no effect: an implementation does not need to override this method.
     *
     * @return {@code false}
     * @deprecated The resource role editor shows the effect of every policy on its Other tab; this setting is no longer
     * used.
     */
    @Deprecated(since = "3.2", forRemoval = true)
    default boolean isEffectColumnVisible() {
        return false;
    }

    /**
     * Returns the localized name of the policy supported by this provider.
     *
     * @return the name of the policy
     */
    String getLocalizedPolicyName();

    /**
     * Checks if the provider supports the given resource policy type.
     *
     * @param policyType the type of the resource policy
     * @return true if the provider supports the given type, false otherwise
     */
    boolean supports(String policyType);

    /**
     * Returns the class of the fragment that shows the policies of the type on a tab of its own in the resource role
     * editor. Without such a fragment the policies are listed on the Other tab.
     *
     * @return the class of the fragment, or {@code null} to list the policies on the Other tab
     */
    @Internal
    @Nullable
    default Class<? extends Fragment<?>> getPermissionTabFragmentClass() {
        return null;
    }

    /**
     * Returns the label of the tab that shows the policies of the type in the resource role editor, when
     * {@link #getPermissionTabFragmentClass()} provides one.
     *
     * @return the label of the tab, by default the localized name of the policy
     */
    @Internal
    default String getPermissionTabLabel() {
        return getLocalizedPolicyName();
    }
}
