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

package autowire.view;

import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.streams.DownloadHandler;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.Supply;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;

/**
 * Cannot be opened: a view item of the user menu navigates and does not download.
 */
@Route("view-item-download-handler-view")
@ViewController("ViewItemDownloadHandlerView")
@ViewDescriptor("view-item-download-handler-view.xml")
public class ViewItemDownloadHandlerView extends StandardView {

    @Supply(to = "userMenu.viewItem", subject = "downloadHandler")
    protected DownloadHandler userMenuViewItemDownloadHandler() {
        return event -> {
        };
    }
}
