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

package test_support.entity.sales;

import io.jmix.aitools.ExcludeFromAi;
import io.jmix.core.annotation.Secret;
import io.jmix.core.entity.annotation.SystemLevel;
import io.jmix.core.metamodel.annotation.Comment;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;

import java.util.List;

@Entity(name = "aitls_Customer")
@Table(name = "AITLS_CUSTOMER")
@JmixEntity
public class Customer {

    @Id
    @Column(name = "ID")
    private Long id;

    @Column(name = "NAME", nullable = false)
    @Comment("Customer display name")
    private String name;

    @Secret
    @Column(name = "SECRET_TOKEN")
    private String secretToken;

    @SystemLevel
    @Column(name = "SYSTEM_NOTE")
    private String systemNote;

    @Secret
    @SystemLevel
    @Column(name = "SECRET_SYSTEM_NOTE")
    private String secretSystemNote;

    @ExcludeFromAi
    @Column(name = "PII_PHONE")
    private String piiPhone;

    @SystemLevel
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "SYSTEM_REFERRER_ID")
    private Customer systemReferrer;

    @OneToMany(mappedBy = "customer")
    private List<Order> orders;

    @ManyToMany(mappedBy = "customers")
    private List<Tag> tags;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSecretToken() {
        return secretToken;
    }

    public void setSecretToken(String secretToken) {
        this.secretToken = secretToken;
    }

    public String getSystemNote() {
        return systemNote;
    }

    public void setSystemNote(String systemNote) {
        this.systemNote = systemNote;
    }

    public String getSecretSystemNote() {
        return secretSystemNote;
    }

    public void setSecretSystemNote(String secretSystemNote) {
        this.secretSystemNote = secretSystemNote;
    }

    public String getPiiPhone() {
        return piiPhone;
    }

    public void setPiiPhone(String piiPhone) {
        this.piiPhone = piiPhone;
    }

    public List<Order> getOrders() {
        return orders;
    }

    public void setOrders(List<Order> orders) {
        this.orders = orders;
    }

    public Customer getSystemReferrer() {
        return systemReferrer;
    }

    public void setSystemReferrer(Customer systemReferrer) {
        this.systemReferrer = systemReferrer;
    }

    public List<Tag> getTags() {
        return tags;
    }

    public void setTags(List<Tag> tags) {
        this.tags = tags;
    }
}
