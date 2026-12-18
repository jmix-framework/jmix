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
 * A permission that a base role grants to the edited role.
 *
 * @param roleName the localized name of the base role whose policy grants the permission
 * @param via      the localized names of the base roles in between, from the edited role down to {@code roleName};
 *                 empty for a base role the edited role has directly
 */
@Internal
@NullMarked
public record InheritedGrant(String roleName, List<String> via) {
}
