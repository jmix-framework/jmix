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

    def "A saved column order keeps frozen columns at the start and frozen-to-end columns at the end"() {
        given: "A grid with a frozen column and a frozen-to-end column"
        def grid = navigateToView(DataGridTestView).dataGridFrozenColumns

        and: "Settings saved with other columns around the frozen ones"
        def settings = new DataGridSettings(
                columns: ["time", "amount", "date", "number", "dateTime"].collect { new DataGridSettings.Column(key: it) })

        when: "Apply the settings"
        dataGridSettingsBinder.applySettings(grid, settings)

        then: "The frozen columns are at the edges, the other columns keep the saved order"
        grid.columns*.key == ["number", "time", "date", "dateTime", "amount"]
    }
}
