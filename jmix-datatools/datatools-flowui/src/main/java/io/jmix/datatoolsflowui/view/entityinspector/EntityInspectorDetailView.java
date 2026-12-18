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

package io.jmix.datatoolsflowui.view.entityinspector;

import com.google.common.base.Strings;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import com.vaadin.flow.router.RouteParameters;
import io.jmix.core.*;
import io.jmix.core.entity.EntitySystemAccess;
import io.jmix.core.entity.EntityValues;
import io.jmix.core.entity.LoadedPropertiesInfo;
import io.jmix.core.metamodel.model.MetaClass;
import io.jmix.core.metamodel.model.MetaProperty;
import io.jmix.data.PersistenceHints;
import io.jmix.datatools.EntityInspectorSupport;
import io.jmix.datatoolsflowui.action.EntityInspectorAddAction;
import io.jmix.datatoolsflowui.action.EntityInspectorCreateAction;
import io.jmix.datatoolsflowui.action.EntityInspectorEditAction;
import io.jmix.datatoolsflowui.view.entityinspector.assistant.InspectorDataGridBuilder;
import io.jmix.datatoolsflowui.view.entityinspector.assistant.InspectorFetchPlanBuilder;
import io.jmix.datatoolsflowui.view.entityinspector.assistant.InspectorFormLayoutBuilder;
import io.jmix.flowui.Actions;
import io.jmix.flowui.UiComponents;
import io.jmix.flowui.accesscontext.UiEntityAttributeContext;
import io.jmix.flowui.accesscontext.UiEntityContext;
import io.jmix.flowui.action.list.*;
import io.jmix.flowui.action.view.DetailSaveAction;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.kit.action.Action;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.model.*;
import io.jmix.flowui.view.*;
import io.jmix.flowui.view.navigation.UrlParamSerializer;
import org.springframework.beans.factory.annotation.Autowired;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static io.jmix.core.metamodel.model.MetaProperty.Type.ASSOCIATION;
import static io.jmix.core.metamodel.model.MetaProperty.Type.COMPOSITION;

@RouteAlias(value = "datatl/entityinspector/:entityName/:entityId", layout = DefaultMainViewParent.class)
@Route(value = "datatl/entity-inspector/:entityName/:entityId", layout = DefaultMainViewParent.class)
@ViewController("datatl_entityInspectorDetailView")
@ViewDescriptor("entity-inspector-detail-view.xml")
@DialogMode(width = "50em", resizable = true)
public class EntityInspectorDetailView extends StandardDetailView<Object> {

    protected static final String BASE_SELECT_QUERY = "select e from %s s join s.%s e where s = :editEntity";
    protected static final String SOFT_DELETABLE_SELECT_QUERY =
            "select e from %s s join s.%s e where s = :editEntity and e.%s is null";
    protected static final String SINGLE_SELECT_QUERY = "select e from %s e where e.%s = '%s'";
    public static final String ROUTE_PARAM_NAME = "entityName";
    public static final String ROUTE_PARAM_ID = "entityId";
    public static final String BUTTONS_PANEL_STYLE_NAME = "buttons-panel";

    @Autowired
    protected Metadata metadata;
    @Autowired
    protected MessageTools messageTools;
    @Autowired
    protected UiComponents uiComponents;
    @Autowired
    protected DataComponents dataComponents;
    @Autowired
    protected AccessManager accessManager;
    @Autowired
    protected MetadataTools metadataTools;
    @Autowired
    protected Actions actions;
    @Autowired
    protected EntityStates entityStates;
    @Autowired
    protected DataManager dataManager;
    @Autowired
    protected UrlParamSerializer urlParamSerializer;
    @Autowired
    protected EntityUpdateDispatcher entityUpdateDispatcher;
    @Autowired
    protected EntityInspectorSupport entityInspectorSupport;

    @ViewComponent
    protected MessageBundle messageBundle;
    @ViewComponent
    protected DetailSaveAction<Object> saveWithoutClosingAction;

    protected Tabs tabs;
    @Nullable
    protected DataContext parentDataContext;
    protected String parentProperty;
    protected DataContext dataContext;
    protected CollectionContainer<Object> parentDataContainer;

