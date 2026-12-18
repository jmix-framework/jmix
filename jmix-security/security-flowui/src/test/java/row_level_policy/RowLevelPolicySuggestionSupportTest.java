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

import io.jmix.flowui.kit.component.codeeditor.autocomplete.Suggester.SuggestionContext;
import io.jmix.flowui.kit.component.codeeditor.autocomplete.Suggestion;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.securityflowui.view.rowlevelpolicy.RowLevelPolicySuggestionSupport;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import test_support.SecurityFlowuiTestConfiguration;
import test_support.TestEntityUserUiAuthenticator;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.tuple;

/**
 * The suggestions are requested as the code editor requests them: for the text of the editor with the cursor at its
 * end. The policies are of the security data entities: a policy references its role, and a role has a collection of
 * policies.
 */
@UiTest(viewBasePackages = {"io.jmix.securityflowui.view", "test_support.view"},
        authenticator = TestEntityUserUiAuthenticator.class)
@SpringBootTest(classes = {SecurityFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
class RowLevelPolicySuggestionSupportTest {

    static final String POLICY_ENTITY = "sec_RowLevelPolicyEntity";
    static final String ROLE_ENTITY = "sec_RowLevelRoleEntity";

    // The identifier before the cursor, which the editor sends as the prefix.
    static final Pattern PREFIX_PATTERN = Pattern.compile("[\\w$]*$");

    @Autowired
    RowLevelPolicySuggestionSupport suggestionSupport;

    @Test
    void whereClause_afterEntityPlaceholder_suggestsAttributesWithTitles() {
        List<Suggestion> suggestions = suggestionSupport.getWhereClauseSuggestions(
                context("{E}.entityName is not null\nand {E}."), POLICY_ENTITY, null);

        assertThat(suggestions)
                .extracting(Suggestion::getDisplayText, Suggestion::getSuggestionText, Suggestion::getDescriptionText)
                .contains(tuple("role", "role", "Role"), tuple("entityName", "entityName", "Entity name"));
    }

    @Test
    void whereClause_pathWithTypedPrefix_suggestsMatchingAttributesOfReference() {
        assertThat(whereSuggestions("{E}.role.co", null)).containsExactly("code");
    }

    @Test
    void whereClause_aliasOfJoinClause_suggestsAttributesOfJoinedEntity() {
        assertThat(whereSuggestions("r.", "join {E}.role r")).contains("code", "name", "rowLevelPolicies");
    }

    @Test
    void whereClause_noAttributePathBeforeCursor_suggestsNothing() {
        assertThat(whereSuggestions("", null)).isEmpty();
        assertThat(whereSuggestions("{E}.entityName = ", null)).isEmpty();
        assertThat(whereSuggestions("{E}.role.code = 'x' and ", null)).isEmpty();
        assertThat(whereSuggestions("{E}.role.\n", null)).isEmpty();
    }

    @Test
    void whereClause_blankJoinClause_isIgnored() {
        assertThat(whereSuggestions("{E}.ro", "\n ")).containsExactly("role");
    }

    @Test
    void whereClause_invalidJoinClause_doesNotFail() {
        assertThatCode(() -> whereSuggestions("{E}.", "join {E}.unknown u (")).doesNotThrowAnyException();
    }

    @Test
    void whereClause_parameter_suggestsAttributesOfCurrentUserAndLocale() {
        List<Suggestion> suggestions = suggestionSupport.getWhereClauseSuggestions(
                context("{E}.createdBy = :"), POLICY_ENTITY, null);

        // The password of the user is system-level, and session attributes are not known in advance.
        assertThat(suggestions)
                .extracting(Suggestion::getDisplayText)
                .containsExactlyInAnyOrder("current_user_id", "current_user_version", "current_user_username",
                        "current_locale");
        assertThat(suggestions)
                .extracting(Suggestion::getSuggestionText, Suggestion::getDescriptionText)
                .contains(tuple("current_user_username", "Login name"));
    }

    @Test
    void whereClause_parameterWithTypedPrefixAfterOperator_suggestsParameters() {
        assertThat(whereSuggestions("{E}.createdBy=:current_u", null)).contains("current_user_username");
    }

    @Test
    void joinClause_afterEntityPlaceholder_suggestsReferencesAndCollectionsOnly() {
        assertThat(joinSuggestions("join {E}.", POLICY_ENTITY, null)).containsExactly("role");
        assertThat(joinSuggestions("left join {E}.", ROLE_ENTITY, "\n")).containsExactly("rowLevelPolicies");
    }

    @Test
    void script_afterEntityPlaceholder_suggestsAttributesWithTitles() {
        List<Suggestion> suggestions = suggestionSupport.getScriptSuggestions(context("!{E}."), POLICY_ENTITY);

        assertThat(suggestions)
                .extracting(Suggestion::getDisplayText, Suggestion::getSuggestionText, Suggestion::getDescriptionText)
                .contains(tuple("role", "role", "Role"), tuple("entityName", "entityName", "Entity name"));
    }

    @Test
    void script_pathThroughReference_suggestsAttributesOfReference() {
        assertThat(scriptSuggestions("{E}.role?.co", POLICY_ENTITY)).containsExactly("code");
        assertThat(scriptSuggestions("def role = {E}?.role.", POLICY_ENTITY)).contains("code", "name");
    }

    @Test
    void script_pathThroughAttributeOtherThanReference_suggestsNothing() {
        assertThat(scriptSuggestions("{E}.entityName.", POLICY_ENTITY)).isEmpty();
        assertThat(scriptSuggestions("{E}.rowLevelPolicies.", ROLE_ENTITY)).isEmpty();
        assertThat(scriptSuggestions("{E}.unknown.", POLICY_ENTITY)).isEmpty();
    }

    @Test
    void script_noEntityPlaceholderBeforeCursor_suggestsNothing() {
        assertThat(scriptSuggestions("applicationContext.", POLICY_ENTITY)).isEmpty();
        assertThat(scriptSuggestions("{E}.role != null && ", POLICY_ENTITY)).isEmpty();
    }

    @Test
    void noOrUnknownEntity_suggestsNothing() {
        assertThat(whereSuggestions("{E}.", null, null)).isEmpty();
        assertThat(joinSuggestions("join {E}.", "unknown_Entity", null)).isEmpty();
        assertThat(scriptSuggestions("{E}.", null)).isEmpty();
    }

    List<String> whereSuggestions(String text, @Nullable String joinClause) {
        return whereSuggestions(text, POLICY_ENTITY, joinClause);
    }

    List<String> whereSuggestions(String text, @Nullable String entityName, @Nullable String joinClause) {
        return displayTexts(suggestionSupport.getWhereClauseSuggestions(context(text), entityName, joinClause));
    }

    List<String> joinSuggestions(String text, @Nullable String entityName, @Nullable String whereClause) {
        return displayTexts(suggestionSupport.getJoinClauseSuggestions(context(text), entityName, whereClause));
    }

    List<String> scriptSuggestions(String text, @Nullable String entityName) {
        return displayTexts(suggestionSupport.getScriptSuggestions(context(text), entityName));
    }

    SuggestionContext context(String text) {
        Matcher matcher = PREFIX_PATTERN.matcher(text);
        String prefix = matcher.find() ? matcher.group() : "";
        return new SuggestionContext(text, text.length(), prefix);
    }

    List<String> displayTexts(List<Suggestion> suggestions) {
        return suggestions.stream()
                .map(Suggestion::getDisplayText)
                .toList();
    }
}
