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

import com.vaadin.flow.router.Location
import com.vaadin.flow.router.QueryParameters
import facet.url_query_parameters.view.UrlQueryParametersFacetTestView
import org.springframework.boot.test.context.SpringBootTest
import test_support.spec.FlowuiTestSpecification
import tools.jackson.databind.node.StringNode

/**
 * Binders that are registered, replaced and removed from Java while the view is opened and used.
 */
@SpringBootTest
class UrlQueryParametersFacetTest extends FlowuiTestSpecification {

    static final String ROUTE = "UrlQueryParametersFacetTestView"

    @Override
    void setup() {
        registerViewBasePackages("facet.url_query_parameters")
    }

    def "binder registered in BeforeShowEvent receives the opening parameters after its initial state is saved"() {
        when:
        def view = open([a: "1"])

        then:
        view.beforeShowBinder.receivedParameters == [[a: ["1"]]]
        view.beforeShowBinder.calls == ["save", "update"]
    }

    def "binder registered after the view is opened receives only the parameters of the next navigation"() {
        given:
        def view = open([a: "1"])
        def binder = new TestRecordingBinder()

        when:
        view.urlQueryParameters.registerBinder(binder)

        then:
        binder.calls == ["save"]

        when:
        open([a: "2"])

        then:
        binder.calls == ["save", "restore", "update"]
        binder.receivedParameters == [[a: ["2"]]]
    }

    def "pagination binder registered in onInit is restored on re-navigation"() {
        given:
        def view = open([pagination_firstResult: "20", pagination_maxResults: "10"])

        expect:
        view.ownersDl.firstResult == 20

        when:
        def reopenedView = open([:])

        then:
        reopenedView.is(view)
        view.ownersDl.firstResult == 0
    }

    def "binder can replace another binder while the facet restores and applies the state"() {
        given: "a binder that replaces another one each time its own state is changed"
        def view = open([a: "1"])
        def facet = view.urlQueryParameters
        def replaceableBinder = new TestRecordingBinder()
        facet.registerBinder(new TestRecordingBinder({
            facet.removeBinder(replaceableBinder)
            replaceableBinder = new TestRecordingBinder()
            facet.registerBinder(replaceableBinder)
        }))
        facet.registerBinder(replaceableBinder)

        when:
        open([a: "2"])

        then:
        replaceableBinder.receivedParameters == [[a: ["2"]]]
        facet.binders.count { it.is(replaceableBinder) } == 1
    }

    def "parameters reported by a removed binder leave the URL and the binder is no longer listened to"() {
        given:
        def view = open([:])
        def binder = new TestRecordingBinder()
        view.urlQueryParameters.registerBinder(binder)
        binder.report([x: "1"])
        completeUrlUpdate([other: "0"])

        when:
        view.urlQueryParameters.removeBinder(binder)

        then:
        completeUrlUpdate([other: "0", x: "1"]) == [other: ["0"]]

        when:
        binder.report([x: "2"])

        then:
        completeUrlUpdate([other: "0"]) == null
    }

    def "replacing binders in one request keeps every change of the URL"() {
        given:
        def view = open([:])
        def (oldX, oldY, z) = [new TestRecordingBinder(), new TestRecordingBinder(), new TestRecordingBinder()]
        [oldX, oldY, z].each { view.urlQueryParameters.registerBinder(it) }
        oldX.report([x: "1"])
        oldY.report([y: "1"])
        completeUrlUpdate([:])

        when:
        view.urlQueryParameters.removeBinder(oldX)
        view.urlQueryParameters.removeBinder(oldY)
        def newX = new TestRecordingBinder()
        view.urlQueryParameters.registerBinder(newX)
        newX.report([x: "2"])
        z.report([z: "3"])

        then:
        completeUrlUpdate([x: "1", y: "1"]) == [x: ["2"], z: ["3"]]
    }

    // --- helpers ---

    private UrlQueryParametersFacetTestView open(Map<String, String> parameters) {
        ui.navigate(UrlQueryParametersFacetTestView, QueryParameters.simple(parameters))
        def view = ui.internals.activeRouterTargetsChain.first() as UrlQueryParametersFacetTestView
        // The client side updates the URL when the navigation is finished
        ui.internals.dumpPendingJavaScriptInvocations()
        return view
    }

    /**
     * Plays the role of the browser: returns the current URL each time the server asks for it.
     *
     * @return query parameters of the new URL or {@code null} if the URL is not changed
     */
    private Map<String, List<String>> completeUrlUpdate(Map<String, String> currentParameters) {
        def currentLocation = new Location(ROUTE, QueryParameters.simple(currentParameters))
        String newLocation = null

        while (true) {
            def invocations = ui.internals.dumpPendingJavaScriptInvocations()
            def urlRequests = invocations.findAll { it.invocation.expression.contains("window.location.href") }

            invocations.collectMany { it.invocation.parameters }
                    .findAll { it instanceof String && it.startsWith(ROUTE) }
                    .each { newLocation = it }

            if (urlRequests.empty) {
                return newLocation == null ? null : new Location(newLocation).queryParameters.parameters
            }
            urlRequests.each {
                it.complete(StringNode.valueOf("http://localhost:8080/" + currentLocation.pathWithQueryParameters))
            }
        }
    }
}
