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

package entity_inspector;

import com.google.common.collect.ImmutableMap;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.router.RouteParameters;
import io.jmix.core.DataManager;
import io.jmix.core.Metadata;
import io.jmix.core.entity.EntityValues;
import io.jmix.datatoolsflowui.action.EntityInspectorEditAction;
import io.jmix.datatoolsflowui.view.entityinspector.EntityInspectorDetailView;
import io.jmix.flowui.action.list.EditAction;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.data.ContainerDataUnit;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.navigation.UrlParamSerializer;
import io.jmix.flowui.view.navigation.ViewNavigationSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import test_support.EntityInspectorUiTestConfiguration;
import test_support.TestFullAccessUiAuthenticator;
import test_support.entity.InspectorBuilding;
import test_support.entity.InspectorCompany;
import test_support.entity.InspectorDepartment;
import test_support.entity.InspectorEmployee;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * A composition item that has a plain to-many association: Company > Department (composition) > Employee
 * (association). An associated entity is not a part of the aggregate: its own editor saves it to the data store.
 */
@UiTest(authenticator = TestFullAccessUiAuthenticator.class)
@SpringBootTest(classes = EntityInspectorUiTestConfiguration.class)
public class EntityInspectorCompositionItemAssociationTest {

    @Autowired
    DataManager dataManager;
    @Autowired
    Metadata metadata;
    @Autowired
    ViewNavigationSupport navigationSupport;
    @Autowired
    UrlParamSerializer urlParamSerializer;
    @Autowired
    JdbcTemplate jdbcTemplate;

    InspectorCompany company;
    InspectorBuilding headOffice;
    InspectorBuilding branchOffice;

    @BeforeEach
    void setUp() {
        company = dataManager.save(createEntity(InspectorCompany.class, "Acme"));
        headOffice = dataManager.save(createEntity(InspectorBuilding.class, "Head office"));
        branchOffice = dataManager.save(createEntity(InspectorBuilding.class, "Branch office"));

        InspectorDepartment department = createEntity(InspectorDepartment.class, "Sales");
        department.setDescription("Sales team");
        department.setCompany(company);
        department = dataManager.save(department);

        InspectorEmployee employee = createEntity(InspectorEmployee.class, "John Smith");
        employee.setPosition("Manager");
        employee.setDepartment(department);
        employee.setWorkplace(headOffice);
        dataManager.save(employee);
    }

    @AfterEach
    void cleanup() {
        jdbcTemplate.update("delete from TEST_INSPECTOR_EMPLOYEE");
        jdbcTemplate.update("delete from TEST_INSPECTOR_DEPARTMENT");
        jdbcTemplate.update("delete from TEST_INSPECTOR_COMPANY");
        jdbcTemplate.update("delete from TEST_INSPECTOR_BUILDING");
    }

    @Test
    void testAssociatedEntitySavedInReopenedItemIsShownOnNextReopen() {
        EntityInspectorDetailView companyView = navigateToCompany();
        DataGrid<Object> departmentsDataGrid = findDataGrid(companyView);

        EntityInspectorDetailView departmentView = openSingleItemView(departmentsDataGrid);
        ((InspectorDepartment) departmentView.getEditedEntity()).setDescription("Sales team 2");
        // The instance name, which the employees' reference back to the department loads.
        ((InspectorDepartment) departmentView.getEditedEntity()).setName("Sales 2");
        departmentView.closeWithSave();

        EntityInspectorDetailView reopenedDepartmentView = openSingleItemView(departmentsDataGrid);
        DataGrid<Object> employeesDataGrid = findDataGrid(reopenedDepartmentView);
        EntityInspectorDetailView employeeView = openSingleItemView(employeesDataGrid);
        ((InspectorEmployee) employeeView.getEditedEntity()).setPosition("Director");
        employeeView.closeWithSave();

        InspectorEmployee storedEmployee = dataManager.load(InspectorEmployee.class).all().one();
        assertEquals("Director", storedEmployee.getPosition());
        assertEquals("Director", getSingleItem(employeesDataGrid).getPosition());

        reopenedDepartmentView.closeWithSave();

        EntityInspectorDetailView departmentViewOpenedAgain = openSingleItemView(departmentsDataGrid);
        InspectorEmployee shownEmployee = getSingleItem(findDataGrid(departmentViewOpenedAgain));

        assertEquals("Director", shownEmployee.getPosition());
        assertEquals(storedEmployee.getVersion(), shownEmployee.getVersion());
        assertEquals("Sales team 2",
                ((InspectorDepartment) departmentViewOpenedAgain.getEditedEntity()).getDescription());
        assertEquals("Sales 2", ((InspectorDepartment) departmentViewOpenedAgain.getEditedEntity()).getName());
    }

    @Test
    void testAssociatedEntitySavedInReopenedItemIsNotOverwrittenByOwnerSave() {
        EntityInspectorDetailView companyView = navigateToCompany();
        DataGrid<Object> departmentsDataGrid = findDataGrid(companyView);

        EntityInspectorDetailView departmentView = openSingleItemView(departmentsDataGrid);
        ((InspectorDepartment) departmentView.getEditedEntity()).setDescription("Sales team 2");
        departmentView.closeWithSave();

        EntityInspectorDetailView reopenedDepartmentView = openSingleItemView(departmentsDataGrid);
        EntityInspectorDetailView employeeView = openSingleItemView(findDataGrid(reopenedDepartmentView));
        ((InspectorEmployee) employeeView.getEditedEntity()).setPosition("Director");
        employeeView.closeWithSave();
        reopenedDepartmentView.closeWithSave();

        openSingleItemView(departmentsDataGrid).closeWithSave();
        companyView.save();

        assertEquals("Sales team 2", dataManager.load(InspectorDepartment.class).all().one().getDescription());
        assertEquals("Director", dataManager.load(InspectorEmployee.class).all().one().getPosition());
    }

