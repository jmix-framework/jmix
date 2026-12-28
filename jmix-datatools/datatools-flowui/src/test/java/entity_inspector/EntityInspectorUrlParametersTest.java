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

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.internal.PendingJavaScriptInvocation;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.QueryParameters;
import io.jmix.core.DataManager;
import io.jmix.core.Metadata;
import io.jmix.core.event.EntityLoadingEvent;
import io.jmix.core.metamodel.model.MetaClass;
import io.jmix.datatoolsflowui.view.entityinspector.EntityInspectorListView;
import io.jmix.datatoolsflowui.view.entityinspector.ShowMode;
import io.jmix.flowui.DialogWindows;
import io.jmix.flowui.component.UiComponentUtils;
import io.jmix.flowui.component.combobox.JmixComboBox;
import io.jmix.flowui.component.genericfilter.GenericFilter;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.component.pagination.SimplePagination;
import io.jmix.flowui.component.propertyfilter.PropertyFilter;
import io.jmix.flowui.data.pagination.PaginationDataLoader;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.DialogWindow;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ApplicationEventMulticaster;
import org.springframework.jdbc.core.JdbcTemplate;
import test_support.EntityInspectorUiTestConfiguration;
import test_support.TestFullAccessUiAuthenticator;
import test_support.entity.InspectorCompositionMaster;
import test_support.entity.InspectorDepartment;
import tools.jackson.databind.node.StringNode;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@UiTest(authenticator = TestFullAccessUiAuthenticator.class)
@SpringBootTest(classes = EntityInspectorUiTestConfiguration.class)
public class EntityInspectorUrlParametersTest {

    static final String ROUTE = "datatl/entity-inspector";
    static final String CONDITION_PARAM = "genericFilter_genericFilterCondition";
    static final String FIRST_RESULT_PARAM = "pagination_firstResult";
    static final String MAX_RESULTS_PARAM = "pagination_maxResults";

    @Autowired
    DataManager dataManager;
    @Autowired
    Metadata metadata;
    @Autowired
    DialogWindows dialogWindows;
    @Autowired
    JdbcTemplate jdbcTemplate;
    @Autowired
    ApplicationEventMulticaster eventMulticaster;

    // There is one instance of this entity, so each load of the list loads it once
    final ApplicationListener<EntityLoadingEvent<InspectorCompositionMaster>> masterLoadingListener =
            new ApplicationListener<>() {
                @Override
                public void onApplicationEvent(EntityLoadingEvent<InspectorCompositionMaster> event) {
                    masterLoads++;
                }
            };
    int masterLoads;

    @BeforeEach
    void setup() {
        createDepartment("Sales");
        createDepartment("Support");

        InspectorCompositionMaster master = metadata.create(InspectorCompositionMaster.class);
        master.setName("master");
        dataManager.save(master);

        eventMulticaster.addApplicationListener(masterLoadingListener);
    }

    @AfterEach
    void cleanup() {
        eventMulticaster.removeApplicationListener(masterLoadingListener);

        jdbcTemplate.update("delete from TEST_INSPECTOR_COMPOSITION_MASTER");
        jdbcTemplate.update("delete from TEST_INSPECTOR_DEPARTMENT");
    }

    @Test
    void opening_entityAndModeParameters_areApplied() {
        EntityInspectorListView view = open(Map.of(
                "entity", nameOf(InspectorDepartment.class),
                "mode", "all"));

        assertEquals(metadata.getClass(InspectorDepartment.class), entityField(view).getValue());
        assertEquals(ShowMode.ALL, modeField(view).getValue());
        assertTrue(find(view, DataGrid.class).isPresent());
    }

    @Test
    void opening_unknownMode_showsWarningAndKeepsDefaultMode() {
        EntityInspectorListView view = open(Map.of("mode", "unknown"));

        assertEquals(ShowMode.NON_REMOVED, modeField(view).getValue());
        assertNotNull(UiTestUtils.getLastOpenedNotification());
    }

    @Test
    void opening_emptyMode_usesDefaultMode() {
        EntityInspectorListView view = open(Map.of(
                "entity", nameOf(InspectorDepartment.class),
                "mode", ""));

        assertEquals(ShowMode.NON_REMOVED, modeField(view).getValue());
        assertTrue(find(view, DataGrid.class).isPresent());
    }

