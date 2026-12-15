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

package test_support.entity.placeholder;

import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixEntity;
import io.jmix.eclipselink.lazyloading.NotInstantiatedList;
import io.jmix.eclipselink.lazyloading.NotInstantiatedSet;
import jakarta.persistence.*;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Holds its to-many attributes in {@link NotInstantiatedList} / {@link NotInstantiatedSet} field initializers,
 * the placeholders used for non-null Kotlin collection properties.
 */
@JmixEntity
@Entity(name = "test_PlaceholderHolder")
@Table(name = "TEST_PLACEHOLDER_HOLDER")
public class PlaceholderHolder {

    @JmixGeneratedValue
    @Id
    @Column(name = "ID", nullable = false)
    private UUID id;

    @InstanceName
    @Column(name = "NAME")
    private String name;

    @ManyToMany
    @JoinTable(name = "TEST_PLACEHOLDER_HOLDER_ITEM_LINK",
            joinColumns = @JoinColumn(name = "HOLDER_ID"),
            inverseJoinColumns = @JoinColumn(name = "ITEM_ID"))
    private List<PlaceholderItem> items = new NotInstantiatedList<>();

    @ManyToMany
    @JoinTable(name = "TEST_PLACEHOLDER_HOLDER_ITEM_SET_LINK",
            joinColumns = @JoinColumn(name = "HOLDER_ID"),
            inverseJoinColumns = @JoinColumn(name = "ITEM_ID"))
    private Set<PlaceholderItem> itemSet = new NotInstantiatedSet<>();

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<PlaceholderItem> getItems() {
        return items;
    }

    public void setItems(List<PlaceholderItem> items) {
        this.items = items;
    }

    public Set<PlaceholderItem> getItemSet() {
        return itemSet;
    }

    public void setItemSet(Set<PlaceholderItem> itemSet) {
        this.itemSet = itemSet;
    }
}