    protected HashMap<Tab, Component> tabToContentMap = new HashMap();

    protected Boolean isNew = true;
    // Whether the edited entity is loaded from the data store, see initMainContainer().
    protected boolean entityLoadedFromDataStore;
    protected InstanceContainer container;
    protected String metadataClassName;
    protected String metadataId;
    protected MetaClass metaClass;

    @Subscribe
    public void onInit(InitEvent event) {
        dataContext = dataComponents.createDataContext();
        getViewData().setDataContext(dataContext);
        setReloadSaved(true);
        dataContext.setSaveDelegate(this::saveWithUpdateDispatcher);
    }

    /**
     * Saves the entities through {@link EntityUpdateDispatcher}, so that their {@link SaveDelegate}s are used.
     * An entity saved with its owner by cascade is not returned by the owner's save delegate, so it is loaded again;
     * otherwise the data context would keep it as new.
     */
    protected Set<Object> saveWithUpdateDispatcher(SaveContext saveContext) {
        List<Object> entitiesToSave = new ArrayList<>(saveContext.getEntitiesToSave());
        EntitySet savedEntities = entityUpdateDispatcher.save(dataManager, excludeItemsSavedWithOwner(saveContext));

        Set<Object> result = new HashSet<>(savedEntities);
        for (Object entity : entitiesToSave) {
            if (!savedEntities.contains(entity)) {
                dataManager.load(Id.of(entity))
                        .fetchPlan(saveContext.getFetchPlans().get(entity))
                        .hint(PersistenceHints.SOFT_DELETION, false)
                        .optional()
                        .ifPresent(result::add);
            }
        }
        return result;
    }

    /**
     * Removes from the save context the new composition items of a new owner that have a {@link SaveDelegate}.
     * {@link EntityUpdateDispatcher} would save such an item by its delegate separately, possibly before the owner,
     * which fails on the reference to the new owner. The items are left to the owner's save, which persists them by
     * cascade.
     */
    protected SaveContext excludeItemsSavedWithOwner(SaveContext saveContext) {
        List<Object> itemsSavedWithOwner = saveContext.getEntitiesToSave().stream()
                .filter(entityStates::isNew)
                .flatMap(owner -> getCompositionItems(owner).stream())
                .filter(item -> entityStates.isNew(item)
                        && entityUpdateDispatcher.getSaveService(item.getClass()) != null)
                .toList();
        saveContext.getEntitiesToSave().removeAll(itemsSavedWithOwner);
        return saveContext;
    }

    protected List<Object> getCompositionItems(Object owner) {
        List<Object> items = new ArrayList<>();
        for (MetaProperty metaProperty : metadata.getClass(owner).getProperties()) {
            if (metaProperty.getType() == COMPOSITION && EntityFormLayoutUtils.isMany(metaProperty)) {
                Collection<?> propertyItems = EntityValues.getValue(owner, metaProperty.getName());
                if (propertyItems != null) {
                    items.addAll(propertyItems);
                }
            }
        }
        return items;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        applyEntityMetaClass(event);

        super.beforeEnter(event);
    }

    @Override
    protected void processBeforeEnterInternal(BeforeEnterEvent event) {
        applyEntityMetaClass(event);

        super.processBeforeEnterInternal(event);
    }

    protected void applyEntityMetaClass(BeforeEnterEvent event) {
        event.getRouteParameters().get(ROUTE_PARAM_NAME)
                .ifPresent(this::setMetadataClassName);
    }

    @Subscribe
    public void onBeforeShow(BeforeShowEvent event) {
        createContent();

        // A nested editor, opened from a tab of another inspector view, passes its changes to the opener: a composition
        // item to the parent data context, a new associated item to the opener's container. So "Save" would neither
        // write to the data store nor close the dialog.
        saveWithoutClosingAction.setVisible(parentDataContext == null);
    }

