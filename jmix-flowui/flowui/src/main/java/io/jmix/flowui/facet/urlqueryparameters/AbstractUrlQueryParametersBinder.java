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

package io.jmix.flowui.facet.urlqueryparameters;

import com.google.common.base.Strings;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.shared.Registration;
import io.jmix.flowui.component.UiComponentUtils;
import io.jmix.flowui.component.tabsheet.JmixTabSheet;
import io.jmix.flowui.facet.UrlQueryParametersFacet;
import io.jmix.flowui.facet.UrlQueryParametersFacet.UrlQueryParametersChangeEvent;
import io.jmix.flowui.fragment.Fragment;
import io.jmix.flowui.fragment.FragmentUtils;
import io.jmix.flowui.kit.event.EventBus;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * An abstract class for binding a UI component with URL query parameters.
 */
public abstract class AbstractUrlQueryParametersBinder implements UrlQueryParametersFacet.Binder {

    protected String id;

    private EventBus eventBus;

    @Nullable
    @Override
    public String getId() {
        return id;
    }

    @Override
    public void setId(@Nullable String id) {
        this.id = id;
    }

    @Override
    public Registration addUrlQueryParametersChangeListener(Consumer<UrlQueryParametersChangeEvent> listener) {
        return getEventBus().addListener(UrlQueryParametersChangeEvent.class, listener);
    }

    protected String getOwnerId(String defaultComponentId) {
        String ownerId = UiComponentUtils.getComponentId(Objects.requireNonNull(getComponent()))
                // use default id instead
                .orElse(defaultComponentId);

        return addFragmentPrefix(ownerId);
    }

    /**
     * Returns the name of the query parameter that holds the whole state of the component: the given name or
     * the component id if the name is not set. The name is prefixed with the fragment id if the component
     * belongs to a fragment.
     *
     * @param parameter the explicit parameter name
     * @return the query parameter name
     * @throws IllegalStateException if neither the parameter name nor the component id is set
     */
    protected String getParameterName(@Nullable String parameter) {
        String parameterName = Strings.isNullOrEmpty(parameter)
                ? UiComponentUtils.getComponentId(Objects.requireNonNull(getComponent())).orElseThrow(() ->
                new IllegalStateException("Component has neither id nor explicit url query param"))
                : parameter;

        return addFragmentPrefix(parameterName);
    }

    /**
     * Prefixes the parameter name with the id of the fragment that contains the component. The id of a fragment
     * declared in the descriptor of another fragment is unique only within that fragment, so the prefix consists
     * of the ids of both.
     *
     * @param parameterName the parameter name
     * @return the prefixed name or the given name if the component doesn't belong to a fragment
     * @throws IllegalStateException if the fragment has no id
     */
    protected String addFragmentPrefix(String parameterName) {
        return addFragmentPrefix(getComponent(), parameterName);
    }

    private String addFragmentPrefix(@Nullable Component component, String parameterName) {
        Fragment<?> fragment = findParent(component, Fragment.class);
        if (fragment == null) {
            return parameterName;
        }

        Optional<String> ownId = fragment.getId();
        if (ownId.isPresent()) {
            return ownId.get() + "_" + parameterName;
        }

        String localId = FragmentUtils.getComponentId(fragment)
                .orElseThrow(() -> new IllegalStateException("A %s without an id can't use the %s"
                        .formatted(Fragment.class.getSimpleName(), UrlQueryParametersFacet.class)));

        return addFragmentPrefix(getParentOrOwningTabSheet(fragment), localId + "_" + parameterName);
    }

    /**
     * Returns the closest parent of the given type, even if the component is in a tab that has not been opened yet.
     */
    @Nullable
    protected <T extends Component> T findParent(@Nullable Component component, Class<T> parentType) {
        Component current = component;
        while (current != null && !parentType.isInstance(current)) {
            current = getParentOrOwningTabSheet(current);
        }

        return parentType.cast(current);
    }

    @Nullable
    private Component getParentOrOwningTabSheet(Component component) {
        // The content of a tab that has never been selected is not attached to its tab sheet yet
        return component.getParent()
                .orElseGet(() -> ComponentUtil.getData(component, JmixTabSheet.class));
    }

    protected void fireQueryParametersChanged(UrlQueryParametersChangeEvent event) {
        getEventBus().fireEvent(event);
    }

    /**
     * Returns the component associated with this binder.
     *
     * @return the component instance if available, or {@code null} if no component is associated
     */
    @Nullable
    public abstract Component getComponent();

    protected EventBus getEventBus() {
        if (eventBus == null) {
            eventBus = new EventBus();
        }

        return eventBus;
    }
}
