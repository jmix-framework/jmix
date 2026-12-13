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

package test_support.entity;

import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;

import java.util.List;
import java.util.UUID;

@JmixEntity
@Entity(name = "test_DataModelStudent")
@Table(name = "TEST_DATA_MODEL_STUDENT")
public class DataModelStudent {

    @JmixGeneratedValue
    @Id
    @Column(name = "ID", nullable = false)
    private UUID id;

    @Column(name = "NAME")
    private String name;

    @JoinTable(name = "TEST_DATA_MODEL_STUDENT_COURSE_LINK",
            joinColumns = @JoinColumn(name = "STUDENT_ID"),
            inverseJoinColumns = @JoinColumn(name = "COURSE_ID"))
    @ManyToMany
    private List<DataModelCourse> courses;

    @ManyToMany(mappedBy = "mentors")
    private List<DataModelCourse> mentoredCourses;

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

    public List<DataModelCourse> getCourses() {
        return courses;
    }

    public void setCourses(List<DataModelCourse> courses) {
        this.courses = courses;
    }

    public List<DataModelCourse> getMentoredCourses() {
        return mentoredCourses;
    }

    public void setMentoredCourses(List<DataModelCourse> mentoredCourses) {
        this.mentoredCourses = mentoredCourses;
    }
}
