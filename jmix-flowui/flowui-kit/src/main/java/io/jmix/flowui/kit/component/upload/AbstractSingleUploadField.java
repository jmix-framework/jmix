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

package io.jmix.flowui.kit.component.upload;

import com.google.common.base.Preconditions;
import com.google.common.base.Strings;
import com.vaadin.flow.component.*;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.shared.HasTooltip;
import com.vaadin.flow.component.shared.SlotUtils;
import com.vaadin.flow.component.upload.UploadButton;
import com.vaadin.flow.component.upload.UploadCapture;
import com.vaadin.flow.component.upload.UploadI18N;
import com.vaadin.flow.component.upload.UploadManager;
import com.vaadin.flow.dom.Element;
import com.vaadin.flow.dom.ElementConstants;
import com.vaadin.flow.internal.JacksonUtils;
import com.vaadin.flow.server.streams.TransferContext;
import com.vaadin.flow.server.streams.TransferProgressListener;
import com.vaadin.flow.server.streams.UploadHandler;
import com.vaadin.flow.server.streams.UploadMetadata;
import com.vaadin.flow.shared.Registration;
import io.jmix.flowui.kit.component.upload.event.*;
import io.jmix.flowui.kit.component.upload.handler.SupportUploadSuccessHandler.UploadSuccessContext;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Abstract base class for creating single file upload fields.
 * This class handles configuration and customization of upload functionality,
 * including file selection display, upload button components, and related
 * events like file upload progress, completion, failure, or rejection.
 *
 * @param <C>           the type of the component implementing this field
 * @param <V>           the value type of the upload field
 * @param <EV> the value type of the {@link FileUploadSucceededEvent}
 */
