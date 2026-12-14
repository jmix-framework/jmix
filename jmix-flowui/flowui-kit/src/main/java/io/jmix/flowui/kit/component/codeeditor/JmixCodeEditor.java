/*
 * Copyright 2023 Haulmont.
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
package io.jmix.flowui.kit.component.codeeditor;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.vaadin.flow.component.*;
import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.component.dependency.NpmPackage;
import com.vaadin.flow.component.shared.HasSuffix;
import com.vaadin.flow.component.shared.HasTooltip;
import com.vaadin.flow.component.shared.HasValidationProperties;
import com.vaadin.flow.data.binder.HasValidator;
import com.vaadin.flow.data.binder.ValidationResult;
import com.vaadin.flow.data.binder.Validator;
import io.jmix.flowui.kit.component.HasTitle;
import io.jmix.flowui.kit.component.codeeditor.autocomplete.Suggester;
import io.jmix.flowui.kit.component.codeeditor.autocomplete.Suggestion;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Code Editor is a multi-line text area to display and enter source code featured
 * with code highlighting and optional print margin and gutter with line numbers.
 */
@Tag("jmix-code-editor")
@NpmPackage(
        value = "ace-builds",
        version = "1.39.0"
)
@JsModule("./src/code-editor/jmix-code-editor.js")
public class JmixCodeEditor extends AbstractSinglePropertyField<JmixCodeEditor, String>
        implements CompositionNotifier, Focusable<JmixCodeEditor>, HasHelper,
        HasLabel, HasTitle, HasSize, HasStyle, HasSuffix, HasTooltip, HasValidationProperties,
        HasValidator<String>, InputNotifier, KeyNotifier {

    private static final Logger log = LoggerFactory.getLogger(JmixCodeEditor.class);

    protected static final String CODE_EDITOR_VALUE_CHANGED_EVENT = "value-changed";
    protected static final String PROPERTY_THEME_CHANGED_EVENT = "theme-changed";

    protected static final String PROPERTY_VALUE = "value";
    protected static final String PROPERTY_THEME = "theme";
    protected static final String PROPERTY_MODE = "mode";
    protected static final String PROPERTY_HIGHLIGHT_ACTIVE_LINE = "highlightActiveLine";
    protected static final String PROPERTY_HIGHLIGHT_GUTTER_LINE = "highlightGutterLine";
    protected static final String PROPERTY_SHOW_GUTTER = "showGutter";
    protected static final String PROPERTY_SHOW_LINE_NUMBERS = "showLineNumbers";
    protected static final String PROPERTY_SHOW_PRINT_MARGIN = "showPrintMargin";
    protected static final String PROPERTY_PRINT_MARGIN_COLUMN = "printMarginColumn";
    protected static final String PROPERTY_FONT_SIZE = "fontSize";
    protected static final String PROPERTY_TEXT_WRAP = "textWrap";
    protected static final String PROPERTY_USE_SOFT_TABS = "useSoftTabs";

    protected static final int PRINT_MARGIN_COLUMN_DEFAULT_VALUE = 80;
    protected static final String FONT_SIZE_DEFAULT_VALUE = "1rem";

    protected CodeEditorValidationSupport validationSupport;
    protected Suggester suggester;

    protected ObjectMapper objectMapper;

    public JmixCodeEditor() {
        super(PROPERTY_VALUE, "", true);

        ComponentUtil.addListener(this, JmixCodeEditorValueChangedEvent.class, this::onCodeEditorValueChangedEvent);

        initComponent();
    }

    protected void initComponent() {
        if ((getElement().getProperty(PROPERTY_VALUE) == null)) {
            setPresentationValue(getEmptyValue());
        }

        setInvalid(false);
        setPrintMarginColumn(PRINT_MARGIN_COLUMN_DEFAULT_VALUE);
        setFontSize(FONT_SIZE_DEFAULT_VALUE);

        addValueChangeListener(e -> validate());
        addValidationStatusChangeListener(e -> validate());
    }

    /**
     * @return {@code true} if the active line highlighting is enabled, {@code false} otherwise
     */
    @Synchronize(PROPERTY_HIGHLIGHT_ACTIVE_LINE)
    public boolean isHighlightActiveLine() {
        return getElement().getProperty(PROPERTY_HIGHLIGHT_ACTIVE_LINE, true);
    }

    /**
     * Sets the highlight of the active line. If the highlighting is enabled,
     * the line the cursor is on will be highlighted.
     * The highlight is enabled by default.
     *
     * @param highlightActiveLine whether to use active line highlighting
     */
    public void setHighlightActiveLine(boolean highlightActiveLine) {
        getElement().setProperty(PROPERTY_HIGHLIGHT_ACTIVE_LINE, highlightActiveLine);
    }

    /**
     * @return {@code true} if the current gutter line highlighting is enabled, {@code false} otherwise
     */
    @Synchronize(PROPERTY_HIGHLIGHT_GUTTER_LINE)
    public boolean isHighlightGutterLine() {
        return getElement().getProperty(PROPERTY_HIGHLIGHT_GUTTER_LINE, true);
    }

    /**
     * Sets the highlight of the current gutter line. If the highlighting is enabled,
     * the gutter line the cursor is on will be highlighted.
     * The highlight is enabled by default.
     *
     * @param highlightGutterLine whether to use gutter line highlighting
     */
    public void setHighlightGutterLine(boolean highlightGutterLine) {
        getElement().setProperty(PROPERTY_HIGHLIGHT_GUTTER_LINE, highlightGutterLine);
    }

    /**
     * @return {@code true} if gutter is visible, {@code false} otherwise
     */
    @Synchronize(PROPERTY_SHOW_GUTTER)
    public boolean isShowGutter() {
        return getElement().getProperty(PROPERTY_SHOW_GUTTER, true);
    }

    /**
     * Sets the visibility of the gutter.
     * The gutter is visible by default.
     *
     * @param showGutter whether to show the gutter
     */
    public void setShowGutter(boolean showGutter) {
        getElement().setProperty(PROPERTY_SHOW_GUTTER, showGutter);
    }

    /**
     * @return {@code true} if line numbers is visible, {@code false} otherwise
     */
    @Synchronize(PROPERTY_SHOW_LINE_NUMBERS)
    public boolean isShowLineNumbers() {
        return getElement().getProperty(PROPERTY_SHOW_LINE_NUMBERS, true);
    }

    /**
     * Sets the line numbers visibility.
     * The line number is visible by default.
     *
     * @param showLineNumbers whether to show the line numbers
     */
    public void setShowLineNumbers(boolean showLineNumbers) {
        getElement().setProperty(PROPERTY_SHOW_LINE_NUMBERS, showLineNumbers);
    }

    /**
     * @return {@code true} if the print margin, {@code false} otherwise
     */
    @Synchronize(PROPERTY_SHOW_PRINT_MARGIN)
    public boolean isShowPrintMargin() {
        return getElement().getProperty(PROPERTY_SHOW_PRINT_MARGIN, true);
    }

    /**
     * Sets the visibility of the vertical line that shows the limit on the length of a line of code.
     * The print margin is visible by default.
     *
     * @param showPrintMargin whether to show the print margin
     */
    public void setShowPrintMargin(boolean showPrintMargin) {
        getElement().setProperty(PROPERTY_SHOW_PRINT_MARGIN, showPrintMargin);
    }

    /**
     * @return print margin position in symbols
     */
    @Synchronize(PROPERTY_PRINT_MARGIN_COLUMN)
    public int getPrintMarginColumn() {
        return getElement().getProperty(PROPERTY_PRINT_MARGIN_COLUMN, PRINT_MARGIN_COLUMN_DEFAULT_VALUE);
    }

    /**
     * Sets the column for the vertical line, which shows the limit on the length of a line of code.
     * The print margin column is 80 by default.
     *
     * @param printMarginColumn print margin position in symbols
     */
    public void setPrintMarginColumn(int printMarginColumn) {
        getElement().setProperty(PROPERTY_PRINT_MARGIN_COLUMN, printMarginColumn);
    }

    /**
     * Returns the visual theme set for the editor, or {@link CodeEditorTheme#TEXTMATE} if none has
     * been set. A theme explicitly set on the client side is synchronized back, while a theme
     * derived from the application theme is applied on the client only and is not reflected here.
     *
     * @return current visual theme applied to the editor
     */
    @Synchronize(property = PROPERTY_THEME, value = PROPERTY_THEME_CHANGED_EVENT)
    public CodeEditorTheme getTheme() {
        return Optional.ofNullable(getElement().getProperty(PROPERTY_THEME))
                .map(CodeEditorTheme::fromId)
                .orElse(CodeEditorTheme.TEXTMATE);
    }

    /**
     * Sets the visual theme of the editor.
     * The visual theme is {@link CodeEditorTheme#TEXTMATE} by default, but if no theme is specified explicitly,
     * the component will adapt the visual theme to the theme of the application.
     * <p>
     * Thus - when using the light theme of the application, {@link CodeEditorTheme#TEXTMATE} will be applied,
     * when using the dark theme - {@link CodeEditorTheme#NORD_DARK} will be applied.
     * <p>
     * Setting a theme explicitly stops the editor from following the application theme.
     *
     * @param theme the instance of the {@link CodeEditorTheme} to be applied
     */
    public void setTheme(CodeEditorTheme theme) {
        getElement().setProperty(PROPERTY_THEME, theme.getId());
    }

    /**
     * @return current syntax highlighting mode applied to the editor
     */
    @Synchronize(PROPERTY_MODE)
    public CodeEditorMode getMode() {
        return Optional.ofNullable(getElement().getProperty(PROPERTY_MODE))
                .map(CodeEditorMode::fromId)
                .orElse(CodeEditorMode.PLAIN_TEXT);
    }

    /**
     * Sets syntax highlighting for a specific mode.
     * The syntax highlighting mode is {@link CodeEditorMode#PLAIN_TEXT} by default.
     *
     * @param mode the instance of the {@link CodeEditorMode} to be applied
     */
    public void setMode(CodeEditorMode mode) {
        getElement().setProperty(PROPERTY_MODE, mode.getId());
    }

    /**
     * @return font size for code in the editor in CSS font-size string format
     */
    @Synchronize(PROPERTY_FONT_SIZE)
    public String getFontSize() {
        return getElement().getProperty(PROPERTY_FONT_SIZE, FONT_SIZE_DEFAULT_VALUE);
    }

    /**
     * Sets the font size for code in the editor.
     * The font size is {@code 1rem} by default.
     *
     * @param fontSize CSS font-size string
     */
    public void setFontSize(String fontSize) {
        getElement().setProperty(PROPERTY_FONT_SIZE, fontSize);
    }

    /**
     * @return {@code true} if the text content inside editor should be wrapped, {@code false} otherwise
     */
    @Synchronize(PROPERTY_TEXT_WRAP)
    public boolean isTextWrap() {
        return getElement().getProperty(PROPERTY_TEXT_WRAP, false);
    }

    /**
     * Sets the text content wrapping mode. The text wrap is {@code false} by default.
     *
     * @param textWrap whether to wrap text content
     */
    public void setTextWrap(boolean textWrap) {
        getElement().setProperty(PROPERTY_TEXT_WRAP, textWrap);
    }

    /**
     * @return {@code true} if tab character should be represented as spaces instead of a special {@code \t} character,
     * {@code false} otherwise.
     */
    @Synchronize(PROPERTY_USE_SOFT_TABS)
    public boolean isUseSoftTabs() {
        return getElement().getProperty(PROPERTY_USE_SOFT_TABS, true);
    }

    /**
     * Sets the tab character representing mode. Soft tabs mode means that tab character will be represented as a
     * series of spaces. Hard tabs mode means that tab character will be represented as
     * the special {@code \t} character. The soft tabs is {@code true} by default.
     *
     * @param useSoftTabs whether to use soft tabs
     */
    public void setUseSoftTabs(boolean useSoftTabs) {
        getElement().setProperty(PROPERTY_USE_SOFT_TABS, useSoftTabs);
    }

    /**
     * @return tab size in spaces
     */
    public int getTabSize() {
        return getElement().getProperty("tabSize", 4);
    }

    /**
     * Sets the tab size in spaces. The tab size is 4 by default.
     *
     * @param tabSize tab size in spaces
     */
    public void setTabSize(int tabSize) {
        getElement().setProperty("tabSize", tabSize);
    }

    /**
     * The placeholder text that should be displayed in the input element when
     * the user has not entered a value
     *
     * @return the {@code placeholder} property from the web component. May be
     * {@code null} if not yet set.
     */
    @Nullable
    public String getPlaceholder() {
        return getElement().getProperty("placeholder");
    }

    /**
     * Sets the placeholder text that should be displayed in the input element
     * when the user has not entered a value
     *
     * @param placeholder the placeholder text, may be {@code null} to remove.
     */
    public void setPlaceholder(@Nullable String placeholder) {
        getElement().setProperty("placeholder", placeholder);
    }

    /**
     * Determines whether the field is marked as input required.
     *
     * @return {@code true} if the input is required, {@code false} otherwise
     */
    public boolean isRequired() {
        return getElement().getProperty("required", false);
    }

    /**
     * Specifies that the user must fill in a value.
     *
     * @param required the boolean value to set
     */
    public void setRequired(boolean required) {
        getElement().setProperty("required", required);
        getValidationSupport().setRequired(required);
    }

    /**
     * @return {@code true} if default suggestions based on the current editor mode are enabled, {@code false} otherwise
     * @see #setMode(CodeEditorMode)
     */
    public boolean isDefaultSuggestionsEnabled() {
        return getElement().getProperty("defaultSuggestionsEnabled", false);
    }

    /**
     * Sets whether default suggestions based on the current editor mode are enabled.
     * <p>
     * For example, if the {@link CodeEditorMode#JAVA} is set, then when prompted for a suggestion,
     * the standard keywords and local variables and methods defined in the code will be suggested.
     * <p>
     * It is allowed to use custom {@link Suggester} with the default suggester at the same time.
     *
     * @param defaultSuggestionsEnabled whether to enable default suggestions
     */
    public void setDefaultSuggestionsEnabled(boolean defaultSuggestionsEnabled) {
        getElement().setProperty("defaultSuggestionsEnabled", defaultSuggestionsEnabled);
    }

    /**
     * @return {@code true} if live suggestions that are suggested while typing are enabled, {@code false} otherwise
     */
    public boolean isLiveSuggestionsEnabled() {
        return getElement().getProperty("liveSuggestionsEnabled", false);
    }

    /**
     * Sets whether live suggestions that are suggested while typing are enabled.
     * <p>
     * At least one suggester is required.
     *
     * @param liveSuggestionsEnabled whether to enable live suggestions
     * @see #setSuggester(Suggester)
     * @see #setDefaultSuggestionsEnabled(boolean)
     */
    public void setLiveSuggestionsEnabled(boolean liveSuggestionsEnabled) {
        getElement().setProperty("liveSuggestionsEnabled", liveSuggestionsEnabled);
    }

    /**
     * @return regular expression that triggers the display of a popup with suggestions
     */
    @Nullable
    public String getSuggestOn() {
        return getElement().getProperty("suggestOn");
    }

    /**
     * Sets the regular expression that triggers the display of a popup with suggestions.
     * If the end-user enters a sequence of characters that matches the regular expression then
     * a popup with suggestions will open.
     *
     * @param suggestOn regular expression that triggers the display of a popup with suggestions
     */
    public void setSuggestOn(String suggestOn) {
        getElement().setProperty("suggestOn", suggestOn);
    }

    /**
     * @return the current editor suggester that provides suggestion options on request from the client-side
     */
    @Nullable
    public Suggester getSuggester() {
        return suggester;
    }

    /**
     * Sets the {@link Suggester} that provides {@link Suggestion suggestion options} on request from client-side.
     *
     * @param suggester suggester to set
     * @see #setSuggestOn(String)
     */
    public void setSuggester(@Nullable Suggester suggester) {
        this.suggester = suggester;

        getElement().setProperty("serverSuggesterSet", suggester != null);
    }

    /**
     * Returns a serialized list of suggestions for the client-side. The list is generated using a {@link #suggester}
     * based on the current state of the editor on the client-side.
     *
     * @param value          current value from the client-side of the editor (may not match the server-side value)
     * @param cursorPosition current cursor position in the editor
     * @param prefix         literal before current cursor position
     * @return serialized list of suggestions
     * @see #setSuggester(Suggester)
     */
    @ClientCallable
    protected JsonNode getSuggestions(String value, Double cursorPosition, String prefix) {
        List<Suggestion> suggestions = suggester == null
                ? Collections.emptyList()
                : suggester.getSuggestions(new Suggester.SuggestionContext(value, cursorPosition.intValue(), prefix));

        return serialize(suggestions);
    }

    @Override
    protected void setPresentationValue(String newPresentationValue) {
        getElement().setProperty(PROPERTY_VALUE, newPresentationValue);
    }

    @Override
    public String getEmptyValue() {
        return "";
    }

    public void setRequiredIndicatorVisible(boolean requiredIndicatorVisible) {
        super.setRequiredIndicatorVisible(requiredIndicatorVisible);
        getValidationSupport().setRequired(requiredIndicatorVisible);
    }

    public Validator<String> getDefaultValidator() {
        return (value, context) -> getValidationSupport().isInvalid(value)
                ? ValidationResult.ok()
                : ValidationResult.error("");
    }

    protected void validate() {
        setInvalid(getValidationSupport().isInvalid(getValue()));
    }

    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        getElement().setProperty("manualValidation", true);
    }

    protected void onCodeEditorValueChangedEvent(JmixCodeEditorValueChangedEvent event) {
        handleValueChanged(event.isFromClient(), event.getValue());
    }

    protected void handleValueChanged(boolean isFromClient, String newValue) {
        setModelValue(newValue, isFromClient);
    }

    protected CodeEditorValidationSupport getValidationSupport() {
        if (this.validationSupport == null) {
            this.validationSupport = new CodeEditorValidationSupport(this);
        }

        return validationSupport;
    }

    protected JsonNode serialize(Object object) {
        // TODO: gg, looks like it can be simplified
        String rawJson;

        try {
            rawJson = getObjectMapper().writeValueAsString(object);
        } catch (JacksonException e) {
            throw new IllegalStateException("Cannot serialize", e);
        }

        log.debug("Serialized {}", rawJson);

        try {
            return getObjectMapper().readTree(rawJson);
        } catch (JacksonException e) {
            throw new IllegalStateException("Cannot deserialize", e);
        }
    }

    protected ObjectMapper getObjectMapper() {
        if (objectMapper == null) {
            objectMapper = JsonMapper.builder()
                    .changeDefaultPropertyInclusion(incl ->
                            incl.withValueInclusion(JsonInclude.Include.NON_NULL))
                    .build();
        }

        return objectMapper;
    }

    /**
     * An event fired when the value of a {@link JmixCodeEditor} changes.
     */
    @DomEvent(CODE_EDITOR_VALUE_CHANGED_EVENT)
    public static class JmixCodeEditorValueChangedEvent extends ComponentEvent<JmixCodeEditor> {

        protected String value;

        public JmixCodeEditorValueChangedEvent(JmixCodeEditor source, boolean fromClient,
                                               @EventData("event.detail.value") String value) {
            super(source, fromClient);
            this.value = value;
        }

        /**
         * Returns the new value that triggered this value change event.
         *
         * @return the new value
         */
        public String getValue() {
            return value;
        }
    }
}
