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

package component.datepicker

import com.vaadin.flow.component.Component
import com.vaadin.flow.component.datetimepicker.DateTimePicker
import com.vaadin.flow.internal.nodefeature.ElementPropertyMap
import component.datepicker.view.DisabledDatesTestView
import org.springframework.boot.test.context.SpringBootTest
import test_support.spec.FlowuiTestSpecification

/**
 * The calendar only greys disabled dates out, so a date typed by hand must be rejected on the server.
 */
@SpringBootTest
class DisabledDatesTest extends FlowuiTestSpecification {

    void setup() {
        registerViewBasePackages("component.datepicker.view")
    }

    def "#pickerId rejects a typed date disabled by #constraint"() {
        given: "a picker with disabled dates, disabled weekdays and a date metadata provider"
        def picker = navigateToView(DisabledDatesTestView)[pickerId]

        when: "the user types a disabled date"
        typeFromClient(picker, disabled)

        then: "the picker is invalid"
        picker.invalid
        picker.errorMessage == "This date is not available"

        when: "the user types an available date"
        typeFromClient(picker, available)

        then: "the picker is valid"
        !picker.invalid

        where:
        pickerId         | constraint              | disabled           || available
        "datePicker"     | "disabledDates"         | "2026-12-25"       || "2026-12-29"
        "datePicker"     | "disabledWeekdays"      | "2026-12-26"       || "2026-12-29"
        "datePicker"     | "dateMetadataProvider"  | "2026-12-28"       || "2026-12-29"
        "dateTimePicker" | "disabledDates"         | "2026-12-25T00:30" || "2026-12-29T00:30"
        "dateTimePicker" | "disabledWeekdays"      | "2026-12-26T00:30" || "2026-12-29T00:30"
        "dateTimePicker" | "dateMetadataProvider"  | "2026-12-28T00:30" || "2026-12-29T00:30"
    }

    def "an error message set in the i18n object of a picker replaces the default one"() {
        given: "pickers with their own message about a disabled date"
        def view = navigateToView(DisabledDatesTestView)
        view.datePicker.i18n.disabledDateErrorMessage = "We are closed"
        view.dateTimePicker.i18n = new DateTimePicker.DateTimePickerI18n()
                .setDisabledDateErrorMessage("No visits on this day")

        when: "the user types a disabled date"
        typeFromClient(view.datePicker, "2026-12-26")
        typeFromClient(view.dateTimePicker, "2026-12-26T00:30")

        then: "the pickers show their own messages"
        view.datePicker.errorMessage == "We are closed"
        view.dateTimePicker.errorMessage == "No visits on this day"
    }

    private static void typeFromClient(Component picker, String value) {
        picker.element.node.getFeature(ElementPropertyMap)
                .deferredUpdateFromClient("value", value)
                .run()
    }
}
