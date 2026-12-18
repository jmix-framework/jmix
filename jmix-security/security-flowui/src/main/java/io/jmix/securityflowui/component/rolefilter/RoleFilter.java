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

package io.jmix.securityflowui.component.rolefilter;

import com.vaadin.flow.component.AbstractField;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.details.DetailsVariant;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.shared.Registration;
import io.jmix.core.Messages;
import io.jmix.flowui.UiComponents;
import io.jmix.flowui.component.select.JmixSelect;
import io.jmix.flowui.data.items.EnumDataProvider;
import io.jmix.security.model.BaseRole;
import io.jmix.security.model.BaseRoleModel;
import io.jmix.security.model.RoleSourceType;
import io.jmix.security.role.RoleLocalizationSupport;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;

public class RoleFilter extends Composite<Details> implements InitializingBean {

    private FormLayout layout;
    private TextField nameFilter;
    private TextField codeFilter;
    private JmixSelect<RoleSourceType> sourceFilter;

    protected Messages messages;
    protected UiComponents uiComponents;
    protected RoleLocalizationSupport roleLocalizationSupport;

    @Autowired
    public void setMessages(Messages messages) {
        this.messages = messages;
    }

    @Autowired
    public void setUiComponents(UiComponents uiComponents) {
        this.uiComponents = uiComponents;
    }

    @Autowired
    public void setRoleLocalizationSupport(RoleLocalizationSupport roleLocalizationSupport) {
        this.roleLocalizationSupport = roleLocalizationSupport;
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        initNameFilter();
        initCodeFilter();
        initSourceFilter();
        initLayout();
        initRootComponent();
    }

    protected void initNameFilter() {
        nameFilter = uiComponents.create(TextField.class);
        nameFilter.setLabel(messages.getMessage(BaseRoleModel.class, "BaseRoleModel.name"));
        nameFilter.setClearButtonVisible(true);
        nameFilter.addValueChangeListener(this::onFilterFieldValueChange);
    }

    protected void initCodeFilter() {
        codeFilter = uiComponents.create(TextField.class);
        codeFilter.setLabel(messages.getMessage(BaseRoleModel.class, "BaseRoleModel.code"));
        codeFilter.setClearButtonVisible(true);
        codeFilter.addValueChangeListener(this::onFilterFieldValueChange);
    }

    @SuppressWarnings("unchecked")
    protected void initSourceFilter() {
        sourceFilter = uiComponents.create(JmixSelect.class);
        sourceFilter.setLabel(messages.getMessage(BaseRoleModel.class, "BaseRoleModel.source"));
        sourceFilter.setNoVerticalOverlap(true);
        sourceFilter.setEmptySelectionAllowed(true);
        sourceFilter.setItems(new EnumDataProvider<>(RoleSourceType.class));
        sourceFilter.addValueChangeListener(this::onFilterFieldValueChange);
    }

    protected void initLayout() {
        layout = uiComponents.create(FormLayout.class);
        layout.setResponsiveSteps(
                new FormLayout.ResponsiveStep("0", 1),
                new FormLayout.ResponsiveStep("32em", 2),
                new FormLayout.ResponsiveStep("50em", 3)
        );

        layout.add(nameFilter, codeFilter, sourceFilter);
    }

    protected void initRootComponent() {
        getContent().setSummaryText(messages.getMessage(RoleFilter.class, "summaryText"));
        getContent().setWidthFull();
        getContent().addThemeVariants(DetailsVariant.AURA_NO_PADDING);
        getContent().add(layout);
    }

    public boolean isNameFilterVisible() {
        return nameFilter.isVisible();
    }

    public void setNameFilterVisible(boolean visible) {
        nameFilter.setVisible(visible);
    }

    public boolean isCodeFilterVisible() {
        return codeFilter.isVisible();
    }

    public void setCodeFilterVisible(boolean visible) {
        codeFilter.setVisible(visible);
    }

    public boolean isSourceFilterVisible() {
        return sourceFilter.isVisible();
    }

    public void setSourceFilterVisible(boolean visible) {
        sourceFilter.setVisible(visible);
    }

    /**
     * Returns the name of a role that the name filter matches: the name in the user's locale.
     *
     * @param role the role to match
     * @return the name of the role in the user's locale
     */
    protected String getLocalizedName(BaseRole role) {
        return roleLocalizationSupport.getLocalizedName(role);
    }

    protected void onFilterFieldValueChange(AbstractField.ComponentValueChangeEvent<?, ?> event) {
        RoleFilterChangeEvent filterChangeEvent = new RoleFilterChangeEvent(this,
                nameFilter.getValue(), codeFilter.getValue(), sourceFilter.getValue());
        getEventBus().fireEvent(filterChangeEvent);
    }

    public Registration addRoleFilterChangeListener(ComponentEventListener<RoleFilterChangeEvent> listener) {
        return getEventBus().addListener(RoleFilterChangeEvent.class, listener);
    }
}
