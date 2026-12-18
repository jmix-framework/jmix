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
import io.jmix.security.model.EntityAttributePolicyAction;
import io.jmix.security.model.EntityPolicyAction;
import io.jmix.security.model.ResourcePolicyType;
import io.jmix.securityflowui.view.resourcerole.permission.PermissionState.Kind;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;

/**
 * Resolves the state of each permission cell of a role from its own policies and the permissions of its base roles.
 * A wildcard policy of the role itself takes precedence, then a policy of the role for the target itself, then a grant
 * of a base role, explicit or by a wildcard.
 */
@Internal
@NullMarked
public class PermissionStates {

    protected static final String WILDCARD = PermissionState.WILDCARD;

    protected final RolePoliciesEditor editor;
    protected final PermissionTargetsSupport targets;
    protected InheritedPolicies inherited;

    public PermissionStates(RolePoliciesEditor editor, InheritedPolicies inherited, PermissionTargetsSupport targets) {
        this.editor = editor;
        this.inherited = inherited;
        this.targets = targets;
    }

    /**
     * Returns the policies of the base roles.
     */
    public InheritedPolicies getInherited() {
        return inherited;
    }

    /**
     * Replaces the permissions of the base roles, after the base roles of the role have changed.
     */
    public void setInherited(InheritedPolicies inherited) {
        this.inherited = inherited;
    }

    /**
     * Returns the state of an entity operation.
     *
     * @param operation an operation, never {@link EntityPolicyAction#ALL}
     */
    public PermissionState entityOperation(String entityName, EntityPolicyAction operation) {
        if (editor.isEntityOperationGranted(WILDCARD, operation)) {
            return new PermissionState(Kind.WILDCARD, List.of(), WILDCARD);
        }

        List<InheritedGrant> explicit = new ArrayList<>();
        for (String name : editor.getEntityNames(entityName)) {
            addAll(explicit, inherited.getGrants(ResourcePolicyType.ENTITY, name, operation.getId()));
        }
        List<InheritedGrant> wildcard = inherited.getGrants(ResourcePolicyType.ENTITY, WILDCARD, operation.getId());

        return resolve(editor.isEntityOperationGranted(entityName, operation), explicit, wildcard);
    }

    /**
     * Returns the state of an attribute at an access level. The level {@link AttributeAccess#VIEW} is also satisfied
     * by {@link AttributeAccess#MODIFY}.
     *
     * @param level {@link AttributeAccess#VIEW} or {@link AttributeAccess#MODIFY}
     */
    public PermissionState attribute(String entityName, String attribute, AttributeAccess level) {
        String entityWildcard = PermissionState.allAttributesOf(entityName);
        String globalWildcard = PermissionState.ALL_ATTRIBUTES_OF_ALL_ENTITIES;

        if (editor.getAttributeAccess(entityName, WILDCARD).compareTo(level) >= 0) {
            return new PermissionState(Kind.WILDCARD, List.of(), entityWildcard);
        }
        if (editor.getAttributeAccess(WILDCARD, WILDCARD).compareTo(level) >= 0) {
            return new PermissionState(Kind.WILDCARD, List.of(), globalWildcard);
        }

        String action = actionOf(level);
        List<InheritedGrant> explicit = new ArrayList<>();
        List<InheritedGrant> wildcard = new ArrayList<>();
        for (String name : editor.getEntityNames(entityName)) {
            addAll(explicit, inherited.getGrants(ResourcePolicyType.ENTITY_ATTRIBUTE, name + "." + attribute, action));
            addAll(wildcard, inherited.getGrants(ResourcePolicyType.ENTITY_ATTRIBUTE,
                    PermissionState.allAttributesOf(name), action));
        }
        addAll(wildcard, inherited.getGrants(ResourcePolicyType.ENTITY_ATTRIBUTE, globalWildcard, action));

        return resolve(editor.getAttributeAccess(entityName, attribute).compareTo(level) >= 0, explicit, wildcard);
    }

    /**
     * Returns the state of an operation on all entities, as the row of all entities shows it: granted by the role's
     * own {@code *} policy, which may be granted by a base role too, or by a base role only.
     *
     * @param operation an operation, never {@link EntityPolicyAction#ALL}
     */
    public PermissionState entityOperationWildcard(EntityPolicyAction operation) {
        return resolve(editor.isEntityOperationGranted(WILDCARD, operation),
                inherited.getGrants(ResourcePolicyType.ENTITY, WILDCARD, operation.getId()), List.of());
    }

