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
import io.jmix.security.model.EntityAttributePolicyAction;
import io.jmix.security.model.EntityPolicyAction;
import io.jmix.security.model.ResourcePolicyEffect;
import io.jmix.security.model.ResourcePolicyType;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The policies that the base roles of a role hold, indexed by policy type and resource.
 */
@Internal
@NullMarked
public class InheritedPolicies {

    protected final Map<Key, List<Entry>> entries;

    protected InheritedPolicies(Map<Key, List<Entry>> entries) {
        this.entries = entries;
    }

    /**
     * Returns policies without any grant.
     */
    public static InheritedPolicies empty() {
        return new InheritedPolicies(Map.of());
    }

    /**
     * Returns the base roles that grant the target; only {@code allow} policies grant. The resource is matched
     * exactly, so a wildcard is asked for with its own resource string. An entity target is also granted by the
     * {@code all} action, and an attribute target of the {@code view} action by the {@code modify} action.
     *
     * @param type     policy type
     * @param resource policy resource
     * @param action   action, or {@code null} for any action
     * @return the grants, in the order the base roles were visited, without repeats
     */
    public List<InheritedGrant> getGrants(String type, String resource, @Nullable String action) {
        List<Entry> candidates = entries.get(new Key(type, resource));
        if (candidates == null) {
            return List.of();
        }
        List<InheritedGrant> result = new ArrayList<>();
        for (Entry entry : candidates) {
            if (ResourcePolicyEffect.ALLOW.equals(entry.effect())
                    && matches(type, action, entry.action()) && !result.contains(entry.grant())) {
                result.add(entry.grant());
            }
        }
        return result;
    }

    /**
     * Returns the policies of the type that the base roles hold, of any effect.
     *
     * @param type policy type
     * @return the rules without repeats; the rules of one resource are in the order the base roles were visited
     */
    public List<InheritedRule> getRules(String type) {
        Set<InheritedRule> result = new LinkedHashSet<>();
        for (Map.Entry<Key, List<Entry>> mapEntry : entries.entrySet()) {
            if (!mapEntry.getKey().type().equals(type)) {
                continue;
            }
            for (Entry entry : mapEntry.getValue()) {
                result.add(new InheritedRule(mapEntry.getKey().resource(), entry.action(), entry.effect(),
                        entry.grant()));
            }
        }
        return new ArrayList<>(result);
    }

    protected boolean matches(String type, @Nullable String requested, String granted) {
        if (requested == null || requested.equals(granted)) {
            return true;
        }
        if (ResourcePolicyType.ENTITY.equals(type)) {
            return EntityPolicyAction.ALL.getId().equals(granted);
        }
        if (ResourcePolicyType.ENTITY_ATTRIBUTE.equals(type)) {
            return EntityAttributePolicyAction.VIEW.getId().equals(requested)
                    && EntityAttributePolicyAction.MODIFY.getId().equals(granted);
        }
        return false;
    }

    protected record Key(String type, String resource) {
    }

    protected record Entry(String action, String effect, InheritedGrant grant) {
    }

    /**
     * Collects the policies while the base roles are walked.
     */
    static class Builder {

        private final Map<Key, List<Entry>> entries = new HashMap<>();

        void add(String type, String resource, String action, String effect,
                 InheritedGrant grant) {
            entries.computeIfAbsent(new Key(type, resource), k -> new ArrayList<>())
                    .add(new Entry(action, effect, grant));
        }

        InheritedPolicies build() {
            return new InheritedPolicies(entries);
        }
    }
}
