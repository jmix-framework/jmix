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

package component.datepicker.view;

import com.vaadin.flow.component.datepicker.DateMetadata;
import com.vaadin.flow.component.datepicker.DateMetadataProvider;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.component.datepicker.TypedDatePicker;
import io.jmix.flowui.component.datetimepicker.TypedDateTimePicker;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.Supply;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

@Route("disabled-dates-test-view")
@ViewController("DisabledDatesTestView")
@ViewDescriptor("disabled-dates-test-view.xml")
public class DisabledDatesTestView extends StandardView {

    protected static final LocalDate INVENTORY_DAY = LocalDate.of(2026, 12, 28);

    @ViewComponent
    public TypedDatePicker<LocalDate> datePicker;
    @ViewComponent
    public TypedDateTimePicker<OffsetDateTime> dateTimePicker;

    @Subscribe
    public void onInit(InitEvent event) {
        // The date the user sees is not the date in the server's time zone.
        dateTimePicker.setZoneId(ZoneId.of("Pacific/Kiritimati"));
    }

    @Supply(to = "datePicker", subject = "dateMetadataProvider")
    public DateMetadataProvider datePickerDateMetadataProvider() {
        return inventoryDayProvider();
    }

    @Supply(to = "dateTimePicker", subject = "dateMetadataProvider")
    public DateMetadataProvider dateTimePickerDateMetadataProvider() {
        return inventoryDayProvider();
    }

    protected DateMetadataProvider inventoryDayProvider() {
        return DateMetadataProvider.perDate(date ->
                INVENTORY_DAY.equals(date) ? new DateMetadata(date, true) : null);
    }
}
