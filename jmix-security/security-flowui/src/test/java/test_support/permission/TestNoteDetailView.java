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

package test_support.permission;

import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import io.jmix.securityflowui.view.resourcepolicy.ResourcePolicyModelDetailView;

/**
 * The edit view of {@link TestNotePolicyTypeProvider}, with the layout of the generic policy view it extends.
 */
@ViewController("TestNoteDetailView")
@ViewDescriptor("/io/jmix/securityflowui/view/resourcepolicy/resource-policy-model-detail-view.xml")
public class TestNoteDetailView extends ResourcePolicyModelDetailView {
}
