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

package app_settings_view;

import com.vaadin.flow.component.HasText;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.Scroller;
import io.jmix.appsettingsflowui.view.appsettings.AppSettingsEntityView;
import io.jmix.core.Metadata;
import io.jmix.core.metamodel.model.MetaClass;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.navigation.ViewNavigationSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import test_support.AppSettingsFlowuiTestConfiguration;
import test_support.entity.TestMailSettings;
import test_support.entity.TestSettings;

import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;

@UiTest(viewBasePackages = "io.jmix.appsettingsflowui.view")
@SpringBootTest(classes = {AppSettingsFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
class AppSettingsEntityViewTest {

    @Autowired
    ViewNavigationSupport viewNavigationSupport;
    @Autowired
    Metadata metadata;

    @Test
    void propertyCaption_longCaption_shownInFull() {
        FormLayout formLayout = openSettings(TestSettings.class);

        List<String> captions = formLayout.getChildren()
                .filter(Span.class::isInstance)
                .map(component -> ((Span) component).getText())
                .toList();

        assertEquals(List.of("Check for spelling errors when you type text on web pages"), captions);
    }

    @Test
    void propertyDescription_inheritedMessageReference_shownFromDeclaringClassPackage() {
        FormLayout formLayout = openSettings(TestMailSettings.class);

        assertEquals(List.of("Subject templates",
                        "Used to search correspondence. Separated with comma or whitespace."),
                getLabelCellTexts(formLayout, "Subject templates"));
    }

    @Test
    void propertyDescription_literal_shownAsIs() {
        FormLayout formLayout = openSettings(TestMailSettings.class);

        assertEquals(List.of("Host", "Mail server host"), getLabelCellTexts(formLayout, "Host"));
    }

    @Test
    void propertyDescription_empty_notShown() {
        FormLayout formLayout = openSettings(TestMailSettings.class);

        assertEquals(List.of("Port"), getLabelCellTexts(formLayout, "Port"));
    }

    FormLayout openSettings(Class<?> settingsClass) {
        viewNavigationSupport.navigate(AppSettingsEntityView.class);
        AppSettingsEntityView view = UiTestUtils.getCurrentView();

        ComboBox<MetaClass> entitySelector = UiTestUtils.getComponent(view, "entitySelector");
        entitySelector.setValue(metadata.getClass(settingsClass));

        Scroller fieldsScroller = UiTestUtils.getComponent(view, "fieldsScroller");
        return (FormLayout) Objects.requireNonNull(fieldsScroller.getContent());
    }

    /**
     * Returns the texts of the form cell that starts with the given caption, top to bottom.
     */
    List<String> getLabelCellTexts(FormLayout formLayout, String caption) {
        return formLayout.getChildren()
                .map(cell -> cell instanceof HasText hasText && cell.getChildren().findAny().isEmpty()
                        ? List.of(hasText.getText())
                        : cell.getChildren()
                        .filter(HasText.class::isInstance)
                        .map(child -> ((HasText) child).getText())
                        .toList())
                .filter(texts -> !texts.isEmpty() && texts.get(0).equals(caption))
                .findFirst()
                .orElseThrow();
    }
}
