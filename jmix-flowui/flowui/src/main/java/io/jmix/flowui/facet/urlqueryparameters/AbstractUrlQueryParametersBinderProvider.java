/*
 * Copyright 2024 Haulmont.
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

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import io.jmix.flowui.component.UiComponentUtils;
import io.jmix.flowui.exception.GuiDevelopmentException;
import io.jmix.flowui.facet.UrlQueryParametersFacet;
import io.jmix.flowui.fragment.Fragment;
import io.jmix.flowui.view.View;
import io.jmix.flowui.view.navigation.UrlParamSerializer;
import io.jmix.flowui.xml.layout.ComponentLoader;
import io.jmix.flowui.xml.layout.inittask.AbstractInitTask;
import io.jmix.flowui.xml.layout.support.LoaderSupport;
import org.dom4j.Element;
import org.jspecify.annotations.Nullable;


/**
 * Base class for URL query binder providers.
 *
 * @see UrlQueryParametersFacet
 * @see UrlQueryParametersBinderProvider
 */
public abstract class AbstractUrlQueryParametersBinderProvider implements UrlQueryParametersBinderProvider {

    protected UrlParamSerializer urlParamSerializer;
    protected LoaderSupport loaderSupport;

    public AbstractUrlQueryParametersBinderProvider(UrlParamSerializer urlParamSerializer,
                                                    LoaderSupport loaderSupport) {
        this.urlParamSerializer = urlParamSerializer;
        this.loaderSupport = loaderSupport;
    }

    protected String loadRequiredAttribute(Element element, String name, ComponentLoader.Context context) {
        return loaderSupport.loadString(element, name)
                .orElseThrow(() -> new GuiDevelopmentException(
                        String.format("'%s/%s' has no '%s' attribute",
                                UrlQueryParametersFacet.NAME, element.getName(), name), context));
    }

    @Nullable
    protected String loadAttribute(Element element, String name) {
        return loaderSupport.loadString(element, name).orElse(null);
    }

    /**
     * Adds the action that is run when the controller of the facet owner has initialized its components: after
     * {@link View.InitEvent} of a view or {@link Fragment.ReadyEvent} of a fragment.
     *
     * @param facet   the facet
     * @param context the loader context
     * @param action  the action to run
     */
    protected static void addOwnerInitializedAction(UrlQueryParametersFacet facet,
                                                    ComponentLoader.Context context,
                                                    Runnable action) {
        context.addInitTask(new AbstractInitTask() {
            @Override
            public void execute(ComponentLoader.Context context) {
                if (facet.getOwner() instanceof Fragment<?> fragment) {
                    // The controller is already subscribed to the event, so the action is run after its handlers
                    ComponentUtil.addListener(fragment, Fragment.ReadyEvent.class, __ -> action.run());
                } else {
                    action.run();
                }
            }
        });
    }

    protected static Component getComponent(Component owner, String componentId) {
        return UiComponentUtils.findComponent(owner, componentId)
                .orElseThrow(() -> new IllegalArgumentException(
                        String.format("Component with id '%s' not found", componentId)));
    }
}
