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

package facet.url_query_parameters.view;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.facet.UrlQueryParametersFacet;
import io.jmix.flowui.facet.urlqueryparameters.FieldUrlQueryParametersBinder;
import io.jmix.flowui.model.InstanceContainer;
import io.jmix.flowui.view.EditedEntityContainer;
import io.jmix.flowui.view.StandardDetailView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import test_support.entity.sales.Customer;

@Route("EditedEntityUrlQueryParamsTestView/:id")
@ViewController
@ViewDescriptor("edited-entity-url-query-params-test-view.xml")
@EditedEntityContainer("customerDc")
public class EditedEntityUrlQueryParamsTestView extends StandardDetailView<Customer> {

    @ViewComponent
    public InstanceContainer<Customer> customerDc;
    @ViewComponent
    public TypedTextField<String> nameField;

    @ViewComponent
    protected UrlQueryParametersFacet urlQueryParameters;

    @Subscribe
    public void onBeforeShow(BeforeShowEvent event) {
        urlQueryParameters.registerBinder(new FieldUrlQueryParametersBinder<>(nameField, getApplicationContext()));
    }
}
