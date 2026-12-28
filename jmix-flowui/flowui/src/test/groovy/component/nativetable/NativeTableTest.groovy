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

package component.nativetable

import com.vaadin.flow.component.Component
import com.vaadin.flow.component.HasComponentsOfType
import com.vaadin.flow.component.Tag
import com.vaadin.flow.component.html.Span
import com.vaadin.flow.component.html.Table
import com.vaadin.flow.component.orderedlayout.VerticalLayout
import io.jmix.flowui.UiComponents
import io.jmix.flowui.component.UiComponentUtils
import io.jmix.flowui.component.textfield.TypedTextField
import io.jmix.flowui.view.ViewValidation
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import test_support.spec.FlowuiTestSpecification

@SpringBootTest
class NativeTableTest extends FlowuiTestSpecification {

    @Autowired
    UiComponents uiComponents

    @Autowired
    ViewValidation viewValidation

    def "A component in a cell of a row added in Java is found by id and by traversal"() {
        given:
        def layout = new VerticalLayout(tableWithField())

        expect:
        UiComponentUtils.findComponent(layout, "field").isPresent()
        UiComponentUtils.getComponents(layout).any { it.id.orElse(null) == "field" }

        and: "The lookup can start at a part of the table"
        UiComponentUtils.findComponent(layout.getComponentAt(0).body, "field").isPresent()
    }

    def "A required field in a cell is validated unless the table is disabled"() {
        given:
        def table = tableWithField()
        table.enabled = enabled

        expect:
        viewValidation.validateUiComponents(new VerticalLayout(table)).isEmpty() == !enabled

        where:
        enabled << [true, false]
    }

    def "A typed container that is not a part of a table is a container too"() {
        given: "A component that implements HasComponentsOfType<Span> only"
        def span = new Span()
        span.setId("typedChild")
        def container = new TypedContainer()
        container.add(span)

        expect:
        UiComponentUtils.isContainer(container)
        UiComponentUtils.findOwnComponent(container, "typedChild").get().is(span)
        UiComponentUtils.getComponents(container) as List == [span]
    }

    def "A typed container without focusable components does not end the search for the component to focus"() {
        given:
        def container = new TypedContainer()
        container.add(new Span())
        def field = uiComponents.create(TypedTextField)

        and: "A table whose head has nothing to focus"
        def table = tableWithField()
        table.addHeaderRow("Name")

        expect:
        UiComponentUtils.findFocusComponent(new VerticalLayout(container, field)).get().is(field)
        (UiComponentUtils.findFocusComponent(new VerticalLayout(table)).get() as Component).id.get() == "field"
    }

    protected Table tableWithField() {
        def field = uiComponents.create(TypedTextField)
        field.setId("field")
        field.required = true

        def table = uiComponents.create(Table)
        table.addRow().addDataCell(field)
        return table
    }

    @Tag("div")
    static class TypedContainer extends Component implements HasComponentsOfType<Span> {
    }
}
