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

import com.google.common.base.Strings;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import io.jmix.core.ExtendedEntities;
import io.jmix.core.JmixModuleDescriptor;
import io.jmix.core.JmixModules;
import io.jmix.core.MessageTools;
import io.jmix.core.Messages;
import io.jmix.core.Metadata;
import io.jmix.core.MetadataTools;
import io.jmix.core.annotation.Internal;
import io.jmix.core.metamodel.model.MetaClass;
import io.jmix.core.metamodel.model.MetaProperty;
import io.jmix.core.security.SpecificPolicyInfoRegistry;
import io.jmix.core.security.SpecificPolicyInfoRegistry.SpecificPolicyInfo;
import io.jmix.flowui.menu.MenuConfig;
import io.jmix.flowui.menu.MenuItem;
import io.jmix.flowui.sys.ViewSupport;
import io.jmix.flowui.view.ViewInfo;
import io.jmix.flowui.view.ViewRegistry;
import io.jmix.security.model.ResourcePolicyType;
import io.jmix.securityflowui.model.DefaultResourcePolicyGroupResolver;
import io.jmix.securityflowui.view.resourcerole.permission.ViewTargetNode.Kind;
import jakarta.annotation.security.DenyAll;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import jakarta.persistence.MappedSuperclass;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;

/**
 * Lists the targets that a resource role can be granted permissions to: entities and their attributes, menu items
 * and views, and specific permissions.
 */
@Internal
@NullMarked
@Component("sec_PermissionTargetsSupport")
public class PermissionTargetsSupport {

    protected static final String WILDCARD = "*";
    protected static final String MENU_PATH = "menu";
    protected static final String OTHER_VIEWS_PATH = "other";

    @Autowired
    protected Metadata metadata;
    @Autowired
    protected MetadataTools metadataTools;
    @Autowired
    protected MessageTools messageTools;
    @Autowired
    protected Messages messages;
    @Autowired
    protected ExtendedEntities extendedEntities;
    @Autowired
    protected JmixModules jmixModules;
    @Autowired
    protected ViewRegistry viewRegistry;
    @Autowired
    protected ViewSupport viewSupport;
    @Autowired
    protected MenuConfig menuConfig;
    @Autowired
    protected SpecificPolicyInfoRegistry specificPolicyInfoRegistry;
    @Autowired
    protected DefaultResourcePolicyGroupResolver groupResolver;

