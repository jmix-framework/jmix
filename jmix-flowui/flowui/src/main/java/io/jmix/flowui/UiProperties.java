/*
 * Copyright 2022 Haulmont.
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

package io.jmix.flowui;

import io.jmix.flowui.exception.ExceptionDialog;
import io.jmix.flowui.sys.UiTestIdSupport;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Configuration properties for the UI module of a Jmix application.
 */
@ConfigurationProperties(prefix = "jmix.ui")
public class UiProperties {

    /**
     * Enables automatic generation of static IDs for UI components. Static IDs are required to enable unambiguous
     * identification of components in UI autotests.
     * <p>
     * If {@code true}, the {@link UiTestIdSupport#UI_TEST_ID UI_TEST_ID} attribute is added to the DOM tree
     * for components created using the {@link UiComponents} factory.
     */
    boolean uiTestMode;

    /**
     * View that will be used as Login view.
     */
    String loginViewId;

    /**
     * View that will be used as Main view.
     */
    String mainViewId;

    /**
     * View that should be opened after login. This setting will be applied to all users.
     */
    String defaultViewId;

    /**
     * Defines whether menu should be built with menu items from add-ons. {@code true} means using menu items from
     * add-ons, {@code false} - using only menu configuration from the application. The default value is {@code true}.
     */
    boolean compositeMenu;

    Integer defaultMaxFetchSize;
    Map<String, Integer> entityMaxFetchSize;

    Integer defaultPageSize;
    Map<String, Integer> entityPageSize;

    /**
     * File extensions that can be opened for viewing in a browser.
     */
    List<String> viewFileExtensions;

    /**
     * Sets the maximum time in seconds during which the file will be considered relevant.
     * Makes sense for using the built-in PDF viewer in the Chrome browser.
     *
     * @see <a href="https://developer.mozilla.org/en-US/docs/Web/HTTP/Headers/Cache-Control#response_directives">Cache-Control HTTP | MDN</a>
     */
    int fileDownloaderCacheMaxAgeSec;

    /**
     * Threshold in bytes on which downloaded through {@code ByteArrayDownloadDataProvider} byte arrays will be saved to
     * temporary files to prevent HTTP session memory leaks. Default is 100 KB.
     */
    int saveExportedByteArrayDataThresholdBytes;

    /**
     * Whether to reinitialize a session after login to protect from session fixation attacks.
     */
    boolean useSessionFixationProtection;

    /**
     * Whether to set security context to request thread when websocket request from client side is processed.
     */
    boolean websocketRequestSecurityContextProvided;

    /**
     * Whether {@link ExceptionDialog} will open modal or modeless.
     */
    boolean exceptionDialogModal;

    /**
     * When {@code true}, additionally sets the legacy {@code j-test-id} attribute alongside
     * the Vaadin {@code data-testid} attribute for backward compatibility with existing UI tests.
     * Set to {@code false} once all tests have been migrated to use {@code data-testid}.
     */
    boolean useLegacyTestId;

    /**
     * Whether to enable UI observation for view lifecycle events and actions execution.
     * <p>
     * When observation is enabled, {@link io.micrometer.observation.Observation}s are created, which produce spans
     * and {@code jmix.ui.*} metrics when tracing and metrics are configured in the application.
     */
    boolean uiObservationEnabled;

    /**
     * Whether to keep recording the legacy {@link io.micrometer.core.instrument.Timer}-based
     * UI metrics with their original tag schema. Currently controls {@code jmix.ui.data}
     * (tags {@code dataLoader}/{@code view}/{@code lifeCycle}) and {@code jmix.ui.views}
     * (tags {@code view}/{@code lifeCycle}). The same metric names are also produced by the modern
     * Observation path with a different tag schema; this flag exists only for back-compat with
     * dashboards built on the legacy tag set.
     * <p>
     * Defaults to {@code false} in 3.0 — new projects start without the legacy Timer path. Set to
     * {@code true} during a migration if you still have dashboards on the legacy tag schema, and
     * drop the override once dashboards have moved to the modern schema. While both flags are
     * {@code true} the modern Observation Timer-side for {@code jmix.ui.*} is suppressed by a
     * {@code MeterFilter} so the two schemas don't collide on registration; tracing spans are
     * unaffected. See {@link io.jmix.flowui.observation.UiObservationSupport}.
     *
     * @deprecated Goes away together with {@code UiMonitoring} and {@code LegacyUiTimerSupport}
     * once consumers have migrated to the modern Observation tag schema.
     */
    @Deprecated(since = "3.0", forRemoval = true)
    boolean legacyMonitoringEnabled;

