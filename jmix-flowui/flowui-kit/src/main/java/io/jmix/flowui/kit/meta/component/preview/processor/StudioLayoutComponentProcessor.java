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

package io.jmix.flowui.kit.meta.component.preview.processor;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasComponents;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.accordion.Accordion;
import com.vaadin.flow.component.accordion.AccordionPanel;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.NativeDetails;
import com.vaadin.flow.component.html.NativeForm;
import com.vaadin.flow.component.html.Table;
import com.vaadin.flow.component.html.TableCaption;
import com.vaadin.flow.component.html.TableCell;
import com.vaadin.flow.component.html.TableColumn;
import com.vaadin.flow.component.html.TableColumnGroup;
import com.vaadin.flow.component.html.TableRow;
import com.vaadin.flow.component.html.TableRowContainer;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.splitlayout.SplitLayout;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.dom.Element;
import io.jmix.flowui.kit.component.stepper.JmixStepper;
import io.jmix.flowui.kit.component.stepper.StepperStep;
import io.jmix.flowui.kit.meta.component.preview.StudioPreviewChildProcessor;

import java.util.ArrayList;
import java.util.List;

/**
 * Studio preview processor for generic layout containers: {@link Scroller}, {@link SplitLayout},
 * {@link Accordion}, {@link Tabs}, {@link JmixStepper} and its {@link StepperStep}s, {@link Table} and its
 * parts, and any other {@link HasComponents}.
 */
public class StudioLayoutComponentProcessor implements StudioPreviewChildProcessor {

    @Override
    public boolean isSupported(Component parent) {
        return parent instanceof Scroller
                || parent instanceof SplitLayout
                || parent instanceof Accordion
                || parent instanceof Tabs
                || parent instanceof NativeDetails
                || parent instanceof JmixStepper
                || parent instanceof StepperStep
                || isTableContainer(parent)
                || parent instanceof HasComponents;
    }

    @Override
    public boolean addChild(Component parent, Component child, int index) {
        if (parent instanceof Scroller scroller) {
            scroller.setContent(child);
            return true;
        }

        if (parent instanceof NativeDetails details) {
            details.setContent(child);
            return true;
        }

        if (parent instanceof SplitLayout splitLayout) {
            if (splitLayout.getPrimaryComponent() == null) {
                splitLayout.addToPrimary(child);
            } else {
                splitLayout.addToSecondary(child);
            }
            return true;
        }

        if (parent instanceof Accordion accordion) {
            if (child instanceof AccordionPanel panel) {
                accordion.add(panel);
                return true;
            }
            return false;
        }

        if (parent instanceof Tabs tabs) {
            if (child instanceof Tab tab) {
                if (index < 0) {
                    tabs.add(tab);
                } else {
                    tabs.addTabAtIndex(index, tab);
                }
                return true;
            }
            return false;
        }

        if (parent instanceof JmixStepper stepper) {
            if (child instanceof StepperStep step) {
                // Adding a step again moves it, as HasComponents does with a child, from another stepper as well.
                if (step.getParent().orElse(null) instanceof JmixStepper owner && owner != stepper) {
                    owner.remove(step);
                }

                List<StepperStep> steps = new ArrayList<>(stepper.getSteps());
                steps.remove(step);
                steps.add(index < 0 ? steps.size() : Math.min(index, steps.size()), step);

                // Added again in order, as when the XML is loaded: the first visible step is current, the steps
                // after it are not reached yet, so a step inserted before the current one is not completed.
                stepper.getSteps().forEach(stepper::remove);
                steps.forEach(stepper::add);
                return true;
            }

            return false;
        }

        if (parent instanceof StepperStep step) {
            // Studio may give a component to another step before it removes it from the first one: the first step
            // gives it up now, so that removing it there later takes nothing away from this step.
            releaseStepContent(child, step);
            step.setContent(child);
            return true;
        }

        if (isTableContainer(parent)) {
            if (!isTableChildAccepted(parent, child)) {
                return false;
            }
            Element parentElement = parent.getElement();
            int childCount = parentElement.getChildCount();
            // Table has no method that takes an index
            parentElement.insertChild(index < 0 ? childCount : Math.min(index, childCount), child.getElement());
            return true;
        }

        if (parent instanceof NativeForm && child instanceof NativeForm) {
            // Vaadin throws an exception for a form inside a form
            return false;
        }

        if (parent instanceof HasComponents hasComponents) {
            if (index < 0) {
                hasComponents.add(child);
            } else {
                hasComponents.addComponentAtIndex(index, child);
            }
            // Studio may attach a FormItem before or after its value component is built.
            FormLayout form = null;
            if (parent instanceof FormLayout layout) {
                form = layout;
            } else if (parent instanceof FormLayout.FormItem) {
                form = parent.getParent().filter(FormLayout.class::isInstance).map(FormLayout.class::cast).orElse(null);
            }
            if (form != null && !form.getElement().getProperty("autoResponsive", false)) {
                setFormComponentWidth(child);
            }
            return true;
        }
        return false;
    }

