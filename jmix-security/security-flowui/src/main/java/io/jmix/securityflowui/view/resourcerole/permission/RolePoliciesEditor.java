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

import io.jmix.core.ExtendedEntities;
import io.jmix.core.Metadata;
import io.jmix.core.annotation.Internal;
import io.jmix.core.metamodel.model.MetaClass;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.model.DataContext;
import io.jmix.security.model.EntityAttributePolicyAction;
import io.jmix.security.model.EntityPolicyAction;
import io.jmix.security.model.ResourcePolicyEffect;
import io.jmix.security.model.ResourcePolicyModel;
import io.jmix.security.model.ResourcePolicyType;
import io.jmix.securityflowui.model.DefaultResourcePolicyGroupResolver;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Grants and revokes permissions of a role by adding and removing its {@link ResourcePolicyModel} instances in a
 * collection container. Granting a permission that was revoked by the same editor restores the removed policy, so a
 * revoke followed by a grant leaves no unsaved change. The container reports each grant or revoke as one refresh,
 * however many policies it adds and removes.
 */
@Internal
@NullMarked
public class RolePoliciesEditor {

    protected static final List<EntityPolicyAction> OPERATIONS = List.of(EntityPolicyAction.CREATE,
            EntityPolicyAction.READ, EntityPolicyAction.UPDATE, EntityPolicyAction.DELETE);

    protected final CollectionContainer<ResourcePolicyModel> container;
    protected final DataContext dataContext;
    protected final Metadata metadata;
    protected final DefaultResourcePolicyGroupResolver groupResolver;
    protected final ExtendedEntities extendedEntities;

    protected final Map<PolicyKey, ResourcePolicyModel> removedPolicies = new HashMap<>();
    protected int changeDepth;
    protected boolean policiesChanged;

    public RolePoliciesEditor(CollectionContainer<ResourcePolicyModel> container,
                              DataContext dataContext,
                              Metadata metadata,
                              DefaultResourcePolicyGroupResolver groupResolver,
                              ExtendedEntities extendedEntities) {
        this.container = container;
        this.dataContext = dataContext;
        this.metadata = metadata;
        this.groupResolver = groupResolver;
        this.extendedEntities = extendedEntities;
    }

    /**
     * Returns the container that holds the policies of the role.
     */
    public CollectionContainer<ResourcePolicyModel> getContainer() {
        return container;
    }

    /**
     * Returns the data context that tracks the changes of the policies of the role.
     */
    public DataContext getDataContext() {
        return dataContext;
    }

    /**
     * Makes several changes of the policies that the container reports as one refresh, so that the tabs show them once.
     * The container reports nothing if no policy is added or removed. Changes can be nested.
     */
    protected void change(Runnable changes) {
        if (changeDepth++ == 0) {
            policiesChanged = false;
            container.mute();
        }
        try {
            changes.run();
        } finally {
            if (--changeDepth == 0) {
                container.unmute(policiesChanged
                        ? CollectionContainer.UnmuteEventsMode.FIRE_REFRESH_EVENT
                        : CollectionContainer.UnmuteEventsMode.SILENT);
            }
        }
    }

    /**
     * Returns the {@code ALLOW} policies of the role for the target, whatever their action.
     */
    public List<ResourcePolicyModel> getOwnGrants(String type, String resource) {
        List<ResourcePolicyModel> grants = new ArrayList<>();
        for (ResourcePolicyModel policy : container.getItems()) {
            if (isGrantOf(policy, type, resource)) {
                grants.add(policy);
            }
        }
        return grants;
    }

    /**
     * Returns the targets of the type that the role has an {@code ALLOW} policy for, in the order of the policies.
     */
    public Set<String> getGrantedResources(String type) {
        Set<String> resources = new LinkedHashSet<>();
        for (ResourcePolicyModel policy : container.getItems()) {
            if (Objects.equals(policy.getType(), type) && ResourcePolicyEffect.ALLOW.equals(policy.getEffect())
                    && policy.getResource() != null) {
                resources.add(policy.getResource());
            }
        }
        return resources;
    }

