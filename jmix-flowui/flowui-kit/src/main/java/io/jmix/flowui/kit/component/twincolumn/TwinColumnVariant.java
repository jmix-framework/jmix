/*
 * Copyright 2024 Haulmont.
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

package io.jmix.flowui.kit.component.twincolumn;

import com.vaadin.flow.component.shared.ThemeVariant;

/**
 * Set of theme variants applicable for {@link JmixTwinColumn} component.
 */
public enum TwinColumnVariant implements ThemeVariant {

    /**
     * Theme variant with hidden row borders between column items.
     */
    LUMO_NO_ROW_BORDER("no-row-border"),

    /**
     * Theme variant with checkmarks to select items in columns.
     */
    LUMO_CHECKMARKS("checkmarks"),

    /**
     * Theme variant with hidden border of component columns.
     */
    NO_BORDER("no-border"),

    /**
     * Theme variant with no space between buttons and rounded top and bottom borders.
     */
    NO_SPACE_BETWEEN_ACTIONS("no-space-between-actions"),

    /**
     * Theme variant with the label beside the component instead of above it.
     */
    LABEL_ASIDE("label-aside"),

    /**
     * Theme variant with hidden row borders between column items.
     *
     * @deprecated use {@link #LUMO_NO_ROW_BORDER} instead
     */
    @Deprecated(since = "3.0", forRemoval = true)
    NO_ROW_BORDER("no-row-border"),

    /**
     * Theme variant with checkmarks to select items in columns.
     *
     * @deprecated use {@link #LUMO_CHECKMARKS} instead
     */
    @Deprecated(since = "3.0", forRemoval = true)
    CHECKMARKS("checkmarks");

    private final String name;

    TwinColumnVariant(String name) {
        this.name = name;
    }

    @Override
    public String getVariantName() {
        return name;
    }
}