    private void setFormComponentWidth(Component component) {
        if (component instanceof FormLayout.FormItem item) {
            item.getChildren().filter(child -> !"label".equals(child.getElement().getAttribute("slot")))
                    .findFirst().ifPresent(this::setFormComponentWidth);
        } else if (component instanceof HasSize hasSize
                && !"label".equals(component.getElement().getAttribute("slot"))) {
            hasSize.setWidthFull();
        }
    }

    @Override
    public boolean removeChild(Component parent, Component child) {
        if (parent instanceof Scroller scroller) {
            scroller.setContent(null);
            return true;
        }

        if (parent instanceof NativeDetails details) {
            if (details.getContent() != child) {
                return false;
            }
            child.getElement().removeFromParent();
            return true;
        }

        if (parent instanceof SplitLayout splitLayout) {
            splitLayout.remove(child);
            return true;
        }

        if (parent instanceof Accordion accordion) {
            accordion.remove(child);
            return true;
        }

        if (parent instanceof Tabs tabs) {
            if (child instanceof Tab tab) {
                tabs.remove(tab);
                return true;
            }
            return false;
        }

        if (parent instanceof JmixStepper stepper) {
            if (child instanceof StepperStep step && stepper.getSteps().contains(step)) {
                stepper.remove(step);
                return true;
            }

            return false;
        }

        if (parent instanceof StepperStep step) {
            if (step.getContent() == child) {
                step.setContent(null);
                return true;
            }

            return false;
        }

        if (isTableContainer(parent)) {
            if (!parent.getElement().equals(child.getElement().getParent())) {
                return false;
            }
            child.getElement().removeFromParent();
            return true;
        }

        if (parent instanceof HasComponents hasComponents) {
            hasComponents.remove(child);
            return true;
        }
        return false;
    }

    private boolean isTableContainer(Component component) {
        return component instanceof Table
                || component instanceof TableColumnGroup
                || component instanceof TableRowContainer
                || component instanceof TableRow;
    }

    private boolean isTableChildAccepted(Component parent, Component child) {
        if (parent instanceof Table) {
            return child instanceof TableCaption
                    || child instanceof TableColumnGroup
                    || child instanceof TableRowContainer;
        }
        if (parent instanceof TableColumnGroup columnGroup) {
            // A group has either a span or columns, never both
            return child instanceof TableColumn && !columnGroup.hasSpan();
        }
        if (parent instanceof TableRowContainer) {
            return child instanceof TableRow;
        }
        return parent instanceof TableRow && child instanceof TableCell;
    }

    private void releaseStepContent(Component content, StepperStep newStep) {
        // The content of a step is a child of its stepper, next to the steps
        content.getParent()
                .filter(JmixStepper.class::isInstance)
                .map(JmixStepper.class::cast)
                .ifPresent(stepper -> stepper.getSteps().stream()
                        .filter(other -> other != newStep && other.getContent() == content)
                        .forEach(other -> other.setContent(null)));
    }
}
