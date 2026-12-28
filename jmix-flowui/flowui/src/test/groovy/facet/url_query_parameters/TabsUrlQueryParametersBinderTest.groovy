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

import com.vaadin.flow.component.tabs.Tab
import com.vaadin.flow.router.QueryParameters
import facet.url_query_parameters.view.TabsUrlQueryParamsTestView
import io.jmix.flowui.facet.UrlQueryParametersFacet
import org.springframework.boot.test.context.SpringBootTest
import test_support.spec.FlowuiTestSpecification

/**
 * The selected tab of {@code tabSheet} and {@code tabs} bound to the URL.
 */
@SpringBootTest
class TabsUrlQueryParametersBinderTest extends FlowuiTestSpecification {

    @Override
    void setup() {
        registerViewBasePackages("facet.url_query_parameters")
    }

    def "tab from the URL is selected and its lazy content is created before BeforeShowEvent"() {
        when:
        def view = open([tab: "lazyTab"])

        then:
        view.selectedTabOnBeforeShow == "lazyTab"
        view.lazyFieldCreatedOnBeforeShow
    }

    def "'#tabId' in the URL keeps the initial tab"() {
        when:
        def view = open([tab: tabId])

        then:
        view.tabSheet.selectedTab.id.get() == "mainTab"

        where:
        tabId << ["hiddenTab", "disabledTab", "unknownTab", ""]
    }

    def "selecting a tab reports its id"() {
        given:
        def view = open([:])
        def reported = listen(view, "tabSheetBinder")

        when:
        view.tabSheet.selectedIndex = 1

        then:
        reported == [[tab: ["lazyTab"]]]
    }

    def "initial selection of a tab added later is not reported and a tab without an id clears the parameter"() {
        given:
        def view = open([:])
        def reported = listen(view, "emptyTabsBinder")

        when:
        view.emptyTabs.add(new Tab("First"), new Tab("Second"))

        then:
        reported == []

        when:
        view.emptyTabs.selectedIndex = 1

        then:
        reported == [[emptyTabs: []]]
    }

    def "re-navigation without parameters restores the initial tab"() {
        given:
        def view = open([tab: "lazyTab"])
        def reported = listen(view, "tabSheetBinder")

        when:
        def reopenedView = open([:])

        then:
        reopenedView.is(view)
        view.tabSheet.selectedTab.id.get() == "mainTab"
        reported == [[tab: []]]
    }

    def "re-navigation keeps the selected tab if the initial one is removed"() {
        given:
        def view = open([tab: "lazyTab"])
        view.tabSheet.remove(0)

        when:
        open([:])

        then:
        view.tabSheet.selectedTab.id.get() == "lazyTab"
    }

    def "parameter is named after the component by default"() {
        when:
        def view = open([tabs: "secondTab"])

        then:
        view.tabs.selectedTab.id.get() == "secondTab"
    }

    // --- helpers ---

    private TabsUrlQueryParamsTestView open(Map<String, String> parameters) {
        ui.navigate(TabsUrlQueryParamsTestView, QueryParameters.simple(parameters))
        ui.internals.activeRouterTargetsChain.first() as TabsUrlQueryParamsTestView
    }

    private static List<Map<String, List<String>>> listen(TabsUrlQueryParamsTestView view, String binderId) {
        def reported = []
        def binder = view.urlQueryParameters.getSubPart(binderId) as UrlQueryParametersFacet.Binder
        binder.addUrlQueryParametersChangeListener { reported << it.queryParameters.parameters }
        return reported
    }
}