    public UiProperties(@DefaultValue("false") boolean uiTestMode,
                        @DefaultValue("login") String loginViewId,
                        @DefaultValue("main") String mainViewId,
                        @Nullable String defaultViewId,
                        @DefaultValue("true") boolean compositeMenu,
                        @DefaultValue("10000") Integer defaultMaxFetchSize,
                        @Nullable Map<String, Integer> entityMaxFetchSize,
                        @DefaultValue("50") Integer defaultPageSize,
                        @Nullable Map<String, Integer> entityPageSize,
                        @DefaultValue({"jpg", "png", "jpeg", "pdf"}) List<String> viewFileExtensions,
                        @DefaultValue("3600") int fileDownloaderCacheMaxAgeSec,
                        @DefaultValue("102400") int saveExportedByteArrayDataThresholdBytes,
                        @DefaultValue("true") boolean useSessionFixationProtection,
                        @DefaultValue("false") boolean websocketRequestSecurityContextProvided,
                        @DefaultValue("true") boolean exceptionDialogModal,
                        @DefaultValue("false") boolean uiObservationEnabled,
                        @DefaultValue("false") boolean legacyMonitoringEnabled,
                        @DefaultValue("false") boolean useLegacyTestId
    ) {
        this.uiTestMode = uiTestMode;
        this.loginViewId = loginViewId;
        this.mainViewId = mainViewId;
        this.defaultViewId = defaultViewId;
        this.compositeMenu = compositeMenu;
        this.defaultMaxFetchSize = defaultMaxFetchSize;
        this.entityMaxFetchSize = entityMaxFetchSize == null ? Collections.emptyMap() : entityMaxFetchSize;
        this.defaultPageSize = defaultPageSize;
        this.entityPageSize = entityPageSize == null ? Collections.emptyMap() : entityPageSize;
        this.viewFileExtensions = viewFileExtensions;
        this.fileDownloaderCacheMaxAgeSec = fileDownloaderCacheMaxAgeSec;
        this.saveExportedByteArrayDataThresholdBytes = saveExportedByteArrayDataThresholdBytes;
        this.useSessionFixationProtection = useSessionFixationProtection;
        this.websocketRequestSecurityContextProvided = websocketRequestSecurityContextProvided;
        this.exceptionDialogModal = exceptionDialogModal;
        this.uiObservationEnabled = uiObservationEnabled;
        this.legacyMonitoringEnabled = legacyMonitoringEnabled;
        this.useLegacyTestId = useLegacyTestId;
    }

    /**
     * @see #uiTestMode
     */
    public boolean isUiTestMode() {
        return uiTestMode;
    }

    /**
     * @see #loginViewId
     */
    public String getLoginViewId() {
        return loginViewId;
    }

    /**
     * @see #mainViewId
     */
    public String getMainViewId() {
        return mainViewId;
    }

    /**
     * @see #defaultViewId
     */
    @Nullable
    public String getDefaultViewId() {
        return defaultViewId;
    }

    /**
     * @see #compositeMenu
     */
    public boolean isCompositeMenu() {
        return compositeMenu;
    }

    public int getDefaultMaxFetchSize() {
        return defaultMaxFetchSize;
    }

    public int getEntityMaxFetchSize(String entityName) {
        Integer forEntity = entityMaxFetchSize.get(entityName);
        if (forEntity != null)
            return forEntity;
        return defaultMaxFetchSize;
    }

    public int getDefaultPageSize() {
        return defaultPageSize;
    }

    public int getEntityPageSize(String entityName) {
        Integer forEntity = entityPageSize.get(entityName);
        if (forEntity != null)
            return forEntity;
        return defaultPageSize;
    }

    /**
     * @see #viewFileExtensions
     */
    public List<String> getViewFileExtensions() {
        return viewFileExtensions;
    }

    /**
     * @see #fileDownloaderCacheMaxAgeSec
     */
    public int getFileDownloaderCacheMaxAgeSec() {
        return fileDownloaderCacheMaxAgeSec;
    }

    /**
     * @see #saveExportedByteArrayDataThresholdBytes
     */
    public int getSaveExportedByteArrayDataThresholdBytes() {
        return saveExportedByteArrayDataThresholdBytes;
    }

    /**
     * @see #useSessionFixationProtection
     */
    public boolean isUseSessionFixationProtection() {
        return useSessionFixationProtection;
    }

    /**
     * @see #websocketRequestSecurityContextProvided
     */
    public boolean isWebsocketRequestSecurityContextProvided() {
        return websocketRequestSecurityContextProvided;
    }

    /**
     * @see #exceptionDialogModal
     */
    public boolean isExceptionDialogModal() {
        return exceptionDialogModal;
    }

    /**
     * @see #uiObservationEnabled
     */
    public boolean isUiObservationEnabled() {
        return uiObservationEnabled;
    }

    /**
     * @see #legacyMonitoringEnabled
     * @deprecated See {@link #legacyMonitoringEnabled}.
     */
    @Deprecated(since = "3.0", forRemoval = true)
    public boolean isLegacyMonitoringEnabled() {
        return legacyMonitoringEnabled;
    }

    /**
     * @see #useLegacyTestId
     */
    public boolean isUseLegacyTestId() {
        return useLegacyTestId;
    }
}
