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

package io.jmix.flowui.xml.layout.support;

import com.vaadin.flow.component.*;
import com.vaadin.flow.component.HasPlaceholder;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.download.DownloadTarget;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.ThemableLayout;
import com.vaadin.flow.component.shared.HasAllowedCharPattern;
import com.vaadin.flow.component.shared.HasTooltip;
import com.vaadin.flow.component.shared.Tooltip;
import com.vaadin.flow.component.textfield.*;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.data.value.HasValueChangeMode;
import io.jmix.core.ClassManager;
import io.jmix.core.Metadata;
import io.jmix.core.common.util.ReflectionHelper;
import io.jmix.core.impl.DatatypeRegistryImpl;
import io.jmix.core.metamodel.datatype.Datatype;
import io.jmix.flowui.Fragments;
import io.jmix.flowui.component.*;
import io.jmix.flowui.component.formatter.FormatterLoadFactory;
import io.jmix.flowui.component.validation.Validator;
import io.jmix.flowui.component.validation.ValidatorLoadFactory;
import io.jmix.flowui.exception.GuiDevelopmentException;
import io.jmix.flowui.fragment.FragmentOwner;
import io.jmix.flowui.fragmentrenderer.FragmentRenderer;
import io.jmix.flowui.kit.component.*;
import io.jmix.flowui.kit.component.formatter.Formatter;
import io.jmix.flowui.kit.xml.layout.support.ComponentLoaderUtils;
import io.jmix.flowui.kit.xml.layout.support.LoaderUtils;
import io.jmix.flowui.xml.layout.ComponentLoader.Context;
import io.jmix.flowui.xml.layout.loader.PropertiesLoaderSupport;
import io.jmix.flowui.xml.layout.loader.PropertyShortcutCombinationLoader;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.reflect.MethodUtils;
import org.dom4j.Element;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.annotation.Scope;
import org.springframework.core.env.Environment;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.lang.reflect.InvocationTargetException;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

@Component("flowui_ComponentLoaderSupport")
@Scope(BeanDefinition.SCOPE_PROTOTYPE)
public class ComponentLoaderSupport implements ApplicationContextAware {

    protected Context context;
    protected LoaderSupport loaderSupport;
    protected ApplicationContext applicationContext;
    protected Environment environment;
    protected DatatypeRegistryImpl datatypeRegistry;

    public ComponentLoaderSupport(Context context) {
        this.context = context;
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) {
        this.applicationContext = applicationContext;
    }

    @Autowired
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Autowired
    public void setLoaderSupport(LoaderSupport loaderSupport) {
        this.loaderSupport = loaderSupport;
    }

    @Autowired
    public void setDatatypeRegistry(DatatypeRegistryImpl datatypeRegistry) {
        this.datatypeRegistry = datatypeRegistry;
    }

