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

package component.delegate

import com.vaadin.flow.internal.nodefeature.ElementPropertyMap
import io.jmix.core.Metadata
import io.jmix.core.metamodel.datatype.DatatypeRegistry
import io.jmix.flowui.UiComponents
import io.jmix.flowui.component.delegate.TextAreaFieldDelegate
import io.jmix.flowui.component.textfield.TypedTextField
import io.jmix.flowui.data.value.ContainerValueSource
import io.jmix.flowui.model.DataComponents
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import test_support.entity.sales.OrderLine
import test_support.spec.FlowuiTestSpecification

@SpringBootTest
class TextAreaFieldDelegateTest extends FlowuiTestSpecification {

    @Autowired
    UiComponents uiComponents

    @Autowired
    DataComponents dataComponents

    @Autowired
    Metadata metadata

    @Autowired
    DatatypeRegistry datatypeRegistry

    def "TextAreaFieldDelegate binds the typed value of a component that supports it"() {
        given: "A typed component bound to an attribute through the delegate"
        def orderLine = metadata.create(OrderLine)
        orderLine.quantity = 5
        def container = dataComponents.createInstanceContainer(OrderLine)
        container.setItem(orderLine)

        TypedTextField<Integer> field = uiComponents.create(TypedTextField)
        field.datatype = datatypeRegistry.get(Integer)
        def delegate = applicationContext.getBean(TextAreaFieldDelegate, field)

        when: "The value source is set"
        delegate.setValueSource(new ContainerValueSource<>(container, "quantity"))

        then: "The component has the attribute value"
        field.typedValue == 5

        when: "The client sends another value"
        field.element.node.getFeature(ElementPropertyMap)
                .deferredUpdateFromClient("value", "7")
                .run()

        then: "The attribute gets the typed value"
        orderLine.quantity == 7
    }
}
