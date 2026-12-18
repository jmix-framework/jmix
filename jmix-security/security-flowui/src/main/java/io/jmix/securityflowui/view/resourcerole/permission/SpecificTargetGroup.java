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
 * Specific permissions whose names start with the same prefix.
 *
 * @param name        the part of the names before the first dot, or the whole name of a name without a dot
 * @param policyNames the names of the specific permissions, sorted
 */
@Internal
@NullMarked
public record SpecificTargetGroup(String name, List<String> policyNames) {
}
