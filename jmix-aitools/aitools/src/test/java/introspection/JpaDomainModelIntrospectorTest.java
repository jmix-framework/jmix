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

package introspection;

import io.jmix.aitools.dataload.introspection.model.*;
import io.jmix.core.Metadata;
import io.jmix.aitools.dataload.introspection.JpaDomainModelIntrospector;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import test_support.AiToolsTestConfiguration;
import test_support.entity.sales.Order;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = AiToolsTestConfiguration.class)
class JpaDomainModelIntrospectorTest {

    @Autowired
    Metadata metadata;

    @Autowired
    JpaDomainModelIntrospector introspector;

    @Test
    @DisplayName("Introspects entity descriptor and localized entity names")
    void testIntrospectsEntityAndLocalizedNames() {
        EntityDescriptor order = introspector.getEntityDescriptor("aitls_Order");

        assertNotNull(order);
        assertEquals("aitls_Order", order.getName());
        assertTrue(order.getLocalizedNames().contains("Test order"), order.getLocalizedNames().toString());
        assertSame(order, introspector.getEntityDescriptor(metadata.getClass(Order.class)));
    }

    @Test
    @DisplayName("Introspects datatype properties and identifier property")
    void testIntrospectsDatatypePropertiesAndIdProperty() {
        Map<String, EntityPropertyDescriptor> properties = properties("aitls_Order");

        DatatypePropertyDescriptor id = datatype(properties, "id");
        assertEquals("UUID", id.getJavaType());
        assertEquals("datatype", id.getPropertyType());
        assertEquals(Boolean.TRUE, id.getIdentifier());
        assertEquals(Boolean.TRUE, id.getPersistent());
        assertEquals(Boolean.FALSE, id.getMandatory());

        DatatypePropertyDescriptor number = datatype(properties, "number");
        assertEquals("String", number.getJavaType());
        assertEquals("datatype", number.getPropertyType());
        assertNull(number.getIdentifier());
        assertEquals(Boolean.TRUE, number.getPersistent());
        assertEquals(Boolean.TRUE, number.getMandatory());
        assertEquals("Business order number", number.getComment());
        assertTrue(number.getLocalizedNames().contains("Number"), number.getLocalizedNames().toString());

        assertEquals("BigDecimal", datatype(properties, "amount").getJavaType());
        assertEquals("LocalDate", datatype(properties, "orderDate").getJavaType());
        assertEquals("Boolean", datatype(properties, "active").getJavaType());
        assertEquals("Integer", datatype(properties, "version").getJavaType());

        // transientNote is a non-persistent @Transient @JmixProperty: it is not indexed at all.
        assertFalse(properties.containsKey("transientNote"));
    }

    @Test
    @DisplayName("Introspects Jmix enum and plain Java enum properties")
    void testIntrospectsJmixEnumAndPlainJavaEnumProperties() {
        Map<String, EntityPropertyDescriptor> properties = properties("aitls_Order");

        EnumPropertyDescriptor status = enumProperty(properties, "status");
        assertEquals("Status", status.getJavaType());
        assertEquals("enum", status.getPropertyType());
        assertEquals("Status", status.getEnumType().getName());
        assertEquals("O", status.getEnumType().getConstants().get("OPEN").getId());
        assertTrue(status.getEnumType().getConstants().get("OPEN").getLocalizedName().contains("Open"),
                status.getEnumType().getConstants().get("OPEN").getLocalizedName().toString());
        assertEquals("C", status.getEnumType().getConstants().get("CLOSED").getId());
        assertNull(status.getEnumStorageMode());

        EnumPropertyDescriptor plainStatus = enumProperty(properties, "plainStatus");
        assertEquals("TestPlainStatus", plainStatus.getJavaType());
        assertEquals("NEW", plainStatus.getEnumType().getConstants().get("NEW").getId());
        assertEquals("DONE", plainStatus.getEnumType().getConstants().get("DONE").getId());
        assertTrue(plainStatus.getEnumType().getConstants().get("NEW").getLocalizedName().isEmpty());
        assertEquals("string", plainStatus.getEnumStorageMode());

        EnumPropertyDescriptor plainStatusDefault = enumProperty(properties, "plainStatusDefault");
        assertEquals("ordinal", plainStatusDefault.getEnumStorageMode());
        assertEquals(0, plainStatusDefault.getEnumType().getConstants().get("NEW").getId());
        assertEquals(1, plainStatusDefault.getEnumType().getConstants().get("DONE").getId());
    }