@Tag("jmix-upload-field")
@JsModule("./src/uploadfield/jmix-upload-field.js")
public abstract class AbstractSingleUploadField<C extends AbstractSingleUploadField<C, V, EV>, V, EV>
        extends AbstractField<C, V>
        implements HasLabel, HasHelper, HasSize, HasStyle, HasTooltip, HasTheme {

    protected static final String INPUT_CONTAINER_CLASS_NAME = "jmix-upload-field-input-container";
    protected static final String FILE_NAME_COMPONENT_CLASS_NAME = "jmix-upload-field-file-name";
    protected static final String FILE_NAME_COMPONENT_EMPTY_CLASS_NAME = "empty";
    protected static final String CLEAR_COMPONENT_CLASS_NAME = "jmix-upload-field-clear";
    protected static final String UPLOAD_BUTTON_CLASS_NAME = "jmix-upload-field-button";

    protected static final String DROP_ALLOWED_PROPERTY = "dropAllowed";
    protected static final String I18N_PROPERTY = "jmixI18n";
    protected static final String ACCEPTED_FILE_TYPES_PROPERTY = "acceptedFileTypes";

    protected static final String FILE_NOT_SELECTED = "File is not selected";
    protected static final String UPLOAD = "Upload";
    protected static final String CLEAR_COMPONENT_ARIA_LABEL = "Remove file";
    protected static final String TOO_MANY_FILES_MESSAGE = "Too Many Files.";
    protected static final String FILE_IS_TOO_BIG_MESSAGE = "File is Too Big.";
    protected static final String INCORRECT_FILE_TYPE_MESSAGE = "Incorrect File Type.";

    protected static final String NO_FILE_NAME_THEME = "no-file-name";
    protected static final String FULL_WIDTH_THEME = "full-width";

    protected UploadButton uploadButton;
    protected UploadManager uploadManager;
    @Nullable
    protected UploadHandler uploadHandler;
    protected HasComponents content;

    protected Component fileNameComponent;
    protected Component clearComponent;

    protected V internalValue;

    protected String uploadText;
    protected String fileNotSelectedText;

    @Nullable
    protected JmixUploadI18N i18n;
    protected List<String> acceptedFileTypes = List.of();

    protected boolean clearButtonVisible = false;
    protected boolean fileNameVisible = false;
    protected boolean dropAllowed = true;

    public AbstractSingleUploadField(V defaultValue) {
        super(defaultValue);

        uploadManager = createUploadManager();

        content = createContentComponent();
        initContentComponent(content);

        uploadButton = createUploadComponent();
        initUploadComponent(uploadButton);

        fileNameComponent = createFileNameComponent();
        initFileNameComponent(fileNameComponent);

        clearComponent = createClearComponent();
        initClearComponent(clearComponent);

        updateComponentsVisibility();
        updateDropZoneState();

        attachContent(content);
    }

    /**
     * Creates the upload manager of the field. The returned manager sets its upload target only when the field
     * is attached, so the field can be created without a current UI, e.g. in the Studio designer preview.
     * A stock {@link UploadManager} requires a current UI when it is created.
     *
     * @return the upload manager that takes one file at a time
     */
    protected UploadManager createUploadManager() {
        UploadManager manager = new DeferredTargetUploadManager(this);
        manager.setMaxFiles(1);
        return manager;
    }

    protected UploadButton createUploadComponent() {
        return new UploadButton();
    }

    protected HasComponents createContentComponent() {
        return new Div();
    }

    protected Component createFileNameComponent() {
        return new Button();
    }

    protected void initFileNameComponent(Component fileNameComponent) {
        addClassNames(fileNameComponent, FILE_NAME_COMPONENT_CLASS_NAME, FILE_NAME_COMPONENT_EMPTY_CLASS_NAME);

        if (fileNameComponent instanceof HasText) {
            String fileName = Strings.nullToEmpty(generateFileName());
            ((HasText) fileNameComponent).setText(fileName);
        }

        if (fileNameComponent instanceof Button) {
            ((Button) fileNameComponent).addThemeVariants(ButtonVariant.TERTIARY);
        }

        setComponentEnabled(fileNameComponent, false);
    }

    protected Component createClearComponent() {
        return new NativeButton();
    }

    protected void initClearComponent(Component clearComponent) {
        addClassNames(clearComponent, CLEAR_COMPONENT_CLASS_NAME);
        setComponentClickListener(clearComponent, this::onClearButtonClick);
        setComponentAriaLabel(clearComponent, CLEAR_COMPONENT_ARIA_LABEL);
    }

    protected void onClearButtonClick(ClickEvent<?> clickEvent) {
        if (!isEnabled() || isReadOnly()) {
            return;
        }
        uploadManager.clearFileList();
        setInternalValue(getEmptyValue());
    }

    protected void attachContent(HasComponents content) {
        content.add(uploadButton, fileNameComponent);
        SlotUtils.addToSlot(this, "input", content.getElement());
    }

    protected void initUploadComponent(UploadButton upload) {
        upload.setUploadManager(uploadManager);
        upload.addClassName(UPLOAD_BUTTON_CLASS_NAME);
        upload.setText(UPLOAD);

        // The client field takes the manager the button is linked to. Vaadin links the button from an outer
        // 'beforeClientResponse' callback that calls 'executeJs', so the link is sent on the second pass
        // of the callbacks. The same two levels here put the sync after the link on every attach; a plain
        // 'executeJs' would be sent on the first pass, before the button has a manager.
        upload.addAttachListener(event -> event.getUI().beforeClientResponse(upload, context ->
                upload.getElement().executeJs("this.closest('jmix-upload-field')?._syncUploadManager(this)")));
    }

    protected abstract UploadHandler createUploadHandler();

    protected void initUploadHandler() {
        uploadHandler = createUploadHandler();
        uploadManager.setUploadHandler(uploadHandler);
    }

    protected void attachUploadEvents(UploadManager manager) {
        manager.addFileRejectedListener(this::onFileRejectedEvent);
        addListener(JmixUploadInternalErrorEvent.class, this::onJmixUploadInternalError);
    }

    protected void initContentComponent(HasComponents component) {
        addClassNames(component, INPUT_CONTAINER_CLASS_NAME);

        if (component instanceof HasSize) {
            ((HasSize) component).setWidthFull();
        }
    }

    protected <T extends HasComponents> T getContent() {
        return (T) content;
    }

    @Override
    public void setValue(@Nullable V value) {
        setInternalValue(value);
    }

    @Nullable
    @Override
    public V getValue() {
        return internalValue;
    }

    @Nullable
    @Override
    public V getEmptyValue() {
        return null;
    }

    @Override
    public void setReadOnly(boolean readOnly) {
        super.setReadOnly(readOnly);

        // The button is hidden while read-only, but the manager's connector is not,
        // so the connector itself has to refuse uploads.
        uploadManager.setEnabled(!readOnly);

        updateComponentsVisibility();
        updateDropZoneState();
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);

        uploadButton.setEnabled(enabled);

        updateDropZoneState();
    }

    /**
     * Adds file upload progress listener that is informed on upload progress.
     *
     * @param listener progress listener to add
     * @return registration for removal of listener
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public Registration addFileUploadProgressListener(ComponentEventListener<FileUploadProgressEvent<C>> listener) {
        return getEventBus().addListener(FileUploadProgressEvent.class, (ComponentEventListener) listener);
    }

    protected void onProgressUpdate(TransferContext context, long transferredBytes, long totalBytes) {
        getEventBus().fireEvent(new FileUploadProgressEvent<>(this, transferredBytes, totalBytes));
    }

    /**
     * Adds a succeeded listener that is informed on upload finished.
     *
     * @param listener listener to add
     * @return registration for removal of listener
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public Registration addFileUploadFinishedListener(ComponentEventListener<FileUploadFinishedEvent<C>> listener) {
        return getEventBus().addListener(FileUploadFinishedEvent.class, (ComponentEventListener) listener);
    }

    protected void onFinished(TransferContext context, long transferredBytes) {
        getEventBus().fireEvent(new FileUploadFinishedEvent<>(this,
                context.fileName(), getContentType(context.fileName()), context.contentLength()));
    }

    /**
     * Add a listener that is informed on upload failure.
     *
     * @param listener listener to add
     * @return registration for removal of listener
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public Registration addFileUploadFailedListener(ComponentEventListener<FileUploadFailedEvent<C>> listener) {
        return getEventBus().addListener(FileUploadFailedEvent.class, (ComponentEventListener) listener);
    }

    protected void onFailed(TransferContext context, IOException reason) {
        getEventBus().fireEvent(new FileUploadFailedEvent<>(this,
                context.fileName(), getContentType(context.fileName()), context.contentLength(),
                reason));
    }

    /**
     * Add a succeeded listener that is informed on upload start.
     *
     * @param listener listener to add
     * @return registration for removal of listener
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public Registration addFileUploadStartedListener(ComponentEventListener<FileUploadStartedEvent<C>> listener) {
        return getEventBus().addListener(FileUploadStartedEvent.class, (ComponentEventListener) listener);
    }

    protected void onStarted(TransferContext context) {
        getEventBus().fireEvent(new FileUploadStartedEvent<>(this,
                context.fileName(), getContentType(context.fileName()), context.contentLength()));
    }

    /**
     * Adds a listener for file-reject events fired when a file cannot be added due to some constrains:
     * <ul>
     *     <li>{@link #setMaxFileSize(int)}</li>
     *     <li>{@link #setAcceptedMimeTypes(String...)}, {@link #setAcceptedFileExtensions(String...)}</li>
     *     <li>{@link #setAcceptedFileTypes(String...)}</li>
     *     <li>only one file can be uploaded at a time</li>
     * </ul>
     *
     * @param listener listener to add
     * @return registration for removal of listener
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public Registration addFileUploadFileRejectedListener(ComponentEventListener<FileUploadFileRejectedEvent<C>> listener) {
        return getEventBus().addListener(FileUploadFileRejectedEvent.class, (ComponentEventListener) listener);
    }

    protected void onFileRejectedEvent(UploadManager.FileRejectedEvent event) {
        getEventBus().fireEvent(new FileUploadFileRejectedEvent<>(this, getFileRejectedMessage(event.getReason())));
    }

    protected String getFileRejectedMessage(UploadManager.FileRejectionReason reason) {
        UploadI18N.Error error = i18n != null ? i18n.getError() : null;
        return switch (reason) {
            case TOO_MANY_FILES -> Objects.requireNonNullElse(
                    error != null ? error.getTooManyFiles() : null, TOO_MANY_FILES_MESSAGE);
            case FILE_TOO_LARGE -> Objects.requireNonNullElse(
                    error != null ? error.getFileIsTooBig() : null, FILE_IS_TOO_BIG_MESSAGE);
            case INCORRECT_FILE_TYPE, UNKNOWN -> Objects.requireNonNullElse(
                    error != null ? error.getIncorrectFileType() : null, INCORRECT_FILE_TYPE_MESSAGE);
        };
    }

    /**
     * Add a succeeded listener that is informed on upload succeeded.
     *
     * @param listener listener to add
     * @return registration for removal of listener
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public Registration addFileUploadSucceededListener(ComponentEventListener<FileUploadSucceededEvent<C, EV>> listener) {
        return getEventBus().addListener(FileUploadSucceededEvent.class, (ComponentEventListener) listener);
    }

    protected void onSucceeded(UploadSuccessContext<EV> context) {
        UploadMetadata metadata = context.uploadMetadata();
        getEventBus().fireEvent(new FileUploadSucceededEvent<>(this,
                metadata.fileName(), metadata.contentType(), metadata.contentLength(),
                context.data()));
    }

    /**
     * @return the maximum allowed file size in the client-side, in bytes
     */
    public int getMaxFileSize() {
        return (int) uploadManager.getMaxFileSize();
    }

    public void setMaxFileSize(int maxFileSize) {
        uploadManager.setMaxFileSize(maxFileSize);
    }

    /**
     * @return the list of accepted file types for upload
     * @deprecated use {@link #getAcceptedMimeTypes()} and {@link #getAcceptedFileExtensions()} instead
     */
    @Deprecated(since = "3.1", forRemoval = true)
    public List<String> getAcceptedFileTypes() {
        if (isAcceptedMimeTypesOrExtensionsConfigured()) {
            throw new IllegalStateException("Cannot use getAcceptedFileTypes when "
                    + "setAcceptedMimeTypes or "
                    + "setAcceptedFileExtensions are configured. "
                    + "Use getAcceptedMimeTypes() and "
                    + "getAcceptedFileExtensions() instead.");
        }
        return acceptedFileTypes;
    }

    /**
     * Specify the types of files the field offers and accepts on the client. Syntax: a MIME type pattern
     * (wildcards are allowed) or file extensions; a file is accepted when any of them matches. The values are a
     * client-side hint only and are not checked on the server: use {@link #setAcceptedMimeTypes(String...)} and
     * {@link #setAcceptedFileExtensions(String...)} for validation on the server.
     * <p>
     * Example: "video/*","image/tiff" or ".pdf","audio/mp3"
     *
     * @param acceptedFileTypes the allowed file types to be uploaded, or {@code null} to clear any restrictions
     * @deprecated use {@link #setAcceptedMimeTypes(String...)} and/or {@link #setAcceptedFileExtensions(String...)} instead
     */
    @Deprecated(since = "3.1", forRemoval = true)
    public void setAcceptedFileTypes(String... acceptedFileTypes) {
        if (isAcceptedMimeTypesOrExtensionsConfigured()) {
            throw new IllegalStateException("Cannot use setAcceptedFileTypes when "
                    + "setAcceptedMimeTypes or "
                    + "setAcceptedFileExtensions are configured. "
                    + "Mixing the deprecated and new APIs is not "
                    + "supported.");
        }

        // A client-side hint only: the values are neither validated nor checked on the server,
        // so legacy values such as "pdf" without a dot keep working as before.
        this.acceptedFileTypes = acceptedFileTypes == null
                ? List.of()
                : Arrays.stream(acceptedFileTypes)
                .filter(Objects::nonNull)
                .toList();
        getElement().setProperty(ACCEPTED_FILE_TYPES_PROPERTY, String.join(",", this.acceptedFileTypes));
    }

    /**
     * @return the list of accepted MIME types for upload
     */
    public List<String> getAcceptedMimeTypes() {
        checkNoDeprecatedFileTypes("getAcceptedMimeTypes");
        return uploadManager.getAcceptedMimeTypes();
    }

    /**
     * Sets the MIME types that the server accepts. Wildcards are allowed, e.g. {@code "image/*"}, {@code "application/pdf"}.
     * <p>
     * Cannot be combined with {@link #setAcceptedFileTypes(String...)}.
     *
     * @param acceptedMimeTypes the allowed MIME types to be uploaded, or empty to clear any restrictions
     * @see UploadManager#setAcceptedMimeTypes(String...)
     */
    public void setAcceptedMimeTypes(String... acceptedMimeTypes) {
        if (isDeprecatedFileTypesConfigured()) {
            if (acceptedMimeTypes == null || acceptedMimeTypes.length == 0) {
                // The manager would push an empty accept value and wipe the deprecated hint.
                return;
            }
            checkNoDeprecatedFileTypes("setAcceptedMimeTypes");
        }
        uploadManager.setAcceptedMimeTypes(acceptedMimeTypes);
    }

    /**
     * @return the list of accepted file extensions for upload
     */
    public List<String> getAcceptedFileExtensions() {
        checkNoDeprecatedFileTypes("getAcceptedFileExtensions");
        return uploadManager.getAcceptedFileExtensions();
    }

    /**
     * Sets the file extensions that the server accepts, each starting with a dot, e.g. {@code ".pdf"}, {@code ".jpg"}.
     * <p>
     * Cannot be combined with {@link #setAcceptedFileTypes(String...)}.
     *
     * @param acceptedFileExtensions the allowed file extensions to be uploaded, or empty to clear any restrictions
     * @see UploadManager#setAcceptedFileExtensions(String...)
     */
    public void setAcceptedFileExtensions(String... acceptedFileExtensions) {
        if (isDeprecatedFileTypesConfigured()) {
            if (acceptedFileExtensions == null || acceptedFileExtensions.length == 0) {
                // The manager would push an empty accept value and wipe the deprecated hint.
                return;
            }
            checkNoDeprecatedFileTypes("setAcceptedFileExtensions");
        }
        uploadManager.setAcceptedFileExtensions(acceptedFileExtensions);
    }

    protected boolean isDeprecatedFileTypesConfigured() {
        return !getElement().getProperty(ACCEPTED_FILE_TYPES_PROPERTY, "").isEmpty();
    }

    protected boolean isAcceptedMimeTypesOrExtensionsConfigured() {
        return !uploadManager.getAcceptedMimeTypes().isEmpty()
                || !uploadManager.getAcceptedFileExtensions().isEmpty();
    }

    protected void checkNoDeprecatedFileTypes(String methodName) {
        if (isDeprecatedFileTypesConfigured()) {
            throw new IllegalStateException("Cannot use " + methodName
                    + " when setAcceptedFileTypes is configured. "
                    + "Mixing the deprecated and new APIs is not "
                    + "supported.");
        }
    }

    /**
     * @return internationalization properties or {@code null} if not set
     */
    @Nullable
    public JmixUploadI18N getI18n() {
        return i18n;
    }

    /**
     * Sets the internationalization properties.
     *
     * @param i18n properties to set
     */
    public void setI18n(JmixUploadI18N i18n) {
        Preconditions.checkNotNull(i18n);

        this.i18n = i18n;
        getElement().setPropertyJson(I18N_PROPERTY, JacksonUtils.beanToJson(i18n));
    }

    /**
     * @return a component that is set as icon to upload button or {@code null} if not set
     */
    @Nullable
    public Component getUploadIcon() {
        return uploadButton.getIcon();
    }

    /**
     * Sets a component as icon to upload button.
     *
     * @param icon component to set as icon
     */
    public void setUploadIcon(@Nullable Component icon) {
        uploadButton.setIcon(icon);
    }

    /**
     * @return the device input that is used for capturing a new file or {@code null} if not set
     */
    @Nullable
    public UploadCapture getCapture() {
        return uploadButton.getCapture();
    }

    /**
     * Sets the device input to use for capturing a new file, for example {@link UploadCapture#ENVIRONMENT}
     * to take a photo with the back camera of a phone. On devices that support it, clicking the upload button
     * then opens the camera or microphone directly instead of the file browser. The type of input is determined
     * by the accepted MIME types, for example {@code "image/*"} for the camera,
     * see {@link #setAcceptedMimeTypes(String...)}.
     * <p>
     * This is a hint that only mobile browsers follow. Desktop browsers ignore it, even if the computer
     * has a camera, and open the file browser. It does not restrict which files can be uploaded.
     * <p>
     * The default value is {@code null}, which opens the file browser.
     *
     * @param capture the device input to use for capturing a new file or {@code null} to choose existing files
     */
    public void setCapture(@Nullable UploadCapture capture) {
        uploadButton.setCapture(capture);
    }

    /**
     * @return {@code true} if file dropping is enabled, {@code false} otherwise.
     */
    public boolean isDropAllowed() {
        return dropAllowed;
    }

    /**
     * Sets whether the component supports dropping files for uploading. The default value is {@code true}.
     * <p>
     * Files can be dropped anywhere on the field's input area, not only onto the upload button.
     * Dropping is always off while the field is read-only or disabled, regardless of this setting.
     *
     * @param allowed {@code true} to enable dropping
     */
    public void setDropAllowed(boolean allowed) {
        dropAllowed = allowed;

        updateDropZoneState();
    }

    /**
     * @return text that should be shown in the upload button or {@code null} if not set
     */
    @Nullable
    public String getUploadText() {
        return uploadText;
    }

    /**
     * Sets the text that should be shown in the upload button.
     *
     * @param uploadText text to set
     */
    public void setUploadText(@Nullable String uploadText) {
        this.uploadText = uploadText;

        setComponentText(uploadButton, uploadText);
    }

    /**
     * @return text that is shown when file is not uploaded or {@code null} if not set
     */
    @Nullable
    public String getFileNotSelectedText() {
        return fileNotSelectedText;
    }

    /**
     * Sets text that is shown when file is not uploaded.
     *
     * @param fileNotSelectedText text to set
     */
    public void setFileNotSelectedText(@Nullable String fileNotSelectedText) {
        this.fileNotSelectedText = fileNotSelectedText;

        setComponentText(fileNameComponent,
                Strings.isNullOrEmpty(fileNotSelectedText)
                        ? generateFileName()
                        : fileNotSelectedText);
    }

    /**
     * @return {@code true} if name of uploaded file is shown
     */
    public boolean isFileNameVisible() {
        return fileNameVisible;
    }

    /**
     * Enables or disables displaying name of uploaded file.
     * <p>
     * The default value is {@code false}.
     *
     * @param visible whether file name should be shown
     */
    public void setFileNameVisible(boolean visible) {
        fileNameVisible = visible;

        updateComponentsVisibility();
    }

    /**
     * @return {@code true} if clear button is shown
     */
    public boolean isClearButtonVisible() {
        return clearButtonVisible;
    }

    /**
     * Enables or disables displaying clear button.
     * <p>
     * The default value is {@code false}.
     *
     * @param visible whether clear button should be shown
     */
    public void setClearButtonVisible(boolean visible) {
        clearButtonVisible = visible;

        updateComponentsVisibility();
    }

    /**
     * @return aria-label of clear button or {@code null} if not set
     */
    @Nullable
    public String getClearButtonAriaLabel() {
        Element element = clearComponent.getElement();
        return element.getAttribute(ElementConstants.ARIA_LABEL_ATTRIBUTE_NAME);
    }

    /**
     * Sets aria-label attribute to clear button.
     *
     * @param ariaLabel aria-label to set
     */
    public void setClearButtonAriaLabel(@Nullable String ariaLabel) {
        setComponentAriaLabel(clearComponent, ariaLabel);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Override
    public Registration addValueChangeListener(ValueChangeListener<? super ComponentValueChangeEvent<C, V>> listener) {
        ComponentEventListener componentListener = event -> {
            ComponentValueChangeEvent<C, V> valueChangeEvent = (ComponentValueChangeEvent<C, V>) event;
            listener.valueChanged(valueChangeEvent);
        };

        return ComponentUtil.addListener(this, ComponentValueChangeEvent.class, componentListener);
    }

    protected void setInternalValue(@Nullable V value) {
        setInternalValue(value, false);
    }

    protected void setInternalValue(@Nullable V value, boolean fromClient) {
        if (valueEquals(internalValue, value)) {
            return;
        }

        V oldValue = internalValue;
        internalValue = value;

        // update presentation
        setPresentationValue(value);

        ComponentValueChangeEvent<AbstractSingleUploadField<C, V, EV>, V> event =
                new ComponentValueChangeEvent<>(this, this, oldValue, fromClient);
        fireEvent(event);
    }

    @Override
    protected void setPresentationValue(@Nullable V newPresentationValue) {
        getContent().remove(fileNameComponent, clearComponent);
        removeClassNames(fileNameComponent, FILE_NAME_COMPONENT_EMPTY_CLASS_NAME);

        String uploadedFileName = generateFileName();

        setComponentText(fileNameComponent, uploadedFileName);

        getContent().add(fileNameComponent);
        setComponentEnabled(fileNameComponent, newPresentationValue != null);

        if (newPresentationValue == null) {
            addClassNames(fileNameComponent, FILE_NAME_COMPONENT_EMPTY_CLASS_NAME);
        } else {
            getContent().add(clearComponent);
        }
    }

    protected abstract String generateFileName();

    protected abstract String getDefaultUploadText();

    protected void onJmixUploadInternalError(JmixUploadInternalErrorEvent event) {
        handleJmixUploadInternalError(event.getFileName());
    }

    protected void handleJmixUploadInternalError(String fileName) {
        // used in inheritors
    }

    protected void addClassNames(HasElement component, String... classNames) {
        if (component instanceof HasStyle) {
            ((HasStyle) component).addClassNames(classNames);
        }
    }

    protected void addThemeNames(Component component, String... themeNames) {
        if (component instanceof HasTheme) {
            ((HasTheme) component).addThemeNames(themeNames);
        }
    }

    protected void removeThemeNames(Component component, String... themeNames) {
        if (component instanceof HasTheme) {
            ((HasTheme) component).removeThemeNames(themeNames);
        }
    }

    protected void removeClassNames(HasElement component, String... classNames) {
        if (component instanceof HasStyle) {
            ((HasStyle) component).removeClassNames(classNames);
        }
    }

    protected void setComponentEnabled(Component component, boolean enabled) {
        if (component instanceof HasEnabled) {
            ((HasEnabled) component).setEnabled(enabled);
        }
    }

    protected void setComponentText(Component component, String text) {
        if (component instanceof HasText) {
            ((HasText) component).setText(Strings.nullToEmpty(text));
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    protected void setComponentClickListener(Component component, ComponentEventListener<ClickEvent<?>> listener) {
        if (component instanceof ClickNotifier) {
            ((ClickNotifier<?>) component).addClickListener((ComponentEventListener) listener);
        }
    }

    protected void setComponentAriaLabel(Component component, @Nullable String ariaLabel) {
        if (ariaLabel == null) {
            component.getElement().removeAttribute(ElementConstants.ARIA_LABEL_ATTRIBUTE_NAME);
        } else {
            component.getElement().setAttribute(ElementConstants.ARIA_LABEL_ATTRIBUTE_NAME, ariaLabel);
        }
    }

    /**
     * Pushes the effective drop state to the client, where the field's input area acts as
     * a drop zone. Dropping is only offered when it is allowed and the field can accept a
     * file at all.
     */
    protected void updateDropZoneState() {
        getElement().setProperty(DROP_ALLOWED_PROPERTY, dropAllowed && isEnabled() && !isReadOnly());
    }

    protected void updateComponentsVisibility() {
        uploadButton.setVisible(!isReadOnly());
        fileNameComponent.setVisible(fileNameVisible);
        clearComponent.setVisible(clearButtonVisible && !isReadOnly() && fileNameVisible);

        removeThemeName(NO_FILE_NAME_THEME);
        if (!fileNameVisible) {
            addThemeName(NO_FILE_NAME_THEME);
        }
    }

    protected abstract String getContentType(String fileName);

    protected TransferProgressListener createDefaultTransferProgressListener() {
        return new TransferProgressListener() {
            @Override
            public void onStart(TransferContext context) {
                onStarted(context);
            }

            @Override
            public void onProgress(TransferContext context, long transferredBytes, long totalBytes) {
                onProgressUpdate(context, transferredBytes, totalBytes);
            }

            @Override
            public void onError(TransferContext context, IOException reason) {
                onFailed(context, reason);
            }

            @Override
            public void onComplete(TransferContext context, long transferredBytes) {
                onFinished(context, transferredBytes);
            }
        };
    }

    /**
     * Fired by the field's client element whenever an upload fails on the client: the request failed, was aborted
     * or got an error response. It also covers failures before the request reaches the upload handler, e.g. when
     * the container rejects the request, which the server-side listeners never see.
     */
    @DomEvent("jmix-upload-internal-error")
    protected static class JmixUploadInternalErrorEvent extends ComponentEvent<AbstractSingleUploadField<?, ?, ?>> {

        protected String fileName;

        public JmixUploadInternalErrorEvent(AbstractSingleUploadField<?, ?, ?> source, boolean fromClient,
                                            @EventData("event.detail.file.name") String fileName) {
            super(source, fromClient);
            this.fileName = fileName;
        }

        public String getFileName() {
            return fileName;
        }
    }

    /**
     * Sets the upload target when the owner is attached, as {@code Upload} does. The stock manager sets it at once,
     * and the target URL is built from the current UI, so the manager could not be created without one.
     */
    private static class DeferredTargetUploadManager extends UploadManager {

        private Component owner;

        // Assigned while the super constructor sets its default handler, before the field initializers of this
        // class run: these fields must have no initializers, or the assigned values would be reset.
        private UploadHandler constructorHandler;
        private String constructorTargetName;

        DeferredTargetUploadManager(Component owner) {
            super(owner);

            this.owner = owner;
            scheduleUploadHandler(constructorHandler, constructorTargetName);
            constructorHandler = null;
            constructorTargetName = null;
        }

        @Override
        public void setUploadHandler(UploadHandler handler, String targetName) {
            Objects.requireNonNull(handler, "UploadHandler cannot be null");
            Objects.requireNonNull(targetName, "The target name cannot be null");

            if (owner == null) {
                // Called from the super constructor.
                constructorHandler = handler;
                constructorTargetName = targetName;
            } else {
                scheduleUploadHandler(handler, targetName);
            }
        }

        private void scheduleUploadHandler(UploadHandler handler, String targetName) {
            owner.getElement().getNode().runWhenAttached(ui -> ui.beforeClientResponse(owner, context ->
                    super.setUploadHandler(handler, targetName)));
        }
    }
}
