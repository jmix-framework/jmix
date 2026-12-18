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

package test_support.overridden;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import io.jmix.securityflowui.view.rowlevelrole.RowLevelRoleModelLookupView;

/**
 * The lookup view of row-level roles with a descriptor of an application, which has neither the role filter nor the columns
 * shown as badges.
 */
@Route("test-overridden-row-level-role-lookup")
@ViewController("test_OverriddenRowLevelRole.lookup")
@ViewDescriptor("test-overridden-row-level-role-lookup-view.xml")
public class TestOverriddenRowLevelRoleLookupView extends RowLevelRoleModelLookupView {
}
