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
import com.vaadin.flow.component.HasValue;
import io.jmix.flowui.exception.GuiDevelopmentException;
import io.jmix.flowui.facet.UrlQueryParametersFacet;
import io.jmix.flowui.view.navigation.UrlParamSerializer;
import io.jmix.flowui.xml.layout.ComponentLoader;
import io.jmix.flowui.xml.layout.support.LoaderSupport;
import org.dom4j.Element;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

/**
 * Provides {@link FieldUrlQueryParametersBinder}.
 */
@NullMarked
@Component("flowui_FieldUrlQueryParametersBinderProvider")
public class FieldUrlQueryParametersBinderProvider extends AbstractUrlQueryParametersBinderProvider {

    protected final ApplicationContext applicationContext;

    public FieldUrlQueryParametersBinderProvider(UrlParamSerializer urlParamSerializer,
                                                 LoaderSupport loaderSupport,
                                                 ApplicationContext applicationContext) {
        super(urlParamSerializer, loaderSupport);

        this.applicationContext = applicationContext;
    }

    @Override
    public boolean supports(Element element) {
        return FieldUrlQueryParametersBinder.NAME.equals(element.getName());
    }

    @Override
    public void load(UrlQueryParametersFacet facet, Element element, ComponentLoader.Context context) {
        String componentId = loadRequiredAttribute(element, "component", context);
        String binderId = loadAttribute(element, "id");
        String param = loadAttribute(element, "param");

        context.addPreInitTask(new FieldQueryParametersBinderInitTask(
                facet, componentId, binderId, param, applicationContext));
    }

    /**
     * A task that creates {@link FieldUrlQueryParametersBinder} for the field and registers it in the facet.
     */
    public static class FieldQueryParametersBinderInitTask implements ComponentLoader.InitTask {

        protected final UrlQueryParametersFacet facet;
        protected final String componentId;
        @Nullable
        protected final String binderId;
        @Nullable
        protected final String parameter;
        protected final ApplicationContext applicationContext;

        public FieldQueryParametersBinderInitTask(UrlQueryParametersFacet facet,
                                                  String componentId,
                                                  @Nullable String binderId,
                                                  @Nullable String parameter,
                                                  ApplicationContext applicationContext) {
            this.facet = facet;
            this.componentId = componentId;
            this.binderId = binderId;
            this.parameter = parameter;
            this.applicationContext = applicationContext;
        }

        @Override
        public void execute(ComponentLoader.Context context) {
            Preconditions.checkState(facet.getOwner() != null, "%s owner is not set",
                    UrlQueryParametersFacet.NAME);

            if (!(getComponent(facet.getOwner(), componentId) instanceof HasValue<?, ?> field)) {
                throw new IllegalStateException("'%s' is not a field".formatted(componentId));
            }

            FieldUrlQueryParametersBinder<?> binder = new FieldUrlQueryParametersBinder<>(field, applicationContext);
            binder.setId(binderId);
            binder.setParameter(parameter);

            facet.registerBinder(binder);

            // The converters and the items of the field can be set by the controller
            addOwnerInitializedAction(facet, context, () -> {
                try {
                    binder.checkValueType();
                } catch (IllegalStateException e) {
                    throw new GuiDevelopmentException(e.getMessage(), context);
                }

                binder.saveInitialState();
            });
        }
    }
}
