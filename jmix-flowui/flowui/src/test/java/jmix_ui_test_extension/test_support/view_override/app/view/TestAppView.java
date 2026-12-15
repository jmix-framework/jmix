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

package jmix_ui_test_extension.test_support.view_override.app.view;

import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.ViewController;
import jmix_ui_test_extension.test_support.view_override.addon.view.TestAddonView;

/**
 * Application view that overrides {@link TestAddonView} under the same view id and route.
 */
@Route("test-overridden-view")
@ViewController("test_OverriddenView")
public class TestAppView extends TestAddonView {
}
