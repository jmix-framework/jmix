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

import static io.jmix.securityflowui.view.resourcerole.permission.PermissionMarkdownUtils.toMarkdown;
import static io.jmix.securityflowui.view.resourcerole.permission.PermissionMarkdownUtils.toText;

/**
 * Why no permission tab shows a policy of a role as a cell, as the Other tab describes it.
 *
 * @param text     the description shown in the Description column
 * @param markdown the same description as Markdown, shown in the popover of the cell
 */
@Internal
@NullMarked
public record OtherPolicyReason(String text, String markdown) {

    /**
     * Creates a reason from a description whose inserted values are marked with
     * {@link PermissionMarkdownUtils#bold(String)} or {@link PermissionMarkdownUtils#code(String)}.
     *
     * @param description the description
     * @return the reason
     */
    public static OtherPolicyReason of(String description) {
        return new OtherPolicyReason(toText(description), toMarkdown(description));
    }
}
