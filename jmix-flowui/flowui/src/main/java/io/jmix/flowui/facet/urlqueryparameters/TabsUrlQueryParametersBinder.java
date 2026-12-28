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

package io.jmix.flowui.facet.urlqueryparameters;

import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Binds the selected tab of {@link Tabs} to a URL query parameter.
 */
@NullMarked
public class TabsUrlQueryParametersBinder extends AbstractTabsUrlQueryParametersBinder<Tabs> {

    public static final String NAME = "tabs";

    public TabsUrlQueryParametersBinder(Tabs tabs) {
        super(tabs);

        tabs.addSelectedChangeListener(event -> onSelectedTabChange(event.isInitialSelection()));
    }

    @Nullable
    @Override
    protected Tab getSelectedTab() {
        return component.getSelectedTab();
    }

    @Override
    protected void setSelectedTab(@Nullable Tab tab) {
        component.setSelectedTab(tab);
    }
}
