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

package component.grid

import component.grid.view.DataGridTestView
import io.jmix.flowui.facet.settings.component.DataGridSettings
import io.jmix.flowui.facet.settings.component.binder.DataGridSettingsBinder
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import test_support.spec.FlowuiTestSpecification

@SpringBootTest
class DataGridSettingsBinderTest extends FlowuiTestSpecification {

    @Autowired
    DataGridSettingsBinder dataGridSettingsBinder

    @Override
    void setup() {
        registerViewBasePackages("component.grid")
    }

    def "A saved column order keeps the leading frozen and trailing frozen-to-end columns at the edges"() {
        given: "Frozen columns at the start and inside the grid, a frozen-to-end column at the end"
        def grid = navigateToView(DataGridTestView).dataGridFrozenColumns

        and: "Settings saved with other columns before the first frozen column and after the frozen-to-end one"
        def settings = createSettings("dateTime", "amount", "date", "number", "time")

        when: "Apply the settings"
        dataGridSettingsBinder.applySettings(grid, settings)

        then: "The edge columns return to the edges, the other columns keep the saved order"
        grid.columns*.key == ["number", "dateTime", "date", "time", "amount"]
    }

    def "A saved column order that would split a joined header cell keeps the current order"() {
        given: "A grid with a header cell joining the first frozen column and the column after it"
        def grid = navigateToView(DataGridTestView).dataGridFrozenColumns
        grid.prependHeaderRow().join(grid.getColumnByKey("number"), grid.getColumnByKey("date"))

        and: "Settings saved with a column before the joined columns"
        def settings = createSettings("dateTime", "number", "date", "time", "amount")

        when: "Apply the settings"
        dataGridSettingsBinder.applySettings(grid, settings)

        then: "The view keeps working with the current column order"
        noExceptionThrown()
        grid.columns*.key == ["number", "date", "time", "dateTime", "amount"]
    }

    DataGridSettings createSettings(String... keys) {
        new DataGridSettings(columns: keys.collect { new DataGridSettings.Column(key: it) })
    }
}
