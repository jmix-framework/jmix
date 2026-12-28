/*
 * Copyright 2023 Haulmont.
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

package io.jmix.flowui.xml.layout.loader.component;

import com.vaadin.flow.component.combobox.MultiSelectComboBox;
import com.vaadin.flow.component.combobox.MultiSelectComboBoxI18n;
import com.vaadin.flow.component.combobox.PartialMatchMode;
import io.jmix.flowui.xml.layout.loader.AbstractComponentLoader;
import io.jmix.flowui.xml.layout.support.DataLoaderSupport;
import org.dom4j.Element;

import java.util.Objects;

public abstract class AbstractMultiSelectComboBoxLoader<C extends MultiSelectComboBox<?>>
        extends AbstractComponentLoader<C> {

    protected DataLoaderSupport dataLoaderSupport;

    @Override
    public void loadComponent() {
        loadBoolean(element, "clearButtonVisible", resultComponent::setClearButtonVisible);

        getDataLoaderSupport().loadItems(resultComponent, element);

        // These properties are loaded after the data provider is loaded,
        // because setting the data provider resets the value of the readOnly attribute to default.
        loadBoolean(element, "opened", resultComponent::setOpened);
        loadBoolean(element, "autoOpen", resultComponent::setAutoOpen);
        loadInteger(element, "pageSize", resultComponent::setPageSize);
        loadBoolean(element, "autofocus", resultComponent::setAutofocus);
        loadBoolean(element, "allowCustomValue", resultComponent::setAllowCustomValue);
        loadEnum(element, PartialMatchMode.class, "partialMatchMode", resultComponent::setPartialMatchMode);
        loadBoolean(element, "selectedItemsOnTop", resultComponent::setSelectedItemsOnTop);
        loadBoolean(element, "selectAllButtonVisible", resultComponent::setSelectAllButtonVisible);
        loadBoolean(element, "collapseChips", resultComponent::setCollapseChips);
        loadString(element, "overlayWidth", resultComponent::setOverlayWidth);
        loadEnum(element, MultiSelectComboBox.AutoExpandMode.class, "autoExpand",
                resultComponent::setAutoExpand);

        componentLoader().loadPlaceholder(resultComponent, element);
        componentLoader().loadLabel(resultComponent, element);
        componentLoader().loadEnabled(resultComponent, element);
        componentLoader().loadTooltip(resultComponent, element);
        componentLoader().loadClassNames(resultComponent, element);
        componentLoader().loadFocusableAttributes(resultComponent, element);
        componentLoader().loadThemeNames(resultComponent, element);
        componentLoader().loadHelperText(resultComponent, element);
        componentLoader().loadSizeAttributes(resultComponent, element);
        componentLoader().loadValueAndElementAttributes(resultComponent, element);
        componentLoader().loadValidationAttributes(resultComponent, element, context);
        componentLoader().loadAllowedCharPattern(resultComponent, element, context);
        componentLoader().loadAriaLabel(resultComponent, element);
        componentLoader().loadAriaDescription(resultComponent, element);

        componentLoader().loadFragmentRenderer(element, resultComponent::setRenderer);

        loadI18n();
    }

    protected void loadI18n() {
        Element i18nElement = element.element("i18n");
        if (i18nElement == null) {
            return;
        }

        MultiSelectComboBoxI18n i18n = Objects.requireNonNullElseGet(resultComponent.getI18n(),
                MultiSelectComboBoxI18n::new);
        loadResourceString(i18nElement, "selectAll", context.getMessageGroup(), i18n::setSelectAll);
        loadResourceString(i18nElement, "deselectAll", context.getMessageGroup(), i18n::setDeselectAll);
        loadResourceString(i18nElement, "selectFiltered", context.getMessageGroup(), i18n::setSelectFiltered);
        loadResourceString(i18nElement, "deselectFiltered", context.getMessageGroup(), i18n::setDeselectFiltered);
        loadResourceString(i18nElement, "cleared", context.getMessageGroup(), i18n::setCleared);
        loadResourceString(i18nElement, "focused", context.getMessageGroup(), i18n::setFocused);
        loadResourceString(i18nElement, "selected", context.getMessageGroup(), i18n::setSelected);
        loadResourceString(i18nElement, "deselected", context.getMessageGroup(), i18n::setDeselected);
        loadResourceString(i18nElement, "total", context.getMessageGroup(), i18n::setTotal);
        resultComponent.setI18n(i18n);
    }

    protected DataLoaderSupport getDataLoaderSupport() {
        if (dataLoaderSupport == null) {
            dataLoaderSupport = applicationContext.getBean(DataLoaderSupport.class, context);
        }
        return dataLoaderSupport;
    }
}