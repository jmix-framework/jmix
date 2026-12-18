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

package test_support.permission;

import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import io.jmix.flowui.fragment.Fragment;
import io.jmix.flowui.fragment.FragmentDescriptor;
import io.jmix.security.model.ResourcePolicyEffect;
import io.jmix.security.model.ResourcePolicyModel;
import io.jmix.securityflowui.view.resourcerole.permission.OtherPolicyReason;
import io.jmix.securityflowui.view.resourcerole.permission.PermissionContext;
import io.jmix.securityflowui.view.resourcerole.permission.PolicyTypePermissionFragment;
import org.jspecify.annotations.Nullable;

import static io.jmix.securityflowui.view.resourcerole.permission.PermissionMarkdownUtils.bold;

/**
 * The tab of {@link TestNotePolicyTypeProvider}: it counts the own {@code ALLOW} policies of its type and sends a
 * policy of any other effect to the Other tab, with a description of its own.
 */
@FragmentDescriptor("test-note-permissions-fragment.xml")
public class TestNotePermissionsFragment extends Fragment<VerticalLayout> implements PolicyTypePermissionFragment {

    @Nullable
    private PermissionContext context;

    @Override
    public void setPermissionContext(PermissionContext context) {
        this.context = context;
    }

    @Override
    public void refresh() {
    }

    @Override
    public int getOwnTargetCount() {
        if (context == null) {
            return 0;
        }
        return (int) context.editor().getContainer().getItems().stream()
                .filter(policy -> TestNotePolicyTypeProvider.TYPE.equals(policy.getType())
                        && ResourcePolicyEffect.ALLOW.equals(policy.getEffect()))
                .count();
    }

    @Nullable
    @Override
    public OtherPolicyReason getOtherReason(ResourcePolicyModel policy) {
        return ResourcePolicyEffect.ALLOW.equals(policy.getEffect())
                ? null
                : OtherPolicyReason.of("Not applied: note " + bold(policy.getResource()) + " is not allowed");
    }
}
