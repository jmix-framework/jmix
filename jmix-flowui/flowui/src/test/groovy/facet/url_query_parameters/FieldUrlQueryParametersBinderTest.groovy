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

import com.google.common.base.Throwables
import com.vaadin.flow.router.QueryParameters
import com.vaadin.flow.router.RouteParameters
import facet.url_query_parameters.view.EditedEntityUrlQueryParamsTestView
import facet.url_query_parameters.view.FieldUrlQueryParamsTestView
import facet.url_query_parameters.view.UnknownTypeFieldUrlQueryParamsTestView
import io.jmix.core.DataManager
import io.jmix.core.Metadata
import io.jmix.flowui.UiComponents
import io.jmix.flowui.component.combobox.JmixComboBox
import io.jmix.flowui.component.multiselectcombobox.JmixMultiSelectComboBox
import io.jmix.flowui.component.textfield.JmixPasswordField
import io.jmix.flowui.facet.UrlQueryParametersFacet
import io.jmix.flowui.facet.urlqueryparameters.FieldUrlQueryParametersBinder
import io.jmix.flowui.view.navigation.UrlParamSerializer
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import test_support.entity.sales.Customer
import test_support.entity.sales.Order
import test_support.entity.sales.Status
import test_support.spec.FlowuiTestSpecification

import java.sql.Date as SqlDate
import java.time.LocalDate

/**
 * Values of the fields bound to the URL.
 */
@SpringBootTest
class FieldUrlQueryParametersBinderTest extends FlowuiTestSpecification {

    static final SqlDate SQL_DATE = SqlDate.valueOf("2026-12-25")

    @Autowired
    DataManager dataManager
    @Autowired
    Metadata metadata
    @Autowired
    UiComponents uiComponents
    @Autowired
    UrlParamSerializer urlParamSerializer

    Customer customer

    @Override
    void setup() {
        registerViewBasePackages("facet.url_query_parameters")

        customer = metadata.create(Customer)
        customer.name = "Bob"
        customer = dataManager.save(customer)
    }

    void cleanup() {
        dataManager.remove(customer)
    }

    def "value of #fieldId is written as '#text' and read back"() {
        given:
        def view = open([:])
        def reported = listen(view, fieldId)

        when:
        view[fieldId].value = value

        then:
        reported.last() == [(fieldId): [text]]

        when:
        open([(fieldId): text])

        then:
        view[fieldId].value == value

        where:
        fieldId          | value                      || text
        "textField"      | "some text"                || "some text"
        "boundTextField" | "N-1"                      || "N-1"
        "integerField"   | 5                          || "5"
        "checkbox"       | true                       || "true"
        "datePicker"     | LocalDate.of(2026, 12, 25) || "2026-12-25"
        "statusSelect"   | Status.NOT_OK              || "NOT_OK"
    }

    def "field with a datatype is bound by the value of this datatype"() {
        given:
        def view = open([:])
        def reported = listen(view, "typedDatePicker")

        when:
        view.typedDatePicker.typedValue = SQL_DATE

        then:
        reported.last() == [typedDatePicker: [SQL_DATE.time as String]]

        when:
        open([typedDatePicker: SQL_DATE.time as String])

        then:
        view.typedDatePicker.typedValue == SQL_DATE
    }

    def "entity is read by its id and #fieldId keeps it when the items are loaded"() {
        given:
        def serializedId = urlParamSerializer.serialize(customer.id)

        when:
        def view = open([(fieldId): serializedId])

        then:
        view.customersDc.containsItem(customer)
        view[fieldId].value == customer

        when:
        def reported = listen(view, fieldId)
        view[fieldId].value = null
        view[fieldId].value = customer

        then:
        reported == [[(fieldId): []], [(fieldId): [serializedId]]]

        where:
        fieldId << ["customerPicker", "customerComboBox", "customerSelect", "customerRadio"]
    }

    def "text with special characters is not changed"() {
        given:
        def text = "a/b&c+d~e=\u0416 100%"
        def view = open([:])
        def reported = listen(view, "textField")
        view.textField.value = text

        when:
        open(QueryParameters.fromString(new QueryParameters(reported.last()).queryString))

        then:
        view.textField.value == text
    }

    def "clearing a field without an initial value removes the parameter"() {
        given:
        def view = open([textField: "some text"])
        def reported = listen(view, "textField")

        when:
        view.textField.clear()

        then:
        reported == [[textField: []]]
    }

    def "clearing #fieldId with an initial value keeps the parameter, so the link opens the cleared field"() {
        given:
        def view = open([:])
        def reported = listen(view, fieldId)

        when:
        view[fieldId].clear()

        then:
        reported == [[(fieldId): [text]]]

        when:
        open([(fieldId): text])

        then:
        view[fieldId].empty

        where:
        fieldId            || text
        "initialTextField" || ""
        "initialCheckbox"  || "false"
    }

    def "unusable value '#text' of #parameter is ignored"() {
        when:
        def view = open([(parameter): text])

        then:
        view.integerField.value == 1
        view.statusSelect.value == Status.OK
        view.customTypeComboBox.value == metadata.getClass(Customer)
        view.customerPicker.value == null
        view.initialCheckbox.value

        where:
        parameter         | text
        "integerField"    | "abc"
        "initialCheckbox" | "abc"
        "statusSelect"    | "UNKNOWN"
        "customType"      | "unknown_Entity"
        "customerPicker"  | "00000000-0000-0000-0000-000000000000"
    }

