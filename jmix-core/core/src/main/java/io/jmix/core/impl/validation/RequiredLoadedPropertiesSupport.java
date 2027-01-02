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

package io.jmix.core.impl.validation;

import io.jmix.core.DevelopmentException;
import io.jmix.core.EntityImportPlan;
import io.jmix.core.EntityImportPlanProperty;
import io.jmix.core.FetchPlan;
import io.jmix.core.FetchPlanBuilder;
import io.jmix.core.FetchPlanProperty;
import io.jmix.core.FetchPlanRepository;
import io.jmix.core.Metadata;
import io.jmix.core.ReferenceImportBehaviour;
import io.jmix.core.metamodel.model.MetaClass;
import io.jmix.core.metamodel.model.MetaProperty;
import io.jmix.core.metamodel.model.MetaPropertyPath;
import io.jmix.core.metamodel.model.Range;
import io.jmix.core.validation.RequiresLoadedProperties;
import io.jmix.core.validation.group.RestApiChecks;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.Validator;
import jakarta.validation.groups.Default;
import jakarta.validation.metadata.BeanDescriptor;
import jakarta.validation.metadata.ConstraintDescriptor;
import jakarta.validation.metadata.ElementDescriptor;
import jakarta.validation.metadata.PropertyDescriptor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ResolvableType;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.ConcurrentReferenceHashMap;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Collects entity attributes declared by {@link RequiresLoadedProperties} annotations of constraint validators.
 */
@Component("core_RequiredLoadedPropertiesSupport")
public class RequiredLoadedPropertiesSupport {

    @Autowired
    protected Validator validator;
    @Autowired
    protected Metadata metadata;
    @Autowired
    protected FetchPlanRepository fetchPlanRepository;

    protected Map<Class<?>, Declarations> declarationsCache = new ConcurrentReferenceHashMap<>();

    /**
     * Returns attributes required for validation of entities imported by the given plan.
     */
    @NullMarked
    public RequiredLoadedProperties getRequiredProperties(EntityImportPlan importPlan) {
        Set<String> paths = new LinkedHashSet<>();
        collectFromImportPlan(importPlan, "", paths);
        if (paths.isEmpty()) {
            return RequiredLoadedProperties.EMPTY;
        }
        Map<EntityImportPlanProperty, Set<String>> referencePaths = new IdentityHashMap<>();
        Set<String> existingEntityPaths = new LinkedHashSet<>();
        distributePaths(importPlan, paths, "", false, existingEntityPaths, referencePaths);
        return new RequiredLoadedProperties(existingEntityPaths, referencePaths);
    }

    /**
     * Adds the attributes to the fetch plan being built. All references of the paths get their instance names.
     */
    @NullMarked
    public void addToFetchPlan(FetchPlanBuilder fetchPlanBuilder, MetaClass metaClass, Collection<String> paths) {
        for (String path : paths) {
            MetaPropertyPath propertyPath = metaClass.getPropertyPath(path);
            if (propertyPath == null) {
                throw new IllegalArgumentException("Property path '%s' does not exist in %s".formatted(path, metaClass));
            }
            MetaProperty[] metaProperties = propertyPath.getMetaProperties();
            for (int i = 0; i < metaProperties.length; i++) {
                MetaProperty metaProperty = metaProperties[i];
                String currentPath = String.join(".", Arrays.copyOf(propertyPath.getPath(), i + 1));
                boolean last = i == metaProperties.length - 1;
                if (!metaProperty.getRange().isClass()) {
                    fetchPlanBuilder.mergeNestedProperty(currentPath, null);
                } else if (metaProperty.getType() != MetaProperty.Type.EMBEDDED) {
                    fetchPlanBuilder.mergeNestedProperty(currentPath,
                            fetchPlanRepository.getFetchPlan(metaProperty.getRange().asClass(), FetchPlan.INSTANCE_NAME));
                } else if (last) {
                    fetchPlanBuilder.mergeNestedProperty(currentPath,
                            fetchPlanRepository.getFetchPlan(metaProperty.getRange().asClass(), FetchPlan.BASE));
                }
            }
        }
    }

    protected void collectFromImportPlan(EntityImportPlan importPlan, String prefix, Set<String> paths) {
        MetaClass metaClass = metadata.getClass(importPlan.getEntityClass());
        Declarations declarations = getDeclarations(metaClass);
        addPaths(paths, prefix, declarations.entityPaths());

        // Nested plans go first, because they can add paths to the references of this entity.
        for (EntityImportPlanProperty property : importPlan.getProperties()) {
            addPaths(paths, prefix, declarations.getPropertyPaths(property.getName()));
            if (property.getPlan() != null) {
                collectFromImportPlan(property.getPlan(), prefix + property.getName() + ".", paths);
                movePathsToOwner(metaClass.getProperty(property.getName()), prefix, paths);
            }
        }
        for (EntityImportPlanProperty property : importPlan.getProperties()) {
            if (property.getPlan() == null && declarations.cascadedProperties().contains(property.getName())) {
                collectFromReference(metaClass.getProperty(property.getName()).getRange().asClass(),
                        prefix + property.getName() + ".", paths, Collections.emptySet());
            }
        }
    }

