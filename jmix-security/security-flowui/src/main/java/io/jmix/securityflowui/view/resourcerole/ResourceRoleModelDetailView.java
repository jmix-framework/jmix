/*
 * Copyright 2022 Haulmont.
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

package io.jmix.securityflowui.view.resourcerole;

import com.google.common.collect.Sets;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.badge.BadgeVariant;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.data.renderer.Renderer;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import io.jmix.core.ExtendedEntities;
import io.jmix.core.Metadata;
import io.jmix.core.MetadataTools;
import io.jmix.core.SaveContext;
import io.jmix.flowui.Fragments;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.UiComponents;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.component.multiselectcombobox.JmixMultiSelectComboBox;
import io.jmix.flowui.component.tabsheet.JmixTabSheet;
import io.jmix.flowui.component.textarea.JmixTextArea;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.component.validation.ValidationErrors;
import io.jmix.flowui.component.valuepicker.JmixValuePicker;
import io.jmix.flowui.exception.ValidationException;
import io.jmix.flowui.fragment.Fragment;
import io.jmix.flowui.model.*;
import io.jmix.flowui.view.*;
import io.jmix.flowui.view.navigation.UrlParamSerializer;
import io.jmix.security.model.*;
import io.jmix.security.role.ResourceRoleRepository;
import io.jmix.security.role.RoleLocalizationSupport;
import io.jmix.security.role.RolePersistence;
import io.jmix.securityflowui.impl.role.LocalizedRoleColumnsSupport;
import io.jmix.securityflowui.impl.role.RoleBadgesSupport;
import io.jmix.securityflowui.impl.role.RoleEditorAccessSupport;
import io.jmix.securityflowui.model.DefaultResourcePolicyGroupResolver;
import io.jmix.securityflowui.view.resourcerole.permission.EntityPermissionsFragment;
import io.jmix.securityflowui.view.resourcerole.permission.OtherPoliciesFragment;
import io.jmix.securityflowui.view.resourcerole.permission.PermissionContext;
import io.jmix.securityflowui.view.resourcerole.permission.PermissionFragment;
import io.jmix.securityflowui.view.resourcerole.permission.PermissionStates;
import io.jmix.securityflowui.view.resourcerole.permission.PermissionTargetsSupport;
import io.jmix.securityflowui.view.resourcerole.permission.PolicyAccess;
import io.jmix.securityflowui.view.resourcerole.permission.PolicyTypePermissionFragment;
import io.jmix.securityflowui.view.resourcerole.permission.PolicyTypeTab;
import io.jmix.securityflowui.view.resourcerole.permission.RoleInheritanceSupport;
import io.jmix.securityflowui.view.resourcerole.permission.RolePoliciesEditor;
import io.jmix.securityflowui.view.resourcerole.permission.SpecificPermissionsFragment;
import io.jmix.securityflowui.view.resourcerole.permission.ViewPermissionsFragment;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.*;
import java.util.stream.Collectors;

@RouteAlias(value = "sec/resourcerolemodels/:code", layout = DefaultMainViewParent.class)
@Route(value = "sec/resource-role-models/:code", layout = DefaultMainViewParent.class)
@ViewController("sec_ResourceRoleModel.detail")
@ViewDescriptor("resource-role-model-detail-view.xml")
@EditedEntityContainer("roleModelDc")
public class ResourceRoleModelDetailView extends StandardDetailView<ResourceRoleModel> {

    private static final Logger log = LoggerFactory.getLogger(ResourceRoleModelDetailView.class);

    public static final String ROUTE_PARAM_NAME = "code";

    @ViewComponent
    private JmixTabSheet fieldsTabSheet;
    @ViewComponent
    private Tab generalTab;
    @ViewComponent
    private Tab descriptionTab;
    @ViewComponent
    private TypedTextField<String> codeField;
    @ViewComponent
    private JmixValuePicker<String> localizedNamesField;
    @ViewComponent
    private JmixValuePicker<String> localizedDescriptionsField;
    @ViewComponent
    private JmixTextArea descriptionField;
    @ViewComponent
    private JmixMultiSelectComboBox<String> scopesField;
    @ViewComponent
    private DataGrid<ResourceRoleModel> childRolesTable;
    @ViewComponent
    private JmixTabSheet tabSheet;
    @ViewComponent
    private Tab entitiesTab;
    @ViewComponent
    private EntityPermissionsFragment entityPermissionsFragment;
    @ViewComponent
    private Tab viewsTab;
    @ViewComponent
    private ViewPermissionsFragment viewPermissionsFragment;
    @ViewComponent
    private Tab specificTab;
    @ViewComponent
    private SpecificPermissionsFragment specificPermissionsFragment;
    @ViewComponent
    private Tab childRolesTab;
    @ViewComponent
    private Tab otherTab;
    @ViewComponent
    private OtherPoliciesFragment otherPoliciesFragment;
    @ViewComponent
    private MessageBundle messageBundle;

    @ViewComponent
    private DataContext dataContext;
    @ViewComponent
    private InstanceContainer<ResourceRoleModel> roleModelDc;
    @ViewComponent
    private CollectionContainer<ResourceRoleModel> childRolesDc;
    @ViewComponent
    private CollectionPropertyContainer<ResourcePolicyModel> resourcePoliciesDc;

    @Autowired
    private Notifications notifications;
    @Autowired
    private UiComponents uiComponents;
    @Autowired(required = false)
    private RolePersistence rolePersistence;
    @Autowired
    private RoleModelConverter roleModelConverter;
    @Autowired
    private LocalizedRoleColumnsSupport localizedRoleColumnsSupport;
    @Autowired
    private RoleBadgesSupport roleBadgesSupport;
    @Autowired
    private RoleEditorAccessSupport roleEditorAccessSupport;
    @Autowired
    private MetadataTools metadataTools;
    @Autowired
    private RoleLocalizationSupport roleLocalizationSupport;
    @Autowired
    private ResourceRoleRepository roleRepository;
    @Autowired
    private UrlParamSerializer urlParamSerializer;
    @Autowired
    private Metadata metadata;
    @Autowired
    private ExtendedEntities extendedEntities;
    @Autowired
    private DefaultResourcePolicyGroupResolver resourcePolicyGroupResolver;
    @Autowired
    private RoleInheritanceSupport roleInheritanceSupport;
    @Autowired
    private PermissionTargetsSupport permissionTargetsSupport;
    @Autowired
    private Fragments fragments;
    @Autowired(required = false)
    private List<ResourcePolicyTypeProvider> resourcePolicyTypeProviders;

    private final List<PermissionTab> permissionTabs = new ArrayList<>();
    private final List<PolicyTypeTab> policyTypeTabs = new ArrayList<>();
    @Nullable
    private PermissionContext permissionContext;
    private Badge childRolesBadge;

    @Subscribe
    public void onInit(InitEvent event) {
        initScopesField();
        initPermissionTabs();
        childRolesBadge = addCounterBadge(childRolesTab);
    }

    @Subscribe
    public void onInitNewEntity(InitEntityEvent<ResourceRoleModel> event) {
        ResourceRoleModel entity = event.getEntity();
        entity.setSource(RoleSourceType.DATABASE);
        entity.setScopes(Sets.newHashSet(SecurityScope.UI));
    }

    @Override
    public String getPageTitle() {
        String title = super.getPageTitle();
        // may be 'null' while the view is being opened or if a role not found by a code
        ResourceRoleModel roleModel = getEditedEntityOrNull();
        RoleSourceType source = roleModel == null ? null : roleModel.getSource();
        if (source == null) {
            return title;
        }
        return messageBundle.formatMessage("resourceRoleModelDetailView.titleWithSource",
                title, metadataTools.format(source));
    }

    @Override
    protected String getRouteParamName() {
        return ROUTE_PARAM_NAME;
    }

    @Override
    protected void setupEntityToEdit(ResourceRoleModel entityToEdit) {
        // do nothing
    }

    @Override
    protected void initExistingEntity(String serializedEntityCode) {
        String code = urlParamSerializer.deserialize(String.class, serializedEntityCode);
        ResourceRole roleByCode = roleRepository.findRoleByCode(code);

        if (roleByCode == null) {
            notifications.create(messageBundle.formatMessage("error.roleNotFound.message", code))
                    .withType(Notifications.Type.ERROR)
                    .show();
            return;
        }

        ResourceRoleModel resourceRoleModel = roleModelConverter.createResourceRoleModel(roleByCode);
        initTextsOfNotEditedRole(resourceRoleModel);

        childRolesDc.mute();
        childRolesDc.setItems(loadChildRoleModels(resourceRoleModel));
        childRolesDc.unmute();

        // Only a new role can get a code. The field is never made editable here, since attribute security may have made
        // it read-only when it bound it.
        codeField.setReadOnly(true);

        ResourceRoleModel merged = dataContext.merge(resourceRoleModel);
        roleModelDc.setItem(merged);
    }

    private void initTextsOfNotEditedRole(ResourceRoleModel roleModel) {
        // Only a database role is edited here, so its fields hold the stored texts. Any other role is shown read-only
        // by the texts the role lists show, since its stored texts are those of the default locale as of startup.
        if (!RoleSourceType.DATABASE.equals(roleModel.getSource())) {
            roleModel.setName(roleLocalizationSupport.getLocalizedName(roleModel));
            roleModel.setDescription(roleLocalizationSupport.getLocalizedDescription(roleModel));
        }
    }

    protected List<ResourceRoleModel> loadChildRoleModels(ResourceRoleModel editedRoleModel) {
        if (editedRoleModel.getChildRoles() == null || editedRoleModel.getChildRoles().isEmpty()) {
            return Collections.emptyList();
        }
        List<ResourceRoleModel> childRoleModels = new ArrayList<>();
        for (String code : editedRoleModel.getChildRoles()) {
            ResourceRole child = roleRepository.findRoleByCode(code);
            if (child != null) {
                childRoleModels.add(roleModelConverter.createResourceRoleModel(child, false));
            } else {
                log.warn("Role {} was not found while collecting child roles for aggregated role {}",
                        editedRoleModel.getCode(), code);
            }
        }
        return localizedRoleColumnsSupport.sortByName(childRoleModels);
    }

    @Subscribe
    public void onBeforeShow(BeforeShowEvent event) {
        // may be 'null' if a role not found by a code
        setupRoleReadOnlyMode(getEditedEntityOrNull() != null && isDatabaseSource());
        initDescriptionTab();
        initChildRolesTable();
        // The base roles are set while their container is muted, so it reports no change to count them.
        childRolesBadge.setNumber(childRolesDc.getItems().size());
        initPermissionContext();
    }

    private void initDescriptionTab() {
        // Attribute security may have hidden every field of the tab.
        descriptionTab.setEnabled(localizedNamesField.isVisible()
                || localizedDescriptionsField.isVisible()
                || descriptionField.isVisible());
    }

    private void initChildRolesTable() {
        localizedRoleColumnsSupport.install(childRolesTable);
    }

    private void initPermissionTabs() {
        addPermissionTab(entitiesTab, entityPermissionsFragment);
        addPermissionTab(viewsTab, viewPermissionsFragment);
        addPermissionTab(specificTab, specificPermissionsFragment);
        // The contributed tabs come before Other, so that their fragments have the policies when Other asks them
        // which ones they cannot show.
        initPolicyTypeTabs();
        addPermissionTab(otherTab, otherPoliciesFragment);
    }

    private void initPolicyTypeTabs() {
        if (resourcePolicyTypeProviders == null) {
            return;
        }
        for (ResourcePolicyTypeProvider provider : resourcePolicyTypeProviders) {
            Class<? extends Fragment<?>> fragmentClass = provider.getPermissionTabFragmentClass();
            if (fragmentClass != null) {
                addPolicyTypeTab(provider, fragmentClass);
            }
        }
    }

    private void addPolicyTypeTab(ResourcePolicyTypeProvider provider, Class<? extends Fragment<?>> fragmentClass) {
        String fragmentId = StringUtils.uncapitalize(fragmentClass.getSimpleName());
        Fragment<?> fragment = fragments.create(this, fragmentClass, fragmentId);
        if (!(fragment instanceof PolicyTypePermissionFragment permissionFragment)) {
            throw new IllegalStateException("%s of %s does not implement %s".formatted(fragmentClass.getName(),
                    provider.getClass().getName(), PolicyTypePermissionFragment.class.getSimpleName()));
        }

        Tab tab = uiComponents.create(Tab.class);
        tab.setId(fragmentId + "Tab");
        tab.setLabel(provider.getPermissionTabLabel());
        tabSheet.add(tab, fragment, tabSheet.getIndexOf(otherTab));

        addPermissionTab(tab, permissionFragment);
        policyTypeTabs.add(new PolicyTypeTab(provider, permissionFragment));
    }

    private void addPermissionTab(Tab tab, PermissionFragment fragment) {
        permissionTabs.add(new PermissionTab(tab, addCounterBadge(tab), fragment));
    }

    // The label stays the text of the tab, and the badge with the counter follows it. The label is never set again, as
    // that may replace the children of the tab.
    private Badge addCounterBadge(Tab tab) {
        Badge badge = uiComponents.create(Badge.class);
        badge.addThemeVariants(BadgeVariant.SMALL);
        badge.setNumber(0);
        tab.add(badge);
        return badge;
    }

    private void initPermissionContext() {
        ResourceRoleModel roleModel = getEditedEntityOrNull();
        // may be 'null' if a role not found by a code
        if (roleModel == null) {
            return;
        }

        RolePoliciesEditor editor = new RolePoliciesEditor(resourcePoliciesDc, dataContext, metadata,
                resourcePolicyGroupResolver, extendedEntities);
        Set<String> baseRoleCodes = roleModel.getChildRoles() != null ? roleModel.getChildRoles() : Set.of();
        PermissionStates states = new PermissionStates(editor,
                roleInheritanceSupport.collect(roleModel.getCode(), baseRoleCodes), permissionTargetsSupport);
        PolicyAccess policyAccess = isReadOnly()
                ? PolicyAccess.NONE
                : roleEditorAccessSupport.getResourcePolicyAccess();
        permissionContext = new PermissionContext(editor, states, permissionTargetsSupport, policyAccess,
                this::refreshPermissionTabs, List.copyOf(policyTypeTabs));

        for (PermissionTab permissionTab : permissionTabs) {
            permissionTab.fragment().setPermissionContext(permissionContext);
        }
        updatePermissionTabCounters();
    }

    private void refreshPermissionTabs() {
        for (PermissionTab permissionTab : permissionTabs) {
            permissionTab.fragment().refresh();
        }
        updatePermissionTabCounters();
    }

    private void updatePermissionTabCounters() {
        for (PermissionTab permissionTab : permissionTabs) {
            permissionTab.badge().setNumber(permissionTab.fragment().getOwnTargetCount());
        }
    }

    private void setupRoleReadOnlyMode(boolean isDatabaseSource) {
        // A database role is not made editable here, since the view may have been opened in the read-only mode.
        if (!isDatabaseSource || !roleEditorAccessSupport.isUpdatePermitted(getEditedEntity())) {
            setReadOnly(true);
        }

        // Only a database role keeps localized values: a design-time role is translated in message bundles. The fields
        // are never made visible here, since attribute security may have hidden them when it bound them.
        if (!isDatabaseSource) {
            localizedNamesField.setVisible(false);
            localizedDescriptionsField.setVisible(false);
        }
    }

    @Override
    protected ValidationErrors validateView() {
        if (isReadOnly()) {
            return ValidationErrors.none();
        }
        // A tab sheet disables the content of the tabs that are not selected, and a disabled field is not validated.
        // General, which holds every field that can fail, is selected while the view is validated and stays selected
        // when it fails, so that the first invalid field takes the focus.
        Tab selectedTab = fieldsTabSheet.getSelectedTab();
        fieldsTabSheet.setSelectedTab(generalTab);
        ValidationErrors errors = super.validateView();
        if (errors.isEmpty()) {
            fieldsTabSheet.setSelectedTab(selectedTab);
        }
        return errors;
    }

    @Install(to = "childRolesTable.add", subject = "viewConfigurer")
    public void childRolesTableAddViewConfigurer(ResourceRoleModelLookupView view) {
        ResourceRoleModel resourceRoleModel = getEditedEntity();
        view.setCurrentRoleModel(resourceRoleModel);

        List<String> excludedRolesCodes = childRolesDc.getItems().stream()
                .map(BaseRoleModel::getCode)
                .collect(Collectors.toList());

        if (codeField.isReadOnly()) {
            excludedRolesCodes.add(resourceRoleModel.getCode());
        }

        view.setExcludedRoles(excludedRolesCodes);
    }

    @Supply(to = "childRolesTable.source", subject = "renderer")
    public Renderer<ResourceRoleModel> childRolesTableSourceRenderer() {
        return roleBadgesSupport.createSourceRenderer();
    }

    private void initScopesField() {
        scopesField.setItems(Arrays.asList(SecurityScope.UI, SecurityScope.API));
    }

    @Install(to = "codeField", subject = "validator")
    private void codeFieldValidator(String value) {
        ResourceRoleModel editedEntity = getEditedEntity();
        boolean exist = roleRepository.getAllRoles().stream()
                .filter(resourceRole -> {
                    if (resourceRole.getCustomProperties().isEmpty()) {
                        return true;
                    }
                    return !resourceRole.getCustomProperties().get("databaseId")
                            .equals(editedEntity.getCustomProperties().get("databaseId"));
                })
                .anyMatch(resourceRole -> resourceRole.getCode().equals(value));
        if (exist) {
            throw new ValidationException(messageBundle.getMessage("uniqueCode"));
        }
    }

    @Subscribe(id = "resourcePoliciesDc", target = Target.DATA_CONTAINER)
    public void onResourcePoliciesDcCollectionChange(
            CollectionContainer.CollectionChangeEvent<ResourcePolicyModel> event) {
        if (event.getChangeType() == CollectionChangeType.ADD_ITEMS) {
            removeDuplicateResourcePolicy(event.getChanges());
        }
        if (permissionContext != null) {
            refreshPermissionTabs();
        }
    }

    private void removeDuplicateResourcePolicy(Collection<? extends ResourcePolicyModel> addedItems) {
        List<ResourcePolicyModel> allItems = resourcePoliciesDc.getMutableItems();
        List<ResourcePolicyModel> forRemove = new ArrayList<>();
        for (ResourcePolicyModel addedItem : addedItems) {
            for (ResourcePolicyModel allItem : allItems) {
                if (Objects.equals(allItem.getType(), addedItem.getType())
                        && Objects.equals(allItem.getAction(), addedItem.getAction())
                        && Objects.equals(allItem.getResource(), addedItem.getResource())
                        && Objects.equals(allItem.getEffect(), addedItem.getEffect())
                        && !Objects.equals(allItem.getId(), addedItem.getId())
                        // One of the equal policies added together is kept.
                        && !forRemove.contains(allItem)) {
                    forRemove.add(addedItem);
                }
            }
        }

        resourcePoliciesDc.getMutableItems().removeAll(forRemove);
    }

    @Install(target = Target.DATA_CONTEXT)
    private Set<Object> saveDelegate(final SaveContext saveContext) {
        // The role of a read-only view may still differ from the stored one: the Scopes field drops a custom scope.
        if (!isReadOnly()) {
            getRolePersistence().save(getEditedEntity());
            return Set.of(getEditedEntity());
        } else {
            return Set.of();
        }
    }

    @Subscribe(id = "childRolesDc", target = Target.DATA_CONTAINER)
    public void onChildRolesDcCollectionChange(
            final CollectionContainer.CollectionChangeEvent<ResourceRoleModel> event) {
        Set<String> childRoles = childRolesDc.getItems().stream()
                .map(BaseRoleModel::getCode)
                .collect(Collectors.toSet());

        // Sorting the table refreshes its container too, and must not change the role.
        if (childRoles.equals(getEditedEntity().getChildRoles())) {
            return;
        }

        getEditedEntity().setChildRoles(childRoles);
        childRolesBadge.setNumber(childRolesDc.getItems().size());

        // 'null' while the view is being initialized or if a role not found by a code
        if (permissionContext != null) {
            permissionContext.states().setInherited(
                    roleInheritanceSupport.collect(getEditedEntity().getCode(), childRoles));
            refreshPermissionTabs();
        }
    }

    private boolean isDatabaseSource() {
        return RoleSourceType.DATABASE.equals(getEditedEntity().getSource());
    }

    private RolePersistence getRolePersistence() {
        if (rolePersistence == null) {
            throw new IllegalStateException("RolePersistence is not available");
        }
        return rolePersistence;
    }

    /**
     * A tab that shows the permissions of the role to one kind of target.
     *
     * @param badge the badge after the label of the tab that shows its counter
     */
    private record PermissionTab(Tab tab, Badge badge, PermissionFragment fragment) {
    }
}
