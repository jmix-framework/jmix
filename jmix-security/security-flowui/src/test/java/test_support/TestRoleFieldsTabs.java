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

package test_support;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.tabs.Tab;
import io.jmix.flowui.component.tabsheet.JmixTabSheet;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.View;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Works with the tab sheet that holds the fields of a role in the role detail views.
 */
public final class TestRoleFieldsTabs {

    public static final String FIELDS_TAB_SHEET_ID = "fieldsTabSheet";

    private TestRoleFieldsTabs() {
    }

    public static JmixTabSheet getFieldsTabSheet(View<?> view) {
        return UiTestUtils.getComponent(view, FIELDS_TAB_SHEET_ID);
    }

    /**
     * Returns the label of each tab, in their order, with the ids of the fields its form holds.
     */
    public static Map<String, List<String>> getFieldIdsByTab(View<?> view) {
        JmixTabSheet tabSheet = getFieldsTabSheet(view);
        Map<String, List<String>> fieldIds = new LinkedHashMap<>();
        for (int i = 0; i < tabSheet.getTabCount(); i++) {
            Tab tab = tabSheet.getTabAt(i);
            fieldIds.put(tab.getLabel(), tabSheet.getComponent(tab).getChildren()
                    .map(Component::getId)
                    .map(id -> id.orElse(""))
                    .toList());
        }
        return fieldIds;
    }

    /**
     * Returns the id of the selected tab.
     */
    public static String getSelectedTabId(View<?> view) {
        return getFieldsTabSheet(view).getSelectedTab().getId().orElse("");
    }

    /**
     * Selects the tab with the given id and attaches its content, as the response to the browser does.
     */
    public static void selectTab(View<?> view, String tabId) {
        getFieldsTabSheet(view).setSelectedTab(UiTestUtils.getComponent(view, tabId));
        UI.getCurrent().getInternals().getStateTree().runExecutionsBeforeClientResponse();
    }
}