    @Test
    void testReopenedItemShowsStoredStateOfAssociatedEntity() {
        DataGrid<Object> departmentsDataGrid = findDataGrid(navigateToCompany());

        EntityInspectorDetailView departmentView = openSingleItemView(departmentsDataGrid);
        ((InspectorDepartment) departmentView.getEditedEntity()).setDescription("Sales team 2");
        departmentView.closeWithSave();

        jdbcTemplate.update("update TEST_INSPECTOR_EMPLOYEE set POSITION_ = 'Director', VERSION = VERSION + 1");

        EntityInspectorDetailView reopenedDepartmentView = openSingleItemView(departmentsDataGrid);

        assertEquals("Director", getSingleItem(findDataGrid(reopenedDepartmentView)).getPosition());
        assertEquals("Sales team 2",
                ((InspectorDepartment) reopenedDepartmentView.getEditedEntity()).getDescription());
    }

    @Test
    void testAssociatedEntityChangedInReopenedItemKeepsReferenceSavedByItsEditor() {
        EntityInspectorDetailView companyView = navigateToCompany();
        DataGrid<Object> departmentsDataGrid = findDataGrid(companyView);

        EntityInspectorDetailView departmentView = openSingleItemView(departmentsDataGrid);
        ((InspectorDepartment) departmentView.getEditedEntity()).setDescription("Sales team 2");
        departmentView.closeWithSave();

        EntityInspectorDetailView reopenedDepartmentView = openSingleItemView(departmentsDataGrid);
        EntityInspectorDetailView employeeView = openSingleItemView(findDataGrid(reopenedDepartmentView));
        InspectorEmployee editedEmployee = (InspectorEmployee) employeeView.getEditedEntity();
        editedEmployee.setWorkplace(dataManager.load(InspectorBuilding.class).id(branchOffice.getId()).one());
        employeeView.closeWithSave();
        reopenedDepartmentView.closeWithSave();

        EntityInspectorDetailView departmentViewOpenedAgain = openSingleItemView(departmentsDataGrid);
        InspectorEmployee shownEmployee = getSingleItem(findDataGrid(departmentViewOpenedAgain));

        assertEquals(branchOffice.getId(), shownEmployee.getWorkplace().getId());

        // The in-context instance has the stored version: a stale reference would be written back silently.
        shownEmployee.setName("John Smith 2");
        departmentViewOpenedAgain.closeWithSave();
        companyView.save();

        InspectorEmployee storedEmployee = dataManager.load(InspectorEmployee.class).all()
                .fetchPlan(fetchPlan -> fetchPlan.addFetchPlan("_base").add("workplace"))
                .one();
        assertEquals("John Smith 2", storedEmployee.getName());
        assertEquals(branchOffice.getId(), storedEmployee.getWorkplace().getId());
    }

    <T> T createEntity(Class<T> entityClass, String name) {
        T entity = metadata.create(entityClass);
        EntityValues.setValue(entity, "name", name);
        return entity;
    }

    EntityInspectorDetailView navigateToCompany() {
        String entityName = metadata.getClass(InspectorCompany.class).getName();
        RouteParameters routeParameters = new RouteParameters(ImmutableMap.of(
                EntityInspectorDetailView.ROUTE_PARAM_NAME, urlParamSerializer.serialize(entityName),
                EntityInspectorDetailView.ROUTE_PARAM_ID, urlParamSerializer.serialize(company.getId())
        ));
        navigationSupport.navigate(EntityInspectorDetailView.class, routeParameters);

        return UiTestUtils.getCurrentView();
    }

    EntityInspectorDetailView openSingleItemView(DataGrid<Object> dataGrid) {
        List<Object> items = getItems(dataGrid);
        assertEquals(1, items.size());
        dataGrid.select(items.get(0));
        return executeEditAction(dataGrid);
    }

    EntityInspectorDetailView executeEditAction(DataGrid<Object> dataGrid) {
        EditAction<?> editAction = (EditAction<?>) dataGrid.getAction(EntityInspectorEditAction.ID);
        assertNotNull(editAction, "The edit action is not created in the entity inspector");
        editAction.execute();

        return UiTestUtils.getLastOpenedViewDialog();
    }

    InspectorEmployee getSingleItem(DataGrid<Object> dataGrid) {
        List<Object> items = getItems(dataGrid);
        assertEquals(1, items.size());
        return (InspectorEmployee) items.get(0);
    }

    @SuppressWarnings("unchecked")
    List<Object> getItems(DataGrid<Object> dataGrid) {
        return ((ContainerDataUnit<Object>) dataGrid.getItems()).getContainer().getItems();
    }

    @SuppressWarnings("unchecked")
    DataGrid<Object> findDataGrid(EntityInspectorDetailView view) {
        DataGrid<Object> dataGrid = (DataGrid<Object>) findDataGrid(view.getContent()).orElse(null);
        assertNotNull(dataGrid, "The collection data grid is not created in the entity inspector");
        return dataGrid;
    }

    Optional<Component> findDataGrid(Component component) {
        if (component instanceof DataGrid) {
            return Optional.of(component);
        }
        return component.getChildren()
                .map(this::findDataGrid)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .findFirst();
    }
}
