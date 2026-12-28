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

package facet.url_query_parameters;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.router.QueryParameters;
import io.jmix.flowui.facet.UrlQueryParametersFacet.UrlQueryParametersChangeEvent;
import io.jmix.flowui.facet.urlqueryparameters.AbstractUrlQueryParametersBinder;
import io.jmix.flowui.facet.urlqueryparameters.HasInitialState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A binder without a component that records how the facet uses it.
 */
public class TestRecordingBinder extends AbstractUrlQueryParametersBinder implements HasInitialState {

    public final List<String> calls = new ArrayList<>();
    public final List<Map<String, List<String>>> receivedParameters = new ArrayList<>();

    protected final Runnable stateChangeHandler;

    public TestRecordingBinder() {
        this(() -> {
        });
    }

    /**
     * @param stateChangeHandler the action to run each time the facet changes the state of the binder
     */
    public TestRecordingBinder(Runnable stateChangeHandler) {
        this.stateChangeHandler = stateChangeHandler;
    }

    @Override
    public void saveInitialState() {
        calls.add("save");
    }

    @Override
    public boolean isInitialStateSaved() {
        return calls.contains("save");
    }

    @Override
    public void applyInitialState() {
        calls.add("restore");
        stateChangeHandler.run();
    }

    @Override
    public void updateState(QueryParameters queryParameters) {
        calls.add("update");
        receivedParameters.add(queryParameters.getParameters());
        stateChangeHandler.run();
    }

    public void report(Map<String, String> parameters) {
        fireQueryParametersChanged(new UrlQueryParametersChangeEvent(this, QueryParameters.simple(parameters)));
    }

    @Nullable
    @Override
    public Component getComponent() {
        return null;
    }
}
