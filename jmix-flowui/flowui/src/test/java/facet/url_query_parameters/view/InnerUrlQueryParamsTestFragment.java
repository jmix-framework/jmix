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

import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import io.jmix.flowui.component.select.JmixSelect;
import io.jmix.flowui.component.tabsheet.JmixTabSheet;
import io.jmix.flowui.component.tabsheet.JmixTabs;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.facet.UrlQueryParametersFacet;
import io.jmix.flowui.fragment.Fragment;
import io.jmix.flowui.fragment.FragmentDescriptor;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import test_support.entity.sales.Status;

@FragmentDescriptor("inner-url-query-params-test-fragment.xml")
public class InnerUrlQueryParamsTestFragment extends Fragment<VerticalLayout> {

    @ViewComponent
    public JmixTabSheet innerTabSheet;
    @ViewComponent
    public TypedTextField<String> readyField;
    @ViewComponent
    public JmixSelect<Status> readyItemsSelect;
    @ViewComponent
    public JmixTabs readyTabs;
    @ViewComponent
    public UrlQueryParametersFacet urlQueryParameters;

    @Subscribe
    public void onReady(ReadyEvent event) {
        readyField.setValue("ready");
        readyItemsSelect.setItems(Status.class);
        readyTabs.setSelectedIndex(1);
    }
}
