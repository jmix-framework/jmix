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

import io.jmix.core.Metadata;
import io.jmix.reports.ReportsSerialization;
import io.jmix.reports.ReportsTestConfiguration;
import io.jmix.reports.annotation.BandDef;
import io.jmix.reports.annotation.DataSetDef;
import io.jmix.reports.annotation.ReportDef;
import io.jmix.reports.annotation.TemplateDef;
import io.jmix.reports.entity.BandDefinition;
import io.jmix.reports.entity.DataSet;
import io.jmix.reports.entity.DataSetType;
import io.jmix.reports.entity.Orientation;
import io.jmix.reports.entity.Report;
import io.jmix.reports.entity.ReportOutputType;
import io.jmix.reports.impl.builder.AnnotatedReportBuilder;
import io.jmix.reports.test_support.AuthenticatedAsSystem;
import io.jmix.reports.util.DataSetFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Which JPQL data sets apply the permissions of the user running a report: every data set created from now on,
 * and none of the data sets a report already had before the option existed.
 */
@ExtendWith({SpringExtension.class, AuthenticatedAsSystem.class})
@ContextConfiguration(classes = {ReportsTestConfiguration.class})
class JpqlUserPermissionsDefaultsTest {

    @Autowired
    DataSetFactory dataSetFactory;

    @Autowired
    ReportsSerialization reportsSerialization;

    @Autowired
    AnnotatedReportBuilder annotatedReportBuilder;

    @Autowired
    Metadata metadata;

    @Test
    void createEmptyDataSet_appliesUserPermissionsAndKeepsThemWhenSaved() {
        Report report = reportWithDataBand();
        BandDefinition dataBand = dataBand(report);
        DataSet dataSet = dataSetFactory.createEmptyDataSet(dataBand);
        dataBand.setDataSets(List.of(dataSet));

        assertThat(dataSet.getUseDataManager()).isTrue();
        assertThat(dataSet(saveAndReload(report)).getUseDataManager()).isTrue();
    }

    @Test
    void reportWrittenBeforeTheOption_keepsItsDataSetsOnTheLegacyPath() {
        // What a report stored before the option existed holds: a data set with no such property at all.
        Report report = reportWithDataBand();
        BandDefinition dataBand = dataBand(report);
        DataSet dataSet = metadata.create(DataSet.class);
        dataSet.setName("Data");
        dataSet.setType(DataSetType.JPQL);
        dataSet.setText("select p.name as \"name\" from Publisher p");
        dataSet.setUseDataManager(null);
        dataSet.setBandDefinition(dataBand);
        dataBand.setDataSets(List.of(dataSet));

        String json = reportsSerialization.convertToString(report);

        assertThat(json).doesNotContain("useDataManager");
        assertThat(dataSet(reportsSerialization.convertToReport(json)).getUseDataManager()).isNull();
    }

    @Test
    void annotatedDataSet_appliesUserPermissionsUnlessItDeclinesThem() {
        Report byDefault = annotatedReportBuilder.createReportFromDefinition(new DefaultJpqlReport());
        Report declined = annotatedReportBuilder.createReportFromDefinition(new DecliningJpqlReport());

        assertThat(dataSet(byDefault).getUseDataManager()).isTrue();
        assertThat(dataSet(declined).getUseDataManager()).isFalse();
    }

    Report saveAndReload(Report report) {
        return reportsSerialization.convertToReport(reportsSerialization.convertToString(report));
    }

    Report reportWithDataBand() {
        Report report = metadata.create(Report.class);
        report.setName("JPQL data set report");

        BandDefinition rootBand = metadata.create(BandDefinition.class);
        rootBand.setName("Root");
        rootBand.setPosition(0);
        rootBand.setReport(report);

        BandDefinition dataBand = metadata.create(BandDefinition.class);
        dataBand.setName("Data");
        dataBand.setPosition(0);
        dataBand.setOrientation(Orientation.HORIZONTAL);
        dataBand.setReport(report);
        dataBand.setParentBandDefinition(rootBand);
        rootBand.getChildrenBandDefinitions().add(dataBand);

        Set<BandDefinition> bands = new LinkedHashSet<>();
        bands.add(rootBand);
        bands.add(dataBand);
        report.setBands(bands);
        return report;
    }

    BandDefinition dataBand(Report report) {
        return report.getBands().stream()
                .filter(band -> "Data".equals(band.getName()))
                .findFirst()
                .orElseThrow();
    }

    DataSet dataSet(Report report) {
        return dataBand(report).getDataSets().get(0);
    }

    @ReportDef(name = "Default JPQL report", code = "jpql-user-permissions-default")
    @BandDef(name = "Root", root = true)
    @BandDef(name = "Data", parent = "Root",
            dataSets = @DataSetDef(name = "Data", type = DataSetType.JPQL,
                    query = "select p.name as \"name\" from Publisher p"))
    @TemplateDef(code = "default", outputType = ReportOutputType.CSV, isDefault = true,
            filePath = "io/jmix/outside_reports/CorrectReport.csv")
    static class DefaultJpqlReport {
    }

    @ReportDef(name = "Declining JPQL report", code = "jpql-user-permissions-declined")
    @BandDef(name = "Root", root = true)
    @BandDef(name = "Data", parent = "Root",
            dataSets = @DataSetDef(name = "Data", type = DataSetType.JPQL, useDataManager = false,
                    query = "select p.name as \"name\" from Publisher p"))
    @TemplateDef(code = "default", outputType = ReportOutputType.CSV, isDefault = true,
            filePath = "io/jmix/outside_reports/CorrectReport.csv")
    static class DecliningJpqlReport {
    }
}
