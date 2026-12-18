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
import com.vaadin.flow.component.AbstractField.ComponentValueChangeEvent;
import com.vaadin.flow.component.combobox.ComboBox;
import io.jmix.flowui.component.combobox.JmixComboBox;
import io.jmix.flowui.component.select.JmixSelect;
import io.jmix.flowui.kit.component.ComponentUtils;
import io.jmix.flowui.view.*;
import io.jmix.security.model.ResourcePolicyModel;
import org.springframework.beans.factory.annotation.Autowired;

import org.jspecify.annotations.Nullable;

/**
 * The resource role editor no longer opens this view; permissions are edited on its tabs.
 *
 * @deprecated The resource role editor no longer opens this view; permissions are edited on its tabs.
 */
@Deprecated(since = "3.2", forRemoval = true)
@ViewController("sec_EntityAttributeResourcePolicyModel.detail")
@ViewDescriptor("entity-attribute-resource-policy-model-detail-view.xml")
@EditedEntityContainer("resourcePolicyModelDc")
@DialogMode(width = "32em")
public class EntityAttributeResourcePolicyModelDetailView extends StandardDetailView<ResourcePolicyModel> {

    @ViewComponent
    private JmixComboBox<String> entityField;
    @ViewComponent
    private JmixComboBox<String> attributeField;
    @ViewComponent
    private JmixSelect<String> actionField;

    @Autowired
    private ResourcePolicyViewUtils resourcePolicyEditorUtils;

    @Subscribe
    public void onInit(InitEvent event) {
        setReloadEdited(false);
        ComponentUtils.setItemsMap(entityField, resourcePolicyEditorUtils.getEntityOptionsMap());
        entityField.addValueChangeListener(this::onEntityFieldValueChange);
        attributeField.addValueChangeListener(this::onAttributeFieldValueChange);
        resourcePolicyEditorUtils.setEnumItemsAsString(actionField, EntityAttributePolicyAction.class);
    }

    @Subscribe
    public void onBeforeShow(BeforeShowEvent event) {
        String resource = getEditedEntity().getResource();
        if (!Strings.isNullOrEmpty(resource)) {
            String entityName = resource.substring(0, resource.lastIndexOf("."));
            String attributeName = resource.substring(resource.lastIndexOf(".") + 1);

            entityField.setValue(entityName);

            fillAttributeField(entityName);
            attributeField.setValue(attributeName);
        }
    }

    private void onEntityFieldValueChange(ComponentValueChangeEvent<ComboBox<String>, String> event) {
        fillAttributeField(event.getValue());
        attributeField.clear();
        evaluateAndSetResource();
    }

    private void onAttributeFieldValueChange(ComponentValueChangeEvent<ComboBox<String>, String> event) {
        evaluateAndSetResource();
    }

    private void evaluateAndSetResource() {
        getEditedEntity().setResource(entityField.getValue() + "." + attributeField.getValue());
    }

    private void fillAttributeField(@Nullable String entityName) {
        ComponentUtils.setItemsMap(attributeField,
                resourcePolicyEditorUtils.getEntityAttributeOptionsMap(entityName));
    }

    @Override
    public void setReadOnly(boolean readOnly) {
        super.setReadOnly(readOnly);

        entityField.setReadOnly(readOnly);
        attributeField.setReadOnly(readOnly);
    }
}
