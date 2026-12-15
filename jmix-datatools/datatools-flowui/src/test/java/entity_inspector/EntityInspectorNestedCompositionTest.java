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
import io.jmix.datatoolsflowui.action.EntityInspectorCreateAction;
import io.jmix.datatoolsflowui.action.EntityInspectorEditAction;
import io.jmix.datatoolsflowui.view.entityinspector.EntityInspectorDetailView;
import io.jmix.flowui.action.list.CreateAction;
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
import test_support.entity.InspectorDesk;
import test_support.entity.InspectorFloor;
import test_support.entity.InspectorRoom;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Composition items that have composition collections of their own: Building > Floor > Room > Desk.
 */
@UiTest(authenticator = TestFullAccessUiAuthenticator.class)
@SpringBootTest(classes = EntityInspectorUiTestConfiguration.class)
public class EntityInspectorNestedCompositionTest {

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

    InspectorBuilding building;

    @BeforeEach
    void setUp() {
        building = dataManager.save(createEntity(InspectorBuilding.class, "Building 1"));

        InspectorFloor floor = createEntity(InspectorFloor.class, "Floor 1");
        floor.setBuilding(building);
        floor = dataManager.save(floor);

        InspectorRoom room = createEntity(InspectorRoom.class, "Room 1");
        room.setFloor(floor);
        room = dataManager.save(room);

        InspectorDesk desk = createEntity(InspectorDesk.class, "Desk 1");
        desk.setRoom(room);
        dataManager.save(desk);
    }

    @AfterEach
    void cleanup() {
        jdbcTemplate.update("delete from TEST_INSPECTOR_DESK");
        jdbcTemplate.update("delete from TEST_INSPECTOR_ROOM");
        jdbcTemplate.update("delete from TEST_INSPECTOR_FLOOR");
        jdbcTemplate.update("delete from TEST_INSPECTOR_BUILDING");
    }

    @Test
    void testItemWithCollectionKeepsUnsavedValueOnReopen() {
        DataGrid<Object> floorsDataGrid = findDataGrid(navigateToBuilding());

        EntityInspectorDetailView floorView = openSingleItemView(floorsDataGrid);
        ((InspectorFloor) floorView.getEditedEntity()).setName("Floor 2");
        floorView.closeWithSave();

        assertEquals("Floor 2", getSingleItemName(floorsDataGrid));

        EntityInspectorDetailView reopenedFloorView = openSingleItemView(floorsDataGrid);

        assertEquals("Floor 2", ((InspectorFloor) reopenedFloorView.getEditedEntity()).getName());
    }

    @Test
    void testNestedItemEditedInItemDialogIsShownOnItemReopen() {
        DataGrid<Object> floorsDataGrid = findDataGrid(navigateToBuilding());

        EntityInspectorDetailView floorView = openSingleItemView(floorsDataGrid);
        DataGrid<Object> roomsDataGrid = findDataGrid(floorView);
        EntityInspectorDetailView roomView = openSingleItemView(roomsDataGrid);
        ((InspectorRoom) roomView.getEditedEntity()).setName("Room 2");
        roomView.closeWithSave();

        assertEquals("Room 2", getSingleItemName(roomsDataGrid));
        floorView.closeWithSave();

        EntityInspectorDetailView reopenedFloorView = openSingleItemView(floorsDataGrid);

        assertEquals("Room 2", getSingleItemName(findDataGrid(reopenedFloorView)));
    }

    @Test
    void testReopenedItemKeepsUnsavedValueAfterNestedItemIsEdited() {
        DataGrid<Object> floorsDataGrid = findDataGrid(navigateToBuilding());

        // A cleared value, unlike a changed one, is not reported loaded by the setter of a reference.
        EntityInspectorDetailView floorView = openSingleItemView(floorsDataGrid);
        ((InspectorFloor) floorView.getEditedEntity()).setName(null);
        floorView.closeWithSave();

        EntityInspectorDetailView reopenedFloorView = openSingleItemView(floorsDataGrid);
        EntityInspectorDetailView roomView = openSingleItemView(findDataGrid(reopenedFloorView));
        ((InspectorRoom) roomView.getEditedEntity()).setName("Room 2");
        roomView.closeWithSave();

        assertNull(((InspectorFloor) reopenedFloorView.getEditedEntity()).getName());
    }

    @Test
    void testReloadedItemShowsStoredValueOfOwnerUnchangedInParentContext() {
        DataGrid<Object> floorsDataGrid = findDataGrid(navigateToBuilding());

        jdbcTemplate.update("update TEST_INSPECTOR_BUILDING set NAME = 'Building 2'");

        EntityInspectorDetailView floorView = openSingleItemView(floorsDataGrid);

        assertEquals("Building 2", ((InspectorFloor) floorView.getEditedEntity()).getBuilding().getName());
    }

