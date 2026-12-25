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

package excel_header;

import com.vaadin.flow.component.grid.Grid;
import excel_header.view.ExcelHeaderTestView;
import io.jmix.core.DataManager;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.data.ContainerDataUnit;
import io.jmix.flowui.download.DownloadDataProvider;
import io.jmix.flowui.download.DownloadFormat;
import io.jmix.flowui.download.Downloader;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.navigation.ViewNavigationSupport;
import io.jmix.gridexportflowui.action.ExportAction;
import io.jmix.gridexportflowui.exporter.ExportMode;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import test_support.GridExportFlowuiTestConfiguration;
import test_support.entity.Product;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@UiTest(viewBasePackages = {"excel_header.view", "io.jmix.flowui.app"})
@SpringBootTest(classes = {GridExportFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
class ExcelHeaderTest {

    @Autowired
    ViewNavigationSupport navigationSupport;
    @Autowired
    DataManager dataManager;

    @BeforeEach
    void setUp() {
        Product product = dataManager.create(Product.class);
        product.setName("Product 1");
        product.setPosition(1);
        dataManager.saveWithoutReload(product);
    }

    @AfterEach
    void tearDown() {
        dataManager.remove(dataManager.load(Product.class).all().list());
    }

    @Test
    void excelExport_aggregationRowOnTop_headerRowHasColumnHeaders() throws IOException {
        DataGrid<Product> dataGrid = openDataGrid("productsDataGrid");

        try (XSSFWorkbook workbook = export(dataGrid, ExportMode.CURRENT_PAGE)) {
            assertEquals(List.of("Name header", "Position header"), rowValues(workbook.getSheetAt(0), 0, 2));
        }
    }

    @ParameterizedTest
    @EnumSource(ExportMode.class)
    void excelExport_headerRows_exportedAboveColumnHeaders(ExportMode exportMode) throws IOException {
        DataGrid<Product> dataGrid = openDataGrid("headerRowsDataGrid");
        dataGrid.select(((ContainerDataUnit<Product>) dataGrid.getItems()).getContainer().getItems().get(0));

        try (XSSFWorkbook workbook = export(dataGrid, exportMode)) {
            Sheet sheet = workbook.getSheetAt(0);

            // The rows with the filter field and the buttons are not exported.
            assertEquals(3, sheet.getLastRowNum());
            assertEquals(List.of("Product", "", "", ""), rowValues(sheet, 0, 4));
            assertEquals(List.of("Main", "", "Contacts", ""), rowValues(sheet, 1, 4));
            assertEquals(List.of("Name", "Position", "Email", "Phone"), rowValues(sheet, 2, 4));
            assertEquals(List.of("Product 1", "1", "", ""), rowValues(sheet, 3, 4));

            assertEquals(Set.of("A1:D1", "A2:B2", "C2:D2"), mergedRegions(sheet));

            CellStyle joinedCellStyle = sheet.getRow(1).getCell(2).getCellStyle();
            assertEquals(HorizontalAlignment.CENTER, joinedCellStyle.getAlignment());
            assertTrue(workbook.getFontAt(joinedCellStyle.getFontIndex()).getBold());
        }
    }

    @Test
    void excelExport_hiddenColumnUnderJoinedCell_joinsExportedColumnsOnly() throws IOException {
        DataGrid<Product> dataGrid = openDataGrid("headerRowsDataGrid");
        dataGrid.getColumnByKey("phone").setVisible(false);

        try (XSSFWorkbook workbook = export(dataGrid, ExportMode.CURRENT_PAGE)) {
            Sheet sheet = workbook.getSheetAt(0);

            assertEquals(List.of("Main", "", "Contacts"), rowValues(sheet, 1, 3));
            assertEquals(Set.of("A1:C1", "A2:B2"), mergedRegions(sheet));
        }
    }

    @Test
    void excelExport_longHeaderRowText_widensColumnOnlyWhenNotJoined() throws IOException {
        DataGrid<Product> dataGrid = openDataGrid("headerRowsDataGrid");
        Grid.Column<Product> emailColumn = dataGrid.getColumnByKey("email");
        dataGrid.getHeaderRows().get(3).getCell(emailColumn).setText("Contacts of the product supplier");

        int joinedWidth;
        try (XSSFWorkbook workbook = export(dataGrid, ExportMode.CURRENT_PAGE)) {
            joinedWidth = workbook.getSheetAt(0).getColumnWidth(2);
            assertEquals(workbook.getSheetAt(0).getColumnWidth(3), joinedWidth);
        }

        dataGrid.getColumnByKey("phone").setVisible(false);

        try (XSSFWorkbook workbook = export(dataGrid, ExportMode.CURRENT_PAGE)) {
            assertTrue(workbook.getSheetAt(0).getColumnWidth(2) > joinedWidth);
        }
    }

    DataGrid<Product> openDataGrid(String id) {
        navigationSupport.navigate(ExcelHeaderTestView.class);
        return UiTestUtils.getComponent(UiTestUtils.getCurrentView(), id);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    XSSFWorkbook export(DataGrid<Product> dataGrid, ExportMode exportMode) throws IOException {
        ExportAction action = (ExportAction) dataGrid.getAction("excelExportAction");
        Downloader downloader = mock(Downloader.class);
        action.getDataGridExporter().exportDataGrid(downloader, (Grid) dataGrid, exportMode);

        ArgumentCaptor<DownloadDataProvider> dataProvider = ArgumentCaptor.forClass(DownloadDataProvider.class);
        verify(downloader).download(dataProvider.capture(), anyString(), any(DownloadFormat.class));

        try (InputStream stream = dataProvider.getValue().getStream()) {
            return new XSSFWorkbook(stream);
        }
    }

    List<String> rowValues(Sheet sheet, int rowNumber, int columnCount) {
        DataFormatter formatter = new DataFormatter();
        List<String> values = new ArrayList<>();
        for (int c = 0; c < columnCount; c++) {
            values.add(formatter.formatCellValue(sheet.getRow(rowNumber).getCell(c)));
        }

        return values;
    }

    Set<String> mergedRegions(Sheet sheet) {
        return sheet.getMergedRegions().stream()
                .map(CellRangeAddress::formatAsString)
                .collect(Collectors.toSet());
    }
}
