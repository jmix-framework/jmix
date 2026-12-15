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

package jpql_user_permissions;

import io.jmix.flowui.ViewNavigators;
import io.jmix.flowui.component.UiComponentUtils;
import io.jmix.flowui.component.checkbox.JmixCheckbox;
import io.jmix.flowui.component.grid.TreeDataGrid;
import io.jmix.flowui.component.select.JmixSelect;
import io.jmix.flowui.component.tabsheet.JmixTabSheet;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.View;
import io.jmix.reports.entity.BandDefinition;
import io.jmix.reports.entity.DataSetType;
import io.jmix.reports.entity.Report;
import io.jmix.reportsflowui.test_support.AuthenticatedAsAdmin;
import io.jmix.reportsflowui.view.report.ReportDetailView;
import llm_designer.test_support.LlmDesignerTestConfiguration;
import llm_designer.test_support.TestLlmReportUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The option of a JPQL data set to apply the permissions of the user running the report, in the report designer.
 */
@UiTest
@SpringBootTest(classes = {LlmDesignerTestConfiguration.class})
@ExtendWith({AuthenticatedAsAdmin.class})
class JpqlUserPermissionsDesignerUiTest {

    static final int BANDS_TAB_INDEX = 1;

    @Autowired
    ViewNavigators viewNavigators;

    @Autowired
    TestLlmReportUtil reportUtil;

    @AfterEach
    void tearDown() {
        reportUtil.cleanupDatabaseReports();
    }

    @Test
    void useDataManagerField_isShownForJpqlDataSetsOnly() {
        View<?> view = openDesigner(reportUtil.createAndSaveReportWithLlmDataSet());
        JmixCheckbox useDataManagerField = findComponent(view, "useDataManagerField");

        assertThat(useDataManagerField.isVisible()).isFalse();

        this.<JmixSelect<DataSetType>>findComponent(view, "singleDataSetTypeField").setValue(DataSetType.JPQL);

        assertThat(useDataManagerField.isVisible()).isTrue();
    }

    @Test
    void streamingAndUserPermissions_excludeEachOther() {
        // The data set of a report stored before the option existed: a JPQL query applying nothing yet.
        View<?> view = openDesigner(reportUtil.createAndSaveReportWithLlmDataSet());
        this.<JmixSelect<DataSetType>>findComponent(view, "singleDataSetTypeField").setValue(DataSetType.JPQL);
        JmixCheckbox useDataManagerField = findComponent(view, "useDataManagerField");
        JmixCheckbox streamingField = findComponent(view, "streamingField");
        assertThat(streamingField.isEnabled()).isTrue();

        useDataManagerField.setValue(true);

        assertThat(streamingField.isEnabled()).isFalse();

        useDataManagerField.setValue(false);
        streamingField.setValue(true);

        assertThat(useDataManagerField.isEnabled()).isFalse();
    }

    @Test
    void streamingAndUserPermissions_setTogether_bothStayEditable() {
        // Saving refuses the combination, so either flag has to stay clearable on a band that carries both.
        View<?> view = openDesigner(reportUtil.createAndSaveStreamingReportApplyingUserPermissions());

        assertThat(this.<JmixCheckbox>findComponent(view, "useDataManagerField").isEnabled()).isTrue();
        assertThat(this.<JmixCheckbox>findComponent(view, "streamingField").isEnabled()).isTrue();
    }

    View<?> openDesigner(Report report) {
        viewNavigators.detailView(UiTestUtils.getCurrentView(), Report.class)
                .withViewClass(ReportDetailView.class)
                .editEntity(report)
                .navigate();
        View<?> view = UiTestUtils.getCurrentView();

        // The content of an unselected tab is disabled.
        this.<JmixTabSheet>findComponent(view, "mainTabSheet").setSelectedIndex(BANDS_TAB_INDEX);
        TreeDataGrid<BandDefinition> bandsGrid = findComponent(view, "bandsTreeDataGrid");
        BandDefinition dataBand = Objects.requireNonNull(bandsGrid.getItems()).getItems().stream()
                .filter(band -> TestLlmReportUtil.DATA_BAND_NAME.equals(band.getName()))
                .findFirst()
                .orElseThrow();
        bandsGrid.select(dataBand);
        return view;
    }

    @SuppressWarnings("unchecked")
    <T> T findComponent(View<?> view, String componentId) {
        return (T) UiComponentUtils.getComponent(view, componentId);
    }
}
