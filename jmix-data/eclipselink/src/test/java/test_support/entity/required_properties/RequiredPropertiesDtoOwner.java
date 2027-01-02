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
import io.jmix.core.entity.annotation.JmixId;
import io.jmix.core.metamodel.annotation.JmixEntity;
import io.jmix.core.metamodel.annotation.Store;

import java.util.UUID;

@JmixEntity(name = "reqprop_DtoOwner")
@Store(name = "mem1")
@CheckedDtoOwner
public class RequiredPropertiesDtoOwner {

    @JmixId
    @JmixGeneratedValue
    private UUID id;

    private RequiredPropertiesDto first;

    private RequiredPropertiesDto second;

    private RequiredPropertiesDto third;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public RequiredPropertiesDto getFirst() {
        return first;
    }

    public void setFirst(RequiredPropertiesDto first) {
        this.first = first;
    }

    public RequiredPropertiesDto getSecond() {
        return second;
    }

    public void setSecond(RequiredPropertiesDto second) {
        this.second = second;
    }

    public RequiredPropertiesDto getThird() {
        return third;
    }

    public void setThird(RequiredPropertiesDto third) {
        this.third = third;
    }
}