    /**
     * Returns the entities of the application, sorted by title. An entity replaced by another one is represented by
     * the entity that replaces it; mapped superclasses are not listed.
     */
    public List<EntityTarget> getEntityTargets() {
        List<EntityTarget> targets = new ArrayList<>();
        for (MetaClass metaClass : metadata.getSession().getClasses()) {
            if (extendedEntities.getExtendedClass(metaClass) == null && !isMappedSuperclass(metaClass)) {
                targets.add(new EntityTarget(metaClass, messageTools.getEntityCaption(metaClass),
                        isEmbeddable(metaClass), isCurrentProject(metaClass)));
            }
        }
        targets.sort(Comparator.comparing(EntityTarget::title, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(target -> target.metaClass().getName()));
        return targets;
    }

    /**
     * Returns the names of the properties and additional properties of the entity, sorted.
     */
    public List<String> getAttributeNames(MetaClass metaClass) {
        Set<String> names = new TreeSet<>();
        for (MetaProperty property : metaClass.getProperties()) {
            names.add(property.getName());
        }
        for (MetaProperty property : metadataTools.getAdditionalProperties(metaClass)) {
            names.add(property.getName());
        }
        return new ArrayList<>(names);
    }

    /**
     * Returns the tree of menu items and views: the main menu in menu order, without separators, followed by the
     * views that no menu item opens, grouped by the Jmix module of the view, the application module first, and within
     * a module by the entity the view shows.
     */
    public List<ViewTargetNode> getViewTree() {
        ViewTargetNode menuSection = createNode(Kind.MENU_SECTION, MENU_PATH,
                messages.getMessage(PermissionTargetsSupport.class, "viewTargets.menu"));
        Set<String> menuViewIds = new HashSet<>();
        addMenuNodes(menuSection, menuConfig.getRootItems(), menuViewIds);

        ViewTargetNode otherSection = createNode(Kind.OTHER_SECTION, OTHER_VIEWS_PATH,
                messages.getMessage(PermissionTargetsSupport.class, "viewTargets.notInMenu"));
        addOtherViewNodes(otherSection, menuViewIds);

        return List.of(menuSection, otherSection);
    }

    /**
     * Returns the names of the specific permissions known to the application, grouped by the part of the name before
     * the first dot. Groups and names are sorted.
     */
    public List<SpecificTargetGroup> getSpecificGroups() {
        Map<String, Set<String>> namesByGroup = new TreeMap<>();
        for (SpecificPolicyInfo info : specificPolicyInfoRegistry.getSpecificPolicyInfos()) {
            String name = info.getName();
            int dotIndex = name.indexOf('.');
            String group = dotIndex < 0 ? name : name.substring(0, dotIndex);
            namesByGroup.computeIfAbsent(group, key -> new TreeSet<>()).add(name);
        }

        List<SpecificTargetGroup> groups = new ArrayList<>();
        for (Map.Entry<String, Set<String>> entry : namesByGroup.entrySet()) {
            groups.add(new SpecificTargetGroup(entry.getKey(), List.copyOf(entry.getValue())));
        }
        return groups;
    }

    /**
     * Returns whether the specific permission is known to the application.
     */
    public boolean isRegisteredSpecific(String name) {
        for (SpecificPolicyInfo info : specificPolicyInfoRegistry.getSpecificPolicyInfos()) {
            if (name.equals(info.getName())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns whether the entity can be granted operations. An entity replaced by another one counts as the entity
     * that replaces it. Embeddables and mapped superclasses cannot.
     *
     * @param name name of the entity
     */
    public boolean entityHasCells(String name) {
        MetaClass metaClass = findListedEntity(name);
        return metaClass != null && !isEmbeddable(metaClass);
    }

    /**
     * Returns whether the attribute of the entity can be granted. An entity replaced by another one counts as the
     * entity that replaces it; the attributes of mapped superclasses cannot be granted.
     *
     * @param entityName name of the entity
     * @param attribute  name of the attribute, or {@code *} for all attributes of the entity
     */
    public boolean attributeExists(String entityName, String attribute) {
        MetaClass metaClass = findListedEntity(entityName);
        if (metaClass == null) {
            return false;
        }
        return WILDCARD.equals(attribute) || getAttributeNames(metaClass).contains(attribute);
    }

    /**
     * Returns the meta class of the entity, or {@code null} if the application has no entity with the name.
     *
     * @param name name of the entity
     */
    @Nullable
    public MetaClass findMetaClass(String name) {
        return metadata.getSession().findClass(name);
    }

    /**
     * Returns whether the entity is embeddable.
     *
     * @param name name of the entity
     */
    public boolean isEmbeddable(String name) {
        MetaClass metaClass = findMetaClass(name);
        return metaClass != null && isEmbeddable(metaClass);
    }

    /**
     * Returns whether the entity is a mapped superclass.
     *
     * @param name name of the entity
     */
    public boolean isMappedSuperclass(String name) {
        MetaClass metaClass = findMetaClass(name);
        return metaClass != null && isMappedSuperclass(metaClass);
    }

    /**
     * Returns whether the application has a view with the id.
     */
    public boolean viewExists(String id) {
        return viewRegistry.hasView(id);
    }

    /**
     * Returns whether the main menu has a menu item with the id.
     */
    public boolean isMenuItem(String id) {
        return anyMenuItem(menuConfig.getRootItems(),
                item -> !item.isMenu() && !item.isSeparator() && id.equals(item.getId()));
    }

    /**
     * Returns whether the main menu has a menu group with the id.
     */
    public boolean isMenuGroup(String id) {
        return anyMenuItem(menuConfig.getRootItems(), item -> item.isMenu() && id.equals(item.getId()));
    }

    @Nullable
    protected MetaClass findListedEntity(String name) {
        MetaClass metaClass = metadata.getSession().findClass(name);
        if (metaClass == null) {
            return null;
        }
        if (extendedEntities.getExtendedClass(metaClass) != null) {
            metaClass = extendedEntities.getEffectiveMetaClass(metaClass);
        }
        return isMappedSuperclass(metaClass) ? null : metaClass;
    }

    /**
     * Returns the Java class of the entity, or {@code null} for an entity of a dynamic model that has none.
     */
    @Nullable
    protected Class<?> getJavaClass(MetaClass metaClass) {
        return metaClass.getJavaClass();
    }

    protected boolean isEmbeddable(MetaClass metaClass) {
        return getJavaClass(metaClass) != null && metadataTools.isJpaEmbeddable(metaClass);
    }

    protected boolean isMappedSuperclass(MetaClass metaClass) {
        Class<?> javaClass = getJavaClass(metaClass);
        return javaClass != null && javaClass.isAnnotationPresent(MappedSuperclass.class);
    }

    /**
     * Returns whether the entity belongs to the application rather than to the framework or an add-on: its class is in
     * the base package of the application module or under it, or in no Jmix module at all, or it has no class.
     */
    protected boolean isCurrentProject(MetaClass metaClass) {
        Class<?> javaClass = getJavaClass(metaClass);
        if (javaClass == null || findModule(javaClass) == null) {
            return true;
        }
        return isInPackage(javaClass, jmixModules.getLast().getBasePackage());
    }

    protected boolean isInPackage(Class<?> javaClass, String basePackage) {
        String packageName = javaClass.getPackageName();
        return packageName.equals(basePackage) || packageName.startsWith(basePackage + ".");
    }

    /**
     * Returns the Jmix module whose base package is the longest one that contains the class.
     */
    @Nullable
    protected JmixModuleDescriptor findModule(Class<?> javaClass) {
        JmixModuleDescriptor result = null;
        for (JmixModuleDescriptor module : jmixModules.getAll()) {
            String basePackage = module.getBasePackage();
            if (isInPackage(javaClass, basePackage)
                    && (result == null || basePackage.length() > result.getBasePackage().length())) {
                result = module;
            }
        }
        return result;
    }

    protected boolean anyMenuItem(List<MenuItem> items, Predicate<MenuItem> predicate) {
        for (MenuItem item : items) {
            if (predicate.test(item) || anyMenuItem(item.getChildren(), predicate)) {
                return true;
            }
        }
        return false;
    }

    protected void addMenuNodes(ViewTargetNode parent, List<MenuItem> items, Set<String> menuViewIds) {
        for (int i = 0; i < items.size(); i++) {
            MenuItem item = items.get(i);
            if (item.isSeparator()) {
                continue;
            }
            String title = menuConfig.getItemTitle(item);
            if (item.isMenu()) {
                ViewTargetNode group = new ViewTargetNode(Kind.MENU_GROUP, parent.getPath() + "/" + item.getId(),
                        title, null, item.getId(), null, List.of());
                parent.addChild(group);
                addMenuNodes(group, item.getChildren(), menuViewIds);
            } else {
                String viewId = item.getView();
                ViewAccess access = ViewAccess.NONE;
                if (viewId != null) {
                    menuViewIds.add(viewId);
                    ViewInfo viewInfo = viewRegistry.findViewInfo(viewId).orElse(null);
                    if (viewInfo != null) {
                        menuViewIds.add(viewInfo.getId());
                        access = getViewAccess(viewInfo.getControllerClass());
                    }
                }
                parent.addChild(new ViewTargetNode(Kind.MENU_ITEM, parent.getPath() + "/" + i, title, viewId,
                        item.getId(), access.annotation(), access.allowedRoles()));
            }
        }
    }

    protected void addOtherViewNodes(ViewTargetNode section, Set<String> menuViewIds) {
        Map<JmixModuleDescriptor, List<ViewInfo>> viewsByModule = new LinkedHashMap<>();
        List<ViewInfo> viewsWithoutModule = new ArrayList<>();
        for (ViewInfo viewInfo : viewRegistry.getViewInfos()) {
            if (menuViewIds.contains(viewInfo.getId())) {
                continue;
            }
            JmixModuleDescriptor module = findModule(viewInfo.getControllerClass());
            if (module == null) {
                viewsWithoutModule.add(viewInfo);
            } else {
                viewsByModule.computeIfAbsent(module, key -> new ArrayList<>()).add(viewInfo);
            }
        }

        // Modules are sorted from the core to the application, so the application module comes first in reverse.
        List<JmixModuleDescriptor> modules = new ArrayList<>(jmixModules.getAll());
        Collections.reverse(modules);
        for (JmixModuleDescriptor module : modules) {
            List<ViewInfo> views = viewsByModule.get(module);
            if (views != null) {
                ViewTargetNode moduleNode = createNode(Kind.MODULE, section.getPath() + "/" + module.getId(),
                        module.getId());
                addViewNodes(moduleNode, views);
                section.addChild(moduleNode);
            }
        }
        addViewNodes(section, viewsWithoutModule);
    }

    protected void addViewNodes(ViewTargetNode parent, List<ViewInfo> views) {
        Map<MetaClass, List<ViewInfo>> viewsByEntity = new LinkedHashMap<>();
        List<ViewInfo> viewsWithoutEntity = new ArrayList<>();
        for (ViewInfo viewInfo : views) {
            String entityName = groupResolver.resolvePolicyGroup(ResourcePolicyType.SCREEN, viewInfo.getId());
            MetaClass metaClass = entityName == null ? null : metadata.getSession().findClass(entityName);
            if (metaClass == null) {
                viewsWithoutEntity.add(viewInfo);
            } else {
                viewsByEntity.computeIfAbsent(metaClass, key -> new ArrayList<>()).add(viewInfo);
            }
        }

        List<ViewTargetNode> entityNodes = new ArrayList<>();
        for (Map.Entry<MetaClass, List<ViewInfo>> entry : viewsByEntity.entrySet()) {
            MetaClass metaClass = entry.getKey();
            ViewTargetNode entityNode = createNode(Kind.ENTITY, parent.getPath() + "/" + metaClass.getName(),
                    messageTools.getEntityCaption(metaClass));
            addSortedChildren(entityNode, createViewNodes(entityNode, entry.getValue()));
            entityNodes.add(entityNode);
        }
        addSortedChildren(parent, entityNodes);
        addSortedChildren(parent, createViewNodes(parent, viewsWithoutEntity));
    }

    protected List<ViewTargetNode> createViewNodes(ViewTargetNode parent, List<ViewInfo> views) {
        List<ViewTargetNode> nodes = new ArrayList<>();
        for (ViewInfo viewInfo : views) {
            ViewAccess access = getViewAccess(viewInfo.getControllerClass());
            nodes.add(new ViewTargetNode(Kind.VIEW, parent.getPath() + "/" + viewInfo.getId(),
                    getViewTitle(viewInfo), viewInfo.getId(), null, access.annotation(), access.allowedRoles()));
        }
        return nodes;
    }

    protected void addSortedChildren(ViewTargetNode parent, List<ViewTargetNode> children) {
        children.sort(Comparator.comparing(ViewTargetNode::getTitle, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(ViewTargetNode::getPath));
        for (ViewTargetNode child : children) {
            parent.addChild(child);
        }
    }

    protected ViewTargetNode createNode(Kind kind, String path, String title) {
        return new ViewTargetNode(kind, path, title, null, null, null, List.of());
    }

    protected String getViewTitle(ViewInfo viewInfo) {
        String title = viewSupport.getLocalizedTitle(viewInfo);
        return Strings.isNullOrEmpty(title) ? viewInfo.getId() : title;
    }

    /**
     * Returns the access annotation that the view controller or its closest annotated superclass carries, as
     * {@code AccessAnnotationChecker} finds it. {@code DenyAll} leaves the view to its permissions.
     */
    protected ViewAccess getViewAccess(Class<?> controllerClass) {
        Class<?> current = controllerClass;
        while (current != null && current != Object.class) {
            if (current.isAnnotationPresent(DenyAll.class)) {
                return ViewAccess.NONE;
            }
            if (current.isAnnotationPresent(AnonymousAllowed.class)) {
                return new ViewAccess(AnonymousAllowed.class.getSimpleName(), List.of());
            }
            RolesAllowed rolesAllowed = current.getAnnotation(RolesAllowed.class);
            if (rolesAllowed != null) {
                return new ViewAccess(RolesAllowed.class.getSimpleName(), List.of(rolesAllowed.value()));
            }
            if (current.isAnnotationPresent(PermitAll.class)) {
                return new ViewAccess(PermitAll.class.getSimpleName(), List.of());
            }
            current = current.getSuperclass();
        }
        return ViewAccess.NONE;
    }

    /**
     * The access annotation of a view and the roles it allows.
     */
    protected record ViewAccess(@Nullable String annotation, List<String> allowedRoles) {

        static final ViewAccess NONE = new ViewAccess(null, List.of());
    }
}
