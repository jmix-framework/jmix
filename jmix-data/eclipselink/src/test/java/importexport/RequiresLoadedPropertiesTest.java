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

package importexport;

import io.jmix.core.*;
import io.jmix.core.impl.DataStoreFactory;
import io.jmix.core.validation.EntityValidationException;
import io.jmix.data.DataConfiguration;
import io.jmix.eclipselink.EclipselinkConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;
import test_support.DataTestConfiguration;
import test_support.TestContextInititalizer;
import test_support.TestInMemoryDataStore;
import test_support.entity.required_properties.*;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(
        classes = {CoreConfiguration.class, DataConfiguration.class, EclipselinkConfiguration.class, DataTestConfiguration.class},
        initializers = {TestContextInititalizer.class}
)
public class RequiresLoadedPropertiesTest {

    @Autowired
    EntityImportExport entityImportExport;
    @Autowired
    EntityImportPlans entityImportPlans;
    @Autowired
    EntityStates entityStates;
    @Autowired
    Metadata metadata;
    @Autowired
    DataStoreFactory dataStoreFactory;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    UnconstrainedDataManager dataManager;

    RequiredPropertiesCustomer grandparent;
    RequiredPropertiesCustomer parent;
    RequiredPropertiesCustomer customer;
    RequiredPropertiesProduct product;

    @BeforeEach
    void setUp() {
        grandparent = createCustomer("grandparent", null);
        parent = createCustomer("parent", grandparent);
        customer = createCustomer("customer", parent);

        product = metadata.create(RequiredPropertiesProduct.class);
        product.setName("product");
        product.setCode("product-code");
        product.setInfo("product-info");

        dataManager.save(grandparent, parent, customer, product);
        ValidatorProbe.reset();
    }

    @AfterEach
    void tearDown() {
        ValidatorProbe.reset();
        for (String table : List.of("REQPROP_ORDER_WATCHER_LINK", "REQPROP_ORDER_LINE", "REQPROP_ORDER",
                "REQPROP_PRODUCT", "REQPROP_WRONG_REQUIRED_PROPERTY_ENTITY")) {
            jdbc.update("delete from " + table);
        }
        inMemoryDataStore().clear();
        jdbc.update("update REQPROP_CUSTOMER set PARENT_ID = null");
        jdbc.update("delete from REQPROP_CUSTOMER");
    }

    @Test
    void importEntities_reference_onlyDeclaredPropertiesLoaded() {
        importNewOrder(order -> order.setPayer(ref(customer)), plan -> addReference(plan, "payer"));

        RequiredPropertiesCustomer payer = validatedOrder().getPayer();
        assertLoaded(payer, "name", "comment", "parent");
        assertNotLoaded(payer, "code", "grade");
        assertThat(payer.getComment()).isEqualTo("customer-comment");
        assertLoaded(payer.getParent(), "name");
    }

    @Test
    void importEntities_sameEntityInTwoReferences_eachHasItsDeclaredProperties() {
        importNewOrder(order -> {
            order.setCustomer(ref(customer));
            order.setPayer(ref(customer));
        }, plan -> {
            addReference(plan, "customer");
            addReference(plan, "payer");
        });

        assertLoaded(validatedOrder().getCustomer(), "code");
        assertLoaded(validatedOrder().getPayer(), "comment");
    }

    @Test
    void importEntities_otherValidationGroup_notLoaded() {
        importNewOrder(order -> order.setCustomer(ref(customer)), plan -> addReference(plan, "customer"));

        assertNotLoaded(validatedOrder().getCustomer(), "comment");
    }

    @Test
    void importEntities_manyToManyReference_declaredPropertiesLoaded() {
        importNewOrder(order -> order.setWatchers(List.of(ref(customer), ref(parent))),
                plan -> plan.addManyToManyProperty("watchers",
                        ReferenceImportBehaviour.ERROR_ON_MISSING, CollectionImportPolicy.REMOVE_ABSENT_ITEMS));

        assertThat(validatedOrder().getWatchers())
                .extracting(RequiredPropertiesCustomer::getCode)
                .containsExactlyInAnyOrder("customer-code", "parent-code");
    }

    @Test
    void importEntities_composition_propertiesDeclaredByRootAndByAttributeConstraintLoaded() {
        importNewOrder(order -> {
            RequiredPropertiesOrderLine line = metadata.create(RequiredPropertiesOrderLine.class);
            line.setOrder(order);
            line.setProduct(ref(product));
            order.setLines(List.of(line));
        }, plan -> plan.addOneToManyProperty("lines",
                entityImportPlans.builder(RequiredPropertiesOrderLine.class)
                        .addManyToOneProperty("product", ReferenceImportBehaviour.ERROR_ON_MISSING)
                        .build(),
                CollectionImportPolicy.REMOVE_ABSENT_ITEMS));

        RequiredPropertiesProduct validated = ValidatorProbe.getValidated(RequiredPropertiesProduct.class).get(0);
        assertThat(validated.getCode()).isEqualTo("product-code");
        assertThat(validated.getInfo()).isEqualTo("product-info");
    }

