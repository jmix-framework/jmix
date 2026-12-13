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
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;

import java.util.List;
import java.util.UUID;

@JmixEntity
@Entity(name = "test_DataModelCourse")
@Table(name = "TEST_DATA_MODEL_COURSE")
public class DataModelCourse {

    @JmixGeneratedValue
    @Id
    @Column(name = "ID", nullable = false)
    private UUID id;

    @Column(name = "NAME")
    private String name;

    @ManyToMany(mappedBy = "courses")
    private List<DataModelStudent> students;

    @ManyToMany
    private List<DataModelStudent> mentors;

    @JoinTable(name = "TEST_DATA_MODEL_COURSE_REVIEWER_LINK")
    @ManyToMany
    private List<DataModelStudent> reviewers;

    @ElementCollection
    @CollectionTable(name = "TEST_DATA_MODEL_COURSE_TAG", joinColumns = @JoinColumn(name = "COURSE_ID"))
    @Column(name = "TAG")
    private List<String> tags;

    @ElementCollection
    @CollectionTable(name = "TEST_DATA_MODEL_COURSE_KEYWORD")
    private List<String> keywords;

    @ElementCollection
    private List<String> aliases;

    @Embedded
    private DataModelCourseDetails details;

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

    public List<DataModelStudent> getStudents() {
        return students;
    }

    public void setStudents(List<DataModelStudent> students) {
        this.students = students;
    }

    public List<DataModelStudent> getMentors() {
        return mentors;
    }

    public void setMentors(List<DataModelStudent> mentors) {
        this.mentors = mentors;
    }

    public List<DataModelStudent> getReviewers() {
        return reviewers;
    }

    public void setReviewers(List<DataModelStudent> reviewers) {
        this.reviewers = reviewers;
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        this.tags = tags;
    }

    public List<String> getKeywords() {
        return keywords;
    }

    public void setKeywords(List<String> keywords) {
        this.keywords = keywords;
    }

    public List<String> getAliases() {
        return aliases;
    }

    public void setAliases(List<String> aliases) {
        this.aliases = aliases;
    }

    public DataModelCourseDetails getDetails() {
        return details;
    }

    public void setDetails(DataModelCourseDetails details) {
        this.details = details;
    }
}
