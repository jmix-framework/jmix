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

package io.jmix.securityflowui.view.rowlevelpolicy;

import com.google.common.base.Strings;
import com.vaadin.flow.component.AbstractField.ComponentValueChangeEvent;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.markdown.Markdown;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.select.Select;
import io.jmix.core.CoreProperties;
import io.jmix.core.MessageTools;
import io.jmix.core.Metadata;
import io.jmix.core.MetadataTools;
import io.jmix.core.metamodel.model.MetaClass;
import io.jmix.flowui.Dialogs;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.component.checkboxgroup.JmixCheckboxGroup;
import io.jmix.flowui.component.codeeditor.CodeEditor;
import io.jmix.flowui.component.combobox.JmixComboBox;
import io.jmix.flowui.kit.component.ComponentUtils;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.kit.component.codeeditor.autocomplete.Suggester.SuggestionContext;
import io.jmix.flowui.kit.component.codeeditor.autocomplete.Suggestion;
import io.jmix.flowui.model.InstanceContainer.ItemPropertyChangeEvent;
import io.jmix.flowui.view.*;
import io.jmix.security.model.RowLevelPolicyAction;
import io.jmix.security.model.RowLevelPolicyModel;
import io.jmix.security.model.RowLevelPolicyType;
import io.jmix.security.role.RolePersistence;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

@ViewController("sec_RowLevelPolicyModel.detail")
@ViewDescriptor("row-level-policy-model-detail-view.xml")
@EditedEntityContainer("rowLevelPolicyModelDc")
@DialogMode(width = "50em")
public class RowLevelPolicyModelDetailView extends StandardDetailView<RowLevelPolicyModel> {

    private static final Logger log = LoggerFactory.getLogger(RowLevelPolicyModelDetailView.class);

    @ViewComponent
    private JmixComboBox<String> entityNameField;
    @ViewComponent
    private Select<RowLevelPolicyAction> actionField;
    @ViewComponent
    private JmixCheckboxGroup<RowLevelPolicyAction> actionsField;
    @ViewComponent
    private CodeEditor joinClauseField;
    @ViewComponent
    private CodeEditor whereClauseField;
    @ViewComponent
    private CodeEditor scriptField;
    @ViewComponent
    private Div joinClauseHelper;
    @ViewComponent
    private Div whereClauseHelper;
    @ViewComponent
    private Div scriptHelper;
    @ViewComponent
    private Markdown joinClauseExamples;
    @ViewComponent
    private Markdown whereClauseExamples;
    @ViewComponent
    private Markdown scriptExamples;
    @ViewComponent
    private JmixButton checkSyntaxBtn;
    @ViewComponent
    private Anchor docsLink;
    @ViewComponent
    private HorizontalLayout detailActions;
    @ViewComponent
    private MessageBundle messageBundle;

    @Autowired
    private Dialogs dialogs;
    @Autowired
    private MessageTools messageTools;
    @Autowired
    private Notifications notifications;
    @Autowired
    private Metadata metadata;
    @Autowired
    private MetadataTools metadataTools;
    @Autowired(required = false)
    private RolePersistence rolePersistence;
    @Autowired
    private CoreProperties coreProperties;
    @Autowired
    private Environment environment;
    @Autowired
    private RowLevelPolicySuggestionSupport suggestionSupport;

    private boolean multipleActionsAllowed;

    private boolean joinClauseVisible;
    private boolean whereClauseVisible;
    private boolean scriptVisible;
    private boolean scriptReadOnly;
    private boolean actionReadOnly;

    @Subscribe
    public void onInit(InitEvent event) {
        setReloadEdited(false);
        ComponentUtils.setItemsMap(entityNameField, getEntityOptionsMap());
        initHelpers();
    }

    private void initHelpers() {
        // A helper component cannot be declared inside its field in XML.
        joinClauseField.setHelperComponent(joinClauseHelper);
        whereClauseField.setHelperComponent(whereClauseHelper);
        scriptField.setHelperComponent(scriptHelper);

        // The popover scrolls its content in its shadow DOM, which does not take the keyboard focus. Tab moves the
        // focus from the popover to the content, which then scrolls from the keyboard.
        for (Markdown examples : List.of(joinClauseExamples, whereClauseExamples, scriptExamples)) {
            examples.getElement().setAttribute("tabindex", "0");
        }
    }

    @Subscribe
    public void onBeforeShow(BeforeShowEvent event) {
        saveFieldsAccess();
        initActionsField();
        initFieldsAccessForType();
        updateCheckSyntaxButtonEnabledState();
    }