    @Test
    void opening_withoutParameters_keepsUrlWithoutParameters() {
        UI.getCurrent().navigate(EntityInspectorListView.class);

        assertEquals(Map.of(), completeUrlUpdates(QueryParameters.empty()).getParameters());
    }

    @Test
    void opening_filterAndPaginationParameters_areApplied() {
        EntityInspectorListView view = open(Map.of(
                "entity", nameOf(InspectorDepartment.class),
                CONDITION_PARAM, "property:name_contains_S",
                FIRST_RESULT_PARAM, "1",
                MAX_RESULTS_PARAM, "1"));

        assertEquals(List.of("S"), filterValues(view));
        PaginationDataLoader paginationLoader = find(view, SimplePagination.class).orElseThrow().getPaginationLoader();
        assertEquals(1, paginationLoader.getFirstResult());
        assertEquals(1, paginationLoader.getMaxResults());
    }

    @Test
    void opening_entityParameter_loadsDataOnce() {
        open(Map.of("entity", nameOf(InspectorCompositionMaster.class)));

        assertEquals(1, masterLoads);
    }

    @Test
    void reNavigation_anotherEntity_opensItAndLoadsDataOnce() {
        EntityInspectorListView view = open(Map.of("entity", nameOf(InspectorDepartment.class)));

        EntityInspectorListView reopenedView = open(Map.of(
                "entity", nameOf(InspectorCompositionMaster.class),
                "mode", "all",
                CONDITION_PARAM, "property:name_equal_master"));

        assertSame(view, reopenedView);
        assertEquals(metadata.getClass(InspectorCompositionMaster.class), entityField(view).getValue());
        assertEquals(List.of("master"), filterValues(view));
        assertEquals(1, masterLoads);
    }

    @Test
    void reNavigation_withoutParameters_clearsEntityAndMode() {
        EntityInspectorListView view = open(Map.of(
                "entity", nameOf(InspectorDepartment.class),
                "mode", "all"));

        open(Map.of());

        assertTrue(entityField(view).isEmpty());
        assertEquals(ShowMode.NON_REMOVED, modeField(view).getValue());
        assertTrue(find(view, DataGrid.class).isEmpty());
    }

    @Test
    void changingMode_afterReNavigations_loadsDataOnce() {
        Map<String, String> parameters = Map.of("entity", nameOf(InspectorCompositionMaster.class));
        EntityInspectorListView view = open(parameters);
        open(Map.of());
        open(parameters);
        masterLoads = 0;

        modeField(view).setValue(ShowMode.ALL);

        assertEquals(1, masterLoads);
    }

    @Test
    void changingEntityAndMode_updatesUrl() {
        EntityInspectorListView view = open(Map.of());

        entityField(view).setValue(metadata.getClass(InspectorDepartment.class));
        modeField(view).setValue(ShowMode.ALL);

        QueryParameters parameters = completeUrlUpdates(QueryParameters.empty());
        assertEquals(List.of(nameOf(InspectorDepartment.class)), parameters.getParameters("entity"));
        assertEquals(List.of("all"), parameters.getParameters("mode"));
        assertEquals(List.of("0"), parameters.getParameters(FIRST_RESULT_PARAM));

        entityField(view).clear();

        assertEquals(Map.of("mode", List.of("all")), completeUrlUpdates(parameters).getParameters());
    }

    @Test
    void changingEntity_keepsModeAndDropsPreviousFilter() {
        Map<String, String> initialParameters = Map.of(
                "entity", nameOf(InspectorDepartment.class),
                "mode", "all",
                CONDITION_PARAM, "property:name_contains_S");
        EntityInspectorListView view = open(initialParameters);

        entityField(view).setValue(metadata.getClass(InspectorCompositionMaster.class));

        assertEquals(List.of(), filterValues(view));
        QueryParameters parameters = completeUrlUpdates(QueryParameters.simple(initialParameters));
        assertEquals(List.of(nameOf(InspectorCompositionMaster.class)), parameters.getParameters("entity"));
        assertEquals(List.of("all"), parameters.getParameters("mode"));
        assertEquals(List.of(), parameters.getParameters(CONDITION_PARAM));
    }

