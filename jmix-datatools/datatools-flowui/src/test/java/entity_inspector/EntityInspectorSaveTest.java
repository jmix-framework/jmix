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
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.internal.PendingJavaScriptInvocation;
import com.vaadin.flow.router.RouteParameters;
import io.jmix.core.DataManager;
import io.jmix.core.Id;
import io.jmix.core.Metadata;
import io.jmix.datatoolsflowui.action.EntityInspectorCreateAction;
import io.jmix.datatoolsflowui.action.EntityInspectorEditAction;
import io.jmix.datatoolsflowui.view.entityinspector.EntityInspectorDetailView;
import io.jmix.flowui.component.UiComponentUtils;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.data.ContainerDataUnit;
import io.jmix.flowui.kit.action.Action;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.navigation.UrlParamSerializer;
import io.jmix.flowui.view.navigation.ViewNavigationSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import test_support.EntityInspectorUiTestConfiguration;
import test_support.TestFullAccessUiAuthenticator;
import test_support.entity.InspectorCompositionItem;
import test_support.entity.InspectorCompositionMaster;
import test_support.entity.InspectorDepartment;
import tools.jackson.databind.node.StringNode;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@UiTest(authenticator = TestFullAccessUiAuthenticator.class)
@SpringBootTest(classes = EntityInspectorUiTestConfiguration.class)
public class EntityInspectorSaveTest {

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

    @AfterEach
    void cleanup() {
        jdbcTemplate.update("delete from TEST_INSPECTOR_COMPOSITION_ITEM");
        jdbcTemplate.update("delete from TEST_INSPECTOR_COMPOSITION_MASTER");
        jdbcTemplate.update("delete from TEST_INSPECTOR_DEPARTMENT");
    }

    @Test
    void saveWithoutClosingButton_savesEntityAndKeepsViewOpen() {
        InspectorCompositionMaster master = createMaster();

        EntityInspectorDetailView view = navigateToInspector(master);
        ((InspectorCompositionMaster) view.getEditedEntity()).setName("edited");

        JmixButton saveButton = findSaveWithoutClosingButton(view);
        assertTrue(saveButton.isVisible());
        saveButton.click();

        assertEquals("edited", dataManager.load(Id.of(master)).one().getName());
        assertSame(view, UiTestUtils.getCurrentView());
    }

    @Test
    void saveWithoutClosingButton_newEntity_replacesUrlWithSavedEntityId() {
        EntityInspectorDetailView view =
                navigateToInspector(InspectorCompositionMaster.class, EntityInspectorDetailView.NEW_ENTITY_ID);
        InspectorCompositionMaster master = (InspectorCompositionMaster) view.getEditedEntity();
        master.setName("new");

        findSaveWithoutClosingButton(view).click();
        String route = "datatl/entity-inspector/" + serializedEntityName(InspectorCompositionMaster.class) + "/";
        completeFetchCurrentUrl("http://localhost:8080/" + route + EntityInspectorDetailView.NEW_ENTITY_ID);

        List<String> parameters = pendingClientCallParameters();
        assertTrue(parameters.contains(route + urlParamSerializer.serialize(master.getId())),
                () -> "The URL is not replaced with the saved entity id: " + parameters);
    }

    @Test
    void saveWithoutClosingButton_compositionItemDialog_isHidden() {
        InspectorCompositionMaster master = createMaster();
        InspectorCompositionItem item = metadata.create(InspectorCompositionItem.class);
        item.setName("item");
        item.setMaster(master);
        dataManager.save(item);

        EntityInspectorDetailView itemView = openItemView(findCollectionDataGrid(navigateToInspector(master)));

        assertFalse(findSaveWithoutClosingButton(itemView).isVisible());
    }

