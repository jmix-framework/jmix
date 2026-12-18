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

import io.jmix.core.Messages;
import io.jmix.core.annotation.Internal;
import io.jmix.security.model.EntityAttributePolicyAction;
import io.jmix.security.model.EntityPolicyAction;
import io.jmix.security.model.ResourcePolicyEffect;
import io.jmix.security.model.ResourcePolicyModel;
import io.jmix.security.model.ResourcePolicyType;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static io.jmix.securityflowui.view.resourcerole.permission.PermissionMarkdownUtils.bold;
import static io.jmix.securityflowui.view.resourcerole.permission.PermissionMarkdownUtils.code;

/**
 * Finds the policies of a role that no permission tab shows as a cell, and describes the reason for each.
 */
@Internal
@NullMarked
public class OtherPolicyClassifier {

    private static final Logger log = LoggerFactory.getLogger(OtherPolicyClassifier.class);

    protected static final String WILDCARD = "*";
    protected static final String ALL_ATTRIBUTES = "*.*";
    protected static final Set<String> TYPES_WITH_TAB = Set.of(ResourcePolicyType.ENTITY,
            ResourcePolicyType.ENTITY_ATTRIBUTE, ResourcePolicyType.SCREEN, ResourcePolicyType.MENU,
            ResourcePolicyType.SPECIFIC);

    protected final PermissionTargetsSupport targets;
    protected final Messages messages;
    protected final List<PolicyTypeTab> policyTypeTabs;
    protected final Set<String> typesWithSeveralTabs = new HashSet<>();

    public OtherPolicyClassifier(PermissionTargetsSupport targets, Messages messages,
                                 List<PolicyTypeTab> policyTypeTabs) {
        this.targets = targets;
        this.messages = messages;
        this.policyTypeTabs = policyTypeTabs;
    }

    /**
     * Returns why no permission tab shows the policy as a cell, or {@code null} if a tab does. The reasons are
     * checked in this order: the type, the effect and the action, a menu group, the existence of the target.
     * Wildcard resources and specific permissions unknown to the application are shown by the tabs. A policy of a
     * type that a contributed tab shows gets the reason of that tab.
     */
    @Nullable
    public OtherPolicyReason classify(ResourcePolicyModel policy) {
        String type = policy.getType();
        if (type == null) {
            return reason("otherPolicyReason.noCategoryForType");
        }
        if (!TYPES_WITH_TAB.contains(type)) {
            PolicyTypeTab policyTypeTab = findPolicyTypeTab(type);
            return policyTypeTab != null
                    ? policyTypeTab.fragment().getOtherReason(policy)
                    : reason("otherPolicyReason.noCategoryForType");
        }

        String resource = policy.getResource();
        if (!ResourcePolicyEffect.ALLOW.equals(policy.getEffect())) {
            return reason("otherPolicyReason.notAllow");
        }
        OtherPolicyReason notApplied = getNotAppliedReason(type, resource, policy.getAction());
        if (notApplied != null) {
            return notApplied;
        }
        if (resource == null) {
            return getNotFoundReason(null);
        }
        if (ResourcePolicyType.MENU.equals(type) && targets.isMenuGroup(resource) && !targets.isMenuItem(resource)) {
            return reason("otherPolicyReason.menuGroup");
        }
        return targetExists(type, resource) ? null : getNotFoundReason(resource);
    }

    /**
     * Returns the first contributed tab whose provider supports the type, or {@code null} if there is none.
     */
    @Nullable
    protected PolicyTypeTab findPolicyTypeTab(String type) {
        PolicyTypeTab found = null;
        for (PolicyTypeTab policyTypeTab : policyTypeTabs) {
            if (!policyTypeTab.provider().supports(type)) {
                continue;
            }
            if (found == null) {
                found = policyTypeTab;
            } else {
                if (typesWithSeveralTabs.add(type)) {
                    log.warn("Policy type '{}' is supported by more than one provider with a tab; "
                            + "the first one shows it", type);
                }
                break;
            }
        }
        return found;
    }

    /**
     * Returns why an {@code ALLOW} policy of an entity or an attribute is not applied: its action is not defined for
     * its type, or it is an entity policy on an embeddable or a policy on a mapped superclass.
     *
     * @return the reason, or {@code null} if the policy is applied
     */
    @Nullable
    protected OtherPolicyReason getNotAppliedReason(String type, @Nullable String resource, @Nullable String action) {
        if (ResourcePolicyType.ENTITY.equals(type)) {
            if (!isEntityAction(action)) {
                return reason("otherPolicyReason.notEntityAction", code(action));
            }
            if (resource != null && targets.isEmbeddable(resource)) {
                return reason("otherPolicyReason.embeddable", bold(resource));
            }
            if (resource != null && targets.isMappedSuperclass(resource)) {
                return reason("otherPolicyReason.mappedSuperclass", bold(resource));
            }
        } else if (ResourcePolicyType.ENTITY_ATTRIBUTE.equals(type)) {
            if (!isAttributeAction(action)) {
                return reason("otherPolicyReason.notAttributeAction", code(action));
            }
            String entityName = resource != null ? getEntityName(resource) : null;
            if (entityName != null && targets.isMappedSuperclass(entityName)) {
                return reason("otherPolicyReason.mappedSuperclass", bold(entityName));
            }
        }
        return null;
    }

    protected OtherPolicyReason getNotFoundReason(@Nullable String resource) {
        return reason("otherPolicyReason.notFound", bold(Objects.toString(resource, "")));
    }

    /**
     * Creates a reason from a message of this package, whose parameters are marked for the Markdown of the reason.
     */
    protected OtherPolicyReason reason(String key, Object... params) {
        return OtherPolicyReason.of(messages.formatMessage(OtherPolicyClassifier.class, key, params));
    }

    protected boolean targetExists(String type, String resource) {
        switch (type) {
            case ResourcePolicyType.ENTITY:
                return WILDCARD.equals(resource) || targets.entityHasCells(resource);
            case ResourcePolicyType.ENTITY_ATTRIBUTE:
                return ALL_ATTRIBUTES.equals(resource) || attributeExists(resource);
            case ResourcePolicyType.SCREEN:
                return WILDCARD.equals(resource) || targets.viewExists(resource);
            case ResourcePolicyType.MENU:
                return WILDCARD.equals(resource) || targets.isMenuItem(resource);
            default:
                return true;
        }
    }

    protected boolean attributeExists(String resource) {
        int dotIndex = resource.indexOf('.');
        if (dotIndex < 0) {
            return false;
        }
        return targets.attributeExists(resource.substring(0, dotIndex), resource.substring(dotIndex + 1));
    }

    protected String getEntityName(String attributeResource) {
        int dotIndex = attributeResource.indexOf('.');
        return dotIndex < 0 ? attributeResource : attributeResource.substring(0, dotIndex);
    }

    protected boolean isEntityAction(@Nullable String action) {
        for (EntityPolicyAction entityAction : EntityPolicyAction.values()) {
            if (entityAction.getId().equals(action)) {
                return true;
            }
        }
        return false;
    }

    protected boolean isAttributeAction(@Nullable String action) {
        for (EntityAttributePolicyAction attributeAction : EntityAttributePolicyAction.values()) {
            if (attributeAction.getId().equals(action)) {
                return true;
            }
        }
        return false;
    }
}
