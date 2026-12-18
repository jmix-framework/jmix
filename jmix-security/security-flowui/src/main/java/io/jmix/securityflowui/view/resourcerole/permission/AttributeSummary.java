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
 * The attribute access of a role to one entity, for the summary shown with the entity.
 *
 * @param all         the access to every attribute that the role or its base roles grant through
 *                    {@code <entity>.*} or {@code *.*}, the strongest of them
 * @param modifyCount the number of attributes that the role or its base roles grant individually with
 *                    {@link AttributeAccess#MODIFY}
 * @param viewCount   the number of attributes that the role or its base roles grant individually with
 *                    {@link AttributeAccess#VIEW} and not with {@link AttributeAccess#MODIFY}; an attribute is
 *                    counted once, at its strongest access
 */
@Internal
@NullMarked
public record AttributeSummary(AttributeAccess all, int modifyCount, int viewCount) {
}
