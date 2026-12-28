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

package io.jmix.flowui.facet.urlqueryparameters;

import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.datetimepicker.DateTimePicker;
import com.vaadin.flow.component.slider.DecimalSlider;
import com.vaadin.flow.component.slider.IntegerSlider;
import com.vaadin.flow.component.textfield.BigDecimalField;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.timepicker.TimePicker;
import com.vaadin.flow.data.provider.DataProvider;
import com.vaadin.flow.data.selection.MultiSelect;
import io.jmix.core.MetadataTools;
import io.jmix.core.annotation.Internal;
import io.jmix.core.entity.EntityValues;
import io.jmix.core.metamodel.model.MetaClass;
import io.jmix.core.metamodel.model.Range;
import io.jmix.flowui.component.SupportsDatatype;
import io.jmix.flowui.component.SupportsMetaClass;
import io.jmix.flowui.data.EntityItems;
import io.jmix.flowui.data.EntityValueSource;
import io.jmix.flowui.data.SupportsDataProvider;
import io.jmix.flowui.data.SupportsValueSource;
import io.jmix.flowui.data.items.EnumDataProvider;
import io.jmix.flowui.data.items.InMemoryDataProviderWrapper;
import io.jmix.flowui.kit.component.checkbox.JmixSwitch;
import io.jmix.flowui.kit.component.twincolumn.JmixTwinColumn;
import io.jmix.flowui.kit.component.valuepicker.MultiValuePicker;
import io.jmix.flowui.view.navigation.UrlParamSerializer;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Optional;

/**
 * Determines the type of the value held by a field and converts such values to URL query parameters and back.
 */
@Internal
@NullMarked
@Component("flowui_FieldUrlQueryParametersSupport")
public class FieldUrlQueryParametersSupport {

    protected final UrlParamSerializer urlParamSerializer;
    protected final FilterUrlQueryParametersSupport filterUrlQueryParametersSupport;
    protected final MetadataTools metadataTools;

    public FieldUrlQueryParametersSupport(UrlParamSerializer urlParamSerializer,
                                          FilterUrlQueryParametersSupport filterUrlQueryParametersSupport,
                                          MetadataTools metadataTools) {
        this.urlParamSerializer = urlParamSerializer;
        this.filterUrlQueryParametersSupport = filterUrlQueryParametersSupport;
        this.metadataTools = metadataTools;
    }

    /**
     * Determines the type of the field value from the data binding, the datatype, the entity type, the items
     * or the component itself, in this order.
     *
     * @param field the field
     * @return the value type or an empty {@link Optional} if it cannot be determined
     */
    public Optional<ValueType> findValueType(HasValue<?, ?> field) {
        return findBoundType(field)
                .or(() -> findDatatype(field))
                .or(() -> findEntityType(field))
                .or(() -> findItemsType(field))
                .or(() -> findComponentType(field));
    }

    /**
     * @param field the field
     * @return whether the field holds a collection of values
     */
    public boolean isCollectionField(HasValue<?, ?> field) {
        return field instanceof MultiSelect
                || field instanceof MultiValuePicker
                || field instanceof JmixTwinColumn;
    }

    /**
     * Converts the value to a URL query parameter.
     *
     * @param value     the value
     * @param valueType the type of the value
     * @return the parameter value, empty for an entity without an id
     */
    public String serialize(Object value, ValueType valueType) {
        if (valueType.metaClass() == null) {
            return urlParamSerializer.serialize(value);
        }

        Object id = EntityValues.getId(value);
        return id != null ? urlParamSerializer.serialize(id) : "";
    }

    /**
     * Converts the URL query parameter to a value.
     *
     * @param parameterValue the parameter value
     * @param valueType      the type of the value
     * @return the value
     * @throws RuntimeException if the parameter cannot be converted to a value of this type
     */
    public Object deserialize(String parameterValue, ValueType valueType) {
        // UrlParamSerializer reads any other text as false
        if (valueType.javaClass() == Boolean.class
                && !"true".equalsIgnoreCase(parameterValue) && !"false".equalsIgnoreCase(parameterValue)) {
            throw new IllegalArgumentException("'%s' is not a boolean value".formatted(parameterValue));
        }

        return valueType.metaClass() != null
                ? filterUrlQueryParametersSupport.loadEntity(valueType.metaClass(), parameterValue)
                : urlParamSerializer.deserialize(valueType.javaClass(), parameterValue);
    }

