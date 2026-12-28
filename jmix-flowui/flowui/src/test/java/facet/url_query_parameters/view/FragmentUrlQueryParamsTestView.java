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
import io.jmix.flowui.Fragments;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import org.springframework.beans.factory.annotation.Autowired;

@Route("FragmentUrlQueryParamsTestView")
@ViewController
@ViewDescriptor("fragment-url-query-params-test-view.xml")
public class FragmentUrlQueryParamsTestView extends StandardView {

    @ViewComponent
    public OuterUrlQueryParamsTestFragment outer;
    @ViewComponent
    public TypedTextField<String> viewField;

    @Autowired
    protected Fragments fragments;

    public InnerUrlQueryParamsTestFragment createdFromJava;
    public InnerUrlQueryParamsTestFragment createdBeforeShow;

    @Subscribe
    public void onInit(InitEvent event) {
        createdFromJava = fragments.create(outer, InnerUrlQueryParamsTestFragment.class);
        createdFromJava.setId("own");
        outer.getContent().add(createdFromJava);

        viewField.addValueChangeListener(e -> outer.inner.readyField.setValue("set by the view"));
    }

    @Subscribe
    public void onBeforeShow(BeforeShowEvent event) {
        if (createdBeforeShow == null) {
            createdBeforeShow = fragments.create(this, InnerUrlQueryParamsTestFragment.class, "late");
            getContent().add(createdBeforeShow);
        }
    }
}
