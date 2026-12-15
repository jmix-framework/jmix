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

package test_support.entity.company;

import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.DependsOnProperties;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixEntity;
import io.jmix.core.metamodel.annotation.JmixProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Department with a one-to-many collection of {@link Employee} mapped by the {@code department} attribute.
 */
@JmixEntity
@Entity(name = "test_Department")
@Table(name = "TEST_DEPARTMENT")
public class Department {

    @JmixGeneratedValue
    @Column(name = "ID", nullable = false)
    @Id
    private UUID id;

    @InstanceName
    @Column(name = "NAME")
    private String name;

    @OneToMany(mappedBy = "department")
    private List<Employee> employees;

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

    public List<Employee> getEmployees() {
        return employees;
    }

    public void setEmployees(List<Employee> employees) {
        this.employees = employees;
    }

    // Read-only getters that are not meta-properties, see jmix-framework/jmix#5914.
    @DependsOnProperties("name")
    public String getNameOrEmpty() {
        return name == null ? "" : name;
    }

    @DependsOnProperties("employees")
    public List<Employee> getEmployeesSafely() {
        return employees == null ? new ArrayList<>() : employees;
    }

    // A calculated meta-property, see jmix-framework/jmix#6018.
    @JmixProperty
    @DependsOnProperties("name")
    public String getNameUpper() {
        return name == null ? null : name.toUpperCase();
    }
}