    /**
     * Sets whether the policy can be given several actions at once. When allowed, the view shows a group of checkboxes
     * instead of the single action, and {@link #getSelectedActions()} returns the checked actions. The policy itself
     * is saved with the first of them; the code that opened the view creates a policy for each other action.
     * <p>
     * Must be called before the view is shown. Not allowed by default.
     *
     * @param multipleActionsAllowed whether several actions can be selected
     */
    public void setMultipleActionsAllowed(boolean multipleActionsAllowed) {
        this.multipleActionsAllowed = multipleActionsAllowed;
    }

    /**
     * Returns the actions selected for the policy, in the order of {@link RowLevelPolicyAction}: the checked actions
     * if several actions are allowed (see {@link #setMultipleActionsAllowed(boolean)}), otherwise the action of the
     * policy.
     *
     * @return the selected actions, empty if none is selected
     */
    public Set<RowLevelPolicyAction> getSelectedActions() {
        Set<RowLevelPolicyAction> actions = EnumSet.noneOf(RowLevelPolicyAction.class);
        if (multipleActionsAllowed) {
            actions.addAll(actionsField.getValue());
        } else if (getEditedEntity().getAction() != null) {
            actions.add(getEditedEntity().getAction());
        }
        return Collections.unmodifiableSet(actions);
    }

    // Attribute security and the read-only mode of the view have already restricted the fields. The type of the policy
    // restricts them further and must not give back what they took away.
    private void saveFieldsAccess() {
        joinClauseVisible = joinClauseField.isVisible();
        whereClauseVisible = whereClauseField.isVisible();
        scriptVisible = scriptField.isVisible();
        scriptReadOnly = scriptField.isReadOnly();
        actionReadOnly = actionField.isReadOnly();
    }

    private void initActionsField() {
        if (!multipleActionsAllowed) {
            return;
        }
        // The single action is never made visible here, since attribute security may have hidden it.
        actionsField.setVisible(actionField.isVisible());
        actionField.setVisible(false);

        RowLevelPolicyAction action = getEditedEntity().getAction();
        actionsField.setValue(action == null ? Set.of() : Set.of(action));
    }

    @Subscribe("actionsField")
    public void onActionsFieldComponentValueChange(
            ComponentValueChangeEvent<JmixCheckboxGroup<RowLevelPolicyAction>, Set<RowLevelPolicyAction>> event) {
        // The policy keeps the first action. An empty group fails validation, so the action is left as it is.
        if (multipleActionsAllowed && !event.getValue().isEmpty()) {
            getEditedEntity().setAction(Collections.min(event.getValue()));
        }
    }

    @Subscribe(id = "rowLevelPolicyModelDc", target = Target.DATA_CONTAINER)
    private void onRowLevelPolicyModelDcItemPropertyChange(ItemPropertyChangeEvent<RowLevelPolicyModel> event) {
        String property = event.getProperty();

        if ("type".equals(property)) {
            initFieldsAccessForType();
            resetEntityNameIfNotApplicable();
        }

        if ("entityName".equals(property)
                || "whereClause".equals(property)
                || "script".equals(property)) {
            updateCheckSyntaxButtonEnabledState();
        }
    }

    private void updateCheckSyntaxButtonEnabledState() {
        RowLevelPolicyModel entity = getEditedEntity();
        if (entity.getType() == null) {
            checkSyntaxBtn.setEnabled(false);
            return;
        }

        switch (entity.getType()) {
            case JPQL:
                checkSyntaxBtn.setEnabled(!Strings.isNullOrEmpty(entity.getEntityName())
                        && !Strings.isNullOrEmpty(entity.getWhereClause()));
                break;
            case PREDICATE:
                checkSyntaxBtn.setEnabled(!Strings.isNullOrEmpty(entity.getEntityName())
                        && !Strings.isNullOrEmpty(entity.getScript())
                        && isSecurityDataGroovyEnabled());
                break;
            default:
                checkSyntaxBtn.setEnabled(false);
        }
    }

    private void initFieldsAccessForType() {
        RowLevelPolicyType type = getEditedEntity().getType();
        if (type == null) {
            return;
        }

        switch (type) {
            case JPQL:
                entityNameField.getListDataView().setFilter(this::isJpaEntity);
                actionField.setReadOnly(true);
                actionsField.setReadOnly(true);

                joinClauseField.setVisible(joinClauseVisible);
                whereClauseField.setVisible(whereClauseVisible);
                scriptField.setVisible(false);

                getEditedEntity().setAction(RowLevelPolicyAction.READ);
                actionsField.setValue(Set.of(RowLevelPolicyAction.READ));
                getEditedEntity().setScript(null);
                break;
            case PREDICATE:
                entityNameField.getListDataView().removeFilters();
                actionField.setReadOnly(actionReadOnly);
                actionsField.setReadOnly(actionReadOnly);

                joinClauseField.setVisible(false);
                whereClauseField.setVisible(false);
                scriptField.setVisible(scriptVisible);
                scriptField.setReadOnly(scriptReadOnly || !isSecurityDataGroovyEnabled());

                getEditedEntity().setWhereClause(null);
                getEditedEntity().setJoinClause(null);
                break;
        }
    }

