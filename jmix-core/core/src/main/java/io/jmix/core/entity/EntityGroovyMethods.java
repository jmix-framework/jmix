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

package io.jmix.core.entity;

import groovy.lang.MetaClass;
import groovy.lang.MetaClassImpl;
import groovy.lang.MetaMethod;
import groovy.lang.MetaProperty;
import groovy.lang.MissingPropertyException;
import groovy.lang.ReadOnlyPropertyException;
import io.jmix.core.Entity;
import io.jmix.core.EntityEntryExtraState;
import io.jmix.core.EntityPropertyResolver;
import org.codehaus.groovy.runtime.InvokerHelper;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Groovy extension methods of {@link Entity}, registered by the Groovy extension module descriptor of jmix-core.
 * <p>
 * Groovy calls {@code get(String)} and {@code set(String, Object)} for a property that the entity class does not
 * have as a Java property, a field or a Groovy pseudo-property. They delegate to the {@link EntityPropertyResolver}
 * among the extra states of the entity that supports the property, and else to the {@code propertyMissing} of the
 * entity class.
 */
@NullMarked
public final class EntityGroovyMethods {

    private EntityGroovyMethods() {
    }

    /**
     * Returns whether Groovy has registered these methods. Groovy loads extension modules through the class loader
     * that loaded Groovy, so they are missing when jmix-core is loaded by another class loader.
     *
     * @return {@code true} if Groovy calls these methods for entities
     */
    public static boolean isRegistered() {
        MetaMethod method = InvokerHelper.getMetaClass(KeyValueEntity.class).pickMethod("get", new Class[]{String.class});
        return method != null && method.getDeclaringClass().getTheClass() == Entity.class;
    }

    /**
     * Returns a property the entity class does not declare, as Groovy reads {@code entity.name}.
     *
     * @param self entity
     * @param name property name
     * @return property value
     * @throws MissingPropertyException if no resolver of the entity supports the property and the entity class does
     *                                  not handle it with {@code propertyMissing}
     */
    @Nullable
    public static Object get(Entity self, String name) {
        EntityPropertyResolver resolver = findResolver(self, name);
        if (resolver == null) {
            return invokeMissingProperty(self, name, null, true);
        }
        return resolver.readProperty(name);
    }

    /**
     * Sets a property the entity class does not declare, as Groovy assigns {@code entity.name = value}.
     *
     * @param self  entity
     * @param name  property name
     * @param value new value
     * @throws MissingPropertyException  if no resolver of the entity supports the property and the entity class does
     *                                   not handle it with {@code propertyMissing}
     * @throws ReadOnlyPropertyException if the property is a read-only property of the entity class
     */
    public static void set(Entity self, String name, @Nullable Object value) {
        // Groovy also comes here for a property of the class that has no setter.
        MetaProperty property = InvokerHelper.getMetaClass(self).getMetaProperty(name);
        if (property != null) {
            throw new ReadOnlyPropertyException(name, self.getClass());
        }
        EntityPropertyResolver resolver = findResolver(self, name);
        if (resolver == null) {
            invokeMissingProperty(self, name, value, false);
            return;
        }
        resolver.writeProperty(name, value);
    }

    /**
     * Hands a property that no resolver supports to the {@code propertyMissing} of the entity class, which Groovy
     * calls only after these methods.
     */
    @Nullable
    private static Object invokeMissingProperty(Entity entity, String name, @Nullable Object value,
                                                boolean isGetter) {
        MetaClass metaClass = InvokerHelper.getMetaClass(entity);
        if (metaClass instanceof MetaClassImpl metaClassImpl) {
            return metaClassImpl.invokeMissingProperty(entity, name, value, isGetter);
        }
        throw new MissingPropertyException(name, entity.getClass());
    }

    @Nullable
    private static EntityPropertyResolver findResolver(Entity entity, String name) {
        for (EntityEntryExtraState extraState : entity.__getEntityEntry().getAllExtraState()) {
            if (extraState instanceof EntityPropertyResolver resolver && resolver.supportsProperty(name)) {
                return resolver;
            }
        }
        return null;
    }
}
