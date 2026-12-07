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

package io.jmix.flowui.component.stepper;

import com.vaadin.flow.component.Component;
import io.jmix.flowui.component.ComponentContainer;
import io.jmix.flowui.component.UiComponentUtils;
import io.jmix.flowui.fragment.FragmentUtils;
import io.jmix.flowui.kit.component.HasSubParts;
import io.jmix.flowui.kit.component.stepper.JmixStepper;
import io.jmix.flowui.kit.component.stepper.StepperStep;
import io.jmix.flowui.view.ViewValidation;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;

/**
 * A container of ordered steps for step-by-step forms. Shows the content of one step at a time and a header with
 * the steps and their state, owns the navigation between steps and checks a step before the user leaves it
 * forward. Buttons are placed by the developer and bound to the stepper's actions.
 */
public class Stepper extends JmixStepper implements ComponentContainer, HasSubParts,
        ApplicationContextAware, InitializingBean {

    protected ApplicationContext applicationContext;
    protected ViewValidation viewValidation;

    @NullMarked
    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        this.applicationContext = applicationContext;
    }

    @Override
    public void afterPropertiesSet() {
        autowireDependencies();
    }

    protected void autowireDependencies() {
        viewValidation = applicationContext.getBean(ViewValidation.class);
    }

    @NullMarked
    @Override
    public Optional<Component> findOwnComponent(String id) {
        BiPredicate<Component, String> idComparator = getIdComparator();
        return getOwnComponents().stream()
                .filter(component -> idComparator.test(component, id))
                .findAny();
    }

    /**
     * @return the content components of the steps
     */
    @NullMarked
    @Override
    public Collection<Component> getOwnComponents() {
        List<Component> components = new ArrayList<>();
        for (StepperStep step : steps) {
            Component content = step.getContent();
            if (content != null) {
                components.add(content);
            }
        }

        return components;
    }

    /**
     * @param name the step id
     * @return the step with the given id, or {@code null} if not found
     */
    @Nullable
    @Override
    public Object getSubPart(String name) {
        BiPredicate<Component, String> idComparator = getIdComparator();
        return steps.stream()
                .filter(step -> idComparator.test(step, name))
                .findAny()
                .orElse(null);
    }

    /**
     * Returns how to compare component ids: inside a fragment the loader keeps a component's id in the
     * fragment's own storage instead of the element id.
     *
     * @return the id comparator for components of this stepper
     */
    protected BiPredicate<Component, String> getIdComparator() {
        return UiComponentUtils.findFragment(this) == null
                ? UiComponentUtils::sameId
                : FragmentUtils::sameId;
    }
}
