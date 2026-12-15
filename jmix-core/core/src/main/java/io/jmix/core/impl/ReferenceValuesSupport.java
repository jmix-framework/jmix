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

package io.jmix.core.impl;

import io.jmix.core.Metadata;
import io.jmix.core.MetadataTools;
import io.jmix.core.annotation.Internal;
import io.jmix.core.entity.HasInstanceMetaClass;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.model.MetaClass;
import io.jmix.core.metamodel.model.MetaProperty;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

/**
 * Removes initial values from an instance returned by
 * {@link io.jmix.core.UnconstrainedDataManager#getReference(Class, Object)} and from its copies.
 *
 * @see ReferenceLoadedPropertiesInfo
 */
@Internal
@NullMarked
@Component("core_ReferenceValuesSupport")
public class ReferenceValuesSupport {

    @Autowired
    protected Metadata metadata;

    @Autowired
    protected MetadataTools metadataTools;

    /**
     * Fields to clear, computed once per entity class. A {@link ClassValue} keeps the value with the class, so it
     * does not prevent unloading of classes generated at runtime.
     */
    protected ClassValue<List<Field>> fieldsToClear = new ClassValue<>() {
        @Override
        protected List<Field> computeValue(Class<?> type) {
            return findFieldsToClear(type, metadata.getClass(type));
        }
    };

    /**
     * Sets to null, directly in the fields, the values assigned when the instance was created, so that a later set of
     * any value fires a change event and marks the attribute loaded.
     * <p>
     * Keeps the primary key, {@link JmixGeneratedValue} values ({@code equals()} and {@code hashCode()} can depend on
     * them), embedded instances and element collections (entity code can expect them to be not null).
     */
    public void clearInitialValues(Object entity) {
        // An instance meta-class (KeyValueEntity) can differ between instances of one Java class.
        List<Field> fields = entity instanceof HasInstanceMetaClass instanceMetaClassEntity
                && instanceMetaClassEntity.hasInstanceMetaClass()
                ? findFieldsToClear(entity.getClass(), metadata.getClass(entity))
                : fieldsToClear.get(entity.getClass());
        for (Field field : fields) {
            try {
                if (field.get(entity) != null) {
                    field.set(entity, null);
                }
            } catch (IllegalAccessException e) {
                throw new RuntimeException("Error clearing attribute value of a reference", e);
            }
        }
    }

    protected List<Field> findFieldsToClear(Class<?> entityClass, MetaClass metaClass) {
        String primaryKeyName = metadataTools.getPrimaryKeyName(metaClass);
        List<Field> fields = new ArrayList<>();
        for (MetaProperty property : metaClass.getProperties()) {
            if (property.getName().equals(primaryKeyName)
                    || property.getAnnotations().get(JmixGeneratedValue.class.getName()) != null
                    || property.getType() == MetaProperty.Type.EMBEDDED
                    || metadataTools.isElementCollection(property)) {
                continue;
            }
            Field field = findField(entityClass, property.getName());
            if (field == null
                    || field.getType().isPrimitive()
                    || Modifier.isStatic(field.getModifiers())
                    || Modifier.isFinal(field.getModifiers())) {
                continue;
            }
            field.setAccessible(true);
            fields.add(field);
        }
        return List.copyOf(fields);
    }

    /**
     * Finds a field declared in the class or its superclasses, without throwing for a class that does not declare it.
     * Interfaces are not searched: their fields are static and final, so they are never cleared.
     */
    @Nullable
    protected Field findField(Class<?> entityClass, String name) {
        for (Class<?> cls = entityClass; cls != null; cls = cls.getSuperclass()) {
            for (Field field : cls.getDeclaredFields()) {
                if (field.getName().equals(name)) {
                    return field;
                }
            }
        }
        return null;
    }
}
