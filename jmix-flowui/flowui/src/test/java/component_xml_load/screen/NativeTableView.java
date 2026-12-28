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

import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.html.TableBody;
import com.vaadin.flow.component.html.TableCaption;
import com.vaadin.flow.component.html.TableColumnGroup;
import com.vaadin.flow.component.html.TableDataCell;
import com.vaadin.flow.component.html.TableHead;
import com.vaadin.flow.component.html.TableHeaderCell;
import com.vaadin.flow.component.html.TableRow;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.component.nativetable.JmixNativeTable;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;

@Route(value = "native-table-view")
@ViewController("NativeTableView")
@ViewDescriptor("native-table-view.xml")
public class NativeTableView extends StandardView {

    @ViewComponent
    public JmixNativeTable table;
    @ViewComponent
    public TableCaption caption;
    @ViewComponent
    public TableColumnGroup groupWithColumns;
    @ViewComponent
    public TableColumnGroup groupWithSpan;
    @ViewComponent
    public TableHead head;
    @ViewComponent
    public TableHeaderCell headerCell;
    @ViewComponent
    public TableBody body;
    @ViewComponent
    public TableRow bodyRow;
    @ViewComponent
    public TableDataCell dataCell;
    @ViewComponent
    public TableDataCell boundCell;

    @ViewComponent
    public JmixNativeTable disabledTable;

    @ViewComponent
    public JmixNativeTable formTable;
    @ViewComponent
    public TypedTextField<String> cellField;
    @ViewComponent
    public JmixButton cellButton;

    @ViewComponent
    public JmixNativeTable extensibleTable;
    @ViewComponent
    public TableBody extBody;
    @ViewComponent
    public TableRow extRow;

    @ViewComponent
    public JmixNativeTable partlyEmptyTable;

    public boolean cellButtonClicked;

    @Subscribe(id = "cellButton", subject = "clickListener")
    public void onCellButtonClick(ClickEvent<JmixButton> event) {
        cellButtonClicked = true;
    }
}
