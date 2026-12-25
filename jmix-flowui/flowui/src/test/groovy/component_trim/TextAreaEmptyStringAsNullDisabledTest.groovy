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

package component_trim

import com.vaadin.flow.internal.nodefeature.ElementPropertyMap
import component_trim.view.ComponentTrimView
import io.jmix.core.Metadata
import io.jmix.flowui.component.textarea.JmixTextArea
import io.jmix.flowui.data.value.ContainerValueSource
import io.jmix.flowui.model.DataComponents
import io.jmix.flowui.model.InstanceContainer
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import test_support.entity.dataaware.TestLengthEntity
import test_support.spec.FlowuiTestSpecification

@SpringBootTest(properties = "jmix.ui.component.text-area-empty-string-as-null = false")
class TextAreaEmptyStringAsNullDisabledTest extends FlowuiTestSpecification {

    @Autowired
    DataComponents dataComponents

    @Autowired
    Metadata metadata

    @Override
    void setup() {
        registerViewBasePackages "component_trim.view"
    }

    def "TextArea bound to an attribute sets it to an empty string for blank input from the client"() {
        given: "TextArea bound to an entity attribute with a value"
        def textArea = navigateToView(ComponentTrimView).textArea
        def entity = createEntity("value")
        bindToAttribute textArea, entity

        when: "The client sends whitespace only"
        textArea.element.node.getFeature(ElementPropertyMap)
                .deferredUpdateFromClient("value", "   ")
                .run()

        then: "The attribute gets an empty string"
        entity.lengthAttribute == ""
    }

    def "TextArea sets a null attribute of an entity set to the container to an empty string"() {
        given: "TextArea bound to an entity attribute with a value"
        def textArea = navigateToView(ComponentTrimView).textArea
        def container = bindToAttribute textArea, createEntity("value")
        def entity = createEntity(null)

        when: "An entity with a null attribute is set to the container"
        container.setItem(entity)

        then: "The attribute gets an empty string"
        entity.lengthAttribute == ""
    }

    TestLengthEntity createEntity(String attributeValue) {
        def entity = metadata.create(TestLengthEntity)
        entity.lengthAttribute = attributeValue
        entity
    }

    InstanceContainer<TestLengthEntity> bindToAttribute(JmixTextArea textArea, TestLengthEntity entity) {
        def container = dataComponents.createInstanceContainer(TestLengthEntity)
        container.setItem(entity)
        textArea.valueSource = new ContainerValueSource<>(container, "lengthAttribute")
        container
    }
}
