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
import io.jmix.core.metamodel.model.MetaClass;
import org.jspecify.annotations.NullMarked;

/**
 * An entity that a role can be granted permissions to.
 *
 * @param metaClass      the entity
 * @param title          the localized title of the entity
 * @param embeddable     whether the entity is embeddable, so only its attributes can be granted
 * @param currentProject whether the entity belongs to the application rather than to the framework or an add-on
 */
@Internal
@NullMarked
public record EntityTarget(MetaClass metaClass, String title, boolean embeddable, boolean currentProject) {
}
