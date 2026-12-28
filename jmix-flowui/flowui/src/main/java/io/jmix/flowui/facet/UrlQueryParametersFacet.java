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

package io.jmix.flowui.facet;

import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.shared.Registration;
import io.jmix.flowui.kit.component.HasSubParts;
import io.jmix.flowui.view.View;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.EventObject;
import java.util.List;
import java.util.function.Consumer;

/**
 * Represents a facet that manages URL query parameters and provides
 * the ability to bind these parameters to UI components.
 */
@NullMarked
public interface UrlQueryParametersFacet extends Facet, HasSubParts {

    String NAME = "urlQueryParameters";

    /**
     * Register a new query parameters binder.
     * <p>
     * A binder registered after the view has received its query parameters but before the view is opened,
     * e.g. in {@link View.BeforeShowEvent}, gets these parameters immediately. A binder registered later
     * gets only the parameters of the next navigation to the same view.
     *
     * @param binder a binder instance to register
     */
    void registerBinder(Binder binder);

    /**
     * Removes the query parameters binder, e.g. when its component is replaced with another one.
     * The parameters that the binder has reported are removed from the URL.
     * Does nothing if the binder is not registered.
     *
     * @param binder a binder instance to remove
     */
    default void removeBinder(Binder binder) {
        throw new UnsupportedOperationException("%s doesn't support removing binders"
                .formatted(getClass().getSimpleName()));
    }

    /**
     * @return a list of registered query parameter binders
     */
    List<Binder> getBinders();

    /**
     * An interface to be implemented by an object that binds UI component with query parameters.
     */
    @NullMarked
    interface Binder {

        /**
         * @return the query parameters binder id
         */
        @Nullable
        String getId();

        /**
         * Sets the query parameters binder id.
         *
         * @param id id to set
         */
        void setId(@Nullable String id);

        /**
         * Informs query parameters binder that view query parameters has been changed.
         *
         * @param queryParameters a view query parameters
         */
        void updateState(QueryParameters queryParameters);

        /**
         * Adds {@link UrlQueryParametersChangeEvent} listener.
         *
         * @param listener the listener to add, not {@code null}
         * @return a registration object that can be used for removing the listener.
         */
        Registration addUrlQueryParametersChangeListener(Consumer<UrlQueryParametersChangeEvent> listener);
    }

    /**
     * An event which is fired when a query parameters binder informs that
     * its internal state has been changed and it should be reflected on
     * URL's query parameters.
     */
    class UrlQueryParametersChangeEvent extends EventObject {

        protected QueryParameters queryParameters;

        public UrlQueryParametersChangeEvent(Binder source, QueryParameters queryParameters) {
            super(source);
            this.queryParameters = queryParameters;
        }

        @Override
        public Binder getSource() {
            return (Binder) super.getSource();
        }

        /**
         * @return query parameters to set to URL
         */
        public QueryParameters getQueryParameters() {
            return queryParameters;
        }
    }
}
