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
import io.jmix.security.model.ResourcePolicyType;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The state of one permission cell: whether the role grants the target itself, inherits it from a base role, has it
 * covered by a wildcard, or does not grant it.
 *
 * @param kind          the state
 * @param inheritedFrom the base roles that grant the target, also when the role grants it itself; empty if none does
 * @param wildcard      for {@link Kind#WILDCARD}, the text of the wildcard that covers the target: {@link #WILDCARD}
 *                      for an entity operation, {@link #allAttributesOf(String)} or
 *                      {@link #ALL_ATTRIBUTES_OF_ALL_ENTITIES} for an attribute, {@link #ALL_VIEWS} for a view,
 *                      {@link #ALL_MENU_ITEMS} for a menu item and {@link #ALL_SPECIFIC_PERMISSIONS} for a specific
 *                      permission; {@code null} for other states
 */
@Internal
@NullMarked
public record PermissionState(Kind kind, List<InheritedGrant> inheritedFrom, @Nullable String wildcard) {

    /**
     * The resource of a policy that grants every target of its type; also the wildcard of all entities.
     */
    public static final String WILDCARD = "*";

    /**
     * The wildcard of all attributes of all entities.
     */
    public static final String ALL_ATTRIBUTES_OF_ALL_ENTITIES = WILDCARD + "." + WILDCARD;

    /**
     * The wildcard of all views.
     */
    public static final String ALL_VIEWS = ResourcePolicyType.SCREEN + " " + WILDCARD;

    /**
     * The wildcard of all menu items.
     */
    public static final String ALL_MENU_ITEMS = ResourcePolicyType.MENU + " " + WILDCARD;

    /**
     * The wildcard of all specific permissions.
     */
    public static final String ALL_SPECIFIC_PERMISSIONS = ResourcePolicyType.SPECIFIC + " " + WILDCARD;

    /**
     * Returns the wildcard of all attributes of the entity.
     *
     * @param entityName name of the entity, or {@link #WILDCARD} for all entities
     */
    public static String allAttributesOf(String entityName) {
        return entityName + "." + WILDCARD;
    }

    /**
     * Returns whether the wildcard stands for all attributes of an entity or of all entities.
     */
    public static boolean isAllAttributes(String wildcard) {
        return wildcard.endsWith("." + WILDCARD);
    }

    /**
     * Returns whether the permission is in effect, by whatever means.
     */
    public boolean isChecked() {
        return kind != Kind.NOT_GRANTED;
    }

    /**
     * Returns whether a user can change the permission in the role: only a permission that is not granted or that the
     * role grants itself, and only if the role can be edited.
     *
     * @param readOnly whether the role is read-only
     */
    public boolean isEditable(boolean readOnly) {
        return !readOnly && (kind == Kind.NOT_GRANTED || kind == Kind.OWN);
    }

    /**
     * The kind of state.
     */
    public enum Kind {

        /**
         * No policy of the role or its base roles grants the target.
         */
        NOT_GRANTED,

        /**
         * A policy of the role itself grants the target.
         */
        OWN,

        /**
         * Only a base role grants the target.
         */
        INHERITED,

        /**
         * A wildcard policy of the role itself grants the target.
         */
        WILDCARD
    }
}
