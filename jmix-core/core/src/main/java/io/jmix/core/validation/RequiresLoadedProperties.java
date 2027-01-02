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

package io.jmix.core.validation;

import io.jmix.core.EntityImportExport;
import jakarta.validation.ConstraintValidator;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Specifies entity attributes that the annotated {@link ConstraintValidator} reads.
 * <p>
 * When entities are saved through the generic REST API or imported using {@link EntityImportExport}, only the attributes
 * that are being imported and the instance names of referenced entities are loaded from the data store. If a validator
 * reads any other attribute, declare it in this annotation, otherwise the validation fails because of an unfetched
 * attribute. References that an update does not contain are loaded lazily and do not need the annotation. For example:
 * <pre>
 * &#64;RequiresLoadedProperties({"customer.grade", "amount"})
 * public class ValidOrderValidator implements ConstraintValidator&lt;ValidOrder, Order&gt; {
 * </pre>
 * The declared attributes are loaded only for constraints of the {@link jakarta.validation.groups.Default} and
 * {@link io.jmix.core.validation.group.RestApiChecks} groups.
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiresLoadedProperties {

    /**
     * Attribute names or paths like {@code customer.grade}, relative to the validated entity. If the constraint is
     * declared on a reference attribute, the paths are relative to the referenced entity.
     */
    String[] value();
}
