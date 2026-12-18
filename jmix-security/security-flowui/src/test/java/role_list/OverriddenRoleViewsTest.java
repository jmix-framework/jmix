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

package role_list;

import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.StandardListView;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.flowui.view.navigation.ViewNavigationSupport;
import io.jmix.security.model.BaseRoleModel;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import test_support.SecurityFlowuiTestConfiguration;
import test_support.overridden.TestOverriddenResourceRoleListView;
import test_support.overridden.TestOverriddenResourceRoleLookupView;
import test_support.overridden.TestOverriddenRowLevelRoleListView;
import test_support.overridden.TestOverriddenRowLevelRoleLookupView;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * An application may override a role list or lookup with a descriptor of its own, such as a copy of the one of an
 * earlier version, in which the role filter was not declared.
 */
@UiTest(viewBasePackages = {"io.jmix.securityflowui.view", "test_support.overridden"})
@SpringBootTest(classes = {SecurityFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
public class OverriddenRoleViewsTest {

    @Autowired
    ViewNavigationSupport viewNavigationSupport;

    @ParameterizedTest
    @ValueSource(classes = {TestOverriddenResourceRoleListView.class, TestOverriddenResourceRoleLookupView.class,
            TestOverriddenRowLevelRoleListView.class, TestOverriddenRowLevelRoleLookupView.class})
    void descriptorWithoutRoleFilterAndBadgeColumns_opensWithRoles(
            Class<? extends StandardListView<? extends BaseRoleModel>> viewClass) {
        viewNavigationSupport.navigate(viewClass);

        StandardListView<?> view = UiTestUtils.getCurrentView();
        CollectionContainer<BaseRoleModel> roleModelsDc =
                ViewControllerUtils.getViewData(view).getContainer("roleModelsDc");
        assertThat(view).isInstanceOf(viewClass);
        assertThat(roleModelsDc.getItems()).isNotEmpty();
    }
}
