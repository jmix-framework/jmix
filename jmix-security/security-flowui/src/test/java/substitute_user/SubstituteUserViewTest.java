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

package substitute_user;

import io.jmix.flowui.DialogWindows;
import io.jmix.flowui.component.listbox.JmixListBox;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.navigation.ViewNavigationSupport;
import io.jmix.securityflowui.view.resourcerole.ResourceRoleModelListView;
import io.jmix.securityflowui.view.usersubstitution.SubstituteUserView;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.userdetails.UserDetails;
import test_support.SecurityFlowuiTestConfiguration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The user of the tests is not an entity, as in an application that does not keep its users in the database.
 */
@UiTest(viewBasePackages = {"io.jmix.securityflowui.view", "test_support.view"})
@SpringBootTest(classes = {SecurityFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
class SubstituteUserViewTest {

    @Autowired
    ViewNavigationSupport viewNavigationSupport;
    @Autowired
    DialogWindows dialogWindows;

    @Test
    void userFilter_userIsNotEntity_matchesUsername() {
        viewNavigationSupport.navigate(ResourceRoleModelListView.class);
        SubstituteUserView view = dialogWindows.view(UiTestUtils.getCurrentView(), SubstituteUserView.class)
                .open()
                .getView();
        TypedTextField<String> userFilter = UiTestUtils.getComponent(view, "userFilter");
        JmixListBox<UserDetails> usersList = UiTestUtils.getComponent(view, "usersList");

        userFilter.setTypedValue("ADM");
        assertThat(usersList.getListDataView().getItems())
                .extracting(UserDetails::getUsername)
                .containsExactly("admin");

        userFilter.setTypedValue("unknown");
        assertThat(usersList.getListDataView().getItems()).isEmpty();
    }
}
