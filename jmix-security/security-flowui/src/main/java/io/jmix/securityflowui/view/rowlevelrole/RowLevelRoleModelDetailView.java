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

package io.jmix.securityflowui.view.rowlevelrole;

import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.badge.BadgeVariant;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.data.renderer.Renderer;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import io.jmix.core.MetadataTools;
import io.jmix.core.SaveContext;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.UiComponents;
import io.jmix.flowui.action.list.EditAction;
import io.jmix.flowui.action.list.ReadAction;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.component.tabsheet.JmixTabSheet;
import io.jmix.flowui.component.textarea.JmixTextArea;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.component.validation.ValidationErrors;
import io.jmix.flowui.component.valuepicker.JmixValuePicker;
import io.jmix.flowui.exception.ValidationException;
import io.jmix.flowui.kit.action.Action;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.model.CollectionPropertyContainer;
import io.jmix.flowui.model.DataContext;
import io.jmix.flowui.model.InstanceContainer;
import io.jmix.flowui.view.*;
import io.jmix.flowui.view.navigation.UrlParamSerializer;
import io.jmix.security.model.*;
import io.jmix.security.role.RoleLocalizationSupport;
import io.jmix.security.role.RolePersistence;
import io.jmix.security.role.RowLevelRoleRepository;
import io.jmix.securityflowui.impl.role.LocalizedRoleColumnsSupport;
import io.jmix.securityflowui.impl.role.RoleBadgesSupport;
import io.jmix.securityflowui.impl.role.RoleEditorAccessSupport;
import io.jmix.securityflowui.view.rowlevelpolicy.RowLevelPolicyModelDetailView;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.*;
import java.util.stream.Collectors;

@RouteAlias(value = "sec/rowlevelrolemodels/:code", layout = DefaultMainViewParent.class)
@Route(value = "sec/row-level-role-models/:code", layout = DefaultMainViewParent.class)
@ViewController("sec_RowLevelRoleModel.detail")
@ViewDescriptor("row-level-role-model-detail-view.xml")
@EditedEntityContainer("roleModelDc")
public class RowLevelRoleModelDetailView extends StandardDetailView<RowLevelRoleModel> {

    private static final Logger log = LoggerFactory.getLogger(RowLevelRoleModelDetailView.class);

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
    private DataGrid<RowLevelRoleModel> childRolesTable;
    @ViewComponent
    private DataGrid<RowLevelPolicyModel> rowLevelPoliciesTable;
    @ViewComponent
    private Tab rowLevelPoliciesTab;
    @ViewComponent
    private Tab childRolesTab;

    @ViewComponent
    private InstanceContainer<RowLevelRoleModel> roleModelDc;
    @ViewComponent
    private CollectionPropertyContainer<RowLevelPolicyModel> rowLevelPoliciesDc;
    @ViewComponent
    private CollectionContainer<RowLevelRoleModel> childRolesDc;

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
    private RowLevelRoleRepository roleRepository;
    @Autowired
    private UrlParamSerializer urlParamSerializer;
    @Autowired
    private Notifications notifications;
    @Autowired
    private UiComponents uiComponents;
    @ViewComponent
    private DataContext dataContext;
    @ViewComponent
    private MessageBundle messageBundle;

    private Badge rowLevelPoliciesBadge;
    private Badge childRolesBadge;