    @Test
    void importEntities_cyclicValidReference_declaredPropertiesOfValidatedEntitiesLoaded() {
        // every customer in the chain is validated and its validator reads what it declares
        ValidatorProbe.setPredicate(object -> {
            if (object instanceof RequiredPropertiesCustomer c) {
                return c.getGrade() != null && c.getAddress().getCity() != null
                        && (c.getParent() == null || c.getParent().getCode() != null);
            }
            return true;
        });

        importNewOrder(order -> order.setCustomer(ref(customer)), plan -> addReference(plan, "customer"));

        assertThat(ValidatorProbe.getValidated(RequiredPropertiesCustomer.class))
                .contains(customer, parent, grandparent);
    }

    @Test
    void importEntities_invalidReference_validationFails() {
        ValidatorProbe.setPredicate(object ->
                !(object instanceof RequiredPropertiesOrder order) || !"customer-comment".equals(order.getPayer().getComment()));

        assertThatThrownBy(() ->
                importNewOrder(order -> order.setPayer(ref(customer)), plan -> addReference(plan, "payer")))
                .isInstanceOf(EntityValidationException.class);
    }

    @Test
    void importEntities_existingEntity_declaredLocalPropertyOutsideImportPlanLoadedForValidationOnly() {
        RequiredPropertiesOrder existing = createExistingOrder();

        RequiredPropertiesOrder source = metadata.create(RequiredPropertiesOrder.class);
        source.setId(existing.getId());
        source.setNumber("2");
        Collection<Object> result = entityImportExport.importEntities(List.of(source),
                entityImportPlans.builder(RequiredPropertiesOrder.class).addLocalProperty("number").build(), true);

        assertLoaded(validatedOrder(), "note");
        assertThat(validatedOrder().getNote()).isEqualTo("existing note");

        assertNotLoaded(result.iterator().next(), "note");
        RequiredPropertiesOrder saved = dataManager.load(Id.of(existing)).one();
        assertThat(saved.getNumber()).isEqualTo("2");
        assertThat(saved.getNote()).isEqualTo("existing note");
    }

    @Test
    void importEntities_existingEntity_referencesOutsideImportPlanStayLazy() {
        // entity event listeners can read any attribute of these references
        RequiredPropertiesOrder existing = createExistingOrder();
        RequiredPropertiesOrder source = metadata.create(RequiredPropertiesOrder.class, existing.getId());
        source.setNumber("2");
        ValidatorProbe.setPredicate(object -> !(object instanceof RequiredPropertiesOrder order)
                || order.getPayer().getComment() != null && order.getPayer().getCode() != null);

        List<LoadContext<?>> loadContexts = recordLoading(() -> entityImportExport.importEntities(List.of(source),
                entityImportPlans.builder(RequiredPropertiesOrder.class).addLocalProperty("number").build(), true));

        assertThat(loadContexts).hasSize(1);
        assertThat(loadContexts.get(0).getFetchPlan().getProperties())
                .extracting(FetchPlanProperty::getName)
                .containsExactlyInAnyOrder("number", "note");
    }

    @Test
    void importEntities_keptCollectionItem_declaredPropertiesOfItsReferenceLoaded() {
        RequiredPropertiesOrder existing = metadata.create(RequiredPropertiesOrder.class);
        existing.setWatchers(List.of(customer, parent));
        dataManager.save(existing);
        ValidatorProbe.reset(); // JPA validates on save too
        List<String> parentComments = new ArrayList<>();
        ValidatorProbe.setPredicate(object -> {
            if (object instanceof RequiredPropertiesOrder order) {
                order.getWatchers().forEach(watcher -> parentComments.add(watcher.getParent().getComment()));
            }
            return true;
        });

        RequiredPropertiesOrder source = metadata.create(RequiredPropertiesOrder.class, existing.getId());
        RequiredPropertiesCustomer watcher = ref(customer);
        watcher.setParent(ref(parent));
        source.setWatchers(List.of(watcher));
        EntityImportPlanBuilder watcherPlan = entityImportPlans.builder(RequiredPropertiesCustomer.class);
        addReference(watcherPlan, "parent");
        entityImportExport.importEntities(List.of(source),
                entityImportPlans.builder(RequiredPropertiesOrder.class)
                        .addManyToManyProperty("watchers", watcherPlan.build(), CollectionImportPolicy.KEEP_ABSENT_ITEMS)
                        .build(),
                true);

        assertThat(parentComments).contains("parent-comment", "grandparent-comment");
    }

