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

/**
 * A policy that a base role holds.
 *
 * @param resource the policy resource
 * @param action   the policy action
 * @param effect   the policy effect, {@code allow} or {@code deny}
 * @param grant    the base role that holds the policy
 */
@Internal
@NullMarked
public record InheritedRule(String resource, String action, String effect, InheritedGrant grant) {
}
