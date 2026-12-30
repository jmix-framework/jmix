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

import com.google.common.base.Preconditions;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.router.QueryParameters;
import io.jmix.flowui.component.UiComponentUtils;
import io.jmix.flowui.data.EntityValueSource;
import io.jmix.flowui.data.SupportsValueSource;
import io.jmix.flowui.facet.UrlQueryParametersFacet.UrlQueryParametersChangeEvent;
import io.jmix.flowui.facet.urlqueryparameters.FieldUrlQueryParametersSupport.ValueType;
import io.jmix.flowui.model.DataContext;
import io.jmix.flowui.view.View;
import io.jmix.flowui.view.ViewControllerUtils;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationContext;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Binds the value of a field to a URL query parameter.
 * <p>
 * The type of the value is determined from the data binding, the datatype, the entity type, the items or the
 * component itself. If it cannot be determined or the field holds a collection, set both
 * {@link #setSerializer(Function) serializer} and {@link #setDeserializer(Function) deserializer}.
 * <p>
 * A field with a data binding changes only the entity that is in the data container when the view is initialized
 * and is not tracked by {@link DataContext}. So the binder suits an object that holds the view parameters, but not
 * the entity edited in a detail view. Create such an object with {@code Metadata} or {@code DataManager}.
 *
 * @param <V> type of the field value; the model value if the component distinguishes it from the presentation one
 */
@NullMarked
public class FieldUrlQueryParametersBinder<V> extends AbstractUrlQueryParametersBinder implements HasInitialState {

    private static final Logger log = LoggerFactory.getLogger(FieldUrlQueryParametersBinder.class);

    public static final String NAME = "field";

    protected final HasValue<?, ?> field;
    protected final FieldUrlQueryParametersSupport fieldSupport;

    @Nullable
    protected String parameter;
    @Nullable
    protected Function<V, String> serializer;
    @Nullable
    protected Function<String, @Nullable V> deserializer;

    @Nullable
    protected Object initialValue;
    @Nullable
    protected Object initialTypedValue;
    @Nullable
    protected Object initialEntity;
    protected boolean initiallyEmpty = true;
    protected boolean initialStateSaved = false;
    protected boolean initialStateApplying = false;

    public FieldUrlQueryParametersBinder(HasValue<?, ?> field, ApplicationContext applicationContext) {
        Preconditions.checkArgument(field instanceof Component, "The field must be a component");

        this.field = field;
        this.fieldSupport = applicationContext.getBean(FieldUrlQueryParametersSupport.class);

        field.addValueChangeListener(event -> onValueChange());
    }

    @Override
    public void saveInitialState() {
        initialValue = field.getValue();
        initialTypedValue = UiComponentUtils.getValue(field);
        initialEntity = getBoundEntity();
        initiallyEmpty = field.isEmpty();
        initialStateSaved = true;
    }

    @Override
    public boolean isInitialStateSaved() {
        return initialStateSaved;
    }

    @SuppressWarnings("unchecked")
    @Override
    public void applyInitialState() {
        if (isBoundEntityProtected()) {
            return;
        }

        initialStateApplying = true;
        try {
            ((HasValue<?, @Nullable Object>) field).setValue(initialValue);

            // The component can show the value rounded by the format
            if (!Objects.equals(UiComponentUtils.getValue(field), initialTypedValue)) {
                UiComponentUtils.setValue((HasValue<?, @Nullable Object>) field, initialTypedValue);
            }
        } finally {
            initialStateApplying = false;
        }
    }

    @Override
    public void updateState(QueryParameters queryParameters) {
        checkValueType();

        queryParameters.getSingleParameter(getParameter()).ifPresent(this::applyParameterValue);
    }

    protected void applyParameterValue(String parameterValue) {
        if (isBoundEntityProtected()) {
            log.info("Cannot apply URL parameter '{}'. The field is bound to an entity that the view can save",
                    getParameter());
            return;
        }

        if (parameterValue.isEmpty()) {
            field.clear();
            return;
        }

        try {
            V value = deserialize(parameterValue);
            if (value != null) {
                setFieldValue(value);
            } else {
                log.info("Cannot apply URL parameter '{}'. The deserializer returned null", getParameter());
            }
        } catch (Exception e) {
            log.info("Cannot apply URL parameter '{}'. {}", getParameter(), e.toString());
        }
    }

    /**
     * An entity that the view edits must not be changed: the view may save this change to the database later.
     * It is either set to the container after the initialization or, if the binder is registered after that,
     * already tracked by the data context.
     */
    protected boolean isBoundEntityProtected() {
        Object entity = getBoundEntity();
        return initialStateSaved && entity != initialEntity
                || entity != null && isTrackedByDataContext(entity);
    }

    protected boolean isTrackedByDataContext(Object entity) {
        View<?> view = findParent(getComponent(), View.class);
        if (view == null) {
            return false;
        }

        DataContext dataContext = ViewControllerUtils.getViewData(view).getDataContextOrNull();
        return dataContext != null && dataContext.contains(entity);
    }

    @Nullable
    protected Object getBoundEntity() {
        return field instanceof SupportsValueSource<?> supportsValueSource
                && supportsValueSource.getValueSource() instanceof EntityValueSource<?, ?> valueSource
                ? valueSource.getItem()
                : null;
    }

    protected void onValueChange() {
        if (!initialStateSaved) {
            return;
        }

        // The initial state is what the view shows without the parameter
        if (initialStateApplying) {
            fireQueryParametersChanged(new UrlQueryParametersChangeEvent(this, new QueryParameters(
                    Map.of(getParameter(), List.of()))));
            return;
        }

        String parameterValue = serializeFieldValue();

        // If the field is not empty initially, the parameter must say that the field is cleared
        boolean parameterRequired = !initiallyEmpty || !field.isEmpty() && !parameterValue.isEmpty();

        fireQueryParametersChanged(new UrlQueryParametersChangeEvent(this, new QueryParameters(
                Map.of(getParameter(), parameterRequired ? List.of(parameterValue) : List.of()))));
    }

    protected String serializeFieldValue() {
        V value = getFieldValue();
        if (value == null || "".equals(value)) {
            return "";
        }

        return serializer != null
                ? serializer.apply(value)
                : fieldSupport.serialize(value, getValueType());
    }

    @SuppressWarnings("unchecked")
    @Nullable
    protected V deserialize(String parameterValue) {
        return deserializer != null
                ? deserializer.apply(parameterValue)
                : (V) fieldSupport.deserialize(parameterValue, getValueType());
    }

    @SuppressWarnings("unchecked")
    @Nullable
    protected V getFieldValue() {
        return isPresentationValueUsed()
                ? (V) field.getValue()
                : (V) UiComponentUtils.getValue(field);
    }

    @SuppressWarnings("unchecked")
    protected void setFieldValue(V value) {
        if (isPresentationValueUsed()) {
            ((HasValue<?, V>) field).setValue(value);
        } else {
            UiComponentUtils.setValue((HasValue<?, V>) field, value);
        }
    }

    protected boolean isPresentationValueUsed() {
        return serializer == null && getValueType().presentation();
    }

    /**
     * Checks that the binder is able to convert the field value.
     *
     * @throws IllegalStateException if the field cannot be bound with the current settings of the binder
     */
    protected void checkValueType() {
        if (field instanceof PasswordField) {
            throw new IllegalStateException("'%s' is a password field, its value must not get into the URL"
                    .formatted(getFieldId()));
        }

        if ((serializer == null) != (deserializer == null)) {
            throw new IllegalStateException("The binder of the '%s' field must have both serializer and deserializer"
                    .formatted(getFieldId()));
        }

        if (serializer == null) {
            getValueType();
        }
    }

    protected ValueType getValueType() {
        if (fieldSupport.isCollectionField(field)) {
            throw new IllegalStateException(("The '%s' field holds a collection of values. Set both serializer and"
                    + " deserializer of the binder").formatted(getFieldId()));
        }

        return fieldSupport.findValueType(field)
                .orElseThrow(() -> new IllegalStateException(("Cannot determine the value type of the '%s' field."
                        + " Set the datatype of the field or both serializer and deserializer of the binder")
                        .formatted(getFieldId())));
    }

    protected String getFieldId() {
        return UiComponentUtils.getComponentId(getComponent())
                .orElseGet(() -> field.getClass().getSimpleName());
    }

    /**
     * Sets the function that converts a field value to the parameter value. Empty values are not passed to it.
     * Requires {@link #setDeserializer(Function) deserializer}.
     *
     * @param serializer the function to set or {@code null} to convert the value by its type
     */
    public void setSerializer(@Nullable Function<V, String> serializer) {
        this.serializer = serializer;
    }

    /**
     * Sets the function that converts the parameter value to a field value. If it returns {@code null} or throws
     * an exception, the field value is not changed. Requires {@link #setSerializer(Function) serializer}.
     *
     * @param deserializer the function to set or {@code null} to convert the value by its type
     */
    public void setDeserializer(@Nullable Function<String, @Nullable V> deserializer) {
        this.deserializer = deserializer;
    }

    /**
     * Returns the name of the query parameter. If it is not set explicitly, the field id is used.
     * The name is prefixed with the fragment id if the field belongs to a fragment.
     *
     * @return the query parameter name
     * @throws IllegalStateException if neither the parameter name nor the field id is set
     */
    public String getParameter() {
        return getParameterName(parameter);
    }

    /**
     * Sets the name of the query parameter.
     *
     * @param parameter the name to set or {@code null} to use the field id
     */
    public void setParameter(@Nullable String parameter) {
        this.parameter = parameter;
    }

    @Override
    public Component getComponent() {
        return (Component) field;
    }
}