    @Nullable
    protected String loadResourceString(@Nullable String message) {
        return loaderSupport.loadResourceString(message, context.getMessageGroup());
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public void loadDatatype(SupportsDatatype<?> component, Element element) {
        String dataTypeString = loaderSupport.loadString(element, "datatype").orElse(null);

        if (dataTypeString == null) {
            return;
        }

        Datatype datatype = datatypeRegistry.find(dataTypeString);
        component.setDatatype(datatype);
    }

    public void loadSpacing(ThemableLayout layout, Element element) {
        ComponentLoaderUtils.loadSpacing(layout, element);
    }

    public void loadMargin(ThemableLayout layout, Element element) {
        ComponentLoaderUtils.loadMargin(layout, element);
    }

    public void loadPadding(ThemableLayout layout, Element element) {
        ComponentLoaderUtils.loadPadding(layout, element);
    }

    public void loadBoxSizing(ThemableLayout layout, Element element) {
        ComponentLoaderUtils.loadBoxSizing(layout, element);
    }

    public void loadThemableAttributes(ThemableLayout layout, Element element) {
        ComponentLoaderUtils.loadThemableAttributes(layout, element);
    }

    public void loadTooltip(HasTooltip component, Element element) {
        Element tooltipElement = element.element("tooltip");

        if (tooltipElement != null) {
            String text = loaderSupport.loadResourceString(tooltipElement, "text", context.getMessageGroup())
                    .orElse(null);

            boolean markdown = loaderSupport.loadBoolean(tooltipElement, "markdown").orElse(false);

            Tooltip tooltip = markdown
                    ? component.setTooltipMarkdown(text)
                    : component.setTooltipText(text);

            loaderSupport.loadInteger(tooltipElement, "focusDelay", tooltip::setFocusDelay);
            loaderSupport.loadInteger(tooltipElement, "hideDelay", tooltip::setHideDelay);
            loaderSupport.loadInteger(tooltipElement, "hoverDelay", tooltip::setHoverDelay);
            loaderSupport.loadBoolean(tooltipElement, "manual", tooltip::setManual);
            loaderSupport.loadBoolean(tooltipElement, "opened", tooltip::setOpened);
            loaderSupport.loadEnum(tooltipElement, Tooltip.TooltipPosition.class, "position",
                    tooltip::setPosition);
            loaderSupport.loadEnum(tooltipElement, Tooltip.AriaLinkMode.class, "ariaLinkMode",
                    tooltip::setAriaLinkMode);
        }
    }

    public void loadResponsiveSteps(SupportsResponsiveSteps resultComponent, Element element) {
        //noinspection DuplicatedCode
        Element responsiveSteps = element.element("responsiveSteps");
        if (responsiveSteps == null) {
            return;
        }

        List<Element> responsiveStepList = responsiveSteps.elements("responsiveStep");
        if (responsiveStepList.isEmpty()) {
            throw new GuiDevelopmentException(responsiveSteps.getName() + "can't be empty", context);
        }

        List<SupportsResponsiveSteps.ResponsiveStep> pendingSetResponsiveSteps = new ArrayList<>();
        for (Element subElement : responsiveStepList) {
            pendingSetResponsiveSteps.add(loadResponsiveStep(subElement));
        }

        resultComponent.setResponsiveSteps(pendingSetResponsiveSteps);
    }

    protected SupportsResponsiveSteps.ResponsiveStep loadResponsiveStep(Element element) {
        String minWidth = loaderSupport.loadString(element, "minWidth")
                .orElseThrow(() -> new GuiDevelopmentException("'minWidth' can't be empty", context));
        Integer columns = loaderSupport.loadInteger(element, "columns")
                .orElse(1);
        SupportsResponsiveSteps.ResponsiveStep.LabelsPosition labelsPosition =
                loaderSupport.loadEnum(element,
                                SupportsResponsiveSteps.ResponsiveStep.LabelsPosition.class,
                                "labelsPosition")
                        .orElse(null);

        return new SupportsResponsiveSteps.ResponsiveStep(minWidth, columns, labelsPosition);
    }

    public void loadAlignItems(FlexComponent component, Element element) {
        ComponentLoaderUtils.loadAlignItems(component, element);
    }

    public void loadJustifyContent(FlexComponent component, Element element) {
        ComponentLoaderUtils.loadJustifyContent(component, element);
    }

    public void loadFlexibleAttributes(FlexComponent component, Element element) {
        ComponentLoaderUtils.loadFlexibleAttributes(component, element);
    }

    public void loadText(HasText component, Element element) {
        loaderSupport.loadResourceString(element, "text", context.getMessageGroup(), component::setText);
    }

    public void loadTitle(HasTitle component, Element element, Context context) {
        loaderSupport.loadResourceString(element, "title", context.getMessageGroup(), component::setTitle);
    }

    public void loadLabel(HasLabel component, Element element) {
        loaderSupport.loadResourceString(element, "label", context.getMessageGroup(), component::setLabel);
    }

    public void loadRequired(HasRequired resultComponent, Element element, Context context) {
        loaderSupport.loadResourceString(element,
                "requiredMessage",
                context.getMessageGroup(),
                resultComponent::setRequiredMessage
        );
        loaderSupport.loadBoolean(element, "required", resultComponent::setRequired);
    }

    public void loadValueChangeMode(HasValueChangeMode component, Element element) {
        ComponentLoaderUtils.loadValueChangeMode(component, element);
    }

    public void loadClickNotifierAttributes(ClickNotifier<?> component, Element element) {
        loadShortcut(element, "clickShortcut")
                .map(KeyCombination::create)
                .ifPresent(keyCombination ->
                        component.addClickShortcut(keyCombination.getKey(), keyCombination.getKeyModifiers()));
    }

    public void loadFocusableAttributes(Focusable<?> component, Element element) {
        loaderSupport.loadInteger(element, "tabIndex", component::setTabIndex);
        loadShortcut(element, "focusShortcut")
                .map(KeyCombination::create)
                .ifPresent(keyCombination ->
                        component.addFocusShortcut(keyCombination.getKey(), keyCombination.getKeyModifiers()));
    }

    public void loadCss(com.vaadin.flow.component.Component component, Element element) {
        loaderSupport.loadString(element, "css", css -> applyCss(css, component.getStyle()::set));
    }

    public void loadThemeNames(HasTheme component, Element element) {
        ComponentLoaderUtils.loadThemeNames(component, element);
    }

    public void loadClassNames(HasStyle component, Element element) {
        ComponentLoaderUtils.loadClassNames(component, element);
    }

    public void loadThemeList(com.vaadin.flow.component.Component component, Element element) {
        ComponentLoaderUtils.loadThemeList(component, element);
    }

    public void loadValueAndElementAttributes(HasValueAndElement<?, ?> component, Element element) {
        ComponentLoaderUtils.loadValueAndElementAttributes(component, element);
    }

    public void loadValidationAttributes(HasValidation component, Element element, Context context) {
        loaderSupport.loadResourceString(element, "errorMessage", context.getMessageGroup(),
                component::setErrorMessage);

        if (component instanceof SupportsValidation<?>) {
            loadValidation((SupportsValidation<?>) component, element);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public void loadFormatter(SupportsFormatter component, Element element) {
        loadFormatter(element)
                .ifPresent(component::setFormatter);
    }

    public void loadHelperText(HasHelper component, Element element) {
        loaderSupport.loadResourceString(element, "helperText", context.getMessageGroup(), component::setHelperText);
    }

    public void loadPlaceholder(HasPlaceholder component, Element element) {
        loaderSupport.loadResourceString(element, "placeholder", context.getMessageGroup(), component::setPlaceholder);
    }

    public void loadAutofocus(HasAutofocus component, Element element) {
        ComponentLoaderUtils.loadAutofocus(component, element);
    }

    public void loadAutocomplete(HasAutocomplete component, Element element) {
        ComponentLoaderUtils.loadAutocomplete(component, element);
    }

    public void loadAutocapitalize(HasAutocapitalize component, Element element) {
        ComponentLoaderUtils.loadAutocapitalize(component, element);
    }

    public void loadAutocorrect(HasAutocorrect component, Element element) {
        ComponentLoaderUtils.loadAutocorrect(component, element);
    }

    public void loadEnabled(HasEnabled component, Element element) {
        ComponentLoaderUtils.loadEnabled(component, element);
    }

    public void loadAriaLabel(HasAriaLabel component, Element element) {
        loaderSupport.loadResourceString(element, "ariaLabel", context.getMessageGroup(), component::setAriaLabel);
        loaderSupport.loadResourceString(element, "ariaLabelledBy", context.getMessageGroup(), component::setAriaLabelledBy);
    }

    public void loadAriaDescription(HasAriaDescription component, Element element) {
        loaderSupport.loadString(element, "ariaDescribedBy", component::setAriaDescribedBy);
    }

    public void loadTrimming(SupportsTrimming component, Element element) {
        loaderSupport.loadBoolean(element, "trimEnabled", component::setTrimEnabled);
    }

    public void loadWhiteSpace(HasText component, Element element) {
        ComponentLoaderUtils.loadWhiteSpace(component, element);
    }

    public void loadWidth(HasSize component, Element element) {
        ComponentLoaderUtils.loadWidth(component, element);
    }

    public void loadMaxWidth(HasSize component, Element element) {
        ComponentLoaderUtils.loadMaxWidth(component, element);
    }

    public void loadMinWidth(HasSize component, Element element) {
        ComponentLoaderUtils.loadMinWidth(component, element);
    }

    public void loadHeight(HasSize component, Element element) {
        ComponentLoaderUtils.loadHeight(component, element);
    }

    public void loadMaxHeight(HasSize component, Element element) {
        ComponentLoaderUtils.loadMaxHeight(component, element);
    }

    public void loadMinHeight(HasSize component, Element element) {
        ComponentLoaderUtils.loadMinHeight(component, element);
    }

    public void loadSizeAttributes(HasSize component, Element element) {
        ComponentLoaderUtils.loadSizeAttributes(component, element);
    }

    public void loadAllowedCharPattern(HasAllowedCharPattern component, Element element, Context context) {
        loaderSupport.loadResourceString(element, "allowedCharPattern",
                context.getMessageGroup(), component::setAllowedCharPattern);
    }

    public Optional<Duration> loadDuration(Element element, String attributeName) {
        return ComponentLoaderUtils.loadDuration(element, attributeName);
    }

    /**
     * Loads an {@link Icon} from the given {@link Element}.
     * The method tries to retrieve the "icon" attribute value from the element and,
     * if present, parses it into an {@link Icon}.
     *
     * @param element the XML element from which to load the icon
     * @return an {@link Optional} containing the parsed {@link Icon} if the "icon" attribute
     * is present and valid, or an empty {@link Optional} otherwise
     */
    public Optional<Icon> loadIconSetIcon(Element element) {
        return ComponentLoaderUtils.loadIconSetIcon(element);
    }

    /**
     * Loads an {@link Icon} from the given {@link Element} for the attribute
     * with the given name and, if present, parses it into an {@link Icon}.
     *
     * @param element       the XML element from which to load the icon
     * @param attributeName the name of the attribute value to be returned
     * @return an {@link Optional} containing the parsed {@link Icon} if the
     * attribute value is present and valid, or an empty {@link Optional} otherwise
     */
    public Optional<Icon> loadIconSetIcon(Element element, String attributeName) {
        return ComponentLoaderUtils.loadIconSetIcon(element, attributeName);
    }

    public Optional<String> loadShortcutCombination(Element element) {
        return loadShortcut(element, "shortcutCombination");
    }

    public void loadShortcutCombination(HasShortcutCombination component, Element element) {
        loadShortcutCombination(element)
                .map(KeyCombination::create)
                .ifPresent(component::setShortcutCombination);
    }

    public void loadDownloadTarget(HasDownloadHandler component, Element element) {
        loaderSupport.loadEnum(element, DownloadTarget.class, "downloadTarget", component::setDownloadTarget);
    }

    public Optional<String> loadShortcut(Element element, String attributeName) {
        return loaderSupport.loadString(element, attributeName)
                .map(shortcutCombination -> {
                    if (shortcutCombination.startsWith("${") && shortcutCombination.endsWith("}")) {
                        if (isShortcutCombinationFQN(shortcutCombination)) {
                            return loadShortcutCombinationFromFQNConfig(shortcutCombination);
                        }

                        if (isShortcutCombinationConfig(shortcutCombination)) {
                            return loadShortcutCombinationFromConfig(shortcutCombination);
                        }

                        if (isShortcutCombinationAlias(shortcutCombination)) {
                            return loadShortcutCombinationFromAlias(shortcutCombination);
                        }

                        String message = String.format("An error occurred while loading shortcutCombination. " +
                                "Can't find shortcutCombination for code \"%s\"", shortcutCombination);
                        throw new GuiDevelopmentException(message, context);
                    }

                    return shortcutCombination;
                });
    }

    public void loadMetaClass(SupportsMetaClass component, Element element) {
        loaderSupport.loadString(element, "metaClass")
                .ifPresent(metaClass ->
                        component.setMetaClass(applicationContext.getBean(Metadata.class).getClass(metaClass)));
    }

    public void loadDatePickerI18n(Element element, Supplier<DatePicker.DatePickerI18n> getter) {
        DatePicker.DatePickerI18n datePickerI18n = getter.get();

        loadFirstDayOfWeek(datePickerI18n, element);
        loadDateFormat(datePickerI18n, element);
        loaderSupport.loadResourceString(element, "dialogAccessibleName", context.getMessageGroup(),
                datePickerI18n::setDialogAccessibleName);
    }

    public void loadDisabledDates(Element element, Consumer<Collection<LocalDate>> setter) {
        loaderSupport.loadString(element, "disabledDates")
                .ifPresent(datesString -> setter.accept(
                        split(datesString).stream()
                                .map(LocalDate::parse)
                                .toList()));
    }

    public void loadDisabledWeekdays(Element element, Consumer<Collection<DayOfWeek>> setter) {
        loaderSupport.loadString(element, "disabledWeekdays")
                .ifPresent(weekdaysString -> setter.accept(
                        split(weekdaysString).stream()
                                .map(DayOfWeek::valueOf)
                                .toList()));
    }

    @SuppressWarnings({"rawtypes"})
    public void loadFragmentRenderer(Element element, Consumer<ComponentRenderer> setter) {
        loadFragmentRenderer(element)
                .ifPresent(setter);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public Optional<ComponentRenderer> loadFragmentRenderer(Element element) {
        Element fragmentRendererElement = element.element("fragmentRenderer");
        if (fragmentRendererElement == null) {
            return Optional.empty();
        }

        String fragmentClassFqn = loaderSupport.loadString(fragmentRendererElement, "class")
                .orElseThrow(() ->
                        new GuiDevelopmentException("Missing required 'class' attribute", context));

        Class<?> fragmentRendererClass = applicationContext.getBean(ClassManager.class).loadClass(fragmentClassFqn);
        if (!FragmentRenderer.class.isAssignableFrom(fragmentRendererClass)) {
            throw new GuiDevelopmentException(
                    "Class '%s' is not a %s".formatted(fragmentClassFqn, FragmentRenderer.class.getSimpleName()),
                    context
            );
        }

        return Optional.of(new ComponentRenderer<>(
                () -> {
                    // it is necessary to create the component programmatically, not using the element loader,
                    // because the creation will be called at the moment of updating the bound data.
                    // in this case, if you use the loader, required initializations and injections
                    // will not be performed
                    FragmentRenderer fragment = applicationContext.getBean(Fragments.class).create(
                            ((FragmentOwner) context.getOrigin()),
                            fragmentRendererClass.asSubclass(FragmentRenderer.class)
                    );

                    if (fragmentRendererElement.element("properties") != null) {
                        PropertiesLoaderSupport propertiesLoader =
                                applicationContext.getBean(PropertiesLoaderSupport.class, context);
                        propertiesLoader.loadProperties(fragment, fragmentRendererElement);
                    }

                    return fragment;
                },
                (component, item) -> component.setItem(item)
        ));
    }

    protected void loadDateFormat(DatePicker.DatePickerI18n datePickerI18n, Element element) {
        loaderSupport.loadResourceString(element, "dateFormat", context.getMessageGroup())
                .ifPresent(dateFormatString -> {
                    List<String> dateFormatList = LoaderUtils.split(dateFormatString);

                    if (dateFormatList.size() == 1) {
                        datePickerI18n.setDateFormat(dateFormatList.get(0));
                    } else {
                        datePickerI18n.setDateFormats(
                                dateFormatList.get(0),
                                dateFormatList.stream()
                                        .skip(1)
                                        .toArray(String[]::new)
                        );
                    }
                });
    }

    protected void loadFirstDayOfWeek(DatePicker.DatePickerI18n datePickerI18n, Element element) {
        loaderSupport.loadBoolean(element, "weekNumbersVisible", weekNumbersVisible -> {
            if (weekNumbersVisible) {
                // According to the Vaadin documentation: weeksNumbersVisible works only when
                // the first day of the week is set to Monday (1)
                datePickerI18n.setFirstDayOfWeek(1);
            }
        });
    }

    protected boolean isShortcutCombinationFQN(String shortcutCombination) {
        return shortcutCombination.contains("#");
    }

    @Nullable
    protected String loadShortcutCombinationFromFQNConfig(String shortcutCombination) {
        if (isShortcutCombinationFQN(shortcutCombination)) {
            String[] splittedShortcut = shortcutCombination.split("#");
            if (splittedShortcut.length != 2) {
                String message = "An error occurred while loading shortcut: incorrect format of shortcut.";
                throw new GuiDevelopmentException(message, context);
            }

            String classFqn = splittedShortcut[0].substring(2);
            String methodName = splittedShortcut[1].substring(0, splittedShortcut[1].length() - 1);

            //noinspection rawtypes
            Class beanClass;
            try {
                beanClass = ReflectionHelper.loadClass(classFqn);
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(e);
            }

            //noinspection unchecked
            Object bean = applicationContext.getBean(beanClass);

            try {
                String shortcutValue = (String) MethodUtils.invokeMethod(bean, methodName);
                if (StringUtils.isNotEmpty(shortcutValue)) {
                    return shortcutValue;
                }
            } catch (NoSuchMethodException e) {
                String message = String.format("An error occurred while loading shortcut: " +
                        "can't find method \"%s\" in \"%s\"", methodName, classFqn);
                throw new GuiDevelopmentException(message, context);
            } catch (IllegalAccessException | InvocationTargetException e) {
                String message = String.format("An error occurred while loading shortcut: " +
                        "can't invoke method \"%s\" in \"%s\"", methodName, classFqn);
                throw new GuiDevelopmentException(message, context);
            }
        }
        return null;
    }

    protected boolean isShortcutCombinationConfig(String shortcutCombination) {
        return shortcutCombination.contains(".");
    }

    @Nullable
    protected String loadShortcutCombinationFromConfig(String shortcutCombination) {
        if (isShortcutCombinationConfig(shortcutCombination)) {
            String shortcutPropertyKey = shortcutCombination.substring(2, shortcutCombination.length() - 1);
            String shortcutValue = environment.getProperty(shortcutPropertyKey);
            if (StringUtils.isNotEmpty(shortcutValue)) {
                return shortcutValue;
            } else {
                String message = String.format("Component shortcutCombination property \"%s\" doesn't exist", shortcutPropertyKey);
                throw new GuiDevelopmentException(message, context);
            }
        }
        return null;
    }

    protected boolean isShortcutCombinationAlias(String shortcutCombination) {
        return shortcutCombination.endsWith("_SHORTCUT}");
    }

    @Nullable
    protected String loadShortcutCombinationFromAlias(String shortcutCombination) {
        if (isShortcutCombinationAlias(shortcutCombination)) {
            PropertyShortcutCombinationLoader propertyShortcutLoader = applicationContext.getBean(PropertyShortcutCombinationLoader.class);

            String alias = shortcutCombination.substring(2, shortcutCombination.length() - 1);
            if (propertyShortcutLoader.contains(alias)) {
                return propertyShortcutLoader.getShortcut(alias);
            } else {
                String message = String.format("An error occurred while loading shortcutCombination. " +
                        "Can't find shortcutCombination for alias \"%s\"", alias);
                throw new GuiDevelopmentException(message, context);
            }
        }
        return null;
    }

    protected void split(String names, Consumer<String> setter) {
        LoaderUtils.split(names, setter);
    }

    protected List<String> split(String names) {
        return LoaderUtils.split(names);
    }

    protected Optional<Formatter<?>> loadFormatter(Element element) {
        Element formatterElement = element.element("formatter");
        if (formatterElement == null) {
            return Optional.empty();
        }

        int size = formatterElement.elements().size();
        if (size != 1) {
            throw new GuiDevelopmentException("Only one formatter needs to be defined. " +
                    "The current number of formatters is " + size, context);
        }

        Element childElement = formatterElement.elements().get(0);
        FormatterLoadFactory loadFactory = applicationContext.getBean(FormatterLoadFactory.class, context);
        if (loadFactory.isFormatter(childElement)) {
            return Optional.ofNullable(loadFactory.createFormatter(childElement));
        }

        return Optional.empty();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    protected void loadValidation(SupportsValidation<?> component, Element element) {
        Element validatorsHolder = element.element("validators");
        if (validatorsHolder != null) {
            List<Element> validators = validatorsHolder.elements();

            ValidatorLoadFactory loadFactory = applicationContext.getBean(ValidatorLoadFactory.class);

            for (Element validatorElem : validators) {
                Validator validator = loadFactory.createValidator(validatorElem, context.getMessageGroup());
                if (validator != null) {
                    component.addValidator(validator);
                }
            }
        }
    }

    protected void applyCss(String css, BiConsumer<String, String> setter) {
        try {
            LoaderUtils.applyCss(css, setter);
        } catch (IllegalArgumentException e) {
            throw new GuiDevelopmentException(e.getMessage(), context);
        }
    }
}