    @Override
    protected void setupEntityToEdit(String serializedEntityId) {
        if (Strings.isNullOrEmpty(metadataId)) {
            metadataId = serializedEntityId;
        }

        if (metadataId.equalsIgnoreCase("new")) {
            createNewItemByMetaClass();
        } else {
            MetaProperty keyProperty = metadataTools.getPrimaryKeyProperty(metaClass);
            if (keyProperty != null) {
                Class<?> idType = keyProperty.getJavaType();
                Object deserializedId = urlParamSerializer.deserialize(idType, metadataId);

                setEntityToEdit(loadEntityById(deserializedId));
            }
        }
    }

    protected Object loadEntityById(Object entityId) {
        if (!entityInspectorSupport.supportsJpqlQuery(metaClass)) {
            // A store that does not accept a JPQL string is loaded by id. A store without soft
            // deletion ignores the hint, so it is passed on both paths.
            return dataManager.load(metaClass.getJavaClass())
                    .id(entityId)
                    .hint(PersistenceHints.SOFT_DELETION, false)
                    .one();
        }

        String queryString = SINGLE_SELECT_QUERY.formatted(
                metaClass.getName(), metadataTools.getPrimaryKeyName(metaClass), entityId
        );
        return dataManager.load(metaClass.getJavaClass())
                .query(queryString)
                .hint(PersistenceHints.SOFT_DELETION, false)
                .one();
    }

    protected void createNewItemByMetaClass() {
        if (metaClass != null) {
            Object item = dataContext.create(metaClass.getJavaClass());
            setEntityToEdit(item);
        }
    }

    @Override
    protected void setupEntityToEdit(Object entityToEdit) {
        container = initMainContainer(entityToEdit);
        isNew = entityStates.isNew(entityToEdit);
    }

    protected InstanceContainer initMainContainer(Object entity) {
        InstanceContainer container = dataComponents.createInstanceContainer(entity.getClass());
        if (!entityStates.isNew(entity)) {
            InstanceLoader<Object> loader = dataComponents.createInstanceLoader();
            loader.setDataContext(dataContext);

            FetchPlan fetchPlan = InspectorFetchPlanBuilder.of(getApplicationContext(), entity.getClass())
                    .withCollections(true)
                    .withEmbedded(true)
                    .withSystemProperties(true)
                    .build();

            loader.setFetchPlan(fetchPlan);
            container.setFetchPlan(fetchPlan);

            Object id = EntityValues.getId(entity);
            if (id != null) {
                loader.setEntityId(id);
            }

            loader.setHint(PersistenceHints.SOFT_DELETION, false);
            loader.setContainer(container);

            entityLoadedFromDataStore = !doNotReloadEditedEntity(container);
            if (entityLoadedFromDataStore) {
                DataContext parentContext = dataContext.getParent();
                if (parentContext != null) {
                    loader.addPostLoadListener(event ->
                            mergeReferencesFromParentContext(event.getLoadedEntity(), parentContext));
                }
                loader.load();
            } else {
                // Reloading would discard the changes the entity has in the parent data context.
                container.setItem(dataContext.merge(entity));
            }
        } else {
            // A new composition child is saved into the parent data context, which takes only the entities
            // tracked by this one.
            container.setItem(dataContext.getParent() != null ? dataContext.merge(entity) : entity);
        }
        return container;
    }

    /**
     * Merges into this view's data context the local attributes of the entities referenced by the loaded entity,
     * such as its composition owner, that are modified in the parent data context chain. The values are taken from
     * the parent data context. Otherwise the references loaded from the data store would show the stored values
     * and overwrite the unsaved ones when this view is saved into the parent context.
     */
    protected void mergeReferencesFromParentContext(Object entity, DataContext parentContext) {
        for (MetaProperty metaProperty : metadata.getClass(entity).getProperties()) {
            if ((metaProperty.getType() == ASSOCIATION || metaProperty.getType() == COMPOSITION)
                    && !EntityFormLayoutUtils.isMany(metaProperty)
                    && entityStates.isLoaded(entity, metaProperty.getName())) {
                Object reference = EntityValues.getValue(entity, metaProperty.getName());
                Object parentReference = reference != null ? parentContext.find(reference) : null;
                if (parentReference != null && isModifiedInContextChain(parentReference, parentContext)) {
                    dataContext.merge(createReferenceWithLocalAttributes(parentReference));
                }
            }
        }
    }

