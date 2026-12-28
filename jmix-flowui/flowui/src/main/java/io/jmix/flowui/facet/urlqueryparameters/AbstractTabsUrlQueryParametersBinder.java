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

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.router.QueryParameters;
import io.jmix.flowui.facet.UrlQueryParametersFacet.UrlQueryParametersChangeEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Base class for binders that bind the selected tab of a component to a URL query parameter.
 * The parameter value is the tab id, so the bound tabs must have ids.
 * <p>
 * A tab from the URL is selected only if the user can select it, i.e. it is visible and enabled.
 *
 * @param <C> type of the component with tabs
 */
@NullMarked
public abstract class AbstractTabsUrlQueryParametersBinder<C extends Component>
        extends AbstractUrlQueryParametersBinder
        implements HasInitialState {

    private static final Logger log = LoggerFactory.getLogger(AbstractTabsUrlQueryParametersBinder.class);

    protected final C component;

    @Nullable
    protected String parameter;

    @Nullable
    protected Tab initialTab;
    protected boolean initialStateSaved = false;
    protected boolean initialStateApplying = false;

    protected AbstractTabsUrlQueryParametersBinder(C component) {
        this.component = component;
    }

    @Override
    public void saveInitialState() {
        initialTab = getSelectedTab();
        initialStateSaved = true;
    }

    @Override
    public boolean isInitialStateSaved() {
        return initialStateSaved;
    }

    @Override
    public void applyInitialState() {
        // The tab may have been removed since the initial state was saved
        if (initialTab != null && getTabs().noneMatch(initialTab::equals)) {
            return;
        }

        initialStateApplying = true;
        try {
            setSelectedTab(initialTab);
        } finally {
            initialStateApplying = false;
        }
    }

    @Override
    public void updateState(QueryParameters queryParameters) {
        queryParameters.getSingleParameter(getParameter()).ifPresent(tabId ->
                findSelectableTab(tabId).ifPresentOrElse(this::setSelectedTab, () ->
                        log.info("Cannot apply URL parameter '{}'. Tab '{}' is not found or not available",
                                getParameter(), tabId)));
    }

    /**
     * Reports the selected tab to the facet. Must be called when the selected tab is changed.
     *
     * @param initialSelection whether the tab is selected automatically as the first one
     */
    protected void onSelectedTabChange(boolean initialSelection) {
        // The first added tab is selected automatically, it is not the user's choice
        if (initialSelection || !initialStateSaved) {
            return;
        }

        // The initial state is what the view shows without the parameter
        List<String> tabIds = Optional.ofNullable(initialStateApplying ? null : getSelectedTab())
                .flatMap(Component::getId)
                .map(List::of)
                .orElse(List.of());

        fireQueryParametersChanged(new UrlQueryParametersChangeEvent(this,
                new QueryParameters(Map.of(getParameter(), tabIds))));
    }

    protected Optional<Tab> findSelectableTab(String tabId) {
        return getTabs()
                .filter(tab -> tabId.equals(tab.getId().orElse(null)))
                .filter(this::isSelectable)
                .findFirst();
    }

    protected boolean isSelectable(Tab tab) {
        // The component may be inside a not opened tab of another component. The content of such a tab is disabled,
        // so only the own state of the tab matters.
        return tab.isVisible() && tab.getElement().getNode().isEnabledSelf();
    }

    protected Stream<Tab> getTabs() {
        return component.getChildren()
                .filter(Tab.class::isInstance)
                .map(Tab.class::cast);
    }

    /**
     * @return the selected tab or {@code null} if no tab is selected
     */
    @Nullable
    protected abstract Tab getSelectedTab();

    /**
     * Selects the tab.
     *
     * @param tab the tab to select or {@code null} to clear the selection
     */
    protected abstract void setSelectedTab(@Nullable Tab tab);

    /**
     * Returns the name of the query parameter. If it is not set explicitly, the component id is used.
     * The name is prefixed with the fragment id if the component belongs to a fragment.
     *
     * @return the query parameter name
     * @throws IllegalStateException if neither the parameter name nor the component id is set
     */
    public String getParameter() {
        return getParameterName(parameter);
    }

    /**
     * Sets the name of the query parameter.
     *
     * @param parameter the name to set or {@code null} to use the component id
     */
    public void setParameter(@Nullable String parameter) {
        this.parameter = parameter;
    }

    @Override
    public C getComponent() {
        return component;
    }
}
