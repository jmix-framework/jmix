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

package row_level_policy;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasText;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.markdown.Markdown;
import com.vaadin.flow.component.popover.Popover;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.router.RouteParameters;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.flowui.DialogWindows;
import io.jmix.flowui.component.UiComponentUtils;
import io.jmix.flowui.component.checkboxgroup.JmixCheckboxGroup;
import io.jmix.flowui.component.codeeditor.CodeEditor;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.kit.action.Action;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.kit.component.codeeditor.autocomplete.Suggester.SuggestionContext;
import io.jmix.flowui.kit.component.codeeditor.autocomplete.Suggestion;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.util.OperationResult;
import io.jmix.flowui.view.navigation.UrlParamSerializer;
import io.jmix.flowui.view.navigation.ViewNavigationSupport;
import io.jmix.security.model.RowLevelPolicyAction;
import io.jmix.security.model.RowLevelPolicyModel;
import io.jmix.security.model.RowLevelPolicyType;
import io.jmix.security.role.RowLevelRoleRepository;
import io.jmix.securitydata.entity.RowLevelPolicyEntity;
import io.jmix.securitydata.entity.RowLevelRoleEntity;
import io.jmix.securityflowui.view.rowlevelpolicy.RowLevelPolicyModelDetailView;
import io.jmix.securityflowui.view.rowlevelrole.RowLevelRoleModelDetailView;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import test_support.SecurityFlowuiTestConfiguration;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * The policy view is opened as the row-level role editor opens it: as a dialog of the Row-level policies tab.
 */