    protected boolean isModifiedInContextChain(Object entity, DataContext context) {
        for (DataContext current = context; current != null; current = current.getParent()) {
            if (current.isModified(entity)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Creates a reference to the given entity that has its loaded local attributes, except read-only ones. A
     * reference passes only the attributes it reports loaded to a merge, so the merge does not reach the entities
     * that the given one references, including the edited entity itself.
     */
    protected Object createReferenceWithLocalAttributes(Object entity) {
        Object reference = dataManager.getReference(Id.of(entity));
        LoadedPropertiesInfo loadedPropertiesInfo =
                EntitySystemAccess.getEntityEntry(reference).getLoadedPropertiesInfo();
        MetaClass metaClass = metadata.getClass(entity);
        MetaProperty primaryKeyProperty = metadataTools.getPrimaryKeyProperty(metaClass);
        for (MetaProperty metaProperty : metaClass.getProperties()) {
            String name = metaProperty.getName();
            if (!metaProperty.getRange().isClass()
                    && !metaProperty.isReadOnly()
                    && metaProperty != primaryKeyProperty
                    && entityStates.isLoaded(entity, name)) {
                EntityValues.setValue(reference, name, EntityValues.getValue(entity, name));
                // The setter reports the attribute loaded only if the value changes, which a null value
                // or a primitive default does not.
                if (loadedPropertiesInfo != null) {
                    loadedPropertiesInfo.registerProperty(name, true);
                }
            }
        }
        return reference;
    }

    @Override
    protected String getRouteParamName() {
        return ROUTE_PARAM_ID;
    }

    @Override
    protected RouteParameters getSavedEntityRouteParameters(Object entityId) {
        return new RouteParameters(Map.of(
                ROUTE_PARAM_NAME, urlParamSerializer.serialize(metaClass.getName()),
                ROUTE_PARAM_ID, urlParamSerializer.serialize(entityId)
        ));
    }

    @Override
    protected InstanceContainer getEditedEntityContainer() {
        return container;
    }

    @Override
    public String getPageTitle() {
        return metaClass != null
                ? messageTools.getEntityCaption(metaClass)
                : messageBundle.getMessage("entityInspectorDetailView.defaultTitle");
    }

    protected void createContent() {
        InstanceContainer selectedContainer = getEditedEntityContainer();
        tabs = uiComponents.create(Tabs.class);

        tabs.addSelectedChangeListener(this::onSelectedTabChange);
        tabs.setVisible(false);
        tabs.setWidthFull();
        getContent().addComponentAsFirst(tabs);

        InspectorFormLayoutBuilder.from(getApplicationContext(), selectedContainer, isNew)
                .withDisabledProperties(parentProperty)
                .withOwnerComponent(getContent())
                .build();

        if (!isNew && entityLoadedFromDataStore) {
            getEditedEntityLoader().load();
        }

        MetaClass metaClass = selectedContainer.getEntityMetaClass();
        Object item = selectedContainer.getItem();

        for (MetaProperty metaProperty : metaClass.getProperties()) {
            switch (metaProperty.getType()) {
                case COMPOSITION:
                case ASSOCIATION:
                    if (EntityFormLayoutUtils.isMany(metaProperty)) {
                        addDataGrid(selectedContainer, metaProperty);
                    }
                    break;
                case EMBEDDED:
                    Object propertyValue = EntityValues.getValue(item, metaProperty.getName());
                    if (propertyValue != null) {
                        propertyValue = dataContext.merge(propertyValue);
                    }
                    InstanceContainer embeddedContainer = dataComponents.createInstanceContainer(
                            metaProperty.getRange().asClass().getJavaClass(),
                            selectedContainer,
                            metaProperty.getName()
                    );
                    embeddedContainer.setItem(propertyValue);
                    FormLayout embeddedForm = InspectorFormLayoutBuilder.from(
                                    getApplicationContext(),
                                    embeddedContainer,
                                    isNew)
                            .build();
                    embeddedForm.setVisible(false);
                    Tab tab = uiComponents.create(Tab.class);
                    tab.setLabel(getPropertyTitle(selectedContainer.getEntityMetaClass(), metaProperty));
                    tabToContentMap.put(tab, embeddedForm);
                    tabs.add(tab);

                    addComponentBeforeDetailActions(embeddedForm);
                    break;
                default:
                    break;
            }
        }

        if (tabs.getTabCount() != 0) {
            tabs.setVisible(true);
        }
    }

    protected void onSelectedTabChange(Tabs.SelectedChangeEvent selectedChangeEvent) {
        if (selectedChangeEvent.getPreviousTab() != null) {
            tabToContentMap.get(selectedChangeEvent.getPreviousTab()).setVisible(false);
        }
        tabToContentMap.get(selectedChangeEvent.getSelectedTab()).setVisible(true);
    }

    /**
     * Creates a dataGrid for the entities in ONE_TO_MANY or MANY_TO_MANY relation with the current one
     */
    protected void addDataGrid(InstanceContainer parent, MetaProperty childMeta) {
        MetaClass meta = childMeta.getRange().asClass();

        UiEntityContext entityContext = new UiEntityContext(meta);
        accessManager.applyRegisteredConstraints(entityContext);


        UiEntityAttributeContext attributeContext =
                new UiEntityAttributeContext(parent.getEntityMetaClass(), childMeta.getName());
        accessManager.applyRegisteredConstraints(attributeContext);

        //don't show empty dataGrid if the user don't have permissions on the attribute or the entity
        if (!attributeContext.canView() ||
                !entityContext.isViewPermitted()) {
            return;
        }

        Tab tab = uiComponents.create(Tab.class);
        CollectionContainer dataGridContainer = createDataGridContainer(parent, childMeta, meta);

        DataGrid<?> entitiesGrid = InspectorDataGridBuilder.from(
                        getApplicationContext(),
                        dataGridContainer)
                .withSystem(true)
                .build();

        HorizontalLayout buttonsPanel = createButtonsPanel(entitiesGrid, childMeta, dataGridContainer);

        VerticalLayout vbox = uiComponents.create(VerticalLayout.class);

        vbox.setSizeFull();
        vbox.setPadding(false);
        vbox.setVisible(false);
        vbox.add(buttonsPanel, entitiesGrid);
        vbox.expand(entitiesGrid);

        tab.setLabel(getPropertyTitle(parent.getEntityMetaClass(), childMeta));
        tabToContentMap.put(tab, vbox);
        tabs.add(tab);

        addComponentBeforeDetailActions(vbox);
    }

    protected CollectionContainer createDataGridContainer(
            InstanceContainer parent,
            MetaProperty childMeta,
            MetaClass meta) {
        CollectionLoader loader = dataComponents.createCollectionLoader();
        CollectionContainer container = dataComponents.createCollectionContainer(
                meta.getJavaClass(),
                parent,
                childMeta.getName());

        loader.setContainer(container);
        loader.setDataContext(dataContext);
        loader.setLoadDelegate(loadContext -> {
            if (!entityInspectorSupport.supportsJpqlQuery(meta)) {
                return readChildrenFromParent(parent, childMeta);
            }
            if (entityLoadedFromDataStore) {
                return loadChildrenByQuery(parent, childMeta, meta);
            }
            List<Object> children = readChildrenFromParent(parent, childMeta);
            return childMeta.getType() == ASSOCIATION
                    ? refreshAssociatedChildren(children, meta)
                    : children;
        });

        loader.load();
        // Loading the children replaces the content of the owner's collection. With the same entities the owner
        // stays clean, and resetting it would drop the collection baseline that its later changes are measured
        // against. The owner is reset only when the loaded children differ, e.g. lack the soft-deleted ones.
        if (dataContext.isModified(parent.getItem())) {
            dataContext.setModified(parent.getItem(), false);
        }
        return container;
    }

    protected List<Object> loadChildrenByQuery(InstanceContainer parent, MetaProperty childMeta, MetaClass meta) {
        String queryString = metadataTools.isSoftDeletable(meta.getJavaClass())
                ? SOFT_DELETABLE_SELECT_QUERY
                : BASE_SELECT_QUERY;

        String query = String.format(queryString,
                childMeta.getDomain().getName(),
                childMeta.getName(),
                metadataTools.findDeletedDateProperty(meta.getJavaClass()));

        Collection<?> loadedChild = dataManager.load(meta.getJavaClass())
                .query(query)
                .parameter("editEntity", parent.getItem())
                .fetchPlan(InspectorFetchPlanBuilder.of(getApplicationContext(), meta.getJavaClass())
                        .build())
                .list();
        return new ArrayList<>(loadedChild);
    }

    /**
     * Reads the children from the edited entity itself: for a store that cannot run the JPQL query above, and for
     * an entity that is not loaded from the data store, that is a new one or one taken with its unsaved changes from
     * the parent data context. For the latter, the query would merge the stored state of the children over their
     * unsaved one, and over the edited entity's own through their references to it. An entity that is loaded has
     * its collections in the fetch plan, so the property already holds exactly this parent's children.
     */
    protected List<Object> readChildrenFromParent(InstanceContainer parent, MetaProperty childMeta) {
        Collection<?> children = EntityValues.getValue(parent.getItem(), childMeta.getName());
        return children == null ? new ArrayList<>() : new ArrayList<>(children);
    }

    /**
     * Brings the stored state of the associated children read from the edited entity's in-context collection. An
     * associated entity is not a part of the edited entity's aggregate: its own editor saves it to the data store,
     * so the parent data context can hold an outdated instance of it. The children that are neither new nor modified
     * in the data context chain are loaded from the data store, and each is returned with its stored state as
     * {@link #createStoredStateReference(Object, Object)} builds it. The collection itself, with its unsaved
     * additions and exclusions, is kept, as is a child that is not loaded, e.g. one deleted meanwhile.
     */
    protected List<Object> refreshAssociatedChildren(List<Object> children, MetaClass meta) {
        List<Object> childIds = children.stream()
                .filter(child -> !entityStates.isNew(child) && !isModifiedInContextChain(child, dataContext))
                .map(EntityValues::getId)
                .filter(Objects::nonNull)
                .toList();
        if (childIds.isEmpty()) {
            return children;
        }

        FetchPlan fetchPlan = InspectorFetchPlanBuilder.of(getApplicationContext(), meta.getJavaClass())
                .withCollections(true)
                .withEmbedded(true)
                .withSystemProperties(true)
                .build();
        Map<Object, Object> loadedById = new HashMap<>();
        for (Object loaded : dataManager.load(meta.getJavaClass())
                .ids(childIds)
                .fetchPlan(fetchPlan)
                .list()) {
            loadedById.put(EntityValues.getId(loaded), loaded);
        }

        List<Object> refreshed = new ArrayList<>(children.size());
        for (Object child : children) {
            Object loaded = loadedById.get(EntityValues.getId(child));
            Object storedState = loaded != null ? createStoredStateReference(child, loaded) : null;
            refreshed.add(storedState != null ? storedState : child);
        }
        return refreshed;
    }

    /**
     * Creates a reference to the given in-context child that has the stored values of all the attributes the child
     * has loaded, version included, or returns {@code null} if the loaded instance lacks some of them: a child with
     * the stored version and an outdated attribute would write that attribute over the stored one, without an
     * optimistic lock error, when it is saved later. An entity referenced by the child that this data context
     * already holds is passed as its in-context instance, which the merge leaves as it is: merging the loaded one
     * would overwrite the unsaved values of the edited entity through the child's reference back to it.
     */
    @Nullable
    protected Object createStoredStateReference(Object child, Object loaded) {
        Object reference = dataManager.getReference(Id.of(loaded));
        LoadedPropertiesInfo loadedPropertiesInfo =
                EntitySystemAccess.getEntityEntry(reference).getLoadedPropertiesInfo();
        MetaClass metaClass = metadata.getClass(loaded);
        MetaProperty primaryKeyProperty = metadataTools.getPrimaryKeyProperty(metaClass);
        for (MetaProperty metaProperty : metaClass.getProperties()) {
            String name = metaProperty.getName();
            if (metaProperty.isReadOnly()
                    || metaProperty == primaryKeyProperty
                    || !entityStates.isLoaded(child, name)) {
                continue;
            }
            if (!entityStates.isLoaded(loaded, name)) {
                return null;
            }
            EntityValues.setValue(reference, name, toContextValue(metaProperty, EntityValues.getValue(loaded, name)));
            // The setter reports the attribute loaded only if the value changes, which a null value
            // or a primitive default does not.
            if (loadedPropertiesInfo != null) {
                loadedPropertiesInfo.registerProperty(name, true);
            }
        }
        return reference;
    }

    /**
     * Replaces the entities in a loaded attribute value with their instances in this data context, if it holds them.
     */
    @Nullable
    protected Object toContextValue(MetaProperty metaProperty, @Nullable Object value) {
        if (value == null
                || (metaProperty.getType() != ASSOCIATION && metaProperty.getType() != COMPOSITION)) {
            return value;
        }
        if (value instanceof Collection<?> collection) {
            Collection<Object> result = value instanceof Set ? new LinkedHashSet<>() : new ArrayList<>();
            for (Object item : collection) {
                result.add(toContextValue(metaProperty, item));
            }
            return result;
        }
        Object inContext = dataContext.find(value);
        return inContext != null ? inContext : value;
    }

    protected String getPropertyTitle(MetaClass metaClass, MetaProperty metaProperty) {
        return messageTools.getPropertyCaption(metaClass, metaProperty.getName());
    }

    protected HorizontalLayout createButtonsPanel(DataGrid<?> dataGrid, MetaProperty metaProperty, CollectionContainer dataGridContainer) {
        HorizontalLayout propertyButtonsPanel = uiComponents.create(HorizontalLayout.class);
        propertyButtonsPanel.setClassName(BUTTONS_PANEL_STYLE_NAME);

        propertyButtonsPanel.add(createButton(dataGrid, metaProperty));
        if (metaProperty.getType() == ASSOCIATION) {
            propertyButtonsPanel.add(addButton(dataGrid, metaProperty));
        }
        propertyButtonsPanel.add(editButton(dataGrid, metaProperty, dataGridContainer));
        propertyButtonsPanel.add(removeButton(dataGrid, metaProperty));
        return propertyButtonsPanel;
    }

    protected JmixButton addButton(DataGrid<?> dataGrid, MetaProperty metaProperty) {
        JmixButton addButton = uiComponents.create(JmixButton.class);
        AddAction addAction = createAddAction(dataGrid, metaProperty);
        addButton.setAction(addAction);
        dataGrid.addAction(addAction);
        return addButton;
    }

    protected AddAction createAddAction(DataGrid<?> dataGrid, MetaProperty metaProperty) {
        EntityInspectorAddAction addAction = actions.create(EntityInspectorAddAction.ID);
        addAction.setTarget(dataGrid);
        addAction.setViewClass(EntityInspectorListView.class);
        addAction.setEntityNameParameter(getMetaPropertyClass(metaProperty).getName());
        return addAction;
    }

    protected JmixButton createButton(DataGrid<?> dataGrid, MetaProperty metaProperty) {
        JmixButton createButton = uiComponents.create(JmixButton.class);
        CreateAction createAction = createCreateAction(dataGrid, metaProperty);
        createButton.setAction(createAction);
        dataGrid.addAction(createAction);
        return createButton;
    }

    protected CreateAction createCreateAction(DataGrid<?> dataGrid, MetaProperty metaProperty) {
        EntityInspectorCreateAction createAction = actions.create(EntityInspectorCreateAction.ID);
        MetaProperty inverseProperty = metaProperty.getInverse();

        createAction.setOpenMode(OpenMode.DIALOG);
        createAction.setTarget(dataGrid);
        createAction.setViewClass(EntityInspectorDetailView.class);
        createAction.setParentDataContext(parentDataContext != null ? parentDataContext : dataContext);

        if (inverseProperty != null) {
            createAction.setParentProperty(inverseProperty.getName());
        }

        MetaClass metaPropertyClass = getMetaPropertyClass(metaProperty);
        createAction.setEntityMetaClass(metaPropertyClass.getName());
        createAction.setEntityId("new");

        createAction.setNewEntitySupplier(() -> {
            Object newItem = metadata.create(metaPropertyClass);
            if (inverseProperty != null) {
                EntityValues.setValue(
                        newItem,
                        inverseProperty.getName(),
                        getEditedEntityContainer().getItem()
                );
            }
            return newItem;
        });

        return createAction;
    }

    protected JmixButton editButton(DataGrid<?> dataGrid,
                                    MetaProperty metaProperty,
                                    CollectionContainer dataGridContainer) {
        JmixButton editButton = uiComponents.create(JmixButton.class);
        EditAction editAction = createEditAction(dataGrid, metaProperty, dataGridContainer);
        editButton.setAction(editAction);
        dataGrid.addAction(editAction);
        return editButton;
    }

    protected EditAction createEditAction(DataGrid<?> dataGrid,
                                          MetaProperty metaProperty,
                                          CollectionContainer dataGridContainer) {
        EntityInspectorEditAction editAction = actions.create(EntityInspectorEditAction.ID);

        editAction.setTarget(dataGrid);
        editAction.setOpenMode(OpenMode.DIALOG);
        editAction.setViewClass(EntityInspectorDetailView.class);
        editAction.setParentDataContainer(dataGridContainer);
        editAction.addEnabledRule(() -> dataGrid.getSelectedItems().size() == 1);
        if (metaProperty.getType() == COMPOSITION) {
            editAction.setParentDataContext(dataContext);
        }

        MetaProperty inverseProperty = metaProperty.getInverse();
        if (inverseProperty != null) {
            editAction.setParentProperty(inverseProperty.getName());
        }

        dataGrid.addSelectionListener(event -> {
            Object selectedItem = dataGrid.getSingleSelectedItem();
            Object id = selectedItem != null ? EntityValues.getId(selectedItem) : null;
            if (id != null) {
                editAction.setEntityId(urlParamSerializer.serialize(id));
            }
        });

        editAction.setEntityMetaClass(getMetaPropertyClass(metaProperty).getName());
        return editAction;
    }

    protected JmixButton removeButton(DataGrid<?> dataGrid, MetaProperty metaProperty) {
        JmixButton removeButton = uiComponents.create(JmixButton.class);
        Action removeAction = createRemoveAction(dataGrid, metaProperty);
        removeButton.setAction(removeAction);
        dataGrid.addAction(removeAction);
        return removeButton;
    }

    /**
     * Creates either Remove or Exclude action depending on property type
     */
    protected SecuredListDataComponentAction createRemoveAction(DataGrid<?> dataGrid, MetaProperty metaProperty) {
        SecuredListDataComponentAction result;
        switch (metaProperty.getType()) {
            case COMPOSITION:
                result = actions.create(RemoveAction.ID);
                result.setTarget(dataGrid);
                break;
            case ASSOCIATION:
                result = actions.create(ExcludeAction.ID);
                result.setTarget(dataGrid);
                break;
            default:
                throw new IllegalArgumentException("property must contain an entity");
        }
        return result;
    }

    protected void addComponentBeforeDetailActions(Component component) {
        Component detailActions = getContent().getComponent("detailActions");
        getContent().addComponentAtIndex(getContent().indexOf(detailActions), component);
    }

    public void setMetadataClassName(String metadataClassName) {
        this.metadataClassName = metadataClassName;
        this.metaClass = metadata.getClass(metadataClassName);
    }

    public void setMetadataId(String metadataId) {
        this.metadataId = metadataId;
    }

    public void setParentDataContext(@Nullable DataContext parentDataContext) {
        this.parentDataContext = parentDataContext;
    }

    public void setParentProperty(String parentProperty) {
        this.parentProperty = parentProperty;
    }

    public void setParentDataContainer(CollectionContainer<Object> dataContainer) {
        this.parentDataContainer = dataContainer;
    }

    private MetaClass getMetaPropertyClass(MetaProperty metaProperty) {
        return metaProperty.getRange().asClass();
    }
}
