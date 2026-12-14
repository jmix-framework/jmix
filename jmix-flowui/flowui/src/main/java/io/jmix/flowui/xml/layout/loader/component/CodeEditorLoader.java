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

package io.jmix.flowui.xml.layout.loader.component;

import io.jmix.flowui.component.codeeditor.CodeEditor;
import io.jmix.flowui.kit.component.codeeditor.CodeEditorMode;
import io.jmix.flowui.kit.component.codeeditor.CodeEditorTheme;
import io.jmix.flowui.xml.layout.loader.AbstractComponentLoader;
import io.jmix.flowui.xml.layout.support.DataLoaderSupport;
import io.jmix.flowui.xml.layout.support.PrefixSuffixLoaderSupport;

public class CodeEditorLoader extends AbstractComponentLoader<CodeEditor> {

    protected DataLoaderSupport dataLoaderSupport;
    protected PrefixSuffixLoaderSupport prefixSuffixLoaderSupport;

    @Override
    protected CodeEditor createComponent() {
        return factory.create(CodeEditor.class);
    }

    @Override
    public void initComponent() {
        super.initComponent();

        getPrefixSuffixLoaderSupport().createPrefixSuffixComponents(resultComponent, element);
    }

    @Override
    public void loadComponent() {
        getDataLoaderSupport().loadData(resultComponent, element);
        getPrefixSuffixLoaderSupport().loadPrefixSuffixComponents();

        loadBoolean(element, "highlightActiveLine", resultComponent::setHighlightActiveLine);
        loadBoolean(element, "highlightGutterLine", resultComponent::setHighlightGutterLine);
        loadBoolean(element, "showGutter", resultComponent::setShowGutter);
        loadBoolean(element, "showLineNumbers", resultComponent::setShowLineNumbers);
        loadBoolean(element, "showPrintMargin", resultComponent::setShowPrintMargin);
        loadInteger(element, "printMarginColumn", resultComponent::setPrintMarginColumn);
        loadString(element, "fontSize", resultComponent::setFontSize);
        loadBoolean(element, "textWrap", resultComponent::setTextWrap);
        loadBoolean(element, "useSoftTabs", resultComponent::setUseSoftTabs);
        loadInteger(element, "tabSize", resultComponent::setTabSize);
        loadResourceString(element, "placeholder", context.getMessageGroup(), resultComponent::setPlaceholder);

        loadBoolean(element, "defaultSuggestionsEnabled", resultComponent::setDefaultSuggestionsEnabled);
        loadBoolean(element, "liveSuggestionsEnabled", resultComponent::setLiveSuggestionsEnabled);
        loadString(element, "suggestOn", resultComponent::setSuggestOn);

        loadEnum(element, CodeEditorMode.class, "mode", resultComponent::setMode);
        loadEnum(element, CodeEditorTheme.class, "theme", resultComponent::setTheme);

        componentLoader().loadClassNames(resultComponent, element);
        componentLoader().loadEnabled(resultComponent, element);
        componentLoader().loadValidationAttributes(resultComponent, element, context);
        componentLoader().loadSizeAttributes(resultComponent, element);
        componentLoader().loadHelperText(resultComponent, element);
        componentLoader().loadLabel(resultComponent, element);
        componentLoader().loadValueAndElementAttributes(resultComponent, element);
        componentLoader().loadRequired(resultComponent, element, context);
        componentLoader().loadFocusableAttributes(resultComponent, element);
        componentLoader().loadTitle(resultComponent, element, context);
        componentLoader().loadTooltip(resultComponent, element);
    }

    protected DataLoaderSupport getDataLoaderSupport() {
        if (dataLoaderSupport == null) {
            dataLoaderSupport = applicationContext.getBean(DataLoaderSupport.class, context);
        }
        return dataLoaderSupport;
    }

    protected PrefixSuffixLoaderSupport getPrefixSuffixLoaderSupport() {
        if (prefixSuffixLoaderSupport == null) {
            prefixSuffixLoaderSupport = applicationContext.getBean(PrefixSuffixLoaderSupport.class, context);
        }
        return prefixSuffixLoaderSupport;
    }
}