    @Test
    void importEntities_dtoReferences_nestedDeclaredPropertiesNotMissedForSameEntity() {
        RequiredPropertiesDto dto = dataManager.save(metadata.create(RequiredPropertiesDto.class));
        RequiredPropertiesDtoOwner owner = metadata.create(RequiredPropertiesDtoOwner.class);
        owner.setFirst(ref(dto));
        owner.setSecond(ref(dto));
        EntityImportPlanBuilder plan = entityImportPlans.builder(RequiredPropertiesDtoOwner.class);
        addReference(plan, "first");
        addReference(plan, "second");

        List<LoadContext<?>> loadContexts = recordLoading(() ->
                entityImportExport.importEntities(List.of(owner), plan.build(), true));

        assertThat(loadContexts).last().satisfies(lc ->
                assertThat(lc.getFetchPlan().getProperty("parent").getFetchPlan().containsProperty("code")).isTrue());
    }

    @Test
    void importEntities_dtoReferenceWithDeclaredLocalProperty_loadedWithNamedBasePlan() {
        // REST data store cannot use an unnamed fetch plan if the remote application does not allow inline fetch plans
        RequiredPropertiesDto dto = dataManager.save(metadata.create(RequiredPropertiesDto.class));
        RequiredPropertiesDtoOwner owner = metadata.create(RequiredPropertiesDtoOwner.class);
        owner.setThird(ref(dto));
        EntityImportPlanBuilder plan = entityImportPlans.builder(RequiredPropertiesDtoOwner.class);
        addReference(plan, "third");

        List<LoadContext<?>> loadContexts = recordLoading(() ->
                entityImportExport.importEntities(List.of(owner), plan.build(), true));

        assertThat(loadContexts).last()
                .satisfies(lc -> assertThat(lc.getFetchPlan().getName()).isEqualTo(FetchPlan.BASE));
    }

    @Test
    void importEntities_newCompositionItemOfExistingEntity_propertiesOfOwnerLoaded() {
        RequiredPropertiesOrder existing = createExistingOrder();

        RequiredPropertiesOrder source = metadata.create(RequiredPropertiesOrder.class, existing.getId());
        RequiredPropertiesOrderLine line = metadata.create(RequiredPropertiesOrderLine.class);
        line.setOrder(source);
        source.setLines(List.of(line));
        entityImportExport.importEntities(List.of(source),
                entityImportPlans.builder(RequiredPropertiesOrder.class)
                        .addOneToManyProperty("lines",
                                entityImportPlans.builder(RequiredPropertiesOrderLine.class).addLocalProperty("name").build(),
                                CollectionImportPolicy.REMOVE_ABSENT_ITEMS)
                        .build(),
                true);

        RequiredPropertiesOrderLine validated = ValidatorProbe.getValidated(RequiredPropertiesOrderLine.class).get(0);
        assertThat(validated.getOrder().getNumber()).isEqualTo("1");
    }

    @Test
    void importEntities_replacedReference_declaredPropertiesOfPreviousEntityNotLoaded() {
        RequiredPropertiesOrder existing = createExistingOrder();
        RequiredPropertiesOrder source = metadata.create(RequiredPropertiesOrder.class, existing.getId());
        source.setPayer(ref(parent));
        EntityImportPlanBuilder plan = entityImportPlans.builder(RequiredPropertiesOrder.class);
        addReference(plan, "payer");

        List<LoadContext<?>> loadContexts = recordLoading(() ->
                entityImportExport.importEntities(List.of(source), plan.build(), true));

        assertThat(loadContexts).hasSize(2);
        assertThat(loadContexts.get(0).getFetchPlan().getProperty("payer").getFetchPlan().containsProperty("comment"))
                .isFalse();
        assertThat(validatedOrder().getPayer().getComment()).isEqualTo("parent-comment");
    }

    @Test
    void importEntities_noDeclarations_referenceLoadedWithNamedInstanceNamePlan() {
        // REST data store sends the name of the fetch plan to the remote application
        RequiredPropertiesProduct entity = metadata.create(RequiredPropertiesProduct.class);
        entity.setSupplier(ref(customer));
        EntityImportPlanBuilder plan = entityImportPlans.builder(RequiredPropertiesProduct.class);
        addReference(plan, "supplier");

        List<LoadContext<?>> loadContexts = recordLoading(() ->
                entityImportExport.importEntities(List.of(entity), plan.build(), true));

        assertThat(loadContexts).last()
                .satisfies(lc -> assertThat(lc.getFetchPlan().getName()).isEqualTo(FetchPlan.INSTANCE_NAME));
    }