    /**
     * The import sets the owner of collection items to the imported instance, so attributes that the items require from
     * their owner must be loaded for that instance.
     */
    protected void movePathsToOwner(MetaProperty metaProperty, String ownerPrefix, Set<String> paths) {
        MetaProperty inverse = metaProperty.getInverse();
        if (inverse == null || metaProperty.getRange().getCardinality() != Range.Cardinality.ONE_TO_MANY) {
            return;
        }
        String inversePrefix = ownerPrefix + metaProperty.getName() + "." + inverse.getName() + ".";
        Set<String> ownerPaths = getNestedPaths(paths, inversePrefix);
        paths.removeIf(path -> path.startsWith(inversePrefix));
        addPaths(paths, ownerPrefix, ownerPaths);
    }

    /**
     * Collects attributes read when validation is cascaded to a referenced entity by {@code @Valid}.
     */
    protected void collectFromReference(MetaClass metaClass, String prefix, Set<String> paths, Set<MetaClass> visited) {
        Declarations declarations = getDeclarations(metaClass);
        if (visited.contains(metaClass)) {
            // A cycle of @Valid references. Stop here, but the validator of this entity still needs its own attributes.
            addPaths(paths, prefix, declarations.entityPaths().stream()
                    .filter(path -> !containsReference(metaClass, path))
                    .collect(Collectors.toSet()));
            return;
        }
        addPaths(paths, prefix, declarations.entityPaths());

        Set<String> loadedProperties = getFirstNames(paths, prefix);
        for (FetchPlanProperty property :
                fetchPlanRepository.getFetchPlan(metaClass, FetchPlan.INSTANCE_NAME).getProperties()) {
            loadedProperties.add(property.getName());
        }

        Set<MetaClass> visitedWithThis = new HashSet<>(visited);
        visitedWithThis.add(metaClass);
        for (String propertyName : loadedProperties) {
            addPaths(paths, prefix, declarations.getPropertyPaths(propertyName));
            if (declarations.cascadedProperties().contains(propertyName)) {
                collectFromReference(metaClass.getProperty(propertyName).getRange().asClass(),
                        prefix + propertyName + ".", paths, visitedWithThis);
            }
        }
    }

    /**
     * Distributes the collected paths between loading of existing entities and loading of references set by the import.
     * <p>
     * References of existing entities that are not in the import plan are skipped: they are loaded lazily when
     * a validator reads them. Loading them in advance would leave partially loaded references in the saved entity.
     *
     * @param paths               paths relative to the entity of the import plan
     * @param prefix              path from the root entity to the entity of the import plan
     * @param retained            whether the entity can be kept by the import without changes
     * @param existingEntityPaths result paths relative to the root entity
     * @param referencePaths      result paths relative to referenced entities
     */
    protected void distributePaths(EntityImportPlan importPlan, Set<String> paths, String prefix, boolean retained,
                                   Set<String> existingEntityPaths,
                                   Map<EntityImportPlanProperty, Set<String>> referencePaths) {
        MetaClass metaClass = metadata.getClass(importPlan.getEntityClass());
        for (String path : paths) {
            if (!containsReference(metaClass, path)) {
                existingEntityPaths.add(prefix + path);
            }
        }
        for (EntityImportPlanProperty property : importPlan.getProperties()) {
            Set<String> propertyPaths = getNestedPaths(paths, property.getName() + ".");
            if (propertyPaths.isEmpty()) {
                continue;
            }
            String propertyPrefix = prefix + property.getName() + ".";
            boolean many = metaClass.getProperty(property.getName()).getRange().getCardinality().isMany();
            if (property.getPlan() != null) {
                distributePaths(property.getPlan(), propertyPaths, propertyPrefix, retained || many,
                        existingEntityPaths, referencePaths);
                continue;
            }
            referencePaths.computeIfAbsent(property, k -> new LinkedHashSet<>()).addAll(propertyPaths);
            boolean alwaysReplaced = !retained && !many
                    && property.getReferenceImportBehaviour() == ReferenceImportBehaviour.ERROR_ON_MISSING;
            if (!alwaysReplaced) {
                addPaths(existingEntityPaths, propertyPrefix, propertyPaths);
            }
        }
    }

    protected boolean containsReference(MetaClass metaClass, String path) {
        MetaPropertyPath propertyPath = metaClass.getPropertyPath(path);
        return propertyPath != null && Arrays.stream(propertyPath.getMetaProperties())
                .anyMatch(metaProperty -> metaProperty.getRange().isClass()
                        && metaProperty.getType() != MetaProperty.Type.EMBEDDED);
    }

