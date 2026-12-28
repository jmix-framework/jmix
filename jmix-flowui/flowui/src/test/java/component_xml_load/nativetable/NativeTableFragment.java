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

package component_xml_load.nativetable;

import com.vaadin.flow.component.html.TableBody;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import io.jmix.flowui.component.nativetable.JmixNativeTable;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.fragment.Fragment;
import io.jmix.flowui.fragment.FragmentDescriptor;
import io.jmix.flowui.view.ViewComponent;

@FragmentDescriptor("native-table-fragment.xml")
public class NativeTableFragment extends Fragment<VerticalLayout> {

    @ViewComponent
    public JmixNativeTable fragmentTable;
    @ViewComponent
    public TableBody fragmentTableBody;
    @ViewComponent
    public TypedTextField<String> fragmentTableField;
}
