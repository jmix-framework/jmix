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

package io.jmix.core.impl.validation;

import io.jmix.core.EntityImportPlanProperty;
import io.jmix.core.validation.RequiresLoadedProperties;
import org.jspecify.annotations.NullMarked;

import java.util.Collections;
import java.util.Map;
import java.util.Set;

/**
 * Attributes that must be loaded for the validation of entities imported by an import plan.
 *
 * @see RequiresLoadedProperties
 * @see RequiredLoadedPropertiesSupport
 */
@NullMarked
public class RequiredLoadedProperties {

    public static final RequiredLoadedProperties EMPTY =
            new RequiredLoadedProperties(Collections.emptySet(), Collections.emptyMap());

    protected final Set<String> paths;
    protected final Map<EntityImportPlanProperty, Set<String>> referencePaths;

    public RequiredLoadedProperties(Set<String> paths, Map<EntityImportPlanProperty, Set<String>> referencePaths) {
        this.paths = paths;
        this.referencePaths = referencePaths;
    }

    /**
     * @return paths to load for an existing entity imported by the plan, relative to this entity
     */
    public Set<String> getPaths() {
        return paths;
    }

    /**
     * @return paths relative to the entity referenced by the given property of the import plan
     */
    public Set<String> getReferencePaths(EntityImportPlanProperty importPlanProperty) {
        return referencePaths.getOrDefault(importPlanProperty, Collections.emptySet());
    }
}
