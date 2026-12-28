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

package io.jmix.flowui.xml.layout.loader.html;

import com.vaadin.flow.component.ClickNotifier;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HtmlComponent;
import io.jmix.flowui.exception.GuiDevelopmentException;
import io.jmix.flowui.xml.layout.ComponentLoader;
import io.jmix.flowui.xml.layout.loader.LayoutLoader;
import org.dom4j.Element;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;

/**
 * Loads an HTML component that accepts only children of certain types.
 */
@NullMarked
public abstract class AbstractTypedHtmlContainerLoader<T extends HtmlComponent> extends AbstractHtmlComponentLoader<T> {

    protected List<ComponentLoader<?>> pendingLoadComponents = new ArrayList<>();

    @Override
    public void initComponent() {
        super.initComponent();

        createSubComponents();
    }

    @Override
    public void loadComponent() {
        super.loadComponent();

        if (resultComponent instanceof HasEnabled hasEnabled) {
            componentLoader().loadEnabled(hasEnabled, element);
        }
        if (resultComponent instanceof ClickNotifier<?> clickNotifier) {
            componentLoader().loadClickNotifierAttributes(clickNotifier, element);
        }

        loadSubComponents();
    }

    protected void createSubComponents() {
        LayoutLoader loader = getLayoutLoader();

        for (Element childElement : element.elements()) {
            ComponentLoader<?> childLoader = loader.createComponentLoader(childElement);
            childLoader.initComponent();
            pendingLoadComponents.add(childLoader);

            if (!addSubComponent(childLoader.getResultComponent(), childElement)) {
                throw new GuiDevelopmentException(String.format("'%s' cannot contain '%s'",
                        element.getName(), childElement.getName()), context);
            }
        }
    }

    protected void loadSubComponents() {
        for (ComponentLoader<?> childLoader : pendingLoadComponents) {
            childLoader.loadComponent();
        }

        pendingLoadComponents.clear();
    }

    /**
     * Adds a child component to the loaded component if its type is accepted.
     *
     * @param child        the child component, its attributes are not loaded yet
     * @param childElement the XML element of the child component
     * @return {@code true} if the child is added, {@code false} if the loaded component does not accept
     * children of this type
     */
    protected abstract boolean addSubComponent(Component child, Element childElement);
}
