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
import io.jmix.securityflowui.view.resourcerole.ResourcePolicyTypeProvider;
import org.jspecify.annotations.NullMarked;

/**
 * A tab of the resource role editor that a policy type provider contributes.
 *
 * @param provider the provider that contributes the tab and tells which policy types it shows
 * @param fragment the content of the tab
 */
@Internal
@NullMarked
public record PolicyTypeTab(ResourcePolicyTypeProvider provider, PolicyTypePermissionFragment fragment) {
}
