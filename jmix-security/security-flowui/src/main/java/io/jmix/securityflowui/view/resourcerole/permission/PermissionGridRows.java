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

package io.jmix.securityflowui.view.resourcerole.permission;

import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.data.provider.DataKeyMapper;
import io.jmix.core.annotation.Internal;
import org.jspecify.annotations.NullMarked;

import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Refreshes the rows of a permission grid. A change of the permissions updates the rows in place, so the checkbox that
 * the user has just changed stays the same component and keeps the focus. A full refresh of the grid would create all
 * the cells anew.
 *
 * @param <T> the type of the rows
 */
@Internal
@NullMarked
public class PermissionGridRows<T> {

    protected final Grid<T> grid;
    protected final Supplier<? extends Collection<T>> rows;
    protected final Predicate<T> shown;
    protected List<T> shownRows = List.of();

    /**
     * @param rows  returns all the rows, including those that the filters hide
     * @param shown returns whether the filters of the grid show the row; a group of a tree, which is shown when it has
     *              shown rows, always counts as shown
     */
    public PermissionGridRows(Grid<T> grid, Supplier<? extends Collection<T>> rows, Predicate<T> shown) {
        this.grid = grid;
        this.rows = rows;
        this.shown = shown;
    }

    /**
     * Shows the rows anew, after a change of the filters or of the rows themselves.
     */
    public void refreshAll() {
        shownRows = findShownRows();
        grid.getDataProvider().refreshAll();
    }

    /**
     * Shows the changed permissions: in place, unless the change makes the filters show or hide a row.
     */
    public void refresh() {
        if (findShownRows().equals(shownRows)) {
            refreshInPlace(grid, shownRows);
        } else {
            refreshAll();
        }
    }

    /**
     * Updates those of the rows that the browser has. Refreshing the other ones would create cells that nobody sees.
     *
     * @param rows rows that the filters of the grid show
     */
    static <T> void refreshInPlace(Grid<T> grid, Collection<T> rows) {
        DataKeyMapper<T> keyMapper = grid.getDataCommunicator().getKeyMapper();
        for (T row : rows) {
            if (keyMapper.has(row)) {
                grid.getDataProvider().refreshItem(row);
            }
        }
    }

    protected List<T> findShownRows() {
        return rows.get().stream()
                .filter(shown)
                .toList();
    }
}