@UiTest(viewBasePackages = {"io.jmix.securityflowui.view", "test_support.view"})
@SpringBootTest(classes = {SecurityFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
class RowLevelPolicyModelDetailViewTest {

    static final String ROLE_CODE = "database-policies";
    static final String POLICY_ENTITY = "sec_RowLevelPolicyEntity";
    static final String ROLE_ENTITY = "sec_RowLevelRoleEntity";
    static final String GROOVY_DISABLED_PROPERTY_SOURCE = "groovyDisabled";
    static final String SCRIPT = "{E}.code != null";

    @Autowired
    ViewNavigationSupport viewNavigationSupport;
    @Autowired
    UrlParamSerializer urlParamSerializer;
    @Autowired
    UnconstrainedDataManager dataManager;
    @Autowired
    JdbcTemplate jdbcTemplate;
    @Autowired
    RowLevelRoleRepository rowLevelRoleRepository;
    @Autowired
    ConfigurableEnvironment environment;
    @Autowired
    DialogWindows dialogWindows;

    @BeforeEach
    void setUp() {
        RowLevelRoleEntity role = dataManager.create(RowLevelRoleEntity.class);
        role.setCode(ROLE_CODE);
        role.setName("Policies");

        RowLevelPolicyEntity jpqlPolicy = dataManager.create(RowLevelPolicyEntity.class);
        jpqlPolicy.setRole(role);
        jpqlPolicy.setType(RowLevelPolicyType.JPQL);
        jpqlPolicy.setAction(RowLevelPolicyAction.READ);
        jpqlPolicy.setEntityName(POLICY_ENTITY);
        jpqlPolicy.setWhereClause("{E}.entityName is not null");

        RowLevelPolicyEntity predicatePolicy = dataManager.create(RowLevelPolicyEntity.class);
        predicatePolicy.setRole(role);
        predicatePolicy.setType(RowLevelPolicyType.PREDICATE);
        predicatePolicy.setAction(RowLevelPolicyAction.UPDATE);
        predicatePolicy.setEntityName(POLICY_ENTITY);
        predicatePolicy.setScript("{E}.entityName != null");

        dataManager.saveWithoutReload(role, jpqlPolicy, predicatePolicy);
    }

    @AfterEach
    void tearDown() {
        environment.getPropertySources().remove(GROOVY_DISABLED_PROPERTY_SOURCE);
        jdbcTemplate.update("delete from SEC_ROW_LEVEL_POLICY");
        jdbcTemplate.update("delete from SEC_ROW_LEVEL_ROLE");
        // The repository caches roles by code and does not see a delete through JDBC.
        rowLevelRoleRepository.invalidateCache();
    }

    @Test
    void jpqlPolicy_showsClauseEditorsSuggestingAttributesOfChosenEntity() {
        RowLevelPolicyModelDetailView view = openPolicy(RowLevelPolicyType.JPQL, "edit");

        assertThat(getEditor(view, "joinClauseField").isVisible()).isTrue();
        assertThat(getEditor(view, "whereClauseField").isVisible()).isTrue();
        assertThat(getEditor(view, "scriptField").isVisible()).isFalse();
        assertThat(suggest(getEditor(view, "joinClauseField"), "join {E}.")).containsExactly("role");
        assertThat(suggest(getEditor(view, "whereClauseField"), "{E}.ro")).containsExactly("role");

        view.getEditedEntity().setEntityName(ROLE_ENTITY);

        assertThat(suggest(getEditor(view, "whereClauseField"), "{E}.co")).containsExactly("code");
    }

    @Test
    void predicatePolicy_showsScriptEditorSuggestingAttributesOfChosenEntity() {
        RowLevelPolicyModelDetailView view = openPolicy(RowLevelPolicyType.PREDICATE, "edit");
        CodeEditor scriptField = getEditor(view, "scriptField");

        assertThat(getEditor(view, "joinClauseField").isVisible()).isFalse();
        assertThat(getEditor(view, "whereClauseField").isVisible()).isFalse();
        assertThat(scriptField.isVisible()).isTrue();
        assertThat(scriptField.isReadOnly()).isFalse();
        assertThat(suggest(scriptField, "{E}.role?.co")).containsExactly("code");
    }

    @Test
    void policyWithoutType_opensWithCheckSyntaxDisabled() {
        // The role editor gives a new policy its type; code that opens the view itself may not.
        RowLevelPolicyModelDetailView view = dialogWindows.detail(openRole(), RowLevelPolicyModel.class)
                .withViewClass(RowLevelPolicyModelDetailView.class)
                .newEntity()
                .open()
                .getView();

        assertThat(getCheckSyntaxButton(view).isEnabled()).isFalse();
    }

    @Test
    void groovyDisabled_scriptIsReadOnlyAndCannotBeChecked() {
        environment.getPropertySources().addFirst(new MapPropertySource(GROOVY_DISABLED_PROPERTY_SOURCE,
                Map.of("jmix.security.data.groovy-enabled", "false")));

        RowLevelPolicyModelDetailView view = openPolicy(RowLevelPolicyType.PREDICATE, "edit");

        assertThat(getEditor(view, "scriptField").isReadOnly()).isTrue();
        assertThat(getCheckSyntaxButton(view).isEnabled()).isFalse();
    }

    @Test
    void readOnlyPolicy_editorsAreReadOnlyAndExamplesStayAvailable() {
        RowLevelPolicyModelDetailView view = openPolicy(RowLevelPolicyType.JPQL, "read");

        assertThat(getEditor(view, "joinClauseField").isReadOnly()).isTrue();
        assertThat(getEditor(view, "whereClauseField").isReadOnly()).isTrue();
        assertThat(getExamplesLink(getEditor(view, "whereClauseField")).isEnabled()).isTrue();
    }

    @Test
    void openedPolicy_emptyEditorsLeaveItUnchanged() {
        // The policy has no join clause and no script, and an empty editor holds an empty string.
        assertThat(openPolicy(RowLevelPolicyType.JPQL, "edit").hasUnsavedChanges()).isFalse();
    }

    @Test
    void whereClauseCleared_checkSyntaxIsDisabled() {
        RowLevelPolicyModelDetailView view = openPolicy(RowLevelPolicyType.JPQL, "edit");
        assertThat(getCheckSyntaxButton(view).isEnabled()).isTrue();

        getEditor(view, "whereClauseField").setValue("");

        assertThat(getCheckSyntaxButton(view).isEnabled()).isFalse();
    }

    @Test
    void editors_haveHelperTextsWithExamplesLinks() {
        RowLevelPolicyModelDetailView view = openPolicy(RowLevelPolicyType.JPQL, "edit");

        assertHelper(view, getEditor(view, "joinClauseField"),
                "Added to the \"from\" clause of the query.", "Join clause examples", "join {E}.customer c");
        assertHelper(view, getEditor(view, "whereClauseField"),
                "Added to the \"where\" clause of the query", "Where clause examples",
                "{E}.createdBy = :current_user_username");
        assertHelper(view, getEditor(view, "scriptField"),
                "A Groovy script", "Script examples", "applicationContext.getBean(CurrentAuthentication)");
    }

    @Test
    void newPolicy_showsActionsGroup_readOnlyWithReadForJpql() {
        RowLevelPolicyModelDetailView view = performPolicyAction(openRole(), "create", null);
        JmixCheckboxGroup<RowLevelPolicyAction> actionsField = getActionsField(view);

        assertThat(actionsField.isVisible()).isTrue();
        assertThat(getActionField(view).isVisible()).isFalse();
        // The checkboxes are in one row across the form, under Aura too, where a group stacks them by default.
        assertThat(actionsField.hasThemeName("horizontal")).isTrue();
        FormLayout form = UiTestUtils.getComponent(view, "form");
        assertThat(form.getColspan(actionsField)).isEqualTo(2);
        assertThat(actionsField.getValue()).containsExactly(RowLevelPolicyAction.READ);
        assertThat(actionsField.isReadOnly()).isTrue();

        getTypeField(view).setValue(RowLevelPolicyType.PREDICATE);

        // The editors follow the type too.
        assertThat(getEditor(view, "whereClauseField").isVisible()).isFalse();
        assertThat(getEditor(view, "scriptField").isVisible()).isTrue();
        assertThat(actionsField.isReadOnly()).isFalse();
        assertThat(actionsField.getValue()).containsExactly(RowLevelPolicyAction.READ);

        actionsField.setValue(Set.of(RowLevelPolicyAction.CREATE, RowLevelPolicyAction.UPDATE));
        getTypeField(view).setValue(RowLevelPolicyType.JPQL);

        assertThat(actionsField.isReadOnly()).isTrue();
        assertThat(actionsField.getValue()).containsExactly(RowLevelPolicyAction.READ);
        assertThat(view.getEditedEntity().getAction()).isEqualTo(RowLevelPolicyAction.READ);
    }

    @Test
    void noActionTicked_saveFails() {
        RowLevelPolicyModelDetailView view = performPolicyAction(openRole(), "create", null);
        fillPredicatePolicy(view, Set.of());

        assertThat(view.closeWithSave().getStatus()).isEqualTo(OperationResult.Status.FAIL);
        assertThat(getActionsField(view).isInvalid()).isTrue();
    }

    @Test
    void severalActionsTicked_save_addsPolicyForEachAction() {
        RowLevelRoleModelDetailView roleView = openRole();
        RowLevelPolicyModelDetailView view = performPolicyAction(roleView, "create", null);
        fillPredicatePolicy(view, Set.of(
                RowLevelPolicyAction.DELETE, RowLevelPolicyAction.CREATE, RowLevelPolicyAction.UPDATE));

        view.closeWithSave();

        List<RowLevelPolicyModel> added = getPolicies(roleView).subList(2, getPolicies(roleView).size());
        assertThat(added)
                .extracting(RowLevelPolicyModel::getAction)
                .containsExactly(RowLevelPolicyAction.CREATE, RowLevelPolicyAction.UPDATE, RowLevelPolicyAction.DELETE);
        assertThat(added).allSatisfy(policy -> {
            assertThat(policy.getType()).isEqualTo(RowLevelPolicyType.PREDICATE);
            assertThat(policy.getEntityName()).isEqualTo(ROLE_ENTITY);
            assertThat(policy.getScript()).isEqualTo(SCRIPT);
        });
        assertThat(added).extracting(RowLevelPolicyModel::getId).doesNotHaveDuplicates();
        assertThat(getPoliciesBadgeNumber(roleView)).isEqualTo(5);

        assertThat(roleView.save().getStatus()).isEqualTo(OperationResult.Status.SUCCESS);
        assertThat(dataManager.load(RowLevelPolicyEntity.class)
                .query("select e from sec_RowLevelPolicyEntity e where e.entityName = :entityName")
                .parameter("entityName", ROLE_ENTITY)
                .list())
                .extracting(RowLevelPolicyEntity::getAction, RowLevelPolicyEntity::getScript)
                .containsExactlyInAnyOrder(
                        tuple(RowLevelPolicyAction.CREATE, SCRIPT),
                        tuple(RowLevelPolicyAction.UPDATE, SCRIPT),
                        tuple(RowLevelPolicyAction.DELETE, SCRIPT));
    }

    @Test
    void newPolicyCancelled_addsNothing() {
        RowLevelRoleModelDetailView roleView = openRole();
        RowLevelPolicyModelDetailView view = performPolicyAction(roleView, "create", null);
        fillPredicatePolicy(view, Set.of(RowLevelPolicyAction.CREATE, RowLevelPolicyAction.UPDATE));

        view.closeWithDiscard();

        assertThat(getPolicies(roleView)).hasSize(2);
    }

    @Test
    void policyOpenedByEdit_showsActionSelect() {
        RowLevelRoleModelDetailView roleView = openRole();
        RowLevelPolicyModelDetailView created = performPolicyAction(roleView, "create", null);
        fillPredicatePolicy(created, Set.of(RowLevelPolicyAction.CREATE));
        created.closeWithSave();

        // A stored policy, and one created in this session and not yet saved with the role.
        for (RowLevelPolicyModel policy : getPolicies(roleView)) {
            RowLevelPolicyModelDetailView view = performPolicyAction(roleView, "edit", policy);

            assertThat(getActionField(view).isVisible()).isTrue();
            assertThat(getActionsField(view).isVisible()).isFalse();
            assertThat(view.getSelectedActions()).containsExactly(policy.getAction());

            view.closeWithDiscard();
        }
    }

    /**
     * Asserts the helper of an editor: its text, and the Examples link whose popover shows the examples.
     */
    void assertHelper(RowLevelPolicyModelDetailView view, CodeEditor editor, String helperTextStart,
                      String examplesLabel, String exampleCode) {
        Component helper = Objects.requireNonNull(editor.getHelperComponent());
        assertThat(helper.getChildren()
                .filter(HasText.class::isInstance)
                .map(component -> ((HasText) component).getText())
                .findFirst())
                .hasValueSatisfying(text -> assertThat(text).startsWith(helperTextStart));

        NativeButton link = getExamplesLink(editor);
        assertThat(link.getText()).isEqualTo("Examples");
        assertThat(link.getElement().getAttribute("aria-label")).isEqualTo(examplesLabel);

        Popover popover = UiComponentUtils.getComponents(view).stream()
                .filter(Popover.class::isInstance)
                .map(Popover.class::cast)
                .filter(component -> component.getTarget() == link)
                .findFirst()
                .orElseThrow();
        assertThat(popover.getAriaLabel()).hasValue(examplesLabel);
        Markdown examples = popover.getChildren()
                .filter(Markdown.class::isInstance)
                .map(Markdown.class::cast)
                .findFirst()
                .orElseThrow();
        assertThat(examples.getContent()).contains(exampleCode);
        // The examples take the focus from the popover on Tab, so that they scroll from the keyboard.
        assertThat(examples.getElement().getAttribute("tabindex")).isEqualTo("0");
    }

    RowLevelPolicyModelDetailView openPolicy(RowLevelPolicyType type, String actionId) {
        RowLevelRoleModelDetailView roleView = openRole();
        RowLevelPolicyModel policy = getPolicies(roleView).stream()
                .filter(item -> item.getType() == type)
                .findFirst()
                .orElseThrow();
        return performPolicyAction(roleView, actionId, policy);
    }

    RowLevelRoleModelDetailView openRole() {
        viewNavigationSupport.navigate(RowLevelRoleModelDetailView.class, new RouteParameters(
                RowLevelRoleModelDetailView.ROUTE_PARAM_NAME, urlParamSerializer.serialize(ROLE_CODE)));
        return UiTestUtils.getCurrentView();
    }

    RowLevelPolicyModelDetailView performPolicyAction(RowLevelRoleModelDetailView roleView, String actionId,
                                                      @Nullable RowLevelPolicyModel policy) {
        DataGrid<RowLevelPolicyModel> policiesTable = getPoliciesTable(roleView);
        // The grid selects several rows, so the selection is replaced, not added to.
        policiesTable.deselectAll();
        if (policy != null) {
            policiesTable.select(policy);
        }

        // Read is the action of a role defined in code, hidden for a database role; it opens the policy the same way.
        Action action = Objects.requireNonNull(policiesTable.getAction(actionId));
        action.setVisible(true);
        action.perform(new Action.Context(policiesTable));
        return UiTestUtils.getLastOpenedViewDialog();
    }

    DataGrid<RowLevelPolicyModel> getPoliciesTable(RowLevelRoleModelDetailView roleView) {
        return UiTestUtils.getComponent(roleView, "rowLevelPoliciesTable");
    }

    List<RowLevelPolicyModel> getPolicies(RowLevelRoleModelDetailView roleView) {
        return List.copyOf(Objects.requireNonNull(getPoliciesTable(roleView).getItems()).getItems());
    }

    int getPoliciesBadgeNumber(RowLevelRoleModelDetailView roleView) {
        Tab tab = UiTestUtils.getComponent(roleView, "rowLevelPoliciesTab");
        return tab.getChildren()
                .filter(Badge.class::isInstance)
                .map(Badge.class::cast)
                .findFirst()
                .orElseThrow()
                .getNumber();
    }

    /**
     * Fills a new predicate policy and ticks the given actions.
     */
    void fillPredicatePolicy(RowLevelPolicyModelDetailView view, Set<RowLevelPolicyAction> actions) {
        getTypeField(view).setValue(RowLevelPolicyType.PREDICATE);
        view.getEditedEntity().setEntityName(ROLE_ENTITY);
        view.getEditedEntity().setScript(SCRIPT);
        getActionsField(view).setValue(actions);
    }

    Select<RowLevelPolicyType> getTypeField(RowLevelPolicyModelDetailView view) {
        return UiTestUtils.getComponent(view, "typeField");
    }

    Select<RowLevelPolicyAction> getActionField(RowLevelPolicyModelDetailView view) {
        return UiTestUtils.getComponent(view, "actionField");
    }

    JmixCheckboxGroup<RowLevelPolicyAction> getActionsField(RowLevelPolicyModelDetailView view) {
        return UiTestUtils.getComponent(view, "actionsField");
    }

    CodeEditor getEditor(RowLevelPolicyModelDetailView view, String id) {
        return UiTestUtils.getComponent(view, id);
    }

    JmixButton getCheckSyntaxButton(RowLevelPolicyModelDetailView view) {
        return UiTestUtils.getComponent(view, "checkSyntaxBtn");
    }

    NativeButton getExamplesLink(CodeEditor editor) {
        return Objects.requireNonNull(editor.getHelperComponent()).getChildren()
                .filter(NativeButton.class::isInstance)
                .map(NativeButton.class::cast)
                .findFirst()
                .orElseThrow();
    }

    List<String> suggest(CodeEditor editor, String text) {
        return Objects.requireNonNull(editor.getSuggester())
                .getSuggestions(new SuggestionContext(text, text.length(), ""))
                .stream()
                .map(Suggestion::getDisplayText)
                .toList();
    }
}
