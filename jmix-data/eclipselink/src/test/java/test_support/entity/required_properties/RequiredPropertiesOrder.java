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
import io.jmix.core.metamodel.annotation.Composition;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixEntity;
import io.jmix.core.validation.group.UiCrossFieldChecks;
import jakarta.persistence.*;
import jakarta.validation.Valid;

import java.util.List;
import java.util.UUID;

@JmixEntity
@Entity(name = "reqprop_Order")
@Table(name = "REQPROP_ORDER")
@CheckedOrder
@UiCheckedOrder(groups = UiCrossFieldChecks.class)
public class RequiredPropertiesOrder {

    @Id
    @JmixGeneratedValue
    @Column(name = "ID")
    private UUID id;

    @InstanceName
    @Column(name = "NUMBER_")
    private String number;

    @Column(name = "NOTE")
    private String note;

    @Valid
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "CUSTOMER_ID")
    private RequiredPropertiesCustomer customer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "PAYER_ID")
    private RequiredPropertiesCustomer payer;

    @Composition
    @OneToMany(mappedBy = "order")
    private List<RequiredPropertiesOrderLine> lines;

    @ManyToMany
    @JoinTable(name = "REQPROP_ORDER_WATCHER_LINK",
            joinColumns = @JoinColumn(name = "ORDER_ID"),
            inverseJoinColumns = @JoinColumn(name = "CUSTOMER_ID"))
    private List<RequiredPropertiesCustomer> watchers;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getNumber() {
        return number;
    }

    public void setNumber(String number) {
        this.number = number;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public RequiredPropertiesCustomer getCustomer() {
        return customer;
    }

    public void setCustomer(RequiredPropertiesCustomer customer) {
        this.customer = customer;
    }

    public RequiredPropertiesCustomer getPayer() {
        return payer;
    }

    public void setPayer(RequiredPropertiesCustomer payer) {
        this.payer = payer;
    }

    public List<RequiredPropertiesOrderLine> getLines() {
        return lines;
    }

    public void setLines(List<RequiredPropertiesOrderLine> lines) {
        this.lines = lines;
    }

    public List<RequiredPropertiesCustomer> getWatchers() {
        return watchers;
    }

    public void setWatchers(List<RequiredPropertiesCustomer> watchers) {
        this.watchers = watchers;
    }
}
