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

package io.jmix.flowui.facet.impl;

import com.vaadin.flow.component.Composite;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.shared.Registration;
import io.jmix.core.common.util.Preconditions;
import io.jmix.flowui.component.UiComponentUtils;
import io.jmix.flowui.facet.FacetOwner;
import io.jmix.flowui.facet.UrlQueryParametersFacet;
import io.jmix.flowui.facet.urlqueryparameters.HasInitialState;
import io.jmix.flowui.fragment.Fragment;
import io.jmix.flowui.fragment.FragmentUtils;
import io.jmix.flowui.view.View;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.flowui.view.navigation.RouteSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Implementation of the {@link UrlQueryParametersFacet} interface, which manages
 * URL query parameters and provides the ability to bind these parameters to UI components.
 */
public class UrlQueryParametersFacetImpl extends AbstractFacet implements UrlQueryParametersFacet {

    private static final Logger log = LoggerFactory.getLogger(UrlQueryParametersFacetImpl.class);

    protected final RouteSupport routeSupport;

    protected List<Binder> binders = new ArrayList<>();
    protected Map<Binder, BinderRegistration> binderRegistrations = new HashMap<>();
    protected Registration queryParametersChangeRegistration;
    protected Registration initialComponentsStateRegistration;
    protected Registration postReadyRegistration;
    protected Registration pushQueryParametersRegistration;

    protected QueryParameters initialQueryParameters;
    protected QueryParameters postponedQueryParameters;
    /**
     * The parameters the view is being opened with, {@code null} if the view is not being opened.
     */
    @Nullable
    protected QueryParameters openingQueryParameters;
    protected boolean ownerReady = false;

    public UrlQueryParametersFacetImpl(RouteSupport routeSupport) {
        this.routeSupport = routeSupport;
    }

    @Override
    public <T extends Composite<?> & FacetOwner> void setOwner(@Nullable T owner) {
        super.setOwner(owner);

        if (queryParametersChangeRegistration != null) {
            queryParametersChangeRegistration.remove();
            queryParametersChangeRegistration = null;
        }

        if (initialComponentsStateRegistration != null) {
            initialComponentsStateRegistration.remove();
            initialComponentsStateRegistration = null;
        }

        if (postReadyRegistration != null) {
            postReadyRegistration.remove();
            postReadyRegistration = null;
        }

        if (owner != null && !UiComponentUtils.isComponentAttachedToDialog(owner)) {
            View<?> view;
            if (owner instanceof View) {
                view = (View<?>) owner;
            } else if (owner instanceof Fragment<?> fragment) {
                // in case of fragment
                view = FragmentUtils.getHostView(fragment);
            } else {
                throw new IllegalStateException("Unknown parent type for the %s: %s"
                        .formatted(UrlQueryParametersFacet.class.getSimpleName(), owner.getClass().getName()));
            }

            queryParametersChangeRegistration = ViewControllerUtils
                    .addQueryParametersChangeListener(view, this::onViewQueryParametersChanged);
            initialComponentsStateRegistration = ViewControllerUtils
                    .addRestoreComponentsStateEventListener(view, this::onRestoreInitialComponentsState);
            postReadyRegistration = ViewControllerUtils.addPostReadyListener(view, this::onPostReady);
        }
    }

    protected void onViewQueryParametersChanged(View.QueryParametersChangeEvent event) {
        if (UiComponentUtils.isComponentAttachedToDialog(owner)) {
            return;
        }

        log.debug("Updating binders state: {}", queryParametersString(event.getQueryParameters()));

        openingQueryParameters = event.getQueryParameters();
        binders.forEach(this::saveInitialStateIfNeeded);

        for (Binder binder : List.copyOf(binders)) {
            // Can be removed by another binder that has already applied the parameters
            if (binders.contains(binder)) {
                binder.updateState(event.getQueryParameters());
            }
        }
    }

    protected void onRestoreInitialComponentsState(View.RestoreComponentsStateEvent event) {
        if (UiComponentUtils.isComponentAttachedToDialog(owner)) {
            return;
        }

        log.debug("Restoring initial components state");

        ownerReady = false;
        initialQueryParameters = null;

        for (Binder binder : List.copyOf(binders)) {
            // Can be removed by another binder that has already restored its state
            if (binders.contains(binder)
                    && binder instanceof HasInitialState hasInitialState
                    && hasInitialState.isInitialStateSaved()) {
                hasInitialState.applyInitialState();
            }
        }
    }

    protected void onPostReady(View.PostReadyEvent event) {
        if (UiComponentUtils.isComponentAttachedToDialog(owner)) {
            return;
        }

        log.debug("Applying initial QueryParameters: {}", queryParametersString(initialQueryParameters));

        if (initialQueryParameters != null) {
            QueryParameters queryParametersToAdd = initialQueryParameters;
            owner.getUI().ifPresent(ui ->
                    ui.beforeClientResponse(owner, __ -> {
                        if (owner instanceof View<?> && ui.getCurrentView() != owner) {
                            return;
                        }

                        // must be executed immediately before the client responds,
                        // otherwise the server-side location will be the previous one
                        Location location = routeSupport.getActiveViewLocation(ui);

                        QueryParameters queryParameters = routeSupport.mergeQueryParameters(
                                location.getQueryParameters(),
                                queryParametersToAdd
                        );

                        Location newLocation = new Location(location.getPath(), queryParameters);
                        ui.getPage().getHistory().replaceState(null, newLocation);
                    })
            );
        }

        initialQueryParameters = null;
        openingQueryParameters = null;
        ownerReady = true;
    }

