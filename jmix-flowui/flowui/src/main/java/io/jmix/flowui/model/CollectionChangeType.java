/*
 * Copyright 2022 Haulmont.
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

package io.jmix.flowui.model;

/**
 * Describes the type of collection change event.
 */
public enum CollectionChangeType {

    /**
     * The collection was completely replaced or otherwise changed in such a way that the framework cannot determine
     * what exactly items were added or removed.
     */
    REFRESH,

    /**
     * Some items were added to the collection.
     * An event of this type contains information on what items were added.
     */
    ADD_ITEMS,

    /**
     * Some items were removed from the collection.
     * An event of this type contains information on what items were removed.
     */
    REMOVE_ITEMS,

    /**
     * An item was replaced in the collection with another instance of the same entity.
     * An event of this type contains the new item.
     * <p>
     * Setting another entity in place of an item, for example when swapping items, is reported as {@link #REFRESH}.
     */
    SET_ITEM
}
