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

package io.jmix.flowui.kit.component;

import com.vaadin.flow.component.ModalityMode;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.download.DownloadTarget;
import com.vaadin.flow.server.Command;
import com.vaadin.flow.server.streams.DownloadHandler;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Interface for UI components and menu items that download content when they are clicked.
 * <p>
 * The browser starts the download as part of the click, and the {@link DownloadHandler} runs each time
 * the browser requests the content. Click listeners and the action of the component are executed as usual,
 * and the download does not wait for them. To start a download from the server code, for example after
 * a check or a confirmation, use the {@code Downloader} bean instead.
 * <p>
 * The shortcut of a button starts the download too, the shortcut of its action executes the action only.
 * <p>
 * The content is served only while the component is attached, visible, enabled and not behind a dialog with
 * the {@link ModalityMode#STRICT} modality. The download can fail if a click listener or the action changes
 * that, for example opens such a dialog. A button that is disabled by its own
 * {@link Button#setDisableOnClick(boolean) disable on click} still serves the content, and so does a disabled
 * component whose handler is returned by {@link DownloadHandler#allowDisabled()}.
 * <p>
 * The handler runs without the lock of the Vaadin session. Change UI components from it only through
 * {@link UI#access(Command)}.
 */
@NullMarked
public interface HasDownloadHandler {

    /**
     * Returns the handler that produces the content downloaded on click.
     *
     * @return the download handler or {@code null} if a click does not download anything
     */
    @Nullable
    DownloadHandler getDownloadHandler();

    /**
     * Sets the handler that produces the content downloaded on click.
     *
     * @param downloadHandler the download handler to set or {@code null} to not download anything
     */
    void setDownloadHandler(@Nullable DownloadHandler downloadHandler);

    /**
     * Returns where the browser puts the downloaded content.
     *
     * @return the download target, {@link DownloadTarget#SAVE_AS_FILE} by default
     */
    DownloadTarget getDownloadTarget();

    /**
     * Sets where the browser puts the downloaded content: saves it as a file or shows it in a new browser tab.
     * <p>
     * The target does not depend on the type of the content. The {@code jmix.ui.view-file-extensions} application
     * property affects the {@code Downloader} bean only.
     *
     * @param downloadTarget the download target to set
     */
    void setDownloadTarget(DownloadTarget downloadTarget);
}