    @Test
    void clearingEntity_removesItsFilterFromUrl() {
        Map<String, String> initialParameters = Map.of(
                "entity", nameOf(InspectorDepartment.class),
                "mode", "all",
                CONDITION_PARAM, "property:name_contains_S");
        EntityInspectorListView view = open(initialParameters);

        entityField(view).clear();

        assertTrue(find(view, DataGrid.class).isEmpty());
        assertEquals(Map.of("mode", List.of("all")),
                completeUrlUpdates(QueryParameters.simple(initialParameters)).getParameters());
    }

    @Test
    void openingInDialog_entityName_showsEntityAndKeepsUrl() {
        DialogWindow<EntityInspectorListView> dialog = dialogWindows
                .view(UiTestUtils.getCurrentView(), EntityInspectorListView.class)
                .build();
        dialog.getView().setEntityName(nameOf(InspectorCompositionMaster.class));
        dialog.open();

        assertTrue(find(dialog.getView(), DataGrid.class).isPresent());
        assertEquals(1, masterLoads);
        assertEquals(Map.of(), completeUrlUpdates(QueryParameters.empty()).getParameters());
    }

    void createDepartment(String name) {
        InspectorDepartment department = metadata.create(InspectorDepartment.class);
        department.setName(name);
        dataManager.save(department);
    }

    String nameOf(Class<?> entityClass) {
        return metadata.getClass(entityClass).getName();
    }

    EntityInspectorListView open(Map<String, String> parameters) {
        UI.getCurrent().navigate(EntityInspectorListView.class, QueryParameters.simple(parameters));
        EntityInspectorListView view = UiTestUtils.getCurrentView();
        // The browser finishes the navigation: the URL has the parameters the view is opened with
        UI.getCurrent().getInternals().dumpPendingJavaScriptInvocations();
        return view;
    }

    @SuppressWarnings("unchecked")
    JmixComboBox<MetaClass> entityField(EntityInspectorListView view) {
        return (JmixComboBox<MetaClass>) UiComponentUtils.findComponent(view, "entitiesLookup").orElseThrow();
    }

    @SuppressWarnings("unchecked")
    Select<ShowMode> modeField(EntityInspectorListView view) {
        return (Select<ShowMode>) UiComponentUtils.findComponent(view, "showMode").orElseThrow();
    }

    List<?> filterValues(EntityInspectorListView view) {
        return find(view, GenericFilter.class).orElseThrow()
                .getCurrentConfiguration().getRootLogicalFilterComponent().getFilterComponents().stream()
                .map(component -> ((PropertyFilter<?>) component).getValue())
                .toList();
    }

    <T> Optional<T> find(EntityInspectorListView view, Class<T> componentClass) {
        return withDescendants(view.getContent())
                .filter(componentClass::isInstance)
                .map(componentClass::cast)
                .findFirst();
    }

    static Stream<Component> withDescendants(Component component) {
        return Stream.concat(Stream.of(component),
                component.getChildren().flatMap(EntityInspectorUrlParametersTest::withDescendants));
    }

    /**
     * Plays the role of the browser: answers the requests of the current URL and applies the updates of it.
     *
     * @return query parameters of the resulting URL
     */
    static QueryParameters completeUrlUpdates(QueryParameters currentParameters) {
        Location location = new Location(ROUTE, currentParameters);

        List<PendingJavaScriptInvocation> invocations;
        do {
            UI.getCurrent().getInternals().getStateTree().runExecutionsBeforeClientResponse();
            invocations = UI.getCurrent().getInternals().dumpPendingJavaScriptInvocations();
            for (PendingJavaScriptInvocation invocation : invocations) {
                if (invocation.getInvocation().getExpression().contains("window.location.href")) {
                    invocation.complete(StringNode.valueOf(
                            "http://localhost:8080/" + location.getPathWithQueryParameters()));
                }
                for (Object parameter : invocation.getInvocation().getParameters()) {
                    if (parameter instanceof String url && url.startsWith(ROUTE)) {
                        location = new Location(url);
                    }
                }
            }
        } while (!invocations.isEmpty());

        return location.getQueryParameters();
    }
}
