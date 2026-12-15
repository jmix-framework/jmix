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

package jmix_ui_test_extension;

import com.vaadin.flow.component.UI;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.ViewRegistry;
import jmix_ui_test_extension.test_support.view_override.addon.TestViewOverrideAddonConfiguration;
import jmix_ui_test_extension.test_support.view_override.app.TestViewOverrideAppConfiguration;
import jmix_ui_test_extension.test_support.view_override.app.view.TestAppView;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import test_support.FlowuiTestConfiguration;

/**
 * Checks that without view base packages an application view overriding an add-on view wins, as in the running
 * application, whatever the registration order of the view controllers configuration beans.
 */
@UiTest
// The add-on configuration goes after the application one, so its view controllers configuration bean
// is registered last.
@SpringBootTest(classes = {FlowuiTestConfiguration.class, TestViewOverrideAppConfiguration.class,
        TestViewOverrideAddonConfiguration.class, FlowuiTestAssistConfiguration.class})
class UiTestViewOverrideTest {

    @Autowired
    ViewRegistry viewRegistry;

    @Test
    void getViewInfo_viewOverriddenByApplication_returnsApplicationView() {
        Assertions.assertEquals(TestAppView.class,
                viewRegistry.getViewInfo("test_OverriddenView").getControllerClass());
    }

    @Test
    void navigate_routeOverriddenByApplication_opensApplicationView() {
        UI.getCurrent().navigate("test-overridden-view");

        Assertions.assertEquals(TestAppView.class, UiTestUtils.getCurrentView().getClass());
    }
}
