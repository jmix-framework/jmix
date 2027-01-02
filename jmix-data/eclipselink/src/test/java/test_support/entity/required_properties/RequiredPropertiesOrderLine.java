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

import java.util.UUID;

@JmixEntity
@Entity(name = "reqprop_OrderLine")
@Table(name = "REQPROP_ORDER_LINE")
@CheckedOrderLine
public class RequiredPropertiesOrderLine {

    @Id
    @JmixGeneratedValue
    @Column(name = "ID")
    private UUID id;

    @InstanceName
    @Column(name = "NAME")
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ORDER_ID")
    private RequiredPropertiesOrder order;

    @CheckedProduct
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "PRODUCT_ID")
    private RequiredPropertiesProduct product;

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

    public RequiredPropertiesOrder getOrder() {
        return order;
    }

    public void setOrder(RequiredPropertiesOrder order) {
        this.order = order;
    }

    public RequiredPropertiesProduct getProduct() {
        return product;
    }

    public void setProduct(RequiredPropertiesProduct product) {
        this.product = product;
    }
}
