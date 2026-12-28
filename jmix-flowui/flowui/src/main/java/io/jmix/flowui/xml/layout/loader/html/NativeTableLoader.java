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

package io.jmix.flowui.xml.layout.loader.html;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HtmlComponent;
import com.vaadin.flow.component.html.*;
import io.jmix.flowui.component.nativetable.JmixNativeTable;
import io.jmix.flowui.exception.GuiDevelopmentException;
import io.jmix.flowui.kit.xml.layout.support.LoaderUtils;
import org.dom4j.Element;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class NativeTableLoader extends AbstractTypedHtmlContainerLoader<JmixNativeTable> {

    @Override
    protected JmixNativeTable createComponent() {
        return factory.create(JmixNativeTable.class);
    }

    @Override
    public void loadComponent() {
        super.loadComponent();

        componentLoader().loadAriaLabel(resultComponent, element);
    }

    /**
     * {@inheritDoc}
     * <p>
     * The table puts a part in its place itself, so the parts can follow in any order.
     */
    @Override
    protected boolean addSubComponent(Component child, Element childElement) {
        if (child instanceof TableCaption caption) {
            checkSinglePart(resultComponent.hasCaption(), childElement);
            resultComponent.setCaption(caption);
        } else if (child instanceof TableColumnGroup columnGroup) {
            resultComponent.addColumnGroup(columnGroup);
        } else if (child instanceof TableHead head) {
            checkSinglePart(resultComponent.hasHead(), childElement);
            resultComponent.setHead(head);
        } else if (child instanceof TableBody body) {
            resultComponent.addBody(body);
        } else if (child instanceof TableFoot foot) {
            checkSinglePart(resultComponent.hasFoot(), childElement);
            resultComponent.setFoot(foot);
        } else {
            return false;
        }
        return true;
    }

    protected void checkSinglePart(boolean alreadyAdded, Element partElement) {
        if (alreadyAdded) {
            throw new GuiDevelopmentException(String.format("'%s' must have no more than one '%s'",
                    element.getName(), partElement.getName()), context);
        }
    }

    public static class TableCaptionLoader extends AbstractHtmlContainerLoader<TableCaption> {

        @Override
        protected TableCaption createComponent() {
            return factory.create(TableCaption.class);
        }
    }

    public static class TableColumnGroupLoader extends AbstractTypedHtmlContainerLoader<TableColumnGroup> {

        @Override
        protected TableColumnGroup createComponent() {
            return factory.create(TableColumnGroup.class);
        }

        @Override
        public void loadComponent() {
            super.loadComponent();

            loadInteger(element, "span", resultComponent::setSpan);
        }

        @Override
        protected boolean addSubComponent(Component child, Element childElement) {
            if (child instanceof TableColumn column) {
                resultComponent.add(column);
                return true;
            }
            return false;
        }
    }

    public static class TableColumnLoader extends AbstractHtmlComponentLoader<TableColumn> {

        @Override
        protected TableColumn createComponent() {
            return factory.create(TableColumn.class);
        }

        @Override
        public void loadComponent() {
            super.loadComponent();

            loadInteger(element, "span", resultComponent::setSpan);
        }
    }

    protected abstract static class AbstractTableRowContainerLoader<T extends HtmlComponent & TableRowContainer>
            extends AbstractTypedHtmlContainerLoader<T> {

        @Override
        protected boolean addSubComponent(Component child, Element childElement) {
            if (child instanceof TableRow row) {
                resultComponent.add(row);
                return true;
            }
            return false;
        }
    }

    public static class TableHeadLoader extends AbstractTableRowContainerLoader<TableHead> {

        @Override
        protected TableHead createComponent() {
            return factory.create(TableHead.class);
        }
    }

    public static class TableBodyLoader extends AbstractTableRowContainerLoader<TableBody> {

        @Override
        protected TableBody createComponent() {
            return factory.create(TableBody.class);
        }
    }

    public static class TableFootLoader extends AbstractTableRowContainerLoader<TableFoot> {

        @Override
        protected TableFoot createComponent() {
            return factory.create(TableFoot.class);
        }
    }

    public static class TableRowLoader extends AbstractTypedHtmlContainerLoader<TableRow> {

        @Override
        protected TableRow createComponent() {
            return factory.create(TableRow.class);
        }

        @Override
        protected boolean addSubComponent(Component child, Element childElement) {
            if (child instanceof TableCell cell) {
                resultComponent.add(cell);
                return true;
            }
            return false;
        }
    }

    protected abstract static class AbstractTableCellLoader<T extends TableCell>
            extends AbstractHtmlContainerLoader<T> {

        @Override
        public void loadComponent() {
            super.loadComponent();

            loadInteger(element, "colspan", resultComponent::setColspan);
            loadInteger(element, "rowspan", resultComponent::setRowspan);
            loadString(element, "headerIds")
                    .ifPresent(headerIds -> resultComponent.setHeaderIds(LoaderUtils.split(headerIds)));
        }
    }

    public static class TableHeaderCellLoader extends AbstractTableCellLoader<TableHeaderCell> {

        @Override
        protected TableHeaderCell createComponent() {
            return factory.create(TableHeaderCell.class);
        }

        @Override
        public void loadComponent() {
            super.loadComponent();

            loadEnum(element, TableHeaderCell.Scope.class, "scope", resultComponent::setScope);

            componentLoader().loadClickNotifierAttributes(resultComponent, element);
        }
    }

    public static class TableDataCellLoader extends AbstractTableCellLoader<TableDataCell> {

        @Override
        protected TableDataCell createComponent() {
            return factory.create(TableDataCell.class);
        }

        @Override
        public void loadComponent() {
            super.loadComponent();

            componentLoader().loadClickNotifierAttributes(resultComponent, element);
        }
    }
}