    /**
     * Returns the state of the access to all attributes of an entity, as the row of all attributes shows it. The
     * role's own {@code *.*} policy covers the {@code <entity>.*} row; otherwise the row is granted by the role's own
     * policy, which may be granted by a base role too, or by a base role only. The level {@link AttributeAccess#VIEW}
     * is also satisfied by {@link AttributeAccess#MODIFY}.
     *
     * @param entityName name of the entity, or {@code *} for all attributes of all entities
     * @param level      {@link AttributeAccess#VIEW} or {@link AttributeAccess#MODIFY}
     */
    public PermissionState attributeWildcard(String entityName, AttributeAccess level) {
        String globalWildcard = PermissionState.ALL_ATTRIBUTES_OF_ALL_ENTITIES;
        boolean allEntities = WILDCARD.equals(entityName);

        if (!allEntities && editor.getAttributeAccess(WILDCARD, WILDCARD).compareTo(level) >= 0) {
            return new PermissionState(Kind.WILDCARD, List.of(), globalWildcard);
        }

        String action = actionOf(level);
        List<InheritedGrant> explicit = new ArrayList<>();
        for (String name : editor.getEntityNames(entityName)) {
            addAll(explicit, inherited.getGrants(ResourcePolicyType.ENTITY_ATTRIBUTE,
                    PermissionState.allAttributesOf(name), action));
        }
        List<InheritedGrant> wildcard = allEntities
                ? List.of()
                : inherited.getGrants(ResourcePolicyType.ENTITY_ATTRIBUTE, globalWildcard, action);

        return resolve(editor.getAttributeAccess(entityName, WILDCARD).compareTo(level) >= 0, explicit, wildcard);
    }

