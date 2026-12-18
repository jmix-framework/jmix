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
import io.jmix.security.model.ResourcePolicy;
import io.jmix.security.model.ResourceRole;
import io.jmix.security.model.RoleSourceType;
import io.jmix.security.role.ResourceRoleRepository;
import io.jmix.security.role.RoleLocalizationSupport;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Collects the permissions that the base roles of a role grant to it.
 */
@Internal
@NullMarked
@Component("sec_RoleInheritanceSupport")
public class RoleInheritanceSupport {

    private static final Logger log = LoggerFactory.getLogger(RoleInheritanceSupport.class);

    @Autowired
    protected ResourceRoleRepository resourceRoleRepository;
    @Autowired
    protected RoleLocalizationSupport roleLocalizationSupport;

    /**
     * Collects the policies of the base roles, with the roles they come through, transitively.
     * Each role is visited once, the base roles of the role first and then their base roles, so a role is reported
     * through the shortest chain. A cycle, a cycle back to the edited role and a code that does not resolve are
     * skipped.
     *
     * @param editedRoleCode the code of the edited role, or {@code null} for a role that is not saved yet
     * @param baseRoleCodes  the codes of the base roles of the edited role
     * @return the policies of the base roles
     */
    public InheritedPolicies collect(@Nullable String editedRoleCode, Collection<String> baseRoleCodes) {
        InheritedPolicies.Builder builder = new InheritedPolicies.Builder();
        Set<String> visited = new HashSet<>();
        if (editedRoleCode != null) {
            visited.add(editedRoleCode);
        }

        Deque<BaseRole> queue = new ArrayDeque<>();
        for (String code : baseRoleCodes) {
            queue.add(new BaseRole(code, List.of()));
        }
        while (!queue.isEmpty()) {
            visit(queue.poll(), queue, visited, builder);
        }
        return builder.build();
    }

    protected void visit(BaseRole baseRole, Deque<BaseRole> queue, Set<String> visited,
                         InheritedPolicies.Builder builder) {
        String code = baseRole.code();
        if (!visited.add(code)) {
            log.debug("Base role '{}' is skipped: it is already visited", code);
            return;
        }
        ResourceRole role = resourceRoleRepository.findRoleByCode(code);
        if (role == null) {
            log.debug("Base role '{}' is skipped: it is not found", code);
            return;
        }
        String name = roleLocalizationSupport.getLocalizedName(role);
        InheritedGrant grant = new InheritedGrant(name, baseRole.via());
        for (ResourcePolicy policy : role.getResourcePolicies()) {
            builder.add(policy.getType(), policy.getResource(), policy.getAction(), policy.getEffect(), grant);
        }
        // The policies of a role defined in code already include those of its parents. A role of another provider may
        // have no set of base roles at all.
        if (role.getChildRoles() != null && !RoleSourceType.ANNOTATED_CLASS.getId().equals(role.getSource())) {
            List<String> childVia = new ArrayList<>(baseRole.via());
            childVia.add(name);
            for (String childCode : role.getChildRoles()) {
                queue.add(new BaseRole(childCode, List.copyOf(childVia)));
            }
        }
    }

    /**
     * A base role to visit.
     *
     * @param code the code of the role
     * @param via  the names of the roles it comes through, the base role of the edited role first
     */
    protected record BaseRole(String code, List<String> via) {
    }
}