    def "installed serializer and deserializer are used"() {
        given:
        def view = open([customType: "test_Order"])

        expect:
        view.customTypeComboBox.value == metadata.getClass(Order)

        when:
        def reported = listen(view, "customType")
        view.customTypeComboBox.value = metadata.getClass(Customer)

        then:
        reported == [[customType: ["test_Customer"]]]
    }

    def "re-navigation without parameters restores the initial value"() {
        given:
        def view = open([initialTextField: "changed"])

        expect:
        view.initialTextField.value == "changed"

        when:
        def reopenedView = open([:])

        then:
        reopenedView.is(view)
        view.initialTextField.value == "initial"
    }

    def "initial values are not written to the URL"() {
        when:
        def view = open([:])

        then:
        writtenUrls() == []

        when:
        view.initialTextField.value = "changed"
        writtenUrls()
        open([:])

        then:
        writtenUrls() == []
    }

    def "field changed by another field while the state is restored leaves no parameter in the URL"() {
        given:
        def view = open([textField: "some text"])
        view.dependentField.value = "changed"
        writtenUrls()

        when:
        open([:])

        then:
        view.dependentField.value == "dependent"
        writtenUrls() == []
    }

    def "restoring the initial value clears the conversion error"() {
        given:
        def view = open([:])
        view.decimalField.fieldDelegate.conversionInvalid = true

        when:
        open([:])

        then:
        !view.decimalField.invalid
    }

    def "initial value of a field with a datatype is restored without rounding"() {
        given:
        def view = open([decimalField: "1"])

        expect:
        view.decimalField.typedValue == 1.0

        when:
        open([:])

        then:
        view.decimalField.typedValue == 0.12345
    }

    def "entity that is set to the container after the initialization is not changed on re-navigation"() {
        given: "a view that shows another entity now, e.g. a detail view with the loaded one"
        def view = open([:])
        def loadedOrder = metadata.create(Order)
        loadedOrder.number = "loaded"
        view.orderDc.item = loadedOrder

        when:
        open([boundTextField: "N-1"])

        then:
        loadedOrder.number == "loaded"
    }

    def "#kind entity is not changed by a binder registered when the view already edits it"() {
        when: "the field is in a tab that has not been opened"
        ui.navigate(EditedEntityUrlQueryParamsTestView,
                new RouteParameters("id", kind == "new" ? "new" : customer.id as String),
                QueryParameters.simple([nameField: "changed"]))
        def view = ui.internals.activeRouterTargetsChain.first() as EditedEntityUrlQueryParamsTestView

        then:
        view.customerDc.item.name == name
        view.nameField.typedValue == name

        where:
        kind       || name
        "existing" || "Bob"
        "new"      || null
    }

    def "view with a field of an unknown type fails to open"() {
        when:
        ui.navigate(UnknownTypeFieldUrlQueryParamsTestView)

        then:
        def exception = thrown(Exception)
        def cause = Throwables.getRootCause(exception)
        ["unknownTypeComboBox", "datatype", "deserializer"].every { cause.message.contains(it) }
    }

    def "#fieldClass.simpleName can't be bound#condition"() {
        given:
        def field = uiComponents.create(fieldClass)
        field.id = "someField"
        def binder = new FieldUrlQueryParametersBinder(field, applicationContext)
        binder.serializer = serializer

        when:
        binder.updateState(QueryParameters.of("someField", "1"))

        then:
        def exception = thrown(IllegalStateException)
        exception.message.contains("someField")
        exception.message.contains(reason)

        where:
        fieldClass              | serializer     | condition                    || reason
        JmixMultiSelectComboBox | null           | " without its own converters" || "collection"
        JmixPasswordField       | null           | ""                           || "password"
        JmixComboBox            | { "1" }        | " with a serializer only"    || "deserializer"
    }

    // --- helpers ---

    private FieldUrlQueryParamsTestView open(Map<String, String> parameters) {
        open(QueryParameters.simple(parameters))
    }

    private FieldUrlQueryParamsTestView open(QueryParameters parameters) {
        ui.navigate(FieldUrlQueryParamsTestView, parameters)
        ui.internals.activeRouterTargetsChain.first() as FieldUrlQueryParamsTestView
    }

    /**
     * @return URLs with query parameters that the server sends to the browser when a navigation is finished
     */
    private List<String> writtenUrls() {
        ui.internals.stateTree.runExecutionsBeforeClientResponse()
        ui.internals.dumpPendingJavaScriptInvocations()
                .collectMany { it.invocation.parameters }
                .findAll { it instanceof String && it.startsWith("FieldUrlQueryParamsTestView?") }
    }

    private static List<Map<String, List<String>>> listen(FieldUrlQueryParamsTestView view, String name) {
        def reported = []
        def binder = view.urlQueryParameters.getSubPart(name + "Binder") as UrlQueryParametersFacet.Binder
        binder.addUrlQueryParametersChangeListener { reported << it.queryParameters.parameters }
        return reported
    }
}