    /**
     * Returns whether a base role grants the entity operation explicitly, by a policy named after the entity or after
     * an entity it replaces. A grant by the {@code *} wildcard does not count. Unlike
     * {@link #entityOperation(String, EntityPolicyAction)}, a wildcard of the role itself does not hide the grant.
     *
     * @param operation an operation, never {@link EntityPolicyAction#ALL}
     */
    public boolean isEntityOperationInherited(String entityName, EntityPolicyAction operation) {
        for (String name : editor.getEntityNames(entityName)) {
            if (!inherited.getGrants(ResourcePolicyType.ENTITY, name, operation.getId()).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns whether a base role grants the attribute at the level explicitly, by a policy named after the attribute
     * of the entity or of an entity it replaces. A grant through {@code <entity>.*} or {@code *.*} does not count for
     * a single attribute. Unlike {@link #attribute(String, String, AttributeAccess)}, a wildcard of the role itself
     * does not hide the grant. The level {@link AttributeAccess#VIEW} is also satisfied by
     * {@link AttributeAccess#MODIFY}.
     *
     * @param entityName name of the entity, or {@code *} for all entities
     * @param attribute  name of the attribute, or {@code *} for all attributes
     * @param level      {@link AttributeAccess#VIEW} or {@link AttributeAccess#MODIFY}
     */
    public boolean isAttributeInherited(String entityName, String attribute, AttributeAccess level) {
        String action = actionOf(level);
        for (String name : editor.getEntityNames(entityName)) {
            if (!inherited.getGrants(ResourcePolicyType.ENTITY_ATTRIBUTE, name + "." + attribute, action).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns whether a base role grants a view, a menu item or a specific permission explicitly, by a policy for that
     * resource. A grant by the wildcard of the type does not count. Unlike {@link #view(String)},
     * {@link #menuItem(String)} and {@link #specific(String)}, a wildcard of the role itself does not hide the grant.
     *
     * @param type     {@link ResourcePolicyType#SCREEN}, {@link ResourcePolicyType#MENU} or
     *                 {@link ResourcePolicyType#SPECIFIC}
     * @param resource the id of the view or the menu item, or the name of the specific permission
     */
    public boolean isInherited(String type, String resource) {
        return !inherited.getGrants(type, resource, null).isEmpty();
    }

    /**
     * Returns the state of the permission to open a view.
     */
    public PermissionState view(String viewId) {
        return simple(ResourcePolicyType.SCREEN, viewId, PermissionState.ALL_VIEWS);
    }

    /**
     * Returns the state of the permission to show a menu item.
     */
    public PermissionState menuItem(String menuId) {
        return simple(ResourcePolicyType.MENU, menuId, PermissionState.ALL_MENU_ITEMS);
    }

    /**
     * Returns the state of a specific permission.
     */
    public PermissionState specific(String name) {
        return simple(ResourcePolicyType.SPECIFIC, name, PermissionState.ALL_SPECIFIC_PERMISSIONS);
    }

    /**
     * Returns the state of the wildcard of a type, as its own checkbox shows it: granted by the role's own wildcard
     * policy, which may be granted by a base role too, or by a base role only.
     *
     * @param type {@link ResourcePolicyType#SCREEN}, {@link ResourcePolicyType#MENU} or
     *             {@link ResourcePolicyType#SPECIFIC}
     */
    public PermissionState wildcard(String type) {
        return resolve(editor.isGranted(type, WILDCARD, null), inherited.getGrants(type, WILDCARD, null), List.of());
    }

    /**
     * Returns the strongest access to an attribute that the role and its base roles grant by policies named after the
     * attribute, of the entity or of the entities it replaces. A grant to all attributes does not count.
     *
     * @param entityName name of the entity
     * @param attribute  name of the attribute
     */
    public AttributeAccess attributeAccess(String entityName, String attribute) {
        return stronger(editor.getAttributeAccess(entityName, attribute), inheritedAccess(entityName, attribute));
    }

    /**
     * Returns the attribute access to the entity that the role and its base roles grant.
     */
    public AttributeSummary attributeSummary(String entityName) {
        AttributeAccess all = AttributeAccess.NONE;
        for (String wildcardEntity : List.of(entityName, WILDCARD)) {
            all = stronger(all, editor.getAttributeAccess(wildcardEntity, WILDCARD));
            all = stronger(all, inheritedAccess(wildcardEntity, WILDCARD));
        }

        int modifyCount = 0;
        int viewCount = 0;
        MetaClass metaClass = targets.findMetaClass(entityName);
        if (metaClass != null) {
            for (String attribute : targets.getAttributeNames(metaClass)) {
                AttributeAccess access = attributeAccess(entityName, attribute);
                if (access == AttributeAccess.MODIFY) {
                    modifyCount++;
                } else if (access == AttributeAccess.VIEW) {
                    viewCount++;
                }
            }
        }
        return new AttributeSummary(all, modifyCount, viewCount);
    }

    /**
     * Returns whether a menu item or a menu group is shown to users of the role: a menu item when its menu permission
     * is in effect, a group when any menu item below it is shown.
     */
    public boolean isMenuShown(ViewTargetNode node) {
        if (node.getKind() == ViewTargetNode.Kind.MENU_ITEM) {
            String menuId = node.getMenuId();
            return menuId != null && menuItem(menuId).isChecked();
        }
        for (ViewTargetNode child : node.getChildren()) {
            if (isMenuShown(child)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns whether a menu item shows in the menu but opens a view that the role does not permit.
     */
    public boolean isMenuItemBroken(ViewTargetNode node) {
        String menuId = node.getMenuId();
        String viewId = node.getViewId();
        return node.getKind() == ViewTargetNode.Kind.MENU_ITEM
                && menuId != null && viewId != null
                && menuItem(menuId).isChecked()
                && !view(viewId).isChecked();
    }

    protected PermissionState simple(String type, String resource, String wildcardText) {
        if (editor.isGranted(type, WILDCARD, null)) {
            return new PermissionState(Kind.WILDCARD, List.of(), wildcardText);
        }
        return resolve(editor.isGranted(type, resource, null),
                inherited.getGrants(type, resource, null), inherited.getGrants(type, WILDCARD, null));
    }

    protected PermissionState resolve(boolean own, List<InheritedGrant> explicit, List<InheritedGrant> wildcard) {
        List<InheritedGrant> grants = new ArrayList<>(explicit);
        addAll(grants, wildcard);
        if (own) {
            return new PermissionState(Kind.OWN, grants, null);
        }
        return new PermissionState(grants.isEmpty() ? Kind.NOT_GRANTED : Kind.INHERITED, grants, null);
    }

    protected void addAll(List<InheritedGrant> target, List<InheritedGrant> grants) {
        for (InheritedGrant grant : grants) {
            if (!target.contains(grant)) {
                target.add(grant);
            }
        }
    }

    /**
     * Returns the strongest access that the base roles grant to the attribute by policies named after the entity or
     * after the entities it replaces.
     */
    protected AttributeAccess inheritedAccess(String entityName, String attribute) {
        AttributeAccess access = AttributeAccess.NONE;
        for (String name : editor.getEntityNames(entityName)) {
            String resource = name + "." + attribute;
            if (!inherited.getGrants(ResourcePolicyType.ENTITY_ATTRIBUTE, resource,
                    EntityAttributePolicyAction.MODIFY.getId()).isEmpty()) {
                return AttributeAccess.MODIFY;
            }
            if (!inherited.getGrants(ResourcePolicyType.ENTITY_ATTRIBUTE, resource,
                    EntityAttributePolicyAction.VIEW.getId()).isEmpty()) {
                access = AttributeAccess.VIEW;
            }
        }
        return access;
    }

    protected AttributeAccess stronger(AttributeAccess first, AttributeAccess second) {
        return first.compareTo(second) >= 0 ? first : second;
    }

    protected String actionOf(AttributeAccess level) {
        return level == AttributeAccess.MODIFY
                ? EntityAttributePolicyAction.MODIFY.getId()
                : EntityAttributePolicyAction.VIEW.getId();
    }
}
