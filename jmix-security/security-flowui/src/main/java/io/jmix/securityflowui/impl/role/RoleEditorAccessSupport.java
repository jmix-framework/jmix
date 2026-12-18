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

package io.jmix.securityflowui.impl.role;

import io.jmix.core.AccessManager;
import io.jmix.core.EntityStates;
import io.jmix.core.Metadata;
import io.jmix.core.accesscontext.InMemoryCrudEntityContext;
import io.jmix.core.annotation.Internal;
import io.jmix.core.metamodel.model.MetaClass;
import io.jmix.flowui.accesscontext.UiEntityAttributeContext;
import io.jmix.flowui.accesscontext.UiEntityContext;
import io.jmix.security.model.BaseRoleModel;
import io.jmix.security.model.ResourcePolicyModel;
import io.jmix.security.model.ResourceRoleModel;
import io.jmix.security.model.RowLevelPolicyModel;
import io.jmix.securityflowui.view.resourcerole.permission.PolicyAccess;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

/**
 * Tells what the current user may change in the role editors.
 */
@Internal
@Component("sec_RoleEditorAccessSupport")
@NullMarked
public class RoleEditorAccessSupport {

    private static final String RESOURCE_POLICIES_ATTRIBUTE = "resourcePolicies";

    @Autowired
    private AccessManager accessManager;
    @Autowired
    private Metadata metadata;
    @Autowired
    private EntityStates entityStates;
    @Autowired
    private ApplicationContext applicationContext;

    /**
     * Returns whether the user may update the role. The check is the one that a detail view makes when a data loader
     * sets its entity. A role editor has no loader and sets its role before the view starts to listen for it, so the
     * editor makes the check itself. A new role is not checked, as no new entity is.
     *
     * @param roleModel the edited role
     * @return whether the role can be opened for editing
     */
    public boolean isUpdatePermitted(BaseRoleModel roleModel) {
        if (entityStates.isNew(roleModel)) {
            return true;
        }
        MetaClass metaClass = metadata.getClass(roleModel);

        UiEntityContext entityContext = new UiEntityContext(metaClass);
        accessManager.applyRegisteredConstraints(entityContext);

        InMemoryCrudEntityContext inMemoryContext = new InMemoryCrudEntityContext(metaClass, applicationContext);
        accessManager.applyRegisteredConstraints(inMemoryContext);

        return entityContext.isEditPermitted() && inMemoryContext.isUpdatePermitted(roleModel);
    }

    /**
     * Returns what the user may do with the policies of a resource role by the permissions for the policy model: nothing
     * if the user may not modify the attribute of the role that holds the policies.
     *
     * @return what the user may do
     */
    public PolicyAccess getResourcePolicyAccess() {
        UiEntityAttributeContext attributeContext = new UiEntityAttributeContext(
                metadata.getClass(ResourceRoleModel.class), RESOURCE_POLICIES_ATTRIBUTE);
        accessManager.applyRegisteredConstraints(attributeContext);
        if (!attributeContext.canModify()) {
            return PolicyAccess.NONE;
        }

        UiEntityContext entityContext = new UiEntityContext(metadata.getClass(ResourcePolicyModel.class));
        accessManager.applyRegisteredConstraints(entityContext);
        return new PolicyAccess(entityContext.isCreatePermitted(), entityContext.isEditPermitted(),
                entityContext.isDeletePermitted());
    }

    /**
     * Returns whether the user may update the policies of a row-level role.
     *
     * @return whether the policies can be opened for editing
     */
    public boolean isRowLevelPolicyUpdatePermitted() {
        UiEntityContext entityContext = new UiEntityContext(metadata.getClass(RowLevelPolicyModel.class));
        accessManager.applyRegisteredConstraints(entityContext);
        return entityContext.isEditPermitted();
    }
}