    @Test
    @DisplayName("Introspects embedded property and embedded identifier property")
    void testIntrospectsEmbeddedPropertyAndEmbeddedIdProperty() {
        EmbeddedPropertyDescriptor address = embedded(properties("aitls_Order"), "address");
        assertEquals("aitls_Address", address.getJavaType());
        assertEquals("embedded", address.getPropertyType());
        assertTrue(address.getEmbedded());
        assertNull(address.getIdentifier());
        assertEquals(Boolean.TRUE, address.getPersistent());
        assertEquals(Boolean.FALSE, address.getMandatory());

        EmbeddedPropertyDescriptor embeddedId = embedded(properties("aitls_CompositeKeyEntity"), "id");
        assertEquals("aitls_CompositeKey", embeddedId.getJavaType());
        assertEquals("embedded", embeddedId.getPropertyType());
        assertEquals(Boolean.TRUE, embeddedId.getIdentifier());
        assertEquals(Boolean.TRUE, embeddedId.getPersistent());
        assertEquals(Boolean.FALSE, embeddedId.getMandatory());

        DatatypePropertyDescriptor description = datatype(properties("aitls_CompositeKeyEntity"), "description");
        assertEquals("String", description.getJavaType());
        assertNull(description.getIdentifier());
    }

    @Test
    @DisplayName("Introspects entity associations and relation metadata")
    void testIntrospectsAssociations() {
        Map<String, EntityPropertyDescriptor> orderProperties = properties("aitls_Order");
        Map<String, EntityPropertyDescriptor> customerProperties = properties("aitls_Customer");
        Map<String, EntityPropertyDescriptor> tagProperties = properties("aitls_Tag");

        RelationPropertyDescriptor customer = relation(orderProperties, "customer");
        assertEquals("association", customer.getPropertyType());
        assertEquals("aitls_Customer", customer.getJavaType());
        assertEquals("aitls_Customer", customer.getTargetEntityName());
        assertEquals(Boolean.FALSE, customer.getOptionalRelation());
        assertEquals(Boolean.TRUE, customer.getPersistent());
        assertEquals(Boolean.TRUE, customer.getMandatory());
        assertEquals("MANY_TO_ONE", customer.getCardinality());
        assertNull(customer.getMappedBy());

        RelationPropertyDescriptor approval = relation(orderProperties, "approval");
        assertEquals("ONE_TO_ONE", approval.getCardinality());
        assertEquals(Boolean.FALSE, approval.getOptionalRelation());

        RelationPropertyDescriptor shipment = relation(orderProperties, "shipment");
        assertEquals("ONE_TO_ONE", shipment.getCardinality());
        assertNull(shipment.getOptionalRelation());
        assertEquals("order", shipment.getMappedBy());

        RelationPropertyDescriptor orders = relation(customerProperties, "orders");
        assertEquals("ONE_TO_MANY", orders.getCardinality());
        assertEquals("customer", orders.getMappedBy());
        assertNull(orders.getOptionalRelation());

        RelationPropertyDescriptor tags = relation(orderProperties, "tags");
        assertEquals("MANY_TO_MANY", tags.getCardinality());
        assertNull(tags.getMappedBy());

        RelationPropertyDescriptor inverseTags = relation(tagProperties, "orders");
        assertEquals("MANY_TO_MANY", inverseTags.getCardinality());
        assertEquals("tags", inverseTags.getMappedBy());
    }