    @Test
    void saveWithoutClosingButton_associationItemCreateDialog_isHidden() {
        InspectorDepartment department = metadata.create(InspectorDepartment.class);
        department.setName("department");
        dataManager.save(department);

        DataGrid<Object> employeesDataGrid = findCollectionDataGrid(
                navigateToInspector(InspectorDepartment.class, urlParamSerializer.serialize(department.getId())));
        Action createAction = employeesDataGrid.getAction(EntityInspectorCreateAction.ID);
        assertNotNull(createAction, "The create action is not created in the entity inspector");
        createAction.perform(new Action.Context(employeesDataGrid));
        EntityInspectorDetailView employeeView = UiTestUtils.getLastOpenedViewDialog();

        assertFalse(findSaveWithoutClosingButton(employeeView).isVisible());
    }

    private InspectorCompositionMaster createMaster() {
        InspectorCompositionMaster master = metadata.create(InspectorCompositionMaster.class);
        master.setName("master");
        return dataManager.save(master);
    }

    private EntityInspectorDetailView navigateToInspector(InspectorCompositionMaster master) {
        return navigateToInspector(InspectorCompositionMaster.class, urlParamSerializer.serialize(master.getId()));
    }

    private EntityInspectorDetailView navigateToInspector(Class<?> entityClass, String serializedEntityId) {
        RouteParameters routeParameters = new RouteParameters(ImmutableMap.of(
                EntityInspectorDetailView.ROUTE_PARAM_NAME, serializedEntityName(entityClass),
                EntityInspectorDetailView.ROUTE_PARAM_ID, serializedEntityId
        ));
        navigationSupport.navigate(EntityInspectorDetailView.class, routeParameters);

        return UiTestUtils.getCurrentView();
    }

    private String serializedEntityName(Class<?> entityClass) {
        return urlParamSerializer.serialize(metadata.getClass(entityClass).getName());
    }

    // A UI test has no browser, so the current URL that the view requests to replace it is returned here.
    private static void completeFetchCurrentUrl(String url) {
        List<PendingJavaScriptInvocation> fetchUrlInvocations = UI.getCurrent().getInternals()
                .dumpPendingJavaScriptInvocations().stream()
                .filter(invocation -> invocation.getInvocation().getExpression().contains("window.location.href"))
                .toList();
        assertFalse(fetchUrlInvocations.isEmpty(), "The current URL is not requested");
        fetchUrlInvocations.get(fetchUrlInvocations.size() - 1).complete(StringNode.valueOf(url));
    }

    // The URL is replaced by a client call whose expression depends on the router, so all calls are checked.
    private static List<String> pendingClientCallParameters() {
        return UI.getCurrent().getInternals()
                .dumpPendingJavaScriptInvocations().stream()
                .flatMap(invocation -> invocation.getInvocation().getParameters().stream())
                .map(String::valueOf)
                .toList();
    }

    private EntityInspectorDetailView openItemView(DataGrid<Object> itemsDataGrid) {
        List<Object> items = ((ContainerDataUnit<Object>) itemsDataGrid.getItems()).getContainer().getItems();
        assertEquals(1, items.size());
        itemsDataGrid.select(items.get(0));

        Action editAction = itemsDataGrid.getAction(EntityInspectorEditAction.ID);
        assertNotNull(editAction, "The edit action is not created in the entity inspector");
        editAction.perform(new Action.Context(itemsDataGrid));

        return UiTestUtils.getLastOpenedViewDialog();
    }

    @SuppressWarnings("unchecked")
    private DataGrid<Object> findCollectionDataGrid(EntityInspectorDetailView view) {
        return (DataGrid<Object>) findDataGrid(view.getContent())
                .orElseThrow(() -> new AssertionError("The collection data grid is not created in the entity inspector"));
    }

    private Optional<Component> findDataGrid(Component component) {
        if (component instanceof DataGrid) {
            return Optional.of(component);
        }
        return component.getChildren()
                .map(this::findDataGrid)
                .flatMap(Optional::stream)
                .findFirst();
    }

    private JmixButton findSaveWithoutClosingButton(EntityInspectorDetailView view) {
        return UiComponentUtils.getComponent(view, "detailActions").getChildren()
                .filter(JmixButton.class::isInstance)
                .map(JmixButton.class::cast)
                .filter(button -> button.getAction() != null
                        && "saveWithoutClosingAction".equals(button.getAction().getId()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("The 'Save' button is not found"));
    }
}
