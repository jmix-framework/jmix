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

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Media;
import com.vaadin.flow.component.html.Source;
import org.dom4j.Element;
import org.jspecify.annotations.NullMarked;

/**
 * Loads a media player with its {@code source} elements.
 */
@NullMarked
public abstract class AbstractMediaLoader<T extends Media> extends AbstractTypedHtmlContainerLoader<T> {

    @Override
    public void loadComponent() {
        super.loadComponent();

        loadBoolean(element, "autoplay", resultComponent::setAutoplay);
        loadBoolean(element, "controlsVisible", resultComponent::setControlsVisible);
        loadBoolean(element, "loop", resultComponent::setLoop);
        loadBoolean(element, "muted", resultComponent::setMuted);
        loadEnum(element, Media.Preload.class, "preload", resultComponent::setPreload);
        componentLoader().loadAriaLabel(resultComponent, element);
    }

    @Override
    protected boolean addSubComponent(Component child, Element childElement) {
        if (child instanceof Source source) {
            resultComponent.add(source);
            return true;
        }
        return false;
    }
}