    @Override
    public void registerBinder(Binder binder) {
        Preconditions.checkNotNullArgument(binder);

        Set<String> reportedParameters = new HashSet<>();
        Registration changeListenerRegistration = binder.addUrlQueryParametersChangeListener(event -> {
            reportedParameters.addAll(event.getQueryParameters().getParameters().keySet());
            onComponentQueryParametersChanged(event);
        });

        binders.add(binder);
        binderRegistrations.put(binder, new BinderRegistration(changeListenerRegistration, reportedParameters));

        if (ownerReady || openingQueryParameters != null) {
            saveInitialStateIfNeeded(binder);
        }

        if (openingQueryParameters != null) {
            binder.updateState(openingQueryParameters);
        }
    }

    @NullMarked
    @Override
    public void removeBinder(Binder binder) {
        Preconditions.checkNotNullArgument(binder);

        BinderRegistration registration = binderRegistrations.remove(binder);
        if (registration == null) {
            return;
        }

        registration.changeListenerRegistration().remove();
        binders.remove(binder);

        if (!registration.reportedParameters().isEmpty()) {
            Map<String, List<String>> emptyParameters = new HashMap<>();
            registration.reportedParameters().forEach(name -> emptyParameters.put(name, List.of()));

            onComponentQueryParametersChanged(
                    new UrlQueryParametersChangeEvent(binder, new QueryParameters(emptyParameters)));
        }
    }

    protected void saveInitialStateIfNeeded(Binder binder) {
        if (binder instanceof HasInitialState hasInitialState
                && !hasInitialState.isInitialStateSaved()) {
            hasInitialState.saveInitialState();
        }
    }

    protected void onComponentQueryParametersChanged(UrlQueryParametersChangeEvent event) {
        if (owner == null || UiComponentUtils.isComponentAttachedToDialog(owner)) {
            return;
        }

        if (!ownerReady) {
            if (initialQueryParameters == null) {
                initialQueryParameters = QueryParameters.empty();
            }

            log.debug("Collecting initial QueryParameters; added: {}; result: {}",
                    queryParametersString(event.getQueryParameters()),
                    queryParametersString(initialQueryParameters));

            initialQueryParameters = routeSupport.mergeQueryParameters(
                    initialQueryParameters,
                    event.getQueryParameters()
            );
        } else {
            if (postponedQueryParameters == null) {
                postponedQueryParameters = QueryParameters.empty();
            }

            log.debug("Collecting postponed QueryParameters; added: {}; previous: {}",
                    queryParametersString(event.getQueryParameters()),
                    queryParametersString(postponedQueryParameters));

            postponedQueryParameters = routeSupport.mergeQueryParameters(
                    postponedQueryParameters,
                    event.getQueryParameters()
            );

            if (pushQueryParametersRegistration != null) {
                return;
            }

            owner.getUI().ifPresent(ui ->
                    pushQueryParametersRegistration = ui.beforeClientResponse(owner, __ -> {
                        if (owner instanceof View<?> && ui.getCurrentView() != owner) {
                            postponedQueryParameters = null;
                            pushQueryParametersRegistration = null;
                            return;
                        }

                        routeSupport.fetchCurrentLocation(ui, location -> {
                            if (owner instanceof View<?> && ui.getCurrentView() != owner) {
                                return;
                            }

                            QueryParameters queryParameters = routeSupport.mergeQueryParameters(
                                    location.getQueryParameters(),
                                    postponedQueryParameters
                            );

                            log.debug("Merging postponed QueryParameters; added: {}; result: {}",
                                    queryParametersString(postponedQueryParameters),
                                    queryParametersString(queryParameters));

                            postponedQueryParameters = null;
                            pushQueryParametersRegistration = null;

                            routeSupport.setQueryParameters(ui, queryParameters);
                        });
                    })
            );
        }
    }

    @Override
    public List<Binder> getBinders() {
        return Collections.unmodifiableList(binders);
    }

    @Nullable
    @Override
    public Object getSubPart(String name) {
        return binders.stream()
                .filter(binder ->
                        Objects.equals(binder.getId(), name))
                .findAny()
                .orElse(null);
    }

    protected String queryParametersString(@Nullable QueryParameters queryParameters) {
        String queryString = queryParameters != null ? queryParameters.getQueryString() : "";
        return queryString.isEmpty() ? "<empty>" : queryString;
    }

    /**
     * What the facet keeps for a registered binder.
     *
     * @param changeListenerRegistration registration of the listener that the facet adds to the binder
     * @param reportedParameters         names of the parameters that the binder has reported
     */
    protected record BinderRegistration(Registration changeListenerRegistration, Set<String> reportedParameters) {
    }
}
