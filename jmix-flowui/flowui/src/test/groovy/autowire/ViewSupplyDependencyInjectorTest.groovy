/*
 * Copyright 2024 Haulmont.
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

package autowire


import autowire.view.ViewItemDownloadHandlerView
import autowire.view.ViewSupplyDependencyInjectorView
import com.vaadin.flow.data.renderer.ComponentRenderer
import io.jmix.core.DevelopmentException
import org.springframework.boot.test.context.SpringBootTest
import test_support.spec.FlowuiTestSpecification

@SpringBootTest
class ViewSupplyDependencyInjectorTest extends FlowuiTestSpecification {

    @Override
    void setup() {
        registerViewBasePackages("autowire.view")
    }

    def "Autowire renderers"() {
        when: "SupplyDependencyInjectorView is opened"
        def view = navigateToView ViewSupplyDependencyInjectorView

        then: "The renderers will be set"
        view.dataGrid.getColumnByKey("name").getRenderer() instanceof ComponentRenderer
        view.component.getItemRenderer() instanceof ComponentRenderer
    }

    def "Autowire download handlers"() {
        when: "SupplyDependencyInjectorView is opened"
        def view = navigateToView ViewSupplyDependencyInjectorView

        then: "The components and the items get the supplied handlers"
        view.button.downloadHandler.is(view.downloadHandler)
        view.comboButton.downloadHandler.is(view.downloadHandler)
        view.comboButton.getItem("textItem").downloadHandler.is(view.downloadHandler)
        view.dropdownButton.getItem("componentItem").downloadHandler.is(view.downloadHandler)
        view.userMenu.getItem("parentItem").getSubPart("childItem").downloadHandler.is(view.downloadHandler)
    }

    def "A download handler cannot be supplied to a view item"() {
        when:
        navigateToView ViewItemDownloadHandlerView

        then:
        def exception = thrown(DevelopmentException)
        exception.message.contains("'downloadHandler'")
    }
}