    @Subscribe
    public void onInit(InitEvent event) {
        rowLevelPoliciesBadge = addCounterBadge(rowLevelPoliciesTab);
        childRolesBadge = addCounterBadge(childRolesTab);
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

    @Subscribe
    public void onInitNewEntity(InitEntityEvent<RowLevelRoleModel> event) {
        RowLevelRoleModel entity = event.getEntity();
        entity.setSource(RoleSourceType.DATABASE);
    }

    @Override
    public String getPageTitle() {
        String title = super.getPageTitle();
        // may be 'null' while the view is being opened or if a role not found by a code
        RowLevelRoleModel roleModel = getEditedEntityOrNull();
        RoleSourceType source = roleModel == null ? null : roleModel.getSource();
        if (source == null) {
            return title;
        }
        return messageBundle.formatMessage("rowLevelRoleModelDetailView.titleWithSource",
                title, metadataTools.format(source));
    }

    @Override
    protected String getRouteParamName() {
        return ROUTE_PARAM_NAME;
    }

    @Override
    protected void setupEntityToEdit(RowLevelRoleModel entityToEdit) {
        // do nothing
    }

    @Override
    protected void initExistingEntity(String serializedEntityCode) {
        String code = urlParamSerializer.deserialize(String.class, serializedEntityCode);
        RowLevelRole roleByCode = roleRepository.findRoleByCode(code);

        if (roleByCode == null) {
            notifications.create(messageBundle.getMessage("error.roleNotFound.message")
                            .formatted(code))
                    .withType(Notifications.Type.ERROR)
                    .show();
            return;
        }

        RowLevelRoleModel rowLevelRoleModel = roleModelConverter.createRowLevelRoleModel(roleByCode);
        initTextsOfNotEditedRole(rowLevelRoleModel);

        childRolesDc.mute();
        childRolesDc.setItems(loadChildRoleModels(rowLevelRoleModel));
        childRolesDc.unmute();

        // Only a new role can get a code. The field is never made editable here, since attribute security may have made
        // it read-only when it bound it.
        codeField.setReadOnly(true);

        RowLevelRoleModel merged = dataContext.merge(rowLevelRoleModel);
        roleModelDc.setItem(merged);
    }

    private void initTextsOfNotEditedRole(RowLevelRoleModel roleModel) {
        // Only a database role is edited here, so its fields hold the stored texts. Any other role is shown read-only
        // by the texts the role lists show, since its stored texts are those of the default locale as of startup.
        if (!RoleSourceType.DATABASE.equals(roleModel.getSource())) {
            roleModel.setName(roleLocalizationSupport.getLocalizedName(roleModel));
            roleModel.setDescription(roleLocalizationSupport.getLocalizedDescription(roleModel));
        }
    }

    protected List<RowLevelRoleModel> loadChildRoleModels(RowLevelRoleModel editedRoleModel) {
        if (editedRoleModel.getChildRoles() == null || editedRoleModel.getChildRoles().isEmpty()) {
            return Collections.emptyList();
        }
        List<RowLevelRoleModel> childRoleModels = new ArrayList<>();
        for (String code : editedRoleModel.getChildRoles()) {
            RowLevelRole child = roleRepository.findRoleByCode(code);
            if (child != null) {
                childRoleModels.add(roleModelConverter.createRowLevelRoleModel(child, false));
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
        initRowLevelPoliciesActions();
        initDescriptionTab();
        initChildRolesTable();
        // The base roles are set while their container is muted, so it reports no change to count them.
        childRolesBadge.setNumber(childRolesDc.getItems().size());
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

    private void setupRoleReadOnlyMode(boolean isDatabaseSource) {
        // A database role is not made editable here, since the view may have been opened in the read-only mode.
        if (!isDatabaseSource || !roleEditorAccessSupport.isUpdatePermitted(getEditedEntity())) {
            setReadOnly(true);
        }

        if (!isDatabaseSource) {
            // Only a database role keeps localized values: a design-time role is translated in message bundles. The
            // fields are never made visible here, since attribute security may have hidden them when it bound them.
            localizedNamesField.setVisible(false);
            localizedDescriptionsField.setVisible(false);
        }
    }

    private void initRowLevelPoliciesActions() {
        // The policy view does not check whether the user may update the policy, so a user who may not gets Read in
        // place of Edit. The other actions stay shown and are disabled when they are not available.
        boolean policiesUpdatable = !isReadOnly() && roleEditorAccessSupport.isRowLevelPolicyUpdatePermitted();
        for (Action action : rowLevelPoliciesTable.getActions()) {
            if (action instanceof ReadAction) {
                action.setVisible(!policiesUpdatable);
            } else if (action instanceof EditAction) {
                action.setVisible(policiesUpdatable);
                // A double click runs Edit even when it is hidden.
                action.setEnabled(policiesUpdatable);
            }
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
    public void childRolesTableAddViewConfigurer(RowLevelRoleModelLookupView view) {
        RowLevelRoleModel rowLevelRoleModel = getEditedEntity();
        view.setCurrentRoleModel(rowLevelRoleModel);

        List<String> excludedRolesCodes = childRolesDc.getItems().stream()
                .map(BaseRoleModel::getCode)
                .collect(Collectors.toList());

        if (codeField.isReadOnly()) {
            excludedRolesCodes.add(rowLevelRoleModel.getCode());
        }

        view.setExcludedRoles(excludedRolesCodes);
    }

    @Supply(to = "childRolesTable.source", subject = "renderer")
    public Renderer<RowLevelRoleModel> childRolesTableSourceRenderer() {
        return roleBadgesSupport.createSourceRenderer();
    }

    @Supply(to = "rowLevelPoliciesTable.action", subject = "renderer")
    public Renderer<RowLevelPolicyModel> rowLevelPoliciesTableActionRenderer() {
        return roleBadgesSupport.createActionRenderer();
    }

    @Supply(to = "rowLevelPoliciesTable.script", subject = "renderer")
    public Renderer<RowLevelPolicyModel> rowLevelPoliciesTableScriptRenderer() {
        // The role is not loaded yet, so whether it is defined in code is found out when a cell is rendered.
        return new RowLevelPolicyScriptRenderer(
                messageBundle.getMessage("rowLevelPoliciesTable.scriptColumn.text"), this::getNoScriptText);
    }

    @Nullable
    private String getNoScriptText() {
        // may be 'null' if a role not found by a code
        return getEditedEntityOrNull() == null || isDatabaseSource()
                ? null
                : messageBundle.getMessage("rowLevelPoliciesTable.scriptColumn.noScriptText");
    }

    @Install(to = "rowLevelPoliciesTable.create", subject = "initializer")
    private void rowLevelPoliciesTableCreateInitializer(RowLevelPolicyModel rowLevelPolicyModel) {
        rowLevelPolicyModel.setType(RowLevelPolicyType.JPQL);
        rowLevelPolicyModel.setAction(RowLevelPolicyAction.READ);
    }

    @Install(to = "rowLevelPoliciesTable.create", subject = "viewConfigurer")
    private void rowLevelPoliciesTableCreateViewConfigurer(RowLevelPolicyModelDetailView view) {
        view.setMultipleActionsAllowed(true);
        // The dialog subscribed to the view first: the saved policy is in the container when this listener runs.
        ViewControllerUtils.addAfterCloseListener(view, event -> {
            if (event.closedWith(StandardOutcome.SAVE)) {
                addPoliciesForOtherActions(view);
            }
        });
    }

    // A policy holds one action, so each other action selected for a new policy gets a copy of it.
    private void addPoliciesForOtherActions(RowLevelPolicyModelDetailView view) {
        RowLevelPolicyModel savedPolicy = view.getEditedEntity();
        for (RowLevelPolicyAction action : view.getSelectedActions()) {
            if (action == savedPolicy.getAction()) {
                continue;
            }
            RowLevelPolicyModel policy = dataContext.create(RowLevelPolicyModel.class);
            policy.setType(savedPolicy.getType());
            policy.setEntityName(savedPolicy.getEntityName());
            policy.setWhereClause(savedPolicy.getWhereClause());
            policy.setJoinClause(savedPolicy.getJoinClause());
            policy.setScript(savedPolicy.getScript());
            policy.setAction(action);
            rowLevelPoliciesDc.getMutableItems().add(policy);
        }
    }

    @Install(to = "codeField", subject = "validator")
    private void codeFieldValidator(String value) {
        RowLevelRoleModel editedEntity = getEditedEntity();
        boolean exist = roleRepository.getAllRoles().stream()
                .filter(rowLevelRole -> {
                    if (rowLevelRole.getCustomProperties().isEmpty()) {
                        return true;
                    }
                    return !rowLevelRole.getCustomProperties().get("databaseId")
                            .equals(editedEntity.getCustomProperties().get("databaseId"));
                })
                .anyMatch(rowLevelRole -> rowLevelRole.getCode().equals(value));
        if (exist) {
            throw new ValidationException(messageBundle.getMessage("uniqueCode"));
        }
    }

    @Install(target = Target.DATA_CONTEXT)
    private Set<Object> saveDelegate(final SaveContext saveContext) {
        if (!isReadOnly()) {
            getRolePersistence().save(getEditedEntity());
            return Set.of(getEditedEntity());
        } else {
            return Set.of();
        }
    }

    @Subscribe(id = "rowLevelPoliciesDc", target = Target.DATA_CONTAINER)
    public void onRowLevelPoliciesDcCollectionChange(
            final CollectionContainer.CollectionChangeEvent<RowLevelPolicyModel> event) {
        rowLevelPoliciesBadge.setNumber(rowLevelPoliciesDc.getItems().size());
    }

    @Subscribe(id = "childRolesDc", target = Target.DATA_CONTAINER)
    public void onChildRolesDcCollectionChange(
            final CollectionContainer.CollectionChangeEvent<RowLevelRoleModel> event) {
        Set<String> childRoles = childRolesDc.getItems().stream()
                .map(BaseRoleModel::getCode)
                .collect(Collectors.toSet());

        // Sorting the table refreshes its container too, and must not change the role.
        if (childRoles.equals(getEditedEntity().getChildRoles())) {
            return;
        }

        getEditedEntity().setChildRoles(childRoles);
        childRolesBadge.setNumber(childRolesDc.getItems().size());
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
}