    @Test
    @DisplayName("Introspects composition relations and their targets")
    void testIntrospectsCompositions() {
        Map<String, EntityPropertyDescriptor> properties = properties("aitls_Order");

        RelationPropertyDescriptor lines = relation(properties, "lines");
        assertEquals("composition", lines.getPropertyType());
        assertEquals("ONE_TO_MANY", lines.getCardinality());
        assertEquals("order", lines.getMappedBy());
        assertEquals("aitls_OrderLine", lines.getTargetEntityName());

        RelationPropertyDescriptor detail = relation(properties, "detail");
        assertEquals("composition", detail.getPropertyType());
        assertEquals("ONE_TO_ONE", detail.getCardinality());
        assertEquals("order", detail.getMappedBy());
        assertEquals("aitls_OrderDetail", detail.getTargetEntityName());
    }

    @Test
    @DisplayName("Collects all metadata classes on initialization")
    void testInitCollectsAllMetadataClasses() {
        assertNotNull(introspector.getEntityDescriptor("aitls_Order"));
        assertNotNull(introspector.getEntityDescriptor("aitls_Customer"));
        assertNotNull(introspector.getEntityDescriptor("aitls_CompositeKeyEntity"));

        long testEntityCount = introspector.getEntityDescriptors().stream()
                .map(EntityDescriptor::getName)
                .filter(name -> name.startsWith("aitls_"))
                .count();
        assertEquals(11, testEntityCount);
    }

    @Test
    @DisplayName("Does not store entity caption fallbacks as localized names")
    void testDoesNotStoreCaptionFallbacksAsLocalizedNames() {
        EntityDescriptor approval = introspector.getEntityDescriptor("aitls_OrderApproval");
        assertNotNull(approval);
        assertTrue(approval.getLocalizedNames().isEmpty());

        DatatypePropertyDescriptor approvedBy = datatype(properties("aitls_OrderApproval"), "approvedBy");
        assertTrue(approvedBy.getLocalizedNames().isEmpty());
    }

    @Test
    @DisplayName("Descriptor toString methods contain all fields")
    void testDescriptorsToStringContainsFields() {
        EntityDescriptor order = introspector.getEntityDescriptor("aitls_Order");
        assertNotNull(order);

        String entityString = order.toString();
        assertTrue(entityString.contains("EntityDescriptor{name='aitls_Order'"));
        assertTrue(entityString.contains("localizedNames=[Test order]"));
        assertTrue(entityString.contains("properties=["));

        String relationString = relation(properties("aitls_Order"), "lines").toString();
        assertTrue(relationString.contains("RelationPropertyDescriptor{name='lines'"));
        assertTrue(relationString.contains("mappedBy='order'"));
        assertTrue(relationString.contains("cardinality='ONE_TO_MANY'"));

        String enumString = enumProperty(properties("aitls_Order"), "status").toString();
        assertTrue(enumString.contains("EnumPropertyDescriptor{name='status'"));
        assertTrue(enumString.contains("enumType=EnumClassDescriptor{name='Status'"));
        assertTrue(enumString.contains("enumStorageMode='null'"));
        assertTrue(enumString.contains("OPEN=EnumValueDescriptor{id=O, name='OPEN', localizedName=[Open]}"));

        String embeddedString = embedded(properties("aitls_Order"), "address").toString();
        assertTrue(embeddedString.contains("EmbeddedPropertyDescriptor{name='address'"));
        assertTrue(embeddedString.contains("embedded=true"));

        String datatypeString = datatype(properties("aitls_Order"), "id").toString();
        assertTrue(datatypeString.contains("persistent=true"));
        assertTrue(datatypeString.contains("mandatory=false"));
    }

