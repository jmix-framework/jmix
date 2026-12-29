/*
 * Copyright 2022 Haulmont.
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

package io.jmix.flowui.kit.meta.element;

import com.vaadin.flow.component.html.*;
import io.jmix.flowui.kit.meta.StudioAvailableChildrenInfo;
import io.jmix.flowui.kit.meta.StudioElement;
import io.jmix.flowui.kit.meta.StudioPropertiesBinding;
import io.jmix.flowui.kit.meta.StudioUiKit;
import io.jmix.flowui.kit.meta.StudioPropertyGroups;
import io.jmix.flowui.kit.meta.StudioXmlElements;

@StudioUiKit
interface StudioHTMLElements {

    @StudioElement(
            name = "Description",
            classFqn = "com.vaadin.flow.component.html.DescriptionList$Description",
            xmlElement = StudioXmlElements.DESCRIPTION,
            target = {"com.vaadin.flow.component.html.DescriptionList"},
            visible = true,
            propertyGroups = StudioPropertyGroups.HtmlTextElementDefaultProperties.class)
    DescriptionList.Description description();

    @StudioElement(
            name = "Term",
            classFqn = "com.vaadin.flow.component.html.DescriptionList$Term",
            xmlElement = StudioXmlElements.TERM,
            target = "com.vaadin.flow.component.html.DescriptionList",
            visible = true,
            propertyGroups = StudioPropertyGroups.HtmlTextElementDefaultProperties.class)
    DescriptionList.Term term();

    @StudioElement(
            name = "Source",
            classFqn = "com.vaadin.flow.component.html.Source",
            xmlElement = StudioXmlElements.SOURCE,
            target = {"com.vaadin.flow.component.html.Video", "com.vaadin.flow.component.html.Audio"},
            visible = true,
            propertyGroups = StudioPropertyGroups.SourceComponent.class)
    Source source();

    @StudioElement(
            name = "TableCaption",
            classFqn = "com.vaadin.flow.component.html.TableCaption",
            xmlElement = StudioXmlElements.TABLE_CAPTION,
            target = "io.jmix.flowui.component.nativetable.JmixNativeTable",
            visible = true,
            unlimitedCount = false,
            propertyGroups = StudioPropertyGroups.TableCaptionComponent.class,
            propertiesBindings = @StudioPropertiesBinding(
                    source = "dataContainer",
                    item = "property"
            ),
            availableChildren = @StudioAvailableChildrenInfo(
                    availableClasses = @StudioAvailableChildrenInfo.ClassInfo(
                            qualifiedName = StudioAvailableChildrenInfo.FLOW_COMPONENT_FQN,
                            maxCount = 99999
                    )
            )
    )
    TableCaption tableCaption();

    @StudioElement(
            name = "TableColumnGroup",
            classFqn = "com.vaadin.flow.component.html.TableColumnGroup",
            xmlElement = StudioXmlElements.TABLE_COLUMN_GROUP,
            target = "io.jmix.flowui.component.nativetable.JmixNativeTable",
            visible = true,
            propertyGroups = StudioPropertyGroups.TableColumnGroupComponent.class)
    TableColumnGroup tableColumnGroup();

    @StudioElement(
            name = "TableColumn",
            classFqn = "com.vaadin.flow.component.html.TableColumn",
            xmlElement = StudioXmlElements.TABLE_COLUMN,
            target = "com.vaadin.flow.component.html.TableColumnGroup",
            visible = true,
            propertyGroups = StudioPropertyGroups.TableColumnComponent.class)
    TableColumn tableColumn();

    @StudioElement(
            name = "TableHead",
            classFqn = "com.vaadin.flow.component.html.TableHead",
            xmlElement = StudioXmlElements.TABLE_HEAD,
            target = "io.jmix.flowui.component.nativetable.JmixNativeTable",
            visible = true,
            unlimitedCount = false,
            propertyGroups = StudioPropertyGroups.ClickableTablePart.class)
    TableHead tableHead();

    @StudioElement(
            name = "TableBody",
            classFqn = "com.vaadin.flow.component.html.TableBody",
            xmlElement = StudioXmlElements.TABLE_BODY,
            target = "io.jmix.flowui.component.nativetable.JmixNativeTable",
            visible = true,
            propertyGroups = StudioPropertyGroups.ClickableTablePart.class)
    TableBody tableBody();

    @StudioElement(
            name = "TableFoot",
            classFqn = "com.vaadin.flow.component.html.TableFoot",
            xmlElement = StudioXmlElements.TABLE_FOOT,
            target = "io.jmix.flowui.component.nativetable.JmixNativeTable",
            visible = true,
            unlimitedCount = false,
            propertyGroups = StudioPropertyGroups.ClickableTablePart.class)
    TableFoot tableFoot();

    @StudioElement(
            name = "TableRow",
            classFqn = "com.vaadin.flow.component.html.TableRow",
            xmlElement = StudioXmlElements.TABLE_ROW,
            target = {
                    "com.vaadin.flow.component.html.TableHead",
                    "com.vaadin.flow.component.html.TableBody",
                    "com.vaadin.flow.component.html.TableFoot"
            },
            visible = true,
            propertyGroups = StudioPropertyGroups.ClickableTablePart.class)
    TableRow tableRow();

    @StudioElement(
            name = "TableHeaderCell",
            classFqn = "com.vaadin.flow.component.html.TableHeaderCell",
            xmlElement = StudioXmlElements.TABLE_HEADER_CELL,
            target = "com.vaadin.flow.component.html.TableRow",
            visible = true,
            propertyGroups = StudioPropertyGroups.TableHeaderCellComponent.class,
            propertiesBindings = @StudioPropertiesBinding(
                    source = "dataContainer",
                    item = "property"
            ),
            availableChildren = @StudioAvailableChildrenInfo(
                    availableClasses = @StudioAvailableChildrenInfo.ClassInfo(
                            qualifiedName = StudioAvailableChildrenInfo.FLOW_COMPONENT_FQN,
                            maxCount = 99999
                    )
            )
    )
    TableHeaderCell tableHeaderCell();

    @StudioElement(
            name = "TableDataCell",
            classFqn = "com.vaadin.flow.component.html.TableDataCell",
            xmlElement = StudioXmlElements.TABLE_DATA_CELL,
            target = "com.vaadin.flow.component.html.TableRow",
            visible = true,
            propertyGroups = StudioPropertyGroups.TableDataCellComponent.class,
            propertiesBindings = @StudioPropertiesBinding(
                    source = "dataContainer",
                    item = "property"
            ),
            availableChildren = @StudioAvailableChildrenInfo(
                    availableClasses = @StudioAvailableChildrenInfo.ClassInfo(
                            qualifiedName = StudioAvailableChildrenInfo.FLOW_COMPONENT_FQN,
                            maxCount = 99999
                    )
            )
    )
    TableDataCell tableDataCell();

    @StudioElement(
            name = "Html Content",
            xmlElement = StudioXmlElements.CONTENT,
            target = "com.vaadin.flow.component.Html"
    )
    void htmlContent();
}