    @Subscribe("checkSyntaxBtn")
    public void onCheckSyntaxBtnClick(ClickEvent<Button> event) {
        RowLevelPolicyType type = getEditedEntity().getType();
        switch (type) {
            case JPQL:
                checkJpqlSyntax();
                break;
            case PREDICATE:
                if (!isSecurityDataGroovyEnabled()) {
                    return;
                }
                checkPredicateSyntax();
                break;
            default:
                throw new IllegalStateException("Unknown type: " + type);
        }
    }

    private void checkJpqlSyntax() {
        String entityName = getEditedEntity().getEntityName();
        String whereClause = getEditedEntity().getWhereClause();

        if (Strings.isNullOrEmpty(entityName) || Strings.isNullOrEmpty(whereClause)) {
            return;
        }

        List<String> errors = getRolePersistence().checkRowLevelJpqlPolicySyntax(
                entityName, joinClauseField.getValue(), whereClause);
        if (errors.isEmpty()) {
            showTestPassedNotification();
        } else {
            Div content = new Div();
            for (String rec : errors) {
                content.add(new Paragraph(rec.toString()));
            }
            showTestFailedNotification(content);
        }
    }

    private void checkPredicateSyntax() {
        String entityName = getEditedEntity().getEntityName();
        String script = getEditedEntity().getScript();

        if (Strings.isNullOrEmpty(entityName) || Strings.isNullOrEmpty(script)) {
            return;
        }

        String error = getRolePersistence().checkRowLevelPredicatePolicySyntax(entityName, script);
        if (error == null) {
            showTestPassedNotification();
        } else {
            showTestFailedNotification(new Span(error));
        }
    }

    @Install(to = "joinClauseField", subject = "suggester")
    public List<Suggestion> joinClauseFieldSuggester(SuggestionContext context) {
        return suggestionSupport.getJoinClauseSuggestions(context,
                getEditedEntity().getEntityName(), getEditedEntity().getWhereClause());
    }

    @Install(to = "whereClauseField", subject = "suggester")
    public List<Suggestion> whereClauseFieldSuggester(SuggestionContext context) {
        return suggestionSupport.getWhereClauseSuggestions(context,
                getEditedEntity().getEntityName(), getEditedEntity().getJoinClause());
    }

    @Install(to = "scriptField", subject = "suggester")
    public List<Suggestion> scriptFieldSuggester(SuggestionContext context) {
        return suggestionSupport.getScriptSuggestions(context, getEditedEntity().getEntityName());
    }

    private void showTestFailedNotification(Component content) {
        dialogs.createMessageDialog()
                .withHeader(messageBundle.getMessage("notification.testFailed.header"))
                .withContent(content)
                .open();
    }

    private void showTestPassedNotification() {
        notifications.create(messageBundle.getMessage("notification.testPassed.message"))
                .show();
    }

    public Map<String, String> getEntityOptionsMap() {
        return metadata.getClasses().stream()
                .collect(Collectors.toMap(
                        MetaClass::getName,
                        this::getEntityCaption,
                        this::throwDuplicateException,
                        TreeMap::new));
    }

    protected String getEntityCaption(MetaClass metaClass) {
        return String.format("%s (%s)", messageTools.getEntityCaption(metaClass), metaClass.getName());
    }

    protected String throwDuplicateException(String v1, String v2) {
        throw new RuntimeException(String.format("Duplicate key for values %s and %s", v1, v2));
    }

    private RolePersistence getRolePersistence() {
        if (rolePersistence == null) {
            throw new IllegalStateException("RolePersistence is not available");
        }
        return rolePersistence;
    }

    private boolean isSecurityDataGroovyEnabled() {
        return coreProperties.isUnsafeRuntimeFeaturesEnabled()
                && environment.getProperty("jmix.security.data.groovy-enabled", Boolean.class, true);
    }

    private void resetEntityNameIfNotApplicable() {
        RowLevelPolicyModel policy = getEditedEntity();
        if (policy.getType() == RowLevelPolicyType.JPQL
                && policy.getEntityName() != null
                && !isJpaEntity(policy.getEntityName())) {
            policy.setEntityName(null);
        }
    }

    private boolean isJpaEntity(String entityName) {
        MetaClass metaClass = metadata.findClass(entityName);
        return metaClass != null && metadataTools.isJpaEntity(metaClass);
    }
}
