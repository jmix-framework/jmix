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

package io.jmix.flowui.xml.layout.loader.component;

import com.vaadin.flow.component.shared.DisableOnClickMode;
import io.jmix.flowui.kit.action.Action;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.xml.layout.inittask.AssignActionInitTask;
import io.jmix.flowui.xml.layout.loader.AbstractComponentLoader;
import io.jmix.flowui.xml.layout.support.IconLoaderSupport;
import io.jmix.flowui.xml.layout.support.PrefixSuffixLoaderSupport;
import org.dom4j.Element;

public class ButtonLoader extends AbstractComponentLoader<JmixButton> {

    protected PrefixSuffixLoaderSupport prefixSuffixLoaderSupport;
    protected IconLoaderSupport iconLoaderSupport;

    @Override
    protected JmixButton createComponent() {
        return factory.create(JmixButton.class);
    }

    @Override
    public void initComponent() {
        super.initComponent();

        getPrefixSuffixLoaderSupport().createPrefixSuffixComponents(resultComponent, element);
    }

    @Override
    public void loadComponent() {
        getPrefixSuffixLoaderSupport().loadPrefixSuffixComponents();

        loadBoolean(element, "autofocus", resultComponent::setAutofocus);
        loadBoolean(element, "iconAfterText", resultComponent::setIconAfterText);
        // The mode also turns disable on click on, so it is loaded first to let 'disableOnClick' turn it off.
        loadEnum(element, DisableOnClickMode.class, "disableOnClickMode", resultComponent::setDisableOnClick);
        loadBoolean(element, "disableOnClick", resultComponent::setDisableOnClick);

        componentLoader().loadTitle(resultComponent, element, context);
        componentLoader().loadText(resultComponent, element);
        componentLoader().loadTooltip(resultComponent, element);
        componentLoader().loadWhiteSpace(resultComponent, element);
        componentLoader().loadEnabled(resultComponent, element);
        componentLoader().loadClassNames(resultComponent, element);
        componentLoader().loadFocusableAttributes(resultComponent, element);
        componentLoader().loadThemeNames(resultComponent, element);
        componentLoader().loadSizeAttributes(resultComponent, element);
        componentLoader().loadShortcutCombination(resultComponent, element);
        componentLoader().loadDownloadTarget(resultComponent, element);
        componentLoader().loadAriaLabel(resultComponent, element);

        iconLoaderSupport().loadIcon(element, resultComponent::setIcon);

        loadAction(resultComponent, element);
    }

    protected void loadAction(JmixButton component, Element element) {
        loadString(element, "action")
                .ifPresent(actionId -> {
                    AssignActionInitTask<JmixButton> task =
                            new AssignActionInitTask<>(component, actionId);
                    task.setAfterExecuteHandler(this::afterActionSet);
                    getContext().addInitTask(task);
                });
    }

    protected void afterActionSet(Action action) {
        loadVisible(resultComponent, element);
        componentLoader().loadEnabled(resultComponent, element);
        componentLoader().loadThemeNames(resultComponent, element);
        iconLoaderSupport().loadIcon(element, resultComponent::setIcon);

        // set even if an 'empty' value to clear a value from the action
        loadResourceString(element, "title", context.getMessageGroup(), false)
                .ifPresent(resultComponent::setTitle);
        loadResourceString(element, "text", context.getMessageGroup(), false)
                .ifPresent(resultComponent::setText);
    }

    protected PrefixSuffixLoaderSupport getPrefixSuffixLoaderSupport() {
        if (prefixSuffixLoaderSupport == null) {
            prefixSuffixLoaderSupport = applicationContext.getBean(PrefixSuffixLoaderSupport.class, context);
        }
        return prefixSuffixLoaderSupport;
    }

    protected IconLoaderSupport iconLoaderSupport() {
        if (iconLoaderSupport == null) {
            iconLoaderSupport = applicationContext.getBean(IconLoaderSupport.class, context);
        }

        return iconLoaderSupport;
    }
}
