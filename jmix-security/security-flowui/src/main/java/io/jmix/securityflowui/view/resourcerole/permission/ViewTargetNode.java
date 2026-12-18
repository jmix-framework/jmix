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
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A node of the tree of menu items and views that a role can be granted permissions to. Nodes are equal only to
 * themselves.
 */
@Internal
@NullMarked
public final class ViewTargetNode {

    private final Kind kind;
    private final String path;
    private final String title;
    private final @Nullable String viewId;
    private final @Nullable String menuId;
    private final @Nullable String accessAnnotation;
    private final List<String> allowedRoles;
    private final List<ViewTargetNode> children = new ArrayList<>();

    ViewTargetNode(Kind kind, String path, String title, @Nullable String viewId, @Nullable String menuId,
                   @Nullable String accessAnnotation, List<String> allowedRoles) {
        this.kind = kind;
        this.path = path;
        this.title = title;
        this.viewId = viewId;
        this.menuId = menuId;
        this.accessAnnotation = accessAnnotation;
        this.allowedRoles = List.copyOf(allowedRoles);
    }

    public Kind getKind() {
        return kind;
    }

    /**
     * Returns the position of the node in the tree, unique among the nodes of one tree, for example
     * {@code menu/administration/2}.
     */
    public String getPath() {
        return path;
    }

    /**
     * Returns the localized title of the node.
     */
    public String getTitle() {
        return title;
    }

    /**
     * Returns the id of the view that the node opens: set for a view and for a menu item that opens a view.
     */
    @Nullable
    public String getViewId() {
        return viewId;
    }

    /**
     * Returns the id of a menu item or a menu group. Several menu items may share one id.
     */
    @Nullable
    public String getMenuId() {
        return menuId;
    }

    /**
     * Returns the simple name of the access annotation that lets users open the view without a view permission:
     * {@code AnonymousAllowed}, {@code PermitAll} or {@code RolesAllowed}, or {@code null} if there is none.
     */
    @Nullable
    public String getAccessAnnotation() {
        return accessAnnotation;
    }

    /**
     * Returns the roles listed by the {@code RolesAllowed} annotation of the view, or an empty list.
     */
    public List<String> getAllowedRoles() {
        return allowedRoles;
    }

    public List<ViewTargetNode> getChildren() {
        return Collections.unmodifiableList(children);
    }

    void addChild(ViewTargetNode child) {
        children.add(child);
    }

    @Override
    public String toString() {
        return kind + " " + path;
    }

    /**
     * The kind of node.
     */
    public enum Kind {

        /**
         * The section that holds the main menu.
         */
        MENU_SECTION,

        /**
         * A menu group. It has no permission of its own.
         */
        MENU_GROUP,

        /**
         * A menu item that opens a view or calls a bean method.
         */
        MENU_ITEM,

        /**
         * The section that holds the views that no menu item opens.
         */
        OTHER_SECTION,

        /**
         * A Jmix module that the views below it belong to.
         */
        MODULE,

        /**
         * An entity that the views below it show.
         */
        ENTITY,

        /**
         * A view that no menu item opens.
         */
        VIEW
    }
}
