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

package component.nativeform

import com.vaadin.flow.component.UI
import com.vaadin.flow.component.html.NativeForm
import com.vaadin.flow.component.internal.UIInternals
import io.jmix.flowui.UiComponents
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import test_support.spec.FlowuiTestSpecification

@SpringBootTest
class NativeFormTest extends FlowuiTestSpecification {

    @Autowired
    UiComponents uiComponents

    def "The form registers its CSRF token listener when it is attached"() {
        when: "A form is added to the page"
        UI.current.add(uiComponents.create(NativeForm))

        then: "The script of the listener is sent to the browser"
        pendingInvocations()*.expression.any { it.contains("formdata") }
    }

    protected List<UIInternals.JavaScriptInvocation> pendingInvocations() {
        def internals = UI.current.internals
        internals.stateTree.runExecutionsBeforeClientResponse()
        return internals.dumpPendingJavaScriptInvocations()*.invocation
    }
}
