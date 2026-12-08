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

package io.jmix.core;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Resolves the properties an entity class does not declare, for Groovy code. Implemented by an
 * {@link EntityEntryExtraState} of the entity.
 * <p>
 * Groovy code reads and writes a property that the entity class has as a Java property, a field or a Groovy
 * pseudo-property as usual. Any other property, such as {@code entity.attr}, {@code entity.attr = value} or
 * {@code entity['attr']}, is passed to the first extra state of the entity that implements this interface and
 * {@linkplain #supportsProperty(String) supports} the property. Without one, Groovy throws
 * {@link groovy.lang.MissingPropertyException}.
 */
@NullMarked
public interface EntityPropertyResolver {

    /**
     * @param name property name
     * @return {@code true} if this resolver reads and writes the property
     */
    boolean supportsProperty(String name);

    /**
     * Returns the value of a property this resolver {@linkplain #supportsProperty(String) supports}.
     *
     * @param name property name
     * @return property value
     */
    @Nullable
    Object readProperty(String name);

    /**
     * Sets the value of a property this resolver {@linkplain #supportsProperty(String) supports}.
     *
     * @param name  property name
     * @param value new value, as assigned by Groovy code
     */
    void writeProperty(String name, @Nullable Object value);
}