    /**
     * Returns whether the role has an {@code ALLOW} policy for the target and the action.
     *
     * @param action an action, or {@code null} for any action
     */
    public boolean isGranted(String type, String resource, @Nullable String action) {
        for (ResourcePolicyModel policy : getOwnGrants(type, resource)) {
            if (action == null || Objects.equals(policy.getAction(), action)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Grants the permission. Does nothing if it is already granted.
     */
    public void grant(String type, String resource, String action) {
        grant(type, resource, action, () -> groupResolver.resolvePolicyGroup(type, resource));
    }

    /**
     * Returns whether the role grants the operation on the entity, by an own policy of this operation or of
     * {@link EntityPolicyAction#ALL}. A policy named after the original entity of a replaced entity counts for the
     * entity that replaces it.
     *
     * @param entityName name of the entity
     * @param operation  an operation, never {@link EntityPolicyAction#ALL}
     */
    public boolean isEntityOperationGranted(String entityName, EntityPolicyAction operation) {
        for (String name : getEntityNames(entityName)) {
            if (isGranted(ResourcePolicyType.ENTITY, name, operation.getId())
                    || isGranted(ResourcePolicyType.ENTITY, name, EntityPolicyAction.ALL.getId())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Grants or revokes the entity operation. Revoking one operation that is granted by a stored {@code all} policy
     * replaces that policy with policies of the remaining operations. Revoking removes the policies named after the
     * original entity of a replaced entity as well, and granting restores such a policy if this editor removed it.
     *
     * @param entityName name of the entity
     * @param operation  an operation, never {@link EntityPolicyAction#ALL}
     * @param granted    {@code true} to grant the operation, {@code false} to revoke it
     * @throws IllegalArgumentException if the operation is {@link EntityPolicyAction#ALL}
     */
    public void setEntityOperation(String entityName, EntityPolicyAction operation, boolean granted) {
        if (operation == EntityPolicyAction.ALL) {
            throw new IllegalArgumentException(
                    "Operation must be a single " + EntityPolicyAction.class.getSimpleName() + ", not ALL");
        }

        if (granted) {
            if (!isEntityOperationGranted(entityName, operation)) {
                grant(ResourcePolicyType.ENTITY, List.copyOf(getEntityNames(entityName)), operation.getId(),
                        () -> groupResolver.resolvePolicyGroup(ResourcePolicyType.ENTITY, entityName));
            }
            return;
        }

        change(() -> {
            for (String name : getEntityNames(entityName)) {
                revoke(ResourcePolicyType.ENTITY, name, operation.getId());
                splitAll(name, operation);
            }
        });
    }

    /**
     * Returns the strongest access the role grants to the attribute by its own policies. A policy named after the
     * original entity of a replaced entity counts for the entity that replaces it.
     *
     * @param entityName name of the entity, or {@code *} for all entities
     * @param attribute  name of the attribute, or {@code *} for all attributes
     */
    public AttributeAccess getAttributeAccess(String entityName, String attribute) {
        AttributeAccess access = AttributeAccess.NONE;
        for (String resource : getAttributeResources(entityName, attribute)) {
            if (isGranted(ResourcePolicyType.ENTITY_ATTRIBUTE, resource, EntityAttributePolicyAction.MODIFY.getId())) {
                return AttributeAccess.MODIFY;
            }
            if (isGranted(ResourcePolicyType.ENTITY_ATTRIBUTE, resource, EntityAttributePolicyAction.VIEW.getId())) {
                access = AttributeAccess.VIEW;
            }
        }
        return access;
    }

    /**
     * Sets the access to the attribute, leaving at most one own policy for it. The policies named after the original
     * entity of a replaced entity are replaced as well; a new policy is named after the entity itself, unless a policy
     * that this editor removed is restored.
     *
     * @param entityName           name of the entity, or {@code *} for all entities
     * @param attribute            name of the attribute, or {@code *} for all attributes
     * @param viewGrantedElsewhere whether a base role or a wildcard grants viewing the attribute, so that
     *                             {@link AttributeAccess#VIEW} needs no own policy
     */
    public void setAttributeAccess(String entityName, String attribute, AttributeAccess access,
                                   boolean viewGrantedElsewhere) {
        List<String> resources = getAttributeResources(entityName, attribute);
        String modify = EntityAttributePolicyAction.MODIFY.getId();
        String view = EntityAttributePolicyAction.VIEW.getId();

        change(() -> {
            switch (access) {
                case NONE -> revokeAttribute(resources);
                case MODIFY -> keepOnly(resources, modify, null);
                case VIEW -> {
                    if (viewGrantedElsewhere) {
                        revokeAttribute(resources);
                    } else {
                        ResourcePolicyModel replaced = getOwnAttributeGrants(resources).stream()
                                .filter(policy -> modify.equals(policy.getAction()))
                                .findFirst()
                                .orElse(null);
                        keepOnly(resources, view, replaced);
                    }
                }
            }
        });
    }

    /**
     * Keeps one own policy of the action among the resources and removes the others. If none is kept, grants the
     * action on the resources.
     */
    protected void keepOnly(List<String> resources, String action, @Nullable ResourcePolicyModel replaced) {
        boolean kept = false;
        for (ResourcePolicyModel policy : getOwnAttributeGrants(resources)) {
            if (!kept && action.equals(policy.getAction())) {
                kept = true;
            } else {
                removePolicy(policy);
            }
        }
        if (!kept) {
            String resource = resources.get(0);
            if (replaced != null) {
                String group = replaced.getPolicyGroup();
                grant(ResourcePolicyType.ENTITY_ATTRIBUTE, resources, action, () -> group);
            } else {
                grant(ResourcePolicyType.ENTITY_ATTRIBUTE, resources, action,
                        () -> groupResolver.resolvePolicyGroup(ResourcePolicyType.ENTITY_ATTRIBUTE, resource));
            }
        }
    }

    protected void revokeAttribute(List<String> resources) {
        for (String resource : resources) {
            revoke(ResourcePolicyType.ENTITY_ATTRIBUTE, resource, null);
        }
    }

    protected List<ResourcePolicyModel> getOwnAttributeGrants(List<String> resources) {
        List<ResourcePolicyModel> grants = new ArrayList<>();
        for (String resource : resources) {
            grants.addAll(getOwnGrants(ResourcePolicyType.ENTITY_ATTRIBUTE, resource));
        }
        return grants;
    }

    /**
     * Returns the resources of the attribute named after the entity and after the entities it replaces, the entity
     * itself first.
     */
    protected List<String> getAttributeResources(String entityName, String attribute) {
        List<String> resources = new ArrayList<>();
        for (String name : getEntityNames(entityName)) {
            resources.add(attributeResource(name, attribute));
        }
        return resources;
    }

    protected void splitAll(String resource, EntityPolicyAction revoked) {
        for (ResourcePolicyModel all : getOwnGrants(ResourcePolicyType.ENTITY, resource)) {
            if (!EntityPolicyAction.ALL.getId().equals(all.getAction())) {
                continue;
            }
            removePolicy(all);
            String group = all.getPolicyGroup();
            for (EntityPolicyAction remaining : OPERATIONS) {
                if (remaining != revoked && !isGranted(ResourcePolicyType.ENTITY, resource, remaining.getId())) {
                    grant(ResourcePolicyType.ENTITY, resource, remaining.getId(), () -> group);
                }
            }
        }
    }

    /**
     * Returns the names of the entity and of the entities it replaces.
     */
    public Set<String> getEntityNames(String entityName) {
        Set<String> names = new LinkedHashSet<>();
        names.add(entityName);

        MetaClass metaClass = metadata.findClass(entityName);
        while (metaClass != null) {
            metaClass = extendedEntities.getOriginalMetaClass(metaClass);
            if (metaClass != null) {
                names.add(metaClass.getName());
            }
        }
        return names;
    }

    protected String attributeResource(String entityName, String attribute) {
        return entityName + "." + attribute;
    }

    /**
     * Revokes the permission by removing the {@code ALLOW} policies of the target.
     *
     * @param action an action, or {@code null} for any action
     */
    public void revoke(String type, String resource, @Nullable String action) {
        change(() -> {
            for (ResourcePolicyModel policy : getOwnGrants(type, resource)) {
                if (action == null || Objects.equals(policy.getAction(), action)) {
                    removePolicy(policy);
                }
            }
        });
    }

    /**
     * Sets the effect of the rule, leaving at most one own policy of the type, resource and action: one with the
     * effect, or none for {@code null}. Does nothing if the role already has exactly that. A policy of the effect that
     * this editor removed earlier is restored instead of creating a new one.
     *
     * @param type        policy type
     * @param resource    policy resource
     * @param action      policy action
     * @param effect      {@link ResourcePolicyEffect#ALLOW}, {@link ResourcePolicyEffect#DENY}, or {@code null} for no
     *                    policy
     * @param policyGroup the group of a new policy
     */
    public void setEffect(String type, String resource, String action, @Nullable String effect,
                          @Nullable String policyGroup) {
        List<ResourcePolicyModel> own = new ArrayList<>();
        for (ResourcePolicyModel policy : container.getItems()) {
            if (Objects.equals(policy.getType(), type) && Objects.equals(policy.getResource(), resource)
                    && Objects.equals(policy.getAction(), action)) {
                own.add(policy);
            }
        }
        if (own.size() == (effect == null ? 0 : 1)
                && (effect == null || Objects.equals(own.get(0).getEffect(), effect))) {
            return;
        }

        change(() -> {
            boolean kept = false;
            for (ResourcePolicyModel policy : own) {
                if (!kept && effect != null && Objects.equals(policy.getEffect(), effect)) {
                    kept = true;
                } else {
                    removePolicy(policy);
                }
            }
            if (!kept && effect != null) {
                if (!restorePolicy(new PolicyKey(type, resource, action, effect))) {
                    ResourcePolicyModel policy = createPolicy(type, resource, action, policyGroup);
                    policy.setEffect(effect);
                    addPolicy(policy);
                }
            }
        });
    }

    protected void grant(String type, String resource, String action, Supplier<@Nullable String> group) {
        grant(type, List.of(resource), action, group);
    }

    /**
     * Grants the action on the first of the resources, which name one target, unless one of them has it already.
     * A policy of the action that this editor removed from any of the resources is restored instead of creating a new
     * one, looking at the resources in their order.
     */
    protected void grant(String type, List<String> resources, String action, Supplier<@Nullable String> group) {
        for (String resource : resources) {
            if (isGranted(type, resource, action)) {
                return;
            }
        }

        for (String resource : resources) {
            if (restorePolicy(new PolicyKey(type, resource, action, ResourcePolicyEffect.ALLOW))) {
                return;
            }
        }
        addPolicy(createPolicy(type, resources.get(0), action, group.get()));
    }

    /**
     * Adds the policy that this editor removed back to the role. A policy whose removal has been saved since then is
     * not restored, as the store of the roles no longer has it, so a new policy is needed instead.
     *
     * @return whether the policy is restored
     */
    protected boolean restorePolicy(PolicyKey key) {
        ResourcePolicyModel removed = removedPolicies.remove(key);
        if (removed == null || !dataContext.isRemoved(removed)) {
            return false;
        }
        dataContext.evict(removed);
        addPolicy(dataContext.merge(removed));
        return true;
    }

    protected boolean isGrantOf(ResourcePolicyModel policy, String type, String resource) {
        return Objects.equals(policy.getType(), type)
                && Objects.equals(policy.getResource(), resource)
                && ResourcePolicyEffect.ALLOW.equals(policy.getEffect());
    }

    protected void addPolicy(ResourcePolicyModel policy) {
        change(() -> {
            container.getMutableItems().add(policy);
            policiesChanged = true;
        });
    }

    protected void removePolicy(ResourcePolicyModel policy) {
        change(() -> {
            container.getMutableItems().remove(policy);
            dataContext.remove(policy);
            policiesChanged = true;
        });
        removedPolicies.put(
                new PolicyKey(policy.getType(), policy.getResource(), policy.getAction(), policy.getEffect()), policy);
    }

    protected ResourcePolicyModel createPolicy(String type, String resource, String action,
                                               @Nullable String policyGroup) {
        ResourcePolicyModel policy = dataContext.create(ResourcePolicyModel.class);
        policy.setType(type);
        policy.setResource(resource);
        policy.setAction(action);
        policy.setEffect(ResourcePolicyEffect.ALLOW);
        policy.setPolicyGroup(policyGroup);
        return policy;
    }

    protected record PolicyKey(String type, String resource, @Nullable String action, @Nullable String effect) {
    }
}