    protected Optional<ValueType> findBoundType(HasValue<?, ?> field) {
        if (!(field instanceof SupportsValueSource<?> supportsValueSource)
                || !(supportsValueSource.getValueSource() instanceof EntityValueSource<?, ?> valueSource)) {
            return Optional.empty();
        }

        Range range = valueSource.getMetaPropertyPath().getRange();
        if (range.isClass()) {
            return entityType(range.asClass());
        }

        return modelType(range.isEnum()
                ? range.asEnumeration().getJavaClass()
                : range.asDatatype().getJavaClass());
    }

    protected Optional<ValueType> findDatatype(HasValue<?, ?> field) {
        return field instanceof SupportsDatatype<?> supportsDatatype && supportsDatatype.getDatatype() != null
                ? modelType(supportsDatatype.getDatatype().getJavaClass())
                : Optional.empty();
    }

    protected Optional<ValueType> findEntityType(HasValue<?, ?> field) {
        return field instanceof SupportsMetaClass supportsMetaClass && supportsMetaClass.getMetaClass() != null
                ? entityType(supportsMetaClass.getMetaClass())
                : Optional.empty();
    }

    protected Optional<ValueType> findItemsType(HasValue<?, ?> field) {
        if (!(field instanceof SupportsDataProvider<?> supportsDataProvider)) {
            return Optional.empty();
        }

        DataProvider<?, ?> dataProvider = supportsDataProvider.getDataProvider();
        if (dataProvider instanceof InMemoryDataProviderWrapper<?> wrapper) {
            dataProvider = wrapper.getDataProvider();
        }

        if (dataProvider instanceof EnumDataProvider<?> enumDataProvider) {
            return modelType(enumDataProvider.getEnumClass());
        }

        return dataProvider instanceof EntityItems<?> entityItems
                ? entityType(entityItems.getEntityMetaClass())
                : Optional.empty();
    }

    /**
     * A field without a datatype is bound by the value of the component itself. For example, the model value of
     * a date picker is {@link java.util.Date} by default, while the component value is {@link LocalDate}.
     */
    protected Optional<ValueType> findComponentType(HasValue<?, ?> field) {
        Class<?> javaClass = null;

        if (field instanceof TextField || field instanceof TextArea || field instanceof EmailField) {
            javaClass = String.class;
        } else if (field instanceof IntegerField || field instanceof IntegerSlider) {
            javaClass = Integer.class;
        } else if (field instanceof NumberField || field instanceof DecimalSlider) {
            javaClass = Double.class;
        } else if (field instanceof BigDecimalField) {
            javaClass = BigDecimal.class;
        } else if (field instanceof Checkbox || field instanceof JmixSwitch) {
            javaClass = Boolean.class;
        } else if (field instanceof DatePicker) {
            javaClass = LocalDate.class;
        } else if (field instanceof DateTimePicker) {
            javaClass = LocalDateTime.class;
        } else if (field instanceof TimePicker) {
            javaClass = LocalTime.class;
        }

        return Optional.ofNullable(javaClass)
                .map(type -> new ValueType(type, null, true));
    }

    protected Optional<ValueType> modelType(Class<?> javaClass) {
        return Optional.of(new ValueType(javaClass, null, false));
    }

    protected Optional<ValueType> entityType(MetaClass metaClass) {
        // An entity without an id, e.g. a key-value one, cannot be found by the parameter
        return metadataTools.getPrimaryKeyProperty(metaClass) != null
                ? Optional.of(new ValueType(metaClass.getJavaClass(), metaClass, false))
                : Optional.empty();
    }

    /**
     * The type of the value held by a field.
     *
     * @param javaClass    the Java class of the value
     * @param metaClass    the entity type or {@code null} if the value is not an entity
     * @param presentation whether it is the type of the component value rather than of the model one
     */
    public record ValueType(Class<?> javaClass, @Nullable MetaClass metaClass, boolean presentation) {
    }
}