    @Test
    @DisplayName("Indexes entity descriptors by name")
    void testIndexesEntitiesByName() {
        assertTrue(introspector.containsEntity("aitls_Order"));
        assertTrue(introspector.containsEntity("aitls_Customer"));
        assertFalse(introspector.containsEntity("aitls_Unknown"));
        assertNotNull(introspector.getEntityDescriptor("aitls_Order"));
    }

    @Test
    @DisplayName("Never indexes @Secret attributes, nor @SystemLevel ones while they are hidden (the default)")
    void testSecretAndSystemLevelExcludedFromIndex() {
        // @Secret is dropped from the index entirely: hidden from discovery and rejected by JPQL validation.
        assertFalse(introspector.containsProperty("aitls_Customer", "secretToken"));
        assertNull(introspector.resolvePropertyPath("aitls_Customer", "secretToken"));

        // @SystemLevel is dropped the same way under the default exclude-system-level-attributes=true.
        assertFalse(introspector.containsProperty("aitls_Customer", "systemNote"));
        assertNull(introspector.resolvePropertyPath("aitls_Customer", "systemNote"));
        // A path through a hidden system-level reference does not resolve either.
        assertNull(introspector.resolvePropertyPath("aitls_Customer", "systemReferrer.name"));
    }

    @Test
    @DisplayName("Secret wins when an attribute is both @Secret and @SystemLevel (as User.password)")
    void testSecretWinsOverSystemLevelWhenBothPresent() {
        // Mirrors the standard-template User.password (both @Secret and @SystemLevel): @Secret drops the
        // attribute from the index whatever exclude-system-level-attributes says — it is neither exposed nor
        // queryable.
        assertFalse(introspector.containsProperty("aitls_Customer", "secretSystemNote"));
        assertNull(introspector.resolvePropertyPath("aitls_Customer", "secretSystemNote"));
    }

    @Test
    @DisplayName("Never indexes non-persistent attributes: cannot appear in JPQL")
    void testNonPersistentAttributeExcludedFromIndex() {
        // transientNote is a @Transient @JmixProperty on aitls_Order: it has no column, so it cannot be
        // used in JPQL. Like @Secret, it is dropped from the index — hidden from discovery and rejected
        // by JPQL validation (resolvePropertyPath returns null).
        assertFalse(introspector.containsProperty("aitls_Order", "transientNote"));
        assertNull(introspector.resolvePropertyPath("aitls_Order", "transientNote"));

        // A persistent sibling on the same entity stays indexed and queryable.
        assertTrue(introspector.containsProperty("aitls_Order", "number"));
        assertNotNull(introspector.resolvePropertyPath("aitls_Order", "number"));
    }

    @Test
    @DisplayName("Indexes property descriptors by entity and property name")
    void testIndexesPropertiesByEntityAndName() {
        assertTrue(introspector.containsProperty("aitls_Order", "number"));
        assertTrue(introspector.containsProperty("aitls_Order", "customer"));
        assertFalse(introspector.containsProperty("aitls_Order", "unknown"));
        assertFalse(introspector.containsProperty("aitls_Unknown", "number"));

        EntityPropertyDescriptor propertyDescriptor = introspector.getPropertyDescriptor("aitls_Order", "number");
        assertNotNull(propertyDescriptor);
        assertEquals("number", propertyDescriptor.getName());
    }

    @Test
    @DisplayName("Returns relation property descriptors")
    void testReturnsRelationPropertyDescriptors() {
        RelationPropertyDescriptor customer = introspector.getRelationPropertyDescriptor("aitls_Order", "customer");
        assertNotNull(customer);
        assertEquals("aitls_Customer", customer.getTargetEntityName());

        assertNull(introspector.getRelationPropertyDescriptor("aitls_Order", "number"));
    }

