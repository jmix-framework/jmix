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
import facet.url_query_parameters.TestRecordingBinder;
import io.jmix.flowui.component.pagination.SimplePagination;
import io.jmix.flowui.facet.UrlQueryParametersFacet;
import io.jmix.flowui.facet.urlqueryparameters.PaginationUrlQueryParametersBinder;
import io.jmix.flowui.model.CollectionLoader;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import io.jmix.flowui.view.navigation.UrlParamSerializer;
import org.springframework.beans.factory.annotation.Autowired;
import test_support.entity.petclinic.Owner;

@Route("UrlQueryParametersFacetTestView")
@ViewController
@ViewDescriptor("url-query-parameters-facet-test-view.xml")
public class UrlQueryParametersFacetTestView extends StandardView {

    @ViewComponent
    public UrlQueryParametersFacet urlQueryParameters;
    @ViewComponent
    public CollectionLoader<Owner> ownersDl;
    @ViewComponent
    public SimplePagination pagination;

    @Autowired
    protected UrlParamSerializer urlParamSerializer;

    public TestRecordingBinder beforeShowBinder;

    @Subscribe
    public void onInit(InitEvent event) {
        urlQueryParameters.registerBinder(new PaginationUrlQueryParametersBinder(pagination, urlParamSerializer));
    }

    @Subscribe
    public void onBeforeShow(BeforeShowEvent event) {
        if (beforeShowBinder == null) {
            beforeShowBinder = new TestRecordingBinder();
            urlQueryParameters.registerBinder(beforeShowBinder);
        }
    }
}
