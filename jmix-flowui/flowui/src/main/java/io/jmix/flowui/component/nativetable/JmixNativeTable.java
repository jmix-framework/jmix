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

package io.jmix.flowui.component.nativetable;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.html.Table;
import io.jmix.flowui.component.ComponentContainer;
import io.jmix.flowui.component.UiComponentUtils;
import io.jmix.flowui.fragment.FragmentUtils;
import org.jspecify.annotations.NullMarked;

import java.util.Collection;
import java.util.Optional;
import java.util.function.BiPredicate;

/**
 * An HTML {@code <table>}: a caption, column groups, a head, bodies and a foot that are filled with rows and cells.
 * A cell holds a text or any components, and the components in the cells are found by id and validated together with
 * the other components of a view or a fragment.
 * <p>
 * Use it for a layout of a known structure. To show a list of entities, use
 * {@link io.jmix.flowui.component.grid.DataGrid}.
 * <p>
 * The component is not related to the deprecated {@code NativeTable} component of Vaadin.
 */
@NullMarked
public class JmixNativeTable extends Table implements ComponentContainer, HasEnabled {

    /**
     * Returns the part of the table with the given id. Rows, cells and their content are not checked.
     *
     * @param id the id of the caption, a column group or a row group
     * @return an {@link Optional} describing the found part, or an empty {@link Optional}
     */
    @Override
    public Optional<Component> findOwnComponent(String id) {
        BiPredicate<Component, String> idComparator = getIdComparator();
        return getChildren()
                .filter(component -> idComparator.test(component, id))
                .findFirst();
    }

    /**
     * Returns the parts of the table in the order they are shown.
     *
     * @return the caption, the column groups and the row groups
     */
    @Override
    public Collection<Component> getOwnComponents() {
        return getChildren().toList();
    }

    /**
     * Returns how ids of the table parts are compared: a component of a fragment has a fragment id
     * instead of the element id.
     *
     * @return the id comparator for the parts of this table
     */
    protected BiPredicate<Component, String> getIdComparator() {
        return UiComponentUtils.findFragment(this) == null
                ? UiComponentUtils::sameId
                : FragmentUtils::sameId;
    }
}