    @Test
    @DisplayName("Resolves valid property paths through relations")
    void testResolvesValidPropertyPaths() {
        List<EntityPropertyDescriptor> path = introspector.resolvePropertyPath("aitls_Order", "customer.name");
        assertNotNull(path);
        assertEquals(2, path.size());
        assertEquals("customer", path.get(0).getName());
        assertEquals("name", path.get(1).getName());

        List<EntityPropertyDescriptor> nestedPath = introspector.resolvePropertyPath("aitls_Tag", "customers.orders.number");
        assertNotNull(nestedPath);
        assertEquals(3, nestedPath.size());
        assertEquals("customers", nestedPath.get(0).getName());
        assertEquals("orders", nestedPath.get(1).getName());
        assertEquals("number", nestedPath.get(2).getName());
    }

    @Test
    @DisplayName("Resolves property paths into embedded attributes")
    void testResolvesEmbeddedPropertyPaths() {
        List<EntityPropertyDescriptor> path = introspector.resolvePropertyPath("aitls_Order", "address.city");
        assertNotNull(path);
        assertEquals(2, path.size());
        assertEquals("address", path.get(0).getName());
        assertInstanceOf(EmbeddedPropertyDescriptor.class, path.get(0));
        assertEquals("city", path.get(1).getName());

        assertTrue(introspector.containsPropertyPath("aitls_Order", "address.city"));
        assertTrue(introspector.containsPropertyPath("aitls_Order", "address.zip"));
        // An unknown sub-attribute of an embedded property is still rejected.
        assertFalse(introspector.containsPropertyPath("aitls_Order", "address.unknown"));
    }

    @Test
    @DisplayName("Rejects invalid property paths")
    void testRejectsInvalidPropertyPaths() {
        assertNull(introspector.resolvePropertyPath("aitls_Order", "number.value"));
        assertNull(introspector.resolvePropertyPath("aitls_Order", "customer.unknown"));
        assertNull(introspector.resolvePropertyPath("aitls_Unknown", "customer.name"));
        assertNull(introspector.resolvePropertyPath("aitls_Order", ""));

        assertFalse(introspector.containsPropertyPath("aitls_Order", "number.value"));
        assertTrue(introspector.containsPropertyPath("aitls_Order", "customer.name"));
    }

    protected Map<String, EntityPropertyDescriptor> properties(String entityName) {
        EntityDescriptor descriptor = introspector.getEntityDescriptor(entityName);
        assertNotNull(descriptor, entityName);
        return descriptor.getProperties().stream()
                .collect(Collectors.toMap(EntityPropertyDescriptor::getName, Function.identity()));
    }

    protected DatatypePropertyDescriptor datatype(Map<String, EntityPropertyDescriptor> properties, String name) {
        EntityPropertyDescriptor descriptor = properties.get(name);
        assertNotNull(descriptor, name);
        assertInstanceOf(DatatypePropertyDescriptor.class, descriptor);
        return (DatatypePropertyDescriptor) descriptor;
    }

    protected EmbeddedPropertyDescriptor embedded(Map<String, EntityPropertyDescriptor> properties, String name) {
        EntityPropertyDescriptor descriptor = properties.get(name);
        assertNotNull(descriptor, name);
        assertInstanceOf(EmbeddedPropertyDescriptor.class, descriptor);
        return (EmbeddedPropertyDescriptor) descriptor;
    }

    protected EnumPropertyDescriptor enumProperty(Map<String, EntityPropertyDescriptor> properties, String name) {
        EntityPropertyDescriptor descriptor = properties.get(name);
        assertNotNull(descriptor, name);
        assertInstanceOf(EnumPropertyDescriptor.class, descriptor);
        return (EnumPropertyDescriptor) descriptor;
    }

    protected RelationPropertyDescriptor relation(Map<String, EntityPropertyDescriptor> properties, String name) {
        EntityPropertyDescriptor descriptor = properties.get(name);
        assertNotNull(descriptor, name);
        assertInstanceOf(RelationPropertyDescriptor.class, descriptor);
        return (RelationPropertyDescriptor) descriptor;
    }
}
