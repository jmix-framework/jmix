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

package role_detail;

import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.router.RouteParameters;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.StandardDetailView;
import io.jmix.flowui.view.navigation.ViewNavigationSupport;
import io.jmix.securityflowui.view.rowlevelrole.RowLevelRoleModelDetailView;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import test_support.SecurityFlowuiTestConfiguration;
import test_support.TestNoRoleDescriptionsUiAuthenticator;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The user may not view the description and the localized values of a role, so security hides the fields bound to them,
 * and may only view its other attributes. The view must not give back what security took away.
 */
@UiTest(viewBasePackages = {"io.jmix.securityflowui.view", "test_support.view"},
        authenticator = TestNoRoleDescriptionsUiAuthenticator.class)
@SpringBootTest(classes = {SecurityFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
public class RowLevelRoleModelDetailViewSecurityTest {

    @Autowired
    ViewNavigationSupport viewNavigationSupport;

    @Test
    void descriptionTab_userWhoMayViewNoneOfItsFields_isDisabled() {
        RowLevelRoleModelDetailView view = openNewRole();

        assertThat(UiTestUtils.<Tab>getComponent(view, "generalTab").isEnabled()).isTrue();
        assertThat(UiTestUtils.<Tab>getComponent(view, "descriptionTab").isEnabled()).isFalse();
    }

    @Test
    void codeField_newRoleAndUserWhoMayOnlyViewCode_isReadOnly() {
        TypedTextField<String> codeField = UiTestUtils.getComponent(openNewRole(), "codeField");

        assertThat(codeField.isVisible()).isTrue();
        assertThat(codeField.isReadOnly()).isTrue();
    }

    RowLevelRoleModelDetailView openNewRole() {
        viewNavigationSupport.navigate(RowLevelRoleModelDetailView.class, new RouteParameters(
                RowLevelRoleModelDetailView.ROUTE_PARAM_NAME, StandardDetailView.NEW_ENTITY_ID));
        return UiTestUtils.getCurrentView();
    }
}