    protected Set<String> getNestedPaths(Set<String> paths, String prefix) {
        return paths.stream()
                .filter(path -> path.startsWith(prefix))
                .map(path -> path.substring(prefix.length()))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    protected Set<String> getFirstNames(Set<String> paths, String prefix) {
        return getNestedPaths(paths, prefix).stream()
                .map(path -> path.contains(".") ? path.substring(0, path.indexOf('.')) : path)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    protected void addPaths(Set<String> paths, String prefix, Set<String> pathsToAdd) {
        for (String path : pathsToAdd) {
            paths.add(prefix + path);
        }
    }

    protected Declarations getDeclarations(MetaClass metaClass) {
        return declarationsCache.computeIfAbsent(metaClass.getJavaClass(), javaClass -> createDeclarations(metaClass));
    }

    protected Declarations createDeclarations(MetaClass metaClass) {
        BeanDescriptor beanDescriptor = validator.getConstraintsForClass(metaClass.getJavaClass());
        Set<String> entityPaths = getDeclaredPaths(beanDescriptor, metaClass.getJavaClass(), metaClass);

        Map<String, Set<String>> propertyPaths = new HashMap<>();
        Set<String> cascadedProperties = new HashSet<>();
        for (PropertyDescriptor propertyDescriptor : beanDescriptor.getConstrainedProperties()) {
            MetaProperty metaProperty = metaClass.findProperty(propertyDescriptor.getPropertyName());
            if (metaProperty == null) {
                continue;
            }
            MetaClass propertyMetaClass = metaProperty.getRange().isClass() ? metaProperty.getRange().asClass() : null;
            Set<String> declaredPaths = new LinkedHashSet<>();
            addPaths(declaredPaths, metaProperty.getName() + ".",
                    getDeclaredPaths(propertyDescriptor, metaProperty.getJavaType(), propertyMetaClass));
            if (!declaredPaths.isEmpty()) {
                propertyPaths.put(metaProperty.getName(), declaredPaths);
            }
            if (propertyMetaClass != null && isCascaded(propertyDescriptor)) {
                cascadedProperties.add(metaProperty.getName());
            }
        }
        return new Declarations(entityPaths, propertyPaths, cascadedProperties);
    }

    protected boolean isCascaded(PropertyDescriptor propertyDescriptor) {
        // a collection can be declared both as @Valid List<Foo> and List<@Valid Foo>
        return propertyDescriptor.isCascaded()
                || propertyDescriptor.getConstrainedContainerElementTypes().stream()
                .anyMatch(elementDescriptor -> elementDescriptor.isCascaded());
    }

    protected Set<String> getDeclaredPaths(ElementDescriptor elementDescriptor, Class<?> validatedType,
                                           @Nullable MetaClass metaClass) {
        Set<String> result = new LinkedHashSet<>();
        for (ConstraintDescriptor<?> constraintDescriptor : elementDescriptor.findConstraints()
                .unorderedAndMatchingGroups(Default.class, RestApiChecks.class)
                .getConstraintDescriptors()) {
            collectDeclaredPaths(constraintDescriptor, validatedType, metaClass, result);
        }
        return result;
    }

    protected void collectDeclaredPaths(ConstraintDescriptor<?> constraintDescriptor, Class<?> validatedType,
                                        @Nullable MetaClass metaClass, Set<String> result) {
        for (Class<?> validatorClass : constraintDescriptor.getConstraintValidatorClasses()) {
            RequiresLoadedProperties annotation =
                    AnnotationUtils.findAnnotation(validatorClass, RequiresLoadedProperties.class);
            if (annotation == null || !isApplicable(validatorClass, validatedType)) {
                continue;
            }
            for (String path : annotation.value()) {
                if (metaClass == null || metaClass.getPropertyPath(path) == null) {
                    throw new DevelopmentException("Property path '%s' declared by @%s on %s does not exist in %s"
                            .formatted(path, RequiresLoadedProperties.class.getSimpleName(), validatorClass.getName(),
                                    metaClass == null ? validatedType.getName() : metaClass.getName()));
                }
                result.add(path);
            }
        }
        for (ConstraintDescriptor<?> composingConstraint : constraintDescriptor.getComposingConstraints()) {
            collectDeclaredPaths(composingConstraint, validatedType, metaClass, result);
        }
    }

    /**
     * A constraint can have several validators for different types.
     */
    protected boolean isApplicable(Class<?> validatorClass, Class<?> validatedType) {
        return ResolvableType.forClass(validatorClass)
                .as(ConstraintValidator.class)
                .getGeneric(1)
                .resolve(Object.class)
                .isAssignableFrom(validatedType);
    }

    /**
     * @param entityPaths        paths declared by class-level constraints
     * @param propertyPaths      paths declared by constraints of a property, by the property name
     * @param cascadedProperties references annotated with {@link jakarta.validation.Valid}
     */
    protected record Declarations(Set<String> entityPaths,
                                  Map<String, Set<String>> propertyPaths,
                                  Set<String> cascadedProperties) {

        Set<String> getPropertyPaths(String propertyName) {
            return propertyPaths.getOrDefault(propertyName, Collections.emptySet());
        }
    }
}
