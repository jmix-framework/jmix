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

package component_xml_load.screen;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.component.multiselectcombobox.JmixMultiSelectComboBox;
import io.jmix.flowui.component.multiselectcomboboxpicker.JmixMultiSelectComboBoxPicker;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;

@Route("multi-select-combo-box-i18n-view")
@ViewController("MultiSelectComboBoxI18nView")
@ViewDescriptor("multi-select-combo-box-i18n-view.xml")
public class MultiSelectComboBoxI18nView extends StandardView {

    @ViewComponent
    public JmixMultiSelectComboBox<?> multiSelectComboBoxNoI18n;
    @ViewComponent
    public JmixMultiSelectComboBox<?> multiSelectComboBoxEmptyI18n;
    @ViewComponent
    public JmixMultiSelectComboBox<?> multiSelectComboBoxFullI18n;
    @ViewComponent
    public JmixMultiSelectComboBox<?> multiSelectComboBoxPartialI18n;

    @ViewComponent
    public JmixMultiSelectComboBoxPicker<?> multiSelectComboBoxPickerNoI18n;
    @ViewComponent
    public JmixMultiSelectComboBoxPicker<?> multiSelectComboBoxPickerEmptyI18n;
    @ViewComponent
    public JmixMultiSelectComboBoxPicker<?> multiSelectComboBoxPickerFullI18n;
    @ViewComponent
    public JmixMultiSelectComboBoxPicker<?> multiSelectComboBoxPickerPartialI18n;
}
