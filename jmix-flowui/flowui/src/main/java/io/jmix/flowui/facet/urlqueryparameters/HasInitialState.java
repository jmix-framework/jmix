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

import io.jmix.flowui.facet.UrlQueryParametersFacet;
import org.jspecify.annotations.NullMarked;

/**
 * A URL query parameter binder that saves the component's state upon initialization and can restore it.
 */
@NullMarked
public interface HasInitialState {

    /**
     * Saves component's initial state.
     */
    void saveInitialState();

    /**
     * Returns whether the initial state is already saved. If it isn't, {@link UrlQueryParametersFacet} saves it
     * before applying query parameters, which makes the binder restorable no matter how it is registered.
     *
     * @return {@code true} if the initial state is saved, {@code false} otherwise
     */
    default boolean isInitialStateSaved() {
        return true;
    }

    /**
     * Restores the component to its initial state.
     */
    void applyInitialState();
}
