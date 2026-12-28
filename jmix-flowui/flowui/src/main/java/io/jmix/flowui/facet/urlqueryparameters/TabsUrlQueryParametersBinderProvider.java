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

import com.google.common.base.Preconditions;
import com.vaadin.flow.component.tabs.Tabs;
import io.jmix.flowui.component.tabsheet.JmixTabSheet;
import io.jmix.flowui.facet.UrlQueryParametersFacet;
import io.jmix.flowui.view.navigation.UrlParamSerializer;
import io.jmix.flowui.xml.layout.ComponentLoader;
import io.jmix.flowui.xml.layout.support.LoaderSupport;
import org.dom4j.Element;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Provides {@link TabSheetUrlQueryParametersBinder} and {@link TabsUrlQueryParametersBinder}.
 */
@NullMarked
@Component("flowui_TabsUrlQueryParametersBinderProvider")
public class TabsUrlQueryParametersBinderProvider extends AbstractUrlQueryParametersBinderProvider {

    public TabsUrlQueryParametersBinderProvider(UrlParamSerializer urlParamSerializer,
                                                LoaderSupport loaderSupport) {
        super(urlParamSerializer, loaderSupport);
    }

    @Override
    public boolean supports(Element element) {
        return TabSheetUrlQueryParametersBinder.NAME.equals(element.getName())
                || TabsUrlQueryParametersBinder.NAME.equals(element.getName());
    }

    @Override
    public void load(UrlQueryParametersFacet facet, Element element, ComponentLoader.Context context) {
        String componentId = loadRequiredAttribute(element, "component", context);
        String binderId = loadAttribute(element, "id");
        String param = loadAttribute(element, "param");

        context.addPreInitTask(new TabsQueryParametersBinderInitTask(
                facet, element.getName(), componentId, binderId, param));
    }

    /**
     * A task that creates a binder for the component with tabs and registers it in the facet.
     */
    public static class TabsQueryParametersBinderInitTask implements ComponentLoader.InitTask {

        protected final UrlQueryParametersFacet facet;
        protected final String elementName;
        protected final String componentId;
        @Nullable
        protected final String binderId;
        @Nullable
        protected final String parameter;

        public TabsQueryParametersBinderInitTask(UrlQueryParametersFacet facet,
                                                 String elementName,
                                                 String componentId,
                                                 @Nullable String binderId,
                                                 @Nullable String parameter) {
            this.facet = facet;
            this.elementName = elementName;
            this.componentId = componentId;
            this.binderId = binderId;
            this.parameter = parameter;
        }

        @Override
        public void execute(ComponentLoader.Context context) {
            Preconditions.checkState(facet.getOwner() != null, "%s owner is not set",
                    UrlQueryParametersFacet.NAME);

            AbstractTabsUrlQueryParametersBinder<?> binder = createBinder(getComponent(facet.getOwner(), componentId));
            binder.setId(binderId);
            binder.setParameter(parameter);

            facet.registerBinder(binder);

            // The controller can add and select tabs
            addOwnerInitializedAction(facet, context, binder::saveInitialState);
        }

        protected AbstractTabsUrlQueryParametersBinder<?> createBinder(
                com.vaadin.flow.component.Component component) {
            if (TabSheetUrlQueryParametersBinder.NAME.equals(elementName)
                    && component instanceof JmixTabSheet tabSheet) {
                return new TabSheetUrlQueryParametersBinder(tabSheet);
            }

            if (TabsUrlQueryParametersBinder.NAME.equals(elementName)
                    && component instanceof Tabs tabs) {
                return new TabsUrlQueryParametersBinder(tabs);
            }

            throw new IllegalStateException("'%s' is not a '%s' component".formatted(componentId, elementName));
        }
    }
}
