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

package component_generation;

import com.vaadin.flow.internal.nodefeature.ElementPropertyMap;
import io.jmix.core.DataManager;
import io.jmix.core.Metadata;
import io.jmix.core.entity.EntityValues;
import io.jmix.dynattr.AttributeType;
import io.jmix.dynattr.DynAttrMetadata;
import io.jmix.dynattr.DynAttrQueryHints;
import io.jmix.dynattr.model.Category;
import io.jmix.dynattr.model.CategoryAttribute;
import io.jmix.flowui.component.ComponentGenerationContext;
import io.jmix.flowui.component.UiComponentsGenerator;
import io.jmix.flowui.component.textarea.JmixTextArea;
import io.jmix.flowui.data.value.ContainerValueSource;
import io.jmix.flowui.model.DataComponents;
import io.jmix.flowui.model.InstanceContainer;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import test_support.DynAttrFlowuiTestConfiguration;
import test_support.entity.TestNote;

import javax.sql.DataSource;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * A text area of a dynamic attribute that another attribute is recalculated from.
 */
@UiTest
@SpringBootTest(classes = {DynAttrFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
class DependentAttributeTextAreaTest {

    static final String MEMO = "+memo";
    static final String SUMMARY = "+summary";

    @Autowired
    DataManager dataManager;
    @Autowired
    Metadata metadata;
    @Autowired
    DynAttrMetadata dynAttrMetadata;
    @Autowired
    DataComponents dataComponents;
    @Autowired
    UiComponentsGenerator uiComponentsGenerator;
    @Autowired
    DataSource dataSource;

    @BeforeEach
    void setUp() {
        Category category = metadata.create(Category.class);
        category.setName("note");
        category.setEntityType("test_Note");

        CategoryAttribute memo = createAttribute(category, "memo");
        memo.setRowsCount(3);

        CategoryAttribute summary = createAttribute(category, "summary");
        summary.getConfiguration().setDependsOnAttributeCodes(List.of("memo"));
        summary.getConfiguration().setRecalculationScript("return 'memo: ' + dynamicAttributes['memo']");

        dataManager.save(category, memo, summary);
        dynAttrMetadata.reload();
    }

    @AfterEach
    void tearDown() {
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.update("delete from DYNAT_ATTR_VALUE");
        jdbcTemplate.update("delete from DYNAT_CATEGORY_ATTR");
        jdbcTemplate.update("delete from DYNAT_CATEGORY");
        jdbcTemplate.update("delete from TEST_NOTE");
        dynAttrMetadata.reload();
    }

    @Test
    void clearedTextArea_setsAttributeToNull() throws Exception {
        TestNote note = createNote("text");
        JmixTextArea textArea = createTextArea(createContainer(note));

        setValueFromClient(textArea, "");

        assertNull(EntityValues.getValue(note, MEMO));
        assertEquals("memo: null", EntityValues.getValue(note, SUMMARY));
    }

    @Test
    void changedTextArea_setsAttributeAndRecalculatesDependentOne() throws Exception {
        TestNote note = createNote("text");
        JmixTextArea textArea = createTextArea(createContainer(note));

        setValueFromClient(textArea, "new text");

        assertEquals("new text", EntityValues.getValue(note, MEMO));
        assertEquals("memo: new text", EntityValues.getValue(note, SUMMARY));
    }

    @Test
    void itemWithNullAttribute_isNotChangedWhenSetToContainer() {
        InstanceContainer<TestNote> container = createContainer(createNote("text"));
        createTextArea(container);
        TestNote emptyNote = createNote(null);

        container.setItem(emptyNote);

        assertNull(EntityValues.getValue(emptyNote, MEMO));
    }

    CategoryAttribute createAttribute(Category category, String code) {
        CategoryAttribute attribute = metadata.create(CategoryAttribute.class);
        attribute.setCategory(category);
        attribute.setCategoryEntityType(category.getEntityType());
        attribute.setName(code);
        attribute.setCode(code);
        attribute.setDataType(AttributeType.STRING);
        return attribute;
    }

    TestNote createNote(String memo) {
        TestNote note = dataManager.save(metadata.create(TestNote.class));
        TestNote loadedNote = dataManager.load(TestNote.class)
                .id(note.getId())
                .hint(DynAttrQueryHints.LOAD_DYN_ATTR, true)
                .one();
        EntityValues.setValue(loadedNote, MEMO, memo);
        return loadedNote;
    }

    InstanceContainer<TestNote> createContainer(TestNote note) {
        InstanceContainer<TestNote> container = dataComponents.createInstanceContainer(TestNote.class);
        container.setItem(note);
        return container;
    }

    JmixTextArea createTextArea(InstanceContainer<TestNote> container) {
        ComponentGenerationContext context = new ComponentGenerationContext(container.getEntityMetaClass(), MEMO);
        context.setValueSource(new ContainerValueSource<>(container, MEMO));
        return assertInstanceOf(JmixTextArea.class, uiComponentsGenerator.generate(context));
    }

    /**
     * Applies the value the same way as the RPC handler does for a property synchronized from the client.
     */
    static void setValueFromClient(JmixTextArea textArea, String value) throws Exception {
        textArea.getElement().getNode().getFeature(ElementPropertyMap.class)
                .deferredUpdateFromClient("value", value)
                .run();
    }
}
