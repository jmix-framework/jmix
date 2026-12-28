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

package facet.url_query_parameters

import com.vaadin.flow.router.QueryParameters
import facet.url_query_parameters.view.FragmentUrlQueryParamsTestView
import io.jmix.flowui.facet.urlqueryparameters.DataGridFilterUrlQueryParametersBinder
import io.jmix.flowui.facet.urlqueryparameters.PaginationUrlQueryParametersBinder
import io.jmix.flowui.facet.urlqueryparameters.PropertyFilterUrlQueryParametersBinder
import org.springframework.boot.test.context.SpringBootTest
import test_support.entity.sales.Status
import test_support.spec.FlowuiTestSpecification

/**
 * Names of the URL query parameters whose components belong to fragments.
 */
@SpringBootTest
class FragmentUrlQueryParametersTest extends FlowuiTestSpecification {

    @Override
    void setup() {
        registerViewBasePackages("facet.url_query_parameters", "io.jmix.flowui.app")
    }

    def "parameter name is prefixed with the ids of all fragments the component belongs to"() {
        when:
        def view = open([outer_tab: "second", outer_inner_tab: "second"])

        then:
        view.outer.outerTabSheet.selectedTab.id.get() == "second"
        view.outer.inner.innerTabSheet.selectedTab.id.get() == "second"
    }

    def "parameter of a component in a not opened tab has the fragment prefix"() {
        when:
        def view = open([outer_notOpenedTabSheet: "second"])

        then:
        view.outer.notOpenedTabSheet.selectedTab.id.get() == "second"
    }

    def "prefix of a nested fragment that is created from Java is its own id"() {
        when:
        def view = open([own_tab: "second"])

        then:
        view.createdFromJava.innerTabSheet.selectedTab.id.get() == "second"
    }

    def "#binderClass.simpleName in a nested fragment uses the same prefix"() {
        given:
        def facet = open([:]).outer.inner.urlQueryParameters
        def binder = facet.binders.find { binderClass.isInstance(it) }

        expect:
        binder[property] == name

        where:
        binderClass                            | property           || name
        PropertyFilterUrlQueryParametersBinder | "parameter"        || "outer_inner_nameFilter"
        DataGridFilterUrlQueryParametersBinder | "parameter"        || "outer_inner_ownersDataGridFilter"
        PaginationUrlQueryParametersBinder     | "firstResultParam" || "outer_inner_pagination_firstResult"
    }

    def "state set in ReadyEvent of a fragment is the initial one"() {
        given:
        def view = open([outer_inner_readyField      : "changed",
                         outer_inner_readyItemsSelect: "OK",
                         outer_inner_readyTabs       : "first"])
        def inner = view.outer.inner

        expect:
        inner.readyField.value == "changed"
        inner.readyItemsSelect.value == Status.OK
        inner.readyTabs.selectedTab.id.get() == "first"

        when:
        open([:])

        then:
        inner.readyField.value == "ready"
        inner.readyItemsSelect.value == null
        inner.readyTabs.selectedTab.id.get() == "second"
    }

    def "initial state of a fragment is saved before the parameters of the view are applied"() {
        given:
        def view = open([viewField: "some text"])
        def readyField = view.outer.inner.readyField

        expect:
        readyField.value == "set by the view"

        when:
        open([:])

        then:
        readyField.value == "ready"
    }

    def "fragment created in BeforeShowEvent reports its changes and is restored"() {
        given:
        def view = open([:])
        def fragment = view.createdBeforeShow
        def reported = []
        fragment.urlQueryParameters.binders.each { binder ->
            binder.addUrlQueryParametersChangeListener { reported << it.queryParameters.parameters }
        }

        when:
        fragment.readyField.value = "changed"
        fragment.readyTabs.selectedIndex = 0

        then:
        reported == [[late_readyField: ["changed"]], [late_readyTabs: ["first"]]]

        when:
        open([:])

        then:
        fragment.readyField.value == "ready"
        fragment.readyTabs.selectedTab.id.get() == "second"
    }

    // --- helpers ---

    private FragmentUrlQueryParamsTestView open(Map<String, String> parameters) {
        ui.navigate(FragmentUrlQueryParamsTestView, QueryParameters.simple(parameters))
        ui.internals.activeRouterTargetsChain.first() as FragmentUrlQueryParamsTestView
    }
}
