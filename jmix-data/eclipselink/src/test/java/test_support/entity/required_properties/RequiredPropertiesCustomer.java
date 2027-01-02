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

package test_support.entity.required_properties;

import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import jakarta.validation.Valid;

import java.util.UUID;

@JmixEntity
@Entity(name = "reqprop_Customer")
@Table(name = "REQPROP_CUSTOMER")
@CheckedCustomer
public class RequiredPropertiesCustomer {

    @Id
    @JmixGeneratedValue
    @Column(name = "ID")
    private UUID id;

    @InstanceName
    @Column(name = "NAME")
    private String name;

    @Column(name = "CODE")
    private String code;

    @Column(name = "GRADE")
    private String grade;

    @Column(name = "COMMENT_")
    private String comment;

    @Embedded
    private RequiredPropertiesAddress address;

    @Valid
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "PARENT_ID")
    private RequiredPropertiesCustomer parent;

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

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getGrade() {
        return grade;
    }

    public void setGrade(String grade) {
        this.grade = grade;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public RequiredPropertiesCustomer getParent() {
        return parent;
    }

    public void setParent(RequiredPropertiesCustomer parent) {
        this.parent = parent;
    }

    public RequiredPropertiesAddress getAddress() {
        return address;
    }

    public void setAddress(RequiredPropertiesAddress address) {
        this.address = address;
    }
}
