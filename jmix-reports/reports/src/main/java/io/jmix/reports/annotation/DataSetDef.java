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

package io.jmix.reports.annotation;

import io.jmix.reports.entity.DataSetType;
import io.jmix.reports.entity.Orientation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Defines a data set as part of the {@link BandDef}.
 * Additional associated logic can be declared by creating a method annotated with {@link DataSetDelegate}.
 * <br/>
 * Model object is {@link io.jmix.reports.entity.DataSet}.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface DataSetDef {

    /**
     * Data set name (optional).
     * <br/>
     * For Crosstab {@link Orientation#CROSS}) bands, its data sets must be named strictly according to convention:
     * <ul>
     *  <li>Column headers - <code>${band_name}_dynamic_header</code></li>
     *  <li>Row headers - <code>${band_name}_master_data</code></li>
     *  <li>Main content - <code>${band_name}</code></li>
     * </ul>
     */
    String name() default "";

    /**
     * Type that determines how band data will be obtained.
     * Note: GROOVY is not supported here, use DELEGATE instead.
     */
    DataSetType type();

    /**
     * Additional parameters for {@link DataSetType#JPQL} type.
     */
    JsonDataSetParameters json() default @JsonDataSetParameters();

    /**
     * Additional parameters for {@link DataSetType#SINGLE} and {@link DataSetType#MULTI} types.
     */
    EntityDataSetDef entity() default @EntityDataSetDef();

    /**
     * Name of the band field used to merge data from multiple datasets inside one band.
     */
    String linkParameterName() default "";

    /**
     * Name of data store, if the SQL or JPQL query needs to be executed in the additional data store.
     */
    String dataStore() default "";

    /**
     * Flag activating Groovy template processing of the query text.
     */
    boolean processTemplate() default false;

    /**
     * Flag executing a {@link DataSetType#JPQL} query through {@code DataManager}, with the permissions of the user
     * running the report applied: entity and attribute permissions, and the row-level JPQL policies of the entity
     * the query selects from. Set it to {@code false} to execute the query through {@code EntityManager} with no
     * permissions applied, which a streaming band requires.
     */
    boolean useDataManager() default true;

    /**
     * Query text for {@link DataSetType#SQL} and {@link DataSetType#JPQL} types.
     */
    String query() default "";
}