    @Test
    void importEntityIntoSaveContext_withoutValidation_declaredPropertiesLoaded() {
        RequiredPropertiesOrder source = metadata.create(RequiredPropertiesOrder.class);
        source.setPayer(ref(customer));
        SaveContext saveContext = new SaveContext();
        EntityImportPlanBuilder plan = entityImportPlans.builder(RequiredPropertiesOrder.class);
        addReference(plan, "payer");

        entityImportExport.importEntityIntoSaveContext(saveContext, source, plan.build(), false);

        RequiredPropertiesOrder order = (RequiredPropertiesOrder) saveContext.getEntitiesToSave().iterator().next();
        assertLoaded(order.getPayer(), "comment");
    }

    @Test
    void importEntities_wrongPath_failsOnlyWhenValidating() {
        WrongRequiredPropertyEntity source = metadata.create(WrongRequiredPropertyEntity.class);
        source.setName("name");
        EntityImportPlan plan = entityImportPlans.builder(WrongRequiredPropertyEntity.class)
                .addLocalProperty("name")
                .build();

        assertThatThrownBy(() -> entityImportExport.importEntities(List.of(source), plan, true))
                .isInstanceOf(DevelopmentException.class)
                .hasMessageContaining("notExisting")
                .hasMessageContaining("WrongRequiredPropertyValidator")
                .hasMessageContaining("reqprop_WrongRequiredPropertyEntity");

        assertThat(entityImportExport.importEntities(List.of(source), plan, false)).hasSize(1);
    }

    private void importNewOrder(Consumer<RequiredPropertiesOrder> orderInitializer,
                                Consumer<EntityImportPlanBuilder> planInitializer) {
        RequiredPropertiesOrder order = metadata.create(RequiredPropertiesOrder.class);
        orderInitializer.accept(order);
        EntityImportPlanBuilder plan = entityImportPlans.builder(RequiredPropertiesOrder.class);
        planInitializer.accept(plan);
        entityImportExport.importEntities(List.of(order), plan.build(), true);
    }

    private RequiredPropertiesOrder createExistingOrder() {
        RequiredPropertiesOrder order = metadata.create(RequiredPropertiesOrder.class);
        order.setNumber("1");
        order.setNote("existing note");
        order.setPayer(customer);
        dataManager.save(order);
        ValidatorProbe.reset(); // JPA validates on save too
        return order;
    }

    /**
     * Returns contexts that the import loads entities with.
     */
    private List<LoadContext<?>> recordLoading(Runnable runnable) {
        List<LoadContext<?>> result = new ArrayList<>();
        UnconstrainedDataManager recorder = (UnconstrainedDataManager) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{UnconstrainedDataManager.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("load") && args[0] instanceof LoadContext<?> loadContext) {
                        result.add(loadContext);
                    }
                    try {
                        return method.invoke(dataManager, args);
                    } catch (InvocationTargetException e) {
                        throw e.getTargetException();
                    }
                });
        Object target = AopTestUtils.getTargetObject(entityImportExport);
        ReflectionTestUtils.setField(target, "dataManager", recorder);
        try {
            runnable.run();
        } finally {
            ReflectionTestUtils.setField(target, "dataManager", dataManager);
        }
        return result;
    }

    private TestInMemoryDataStore inMemoryDataStore() {
        return (TestInMemoryDataStore) dataStoreFactory.get("mem1");
    }

    private void addReference(EntityImportPlanBuilder plan, String property) {
        plan.addManyToOneProperty(property, ReferenceImportBehaviour.ERROR_ON_MISSING);
    }

    private RequiredPropertiesOrder validatedOrder() {
        return ValidatorProbe.getValidated(RequiredPropertiesOrder.class).get(0);
    }

    private RequiredPropertiesCustomer createCustomer(String name, RequiredPropertiesCustomer parent) {
        RequiredPropertiesCustomer result = metadata.create(RequiredPropertiesCustomer.class);
        result.setName(name);
        result.setCode(name + "-code");
        result.setGrade(name + "-grade");
        result.setComment(name + "-comment");
        result.setParent(parent);
        RequiredPropertiesAddress address = metadata.create(RequiredPropertiesAddress.class);
        address.setCity(name + "-city");
        result.setAddress(address);
        return result;
    }

    @SuppressWarnings("unchecked")
    private <T> T ref(T entity) {
        return (T) metadata.create(entity.getClass(), Id.of(entity).getValue());
    }

    private void assertLoaded(Object entity, String... properties) {
        for (String property : properties) {
            assertThat(entityStates.isLoaded(entity, property)).as(property).isTrue();
        }
    }

    private void assertNotLoaded(Object entity, String... properties) {
        for (String property : properties) {
            assertThat(entityStates.isLoaded(entity, property)).as(property).isFalse();
        }
    }
}