    @Test
    void testReopenedItemConfirmedWithoutChangesKeepsUnsavedValues() {
        EntityInspectorDetailView buildingView = navigateToBuilding();
        DataGrid<Object> floorsDataGrid = findDataGrid(buildingView);

        EntityInspectorDetailView floorView = openSingleItemView(floorsDataGrid);
        ((InspectorFloor) floorView.getEditedEntity()).setName("Floor 2");
        EntityInspectorDetailView roomView = openSingleItemView(findDataGrid(floorView));
        ((InspectorRoom) roomView.getEditedEntity()).setName("Room 2");
        roomView.closeWithSave();
        floorView.closeWithSave();

        openSingleItemView(floorsDataGrid).closeWithSave();

        assertEquals("Floor 2", getSingleItemName(floorsDataGrid));

        buildingView.save();

        assertEquals("Floor 2", dataManager.load(InspectorFloor.class).all().one().getName());
        assertEquals("Room 2", dataManager.load(InspectorRoom.class).all().one().getName());
    }

    @Test
    void testDeepestItemEditedThroughAllLevelsIsShownOnReopenAndSaved() {
        EntityInspectorDetailView buildingView = navigateToBuilding();
        DataGrid<Object> floorsDataGrid = findDataGrid(buildingView);

        EntityInspectorDetailView floorView = openSingleItemView(floorsDataGrid);
        EntityInspectorDetailView roomView = openSingleItemView(findDataGrid(floorView));
        EntityInspectorDetailView deskView = openSingleItemView(findDataGrid(roomView));
        ((InspectorDesk) deskView.getEditedEntity()).setName("Desk 2");
        deskView.closeWithSave();
        roomView.closeWithSave();
        floorView.closeWithSave();

        EntityInspectorDetailView reopenedFloorView = openSingleItemView(floorsDataGrid);
        EntityInspectorDetailView reopenedRoomView = openSingleItemView(findDataGrid(reopenedFloorView));

        assertEquals("Desk 2", getSingleItemName(findDataGrid(reopenedRoomView)));

        reopenedRoomView.closeWithSave();
        reopenedFloorView.closeWithSave();
        buildingView.save();

        assertEquals("Desk 2", dataManager.load(InspectorDesk.class).all().one().getName());
    }

    @Test
    void testNewItemKeepsItsNewNestedItemOnReopen() {
        DataGrid<Object> floorsDataGrid = findDataGrid(navigateToBuilding());

        EntityInspectorDetailView floorView = createItem(floorsDataGrid);
        ((InspectorFloor) floorView.getEditedEntity()).setName("Floor 2");
        EntityInspectorDetailView roomView = createItem(findDataGrid(floorView));
        ((InspectorRoom) roomView.getEditedEntity()).setName("Room 2");
        roomView.closeWithSave();
        floorView.closeWithSave();

        List<Object> floors = getItems(floorsDataGrid);
        assertEquals(2, floors.size());
        floorsDataGrid.select(floors.get(1));
        EntityInspectorDetailView reopenedFloorView = executeEditAction(floorsDataGrid);

        assertEquals("Room 2", getSingleItemName(findDataGrid(reopenedFloorView)));
    }

    <T> T createEntity(Class<T> entityClass, String name) {
        T entity = metadata.create(entityClass);
        EntityValues.setValue(entity, "name", name);
        return entity;
    }

    EntityInspectorDetailView navigateToBuilding() {
        String entityName = metadata.getClass(InspectorBuilding.class).getName();
        RouteParameters routeParameters = new RouteParameters(ImmutableMap.of(
                EntityInspectorDetailView.ROUTE_PARAM_NAME, urlParamSerializer.serialize(entityName),
                EntityInspectorDetailView.ROUTE_PARAM_ID, urlParamSerializer.serialize(building.getId())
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

    EntityInspectorDetailView createItem(DataGrid<Object> dataGrid) {
        CreateAction<?> createAction = (CreateAction<?>) dataGrid.getAction(EntityInspectorCreateAction.ID);
        assertNotNull(createAction, "The create action is not created in the entity inspector");
        createAction.execute();

        return UiTestUtils.getLastOpenedViewDialog();
    }

    String getSingleItemName(DataGrid<Object> dataGrid) {
        List<Object> items = getItems(dataGrid);
        assertEquals(1, items.size());
        return EntityValues.getValue(items.get(0), "name");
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
