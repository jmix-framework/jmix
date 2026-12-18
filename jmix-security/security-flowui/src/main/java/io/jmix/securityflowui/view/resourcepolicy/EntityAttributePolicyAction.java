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

package io.jmix.securityflowui.view.resourcepolicy;

import io.jmix.core.metamodel.datatype.EnumClass;

/**
 * Attribute operations offered by the entity attribute resource policy view.
 *
 * @deprecated Used only by {@link EntityAttributeResourcePolicyModelDetailView}, which is deprecated for removal.
 * Use {@link io.jmix.security.model.EntityAttributePolicyAction} instead.
 */
@Deprecated(since = "3.2", forRemoval = true)
public enum EntityAttributePolicyAction implements EnumClass<String> {

    VIEW(io.jmix.security.model.EntityAttributePolicyAction.VIEW.getId()),
    MODIFY(io.jmix.security.model.EntityAttributePolicyAction.MODIFY.getId());

    private final String id;

    EntityAttributePolicyAction(String id) {
        this.id = id;
    }

    @Override
    public String getId() {
        return id;
    }
}
