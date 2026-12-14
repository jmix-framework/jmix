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

package io.jmix.flowui.xml.layout.loader.container;

import io.jmix.flowui.component.stepper.Stepper;
import io.jmix.flowui.exception.GuiDevelopmentException;
import io.jmix.flowui.icon.Icons;
import io.jmix.flowui.kit.component.stepper.JmixStepper;
import io.jmix.flowui.kit.component.stepper.StepperStep;
import io.jmix.flowui.xml.layout.ComponentLoader;
import io.jmix.flowui.xml.layout.loader.LayoutLoader;
import io.jmix.flowui.xml.layout.support.ActionLoaderSupport;
import org.dom4j.Element;

import java.util.List;

public class StepperLoader extends AbstractContainerLoader<Stepper> {

    protected ActionLoaderSupport actionLoaderSupport;

    @Override
    protected Stepper createComponent() {
        return factory.create(Stepper.class);
    }

    @Override
    public void initComponent() {
        super.initComponent();

        createSteps(element);
    }

    protected void createSteps(Element element) {
        LayoutLoader layoutLoader = getLayoutLoader();

        for (Element stepElement : element.elements("step")) {
            ComponentLoader<?> stepLoader = layoutLoader.createComponentLoader(stepElement);
            stepLoader.initComponent();
            // Added before it is loaded, as other containers add their children: inside a fragment, the step
            // content finds its components by id only once it is attached to the fragment.
            resultComponent.add((StepperStep) stepLoader.getResultComponent());
            pendingLoadComponents.add(stepLoader);
        }
    }

    @Override
    public void loadComponent() {
        loadEnum(element, JmixStepper.Orientation.class, "orientation", resultComponent::setOrientation);
        loaderSupport.loadBoolean(element, "showValidationErrors", resultComponent::setShowValidationErrors);
        loaderSupport.loadBoolean(element, "headerNavigationEnabled", resultComponent::setHeaderNavigationEnabled);

        componentLoader().loadThemeNames(resultComponent, element);
        componentLoader().loadClassNames(resultComponent, element);
        componentLoader().loadSizeAttributes(resultComponent, element);
        componentLoader().loadAriaLabel(resultComponent, element);

        getActionLoaderSupport().loadActions(resultComponent, element);
        loadSubComponents();
    }

    protected ActionLoaderSupport getActionLoaderSupport() {
        if (actionLoaderSupport == null) {
            actionLoaderSupport = applicationContext.getBean(ActionLoaderSupport.class, context);
        }

        return actionLoaderSupport;
    }

    public static class StepLoader extends AbstractContainerLoader<StepperStep> {

        protected Icons icons;

        @Override
        protected StepperStep createComponent() {
            return factory.create(StepperStep.class);
        }

        @Override
        public void initComponent() {
            super.initComponent();

            createContent(element);
        }

        protected void createContent(Element element) {
            List<Element> children = element.elements();
            if (children.size() > 1) {
                // Inside a fragment the step keeps its id in the fragment's storage, getId() is empty there.
                String message = loaderSupport.loadString(element, "id")
                        .map(id -> String.format("Step '%s' must have no more than one child component", id))
                        .orElse("Step must have no more than one child component");
                throw new GuiDevelopmentException(message, context);
            }

            if (!children.isEmpty()) {
                ComponentLoader<?> contentLoader = getLayoutLoader().createComponentLoader(children.get(0));
                contentLoader.initComponent();
                pendingLoadComponents.add(contentLoader);
                resultComponent.setContent(contentLoader.getResultComponent());
            }
        }

        @Override
        public void loadComponent() {
            loaderSupport.loadResourceString(element, "label", context.getMessageGroup(),
                    resultComponent::setLabel);
            loaderSupport.loadResourceString(element, "description", context.getMessageGroup(),
                    resultComponent::setDescription);

            // An attribute only: the one child element of a step is its content, an <icon> component included
            loaderSupport.loadString(element, "icon")
                    .map(getIcons()::get)
                    .ifPresent(resultComponent::setIcon);
            componentLoader().loadClassNames(resultComponent, element);

            loadSubComponents();
        }

        protected Icons getIcons() {
            if (icons == null) {
                icons = applicationContext.getBean(Icons.class);
            }
            return icons;
        }
    }
}
