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

import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.badge.BadgeVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.data.renderer.Renderer;
import io.jmix.core.MetadataTools;
import io.jmix.flowui.UiComponents;
import io.jmix.security.model.BaseRoleModel;
import io.jmix.security.model.ResourceRoleModel;
import io.jmix.security.model.RoleSourceType;
import io.jmix.security.model.RowLevelPolicyAction;
import io.jmix.security.model.RowLevelPolicyModel;
import io.jmix.security.model.SecurityScope;
import org.apache.commons.collections4.CollectionUtils;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.function.Function;

/**
 * Shows the source and the scopes of role models and the actions of row-level policies as badges in the role views.
 */
@Component("sec_RoleBadgesSupport")
@NullMarked
public class RoleBadgesSupport {

    @Autowired
    private UiComponents uiComponents;
    @Autowired
    private MetadataTools metadataTools;

    /**
     * Returns a renderer of the source of a role model as a badge: a green one for a role stored in the database, a
     * plain one for a role defined in code.
     *
     * @param <M> the type of the role models
     * @return the renderer
     */
    public <M extends BaseRoleModel> Renderer<M> createSourceRenderer() {
        return new ComponentRenderer<>(roleModel -> {
            RoleSourceType source = roleModel.getSource();
            return source == null ? null : createBadge(metadataTools.format(source), getThemeName(source));
        });
    }

    /**
     * Returns a renderer of the scopes of a resource role model as badges: a plain one for {@link SecurityScope#UI},
     * a green one for {@link SecurityScope#API} and a red one for any other scope.
     *
     * @param <M> the type of the role models
     * @return the renderer
     */
    public <M extends ResourceRoleModel> Renderer<M> createScopesRenderer() {
        return createScopesRenderer(ResourceRoleModel::getScopes);
    }

    /**
     * Returns a renderer of the scopes of a resource role, given by a function of the item, as badges, like
     * {@link #createScopesRenderer()}.
     *
     * @param scopesProvider gives the scopes of the role of an item, or {@code null} if there is no such role
     * @param <E>            the type of the items
     * @return the renderer
     */
    public <E> Renderer<E> createScopesRenderer(Function<E, @Nullable Collection<String>> scopesProvider) {
        return new ComponentRenderer<>(item -> {
            Collection<String> scopes = scopesProvider.apply(item);
            if (CollectionUtils.isEmpty(scopes)) {
                return null;
            }

            HorizontalLayout badges = uiComponents.create(HorizontalLayout.class);
            for (String scope : scopes) {
                badges.add(createBadge(scope, getThemeName(scope)));
            }
            return badges;
        });
    }

    /**
     * Returns a renderer of the action of a row-level policy model as a badge: a green one for
     * {@link RowLevelPolicyAction#CREATE}, a plain one for {@link RowLevelPolicyAction#READ}, a yellow one for
     * {@link RowLevelPolicyAction#UPDATE} and a red one for {@link RowLevelPolicyAction#DELETE}.
     *
     * @return the renderer
     */
    public Renderer<RowLevelPolicyModel> createActionRenderer() {
        return new ComponentRenderer<>(policyModel -> {
            RowLevelPolicyAction action = policyModel.getAction();
            return action == null ? null : createBadge(metadataTools.format(action), getThemeName(action));
        });
    }

    private Badge createBadge(String text, @Nullable String themeName) {
        Badge badge = uiComponents.create(Badge.class);
        badge.setText(text);
        setTheme(badge, themeName);
        return badge;
    }

    private void setTheme(Badge badge, @Nullable String themeName) {
        if (themeName != null) {
            badge.addThemeName(themeName);
        }
    }

    @Nullable
    private String getThemeName(RoleSourceType source) {
        return switch (source) {
            case ANNOTATED_CLASS -> null;
            case DATABASE -> BadgeVariant.SUCCESS.getVariantName();
        };
    }

    @Nullable
    private String getThemeName(RowLevelPolicyAction action) {
        return switch (action) {
            case CREATE -> BadgeVariant.SUCCESS.getVariantName();
            case READ -> null;
            case UPDATE -> BadgeVariant.WARNING.getVariantName();
            case DELETE -> BadgeVariant.ERROR.getVariantName();
        };
    }

    @Nullable
    private String getThemeName(String scope) {
        return switch (scope) {
            case SecurityScope.UI -> null;
            case SecurityScope.API -> BadgeVariant.SUCCESS.getVariantName();
            default -> BadgeVariant.ERROR.getVariantName();
        };
    }
}
