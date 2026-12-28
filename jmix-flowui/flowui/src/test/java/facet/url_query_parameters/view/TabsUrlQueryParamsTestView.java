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
import io.jmix.flowui.component.UiComponentUtils;
import io.jmix.flowui.component.tabsheet.JmixTabSheet;
import io.jmix.flowui.component.tabsheet.JmixTabs;
import io.jmix.flowui.facet.UrlQueryParametersFacet;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;

@Route("TabsUrlQueryParamsTestView")
@ViewController
@ViewDescriptor("tabs-url-query-params-test-view.xml")
public class TabsUrlQueryParamsTestView extends StandardView {

    @ViewComponent
    public JmixTabSheet tabSheet;
    @ViewComponent
    public JmixTabs tabs;
    @ViewComponent
    public JmixTabs emptyTabs;
    @ViewComponent
    public UrlQueryParametersFacet urlQueryParameters;

    public String selectedTabOnBeforeShow;
    public boolean lazyFieldCreatedOnBeforeShow;

    @Subscribe
    public void onBeforeShow(BeforeShowEvent event) {
        selectedTabOnBeforeShow = tabSheet.getSelectedTab().getId().orElseThrow();
        lazyFieldCreatedOnBeforeShow = UiComponentUtils.findComponent(this, "lazyField").isPresent();
    }
}
