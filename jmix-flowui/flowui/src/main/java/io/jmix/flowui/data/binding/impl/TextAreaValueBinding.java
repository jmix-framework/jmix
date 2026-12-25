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

package io.jmix.flowui.data.binding.impl;

import com.vaadin.flow.component.HasValue;
import io.jmix.flowui.UiComponentProperties;
import io.jmix.flowui.component.SupportsTrimming;
import io.jmix.flowui.component.SupportsTypedValue;
import io.jmix.flowui.data.ValueSource;
import io.jmix.flowui.data.binding.ValueBinding;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

/**
 * Implementation of {@link ValueBinding} for text areas. If trimming is enabled for the component,
 * its empty value is written to the {@link ValueSource} as {@code null}.
 *
 * @param <V> the type of the value managed by this binding
 * @see UiComponentProperties#isTextAreaEmptyStringAsNull()
 */
@Component("flowui_TextAreaValueBinding")
@Scope(BeanDefinition.SCOPE_PROTOTYPE)
public class TextAreaValueBinding<V> extends AbstractValueBinding<V> {

    protected UiComponentProperties uiComponentProperties;

    public TextAreaValueBinding(ValueSource<V> valueSource, HasValue<?, V> component) {
        super(valueSource, component);
    }

    @Autowired
    public void setUiComponentProperties(UiComponentProperties uiComponentProperties) {
        this.uiComponentProperties = uiComponentProperties;
    }

    @Nullable
    @Override
    protected V getComponentValue() {
        return component instanceof SupportsTypedValue
                ? ((SupportsTypedValue<?, ?, V, ?>) component).getTypedValue()
                : component.getValue();
    }

    @Override
    protected void setComponentValue(@Nullable V value) {
        if (component instanceof SupportsTypedValue) {
            ((SupportsTypedValue<?, ?, V, ?>) component).setTypedValue(value);
        } else {
            component.setValue(value);
        }
    }

    @Override
    protected void setValueToSource(@Nullable V value) {
        if (!isEmptyStringAsNull() || !"".equals(value)) {
            super.setValueToSource(value);
            return;
        }

        V sourceValue = valueSource.getValue();
        // The field shows both null and an empty string as an empty value. If the source already has one of them,
        // the change came from the source, e.g. another item is set, and must not modify the item.
        if (sourceValue != null && !"".equals(sourceValue)) {
            super.setValueToSource(null);
        }
    }

    protected boolean isEmptyStringAsNull() {
        return uiComponentProperties.isTextAreaEmptyStringAsNull()
                && component instanceof SupportsTrimming supportsTrimming
                && supportsTrimming.isTrimEnabled();
    }
}
