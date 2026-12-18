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

package io.jmix.securityflowui.view.resourcepolicy;

import com.google.common.base.Strings;
import com.google.common.collect.Sets;
import com.vaadin.flow.component.AbstractField.ComponentValueChangeEvent;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.checkbox.CheckboxGroup;
import com.vaadin.flow.component.combobox.ComboBox;
import io.jmix.core.Metadata;
import io.jmix.flowui.component.checkbox.JmixCheckbox;
import io.jmix.flowui.component.checkboxgroup.JmixCheckboxGroup;
import io.jmix.flowui.component.combobox.JmixComboBox;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.component.validation.ValidationErrors;
import io.jmix.flowui.data.items.EnumDataProvider;
import io.jmix.flowui.kit.component.ComponentUtils;
import io.jmix.flowui.view.*;
import io.jmix.security.model.ResourcePolicyEffect;
import io.jmix.securityflowui.model.DefaultResourcePolicyGroupResolver;
import io.jmix.security.model.ResourcePolicyModel;
import io.jmix.security.model.ResourcePolicyType;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The resource role editor no longer opens this view; permissions are edited on its tabs.
 *
 * @deprecated The resource role editor no longer opens this view; permissions are edited on its tabs.
 */
@Deprecated(since = "3.2", forRemoval = true)
@ViewController("sec_EntityResourcePolicyModel.create")
@ViewDescriptor("entity-resource-policy-model-create-view.xml")
@DialogMode(width = "32em")
public class EntityResourcePolicyModelCreateView extends MultipleResourcePolicyModelCreateView {

    private static final Set<EntityPolicyAction> ALL_ACTION =
            Sets.newHashSet(EntityPolicyAction.class.getEnumConstants());

    @ViewComponent
    private JmixComboBox<String> entityField;
    @ViewComponent
    private TypedTextField<String> policyGroupField;
    @ViewComponent
    private JmixCheckbox allActions;
    @ViewComponent
    private JmixCheckboxGroup<EntityPolicyAction> actionsGroup;

    @Autowired
    private ResourcePolicyViewUtils resourcePolicyEditorUtils;
    @Autowired
    private DefaultResourcePolicyGroupResolver resourcePolicyGroupResolver;

    @Autowired
    private Metadata metadata;
    @ViewComponent
    private MessageBundle messageBundle;

    private boolean hasChanges = false;

    @Subscribe
    public void onInit(InitEvent event) {
        ComponentUtils.setItemsMap(entityField, resourcePolicyEditorUtils.getEntityOptionsMap());
        entityField.addValueChangeListener(this::onEntityFieldValueChange);

        actionsGroup.setItems(new EnumDataProvider<>(EntityPolicyAction.class));
        actionsGroup.addValueChangeListener(this::onActionGroupValueChange);

        allActions.addValueChangeListener(this::onAllActionValueChange);
    }

    private void onEntityFieldValueChange(ComponentValueChangeEvent<ComboBox<String>, String> event) {
        String entityName = event.getValue();
        String policyGroup = resourcePolicyGroupResolver
                .resolvePolicyGroup(ResourcePolicyType.ENTITY, entityName);
        if (policyGroup != null) {
            policyGroupField.setValue(policyGroup);
        } else {
            policyGroupField.clear();
        }

        hasChanges = true;
    }

    @Subscribe("policyGroupField")
    public void onPolicyGroupFieldValueChange(ComponentValueChangeEvent<TypedTextField<String>, String> event) {
        hasChanges = true;
    }

    private void onActionGroupValueChange(
            ComponentValueChangeEvent<CheckboxGroup<EntityPolicyAction>, Set<EntityPolicyAction>> event) {
        long size = actionsGroup.getListDataView().getItems().count();

        if (event.getValue().size() == size) {
            allActions.setValue(true);
            allActions.setIndeterminate(false);
        } else if (event.getValue().isEmpty()) {
            allActions.setValue(false);
            allActions.setIndeterminate(false);
        } else {
            allActions.setIndeterminate(true);
        }

        hasChanges = true;
    }

    private void onAllActionValueChange(ComponentValueChangeEvent<Checkbox, Boolean> event) {
        if (Boolean.TRUE.equals(event.getValue())) {
            actionsGroup.setValue(ALL_ACTION);
        } else {
            actionsGroup.deselectAll();
        }

        hasChanges = true;
    }

    @Override
    protected ValidationErrors validateView() {
        ValidationErrors validationErrors = new ValidationErrors();

        if (Strings.isNullOrEmpty(entityField.getValue())) {
            validationErrors.add(entityField,
                    messageBundle.getMessage("entityResourcePolicyModelCreateView.error.selectEntity"));
        }

        if (getPolicyActions().isEmpty()) {
            validationErrors.add(entityField,
                    messageBundle.getMessage("entityResourcePolicyModelCreateView.error.selectActions"));
        }

        return validationErrors;
    }

    @Override
    public List<ResourcePolicyModel> getResourcePolicies() {
        List<ResourcePolicyModel> policies = new ArrayList<>();
        String entityName = entityField.getValue();
        for (String action : getPolicyActions()) {
            ResourcePolicyModel policy = metadata.create(ResourcePolicyModel.class);
            policy.setType(ResourcePolicyType.ENTITY);
            policy.setResource(entityName);
            policy.setPolicyGroup(policyGroupField.getValue());
            policy.setAction(action);
            policy.setEffect(ResourcePolicyEffect.ALLOW);
            policies.add(policy);
        }

        return policies;
    }

    private Set<String> getPolicyActions() {
        return actionsGroup.getValue().stream()
                .map(EntityPolicyAction::getId)
                .collect(Collectors.toSet());
    }

    @Override
    public boolean hasUnsavedChanges() {
        return hasChanges;
    }
}
