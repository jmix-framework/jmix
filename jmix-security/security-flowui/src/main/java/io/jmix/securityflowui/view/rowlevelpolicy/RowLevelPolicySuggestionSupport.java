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

import io.jmix.core.MessageTools;
import io.jmix.core.Messages;
import io.jmix.core.Metadata;
import io.jmix.core.MetadataTools;
import io.jmix.core.annotation.Internal;
import io.jmix.core.metamodel.model.MetaClass;
import io.jmix.core.metamodel.model.MetaProperty;
import io.jmix.core.security.CurrentAuthentication;
import io.jmix.flowui.component.codeeditor.autocomplete.JpqlUiSuggestionProvider;
import io.jmix.flowui.kit.component.codeeditor.autocomplete.Suggester.SuggestionContext;
import io.jmix.flowui.kit.component.codeeditor.autocomplete.Suggestion;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Suggests what to type into the join clause, the where clause and the script of a row-level policy in
 * {@link RowLevelPolicyModelDetailView}: the attributes of the policy's entity after {@code {E}.}, and the parameters
 * that the framework sets after {@code :}.
 */
@Internal
@NullMarked
@Component("sec_RowLevelPolicySuggestionSupport")
public class RowLevelPolicySuggestionSupport {

    private static final Logger log = LoggerFactory.getLogger(RowLevelPolicySuggestionSupport.class);

    protected static final String CURRENT_USER_PARAMETER_PREFIX = "current_user_";
    protected static final String CURRENT_LOCALE_PARAMETER = "current_locale";

    // A parameter being typed: a colon and the start of its name.
    protected static final Pattern PARAMETER_PATTERN = Pattern.compile(":\\w*$");
    // An attribute being typed after a path: a dot and the start of the attribute name.
    protected static final Pattern ATTRIBUTE_PATTERN = Pattern.compile("\\.\\w*$");
    // An attribute of the instance being typed in a Groovy script: {E}, a path of attributes, a dot or a safe
    // navigation operator, and the start of the attribute name.
    protected static final Pattern SCRIPT_ATTRIBUTE_PATTERN =
            Pattern.compile("\\{E}((?:\\??\\.[A-Za-z_$][\\w$]*)*)\\??\\.([\\w$]*)$");
    protected static final Pattern SCRIPT_PATH_SEPARATOR_PATTERN = Pattern.compile("\\??\\.");

    @Autowired
    protected JpqlUiSuggestionProvider jpqlUiSuggestionProvider;
    @Autowired
    protected CurrentAuthentication currentAuthentication;
    @Autowired
    protected Metadata metadata;
    @Autowired
    protected MetadataTools metadataTools;
    @Autowired
    protected MessageTools messageTools;
    @Autowired
    protected Messages messages;

    /**
     * Returns the suggestions for the join clause being edited: the attributes that can be joined after a path such
     * as {@code {E}.}, and the parameters after {@code :}.
     *
     * @param context     the state of the editor of the join clause
     * @param entityName  the name of the policy's entity, or {@code null} if none is chosen
     * @param whereClause the where clause of the policy
     * @return the suggestions, empty if there is nothing to suggest at the cursor
     */
    public List<Suggestion> getJoinClauseSuggestions(SuggestionContext context, @Nullable String entityName,
                                                     @Nullable String whereClause) {
        return getJpqlSuggestions(context, entityName, context.getText(), whereClause, true);
    }

    /**
     * Returns the suggestions for the where clause being edited: the attributes after a path such as {@code {E}.} or
     * an alias of the join clause, and the parameters after {@code :}.
     *
     * @param context    the state of the editor of the where clause
     * @param entityName the name of the policy's entity, or {@code null} if none is chosen
     * @param joinClause the join clause of the policy
     * @return the suggestions, empty if there is nothing to suggest at the cursor
     */
    public List<Suggestion> getWhereClauseSuggestions(SuggestionContext context, @Nullable String entityName,
                                                      @Nullable String joinClause) {
        return getJpqlSuggestions(context, entityName, joinClause, context.getText(), false);
    }

    /**
     * Returns the suggestions for the Groovy script being edited: the attributes after {@code {E}.}, also through
     * a path of references such as {@code {E}.customer?.}.
     *
     * @param context    the state of the editor of the script
     * @param entityName the name of the policy's entity, or {@code null} if none is chosen
     * @return the suggestions, empty if there is nothing to suggest at the cursor
     */
    public List<Suggestion> getScriptSuggestions(SuggestionContext context, @Nullable String entityName) {
        MetaClass metaClass = findMetaClass(entityName);
        if (metaClass == null) {
            return List.of();
        }

        Matcher matcher = SCRIPT_ATTRIBUTE_PATTERN.matcher(getTextBeforeCursor(context));
        if (!matcher.find()) {
            return List.of();
        }

        for (String attribute : SCRIPT_PATH_SEPARATOR_PATTERN.split(matcher.group(1))) {
            if (attribute.isEmpty()) {
                continue;
            }
            MetaProperty property = metaClass.findProperty(attribute);
            if (property == null
                    || !property.getRange().isClass()
                    || property.getRange().getCardinality().isMany()) {
                return List.of();
            }
            metaClass = property.getRange().asClass();
        }

        String attributePrefix = matcher.group(2);
        MetaClass ownerClass = metaClass;
        return metaClass.getProperties().stream()
                .filter(property -> property.getName().startsWith(attributePrefix))
                .sorted(Comparator.comparing(MetaProperty::getName))
                .map(property -> new Suggestion(property.getName(), property.getName(),
                        messageTools.getPropertyCaption(ownerClass, property.getName())))
                .toList();
    }

    protected List<Suggestion> getJpqlSuggestions(SuggestionContext context, @Nullable String entityName,
                                                  @Nullable String joinClause, @Nullable String whereClause,
                                                  boolean isJoinClause) {
        MetaClass metaClass = findMetaClass(entityName);
        if (metaClass == null) {
            return List.of();
        }

        // The JPQL parser would guess what to suggest for any word, entity names included, so the word before the
        // cursor decides whether to ask it.
        String word = getWordBeforeCursor(context);
        if (PARAMETER_PATTERN.matcher(word).find()) {
            return getParameterSuggestions();
        }
        if (!ATTRIBUTE_PATTERN.matcher(word).find()) {
            return List.of();
        }

        try {
            // A blank clause would still be added to the query and break it.
            return jpqlUiSuggestionProvider.getSuggestions(context,
                    StringUtils.trimToNull(joinClause), StringUtils.trimToNull(whereClause),
                    metaClass.getName(), isJoinClause);
        } catch (RuntimeException e) {
            log.debug("Cannot get suggestions for the {} clause of a row-level policy of {}",
                    isJoinClause ? "join" : "where", entityName, e);
            return List.of();
        }
    }

    /**
     * Returns the parameters that the framework sets: the attributes of the current user, except secret and
     * system-level ones, and the locale of the current user.
     */
    protected List<Suggestion> getParameterSuggestions() {
        List<Suggestion> suggestions = new ArrayList<>();

        MetaClass userClass = currentAuthentication.isSet()
                ? metadata.findClass(currentAuthentication.getUser().getClass())
                : null;
        if (userClass != null) {
            userClass.getProperties().stream()
                    .filter(property -> !metadataTools.isSystemLevel(property) && !metadataTools.isSecret(property))
                    .sorted(Comparator.comparing(MetaProperty::getName))
                    .map(property -> {
                        String parameter = CURRENT_USER_PARAMETER_PREFIX + property.getName();
                        return new Suggestion(parameter, parameter,
                                messageTools.getPropertyCaption(userClass, property.getName()));
                    })
                    .forEach(suggestions::add);
        }

        suggestions.add(new Suggestion(CURRENT_LOCALE_PARAMETER, CURRENT_LOCALE_PARAMETER,
                messages.getMessage(RowLevelPolicySuggestionSupport.class, "currentLocale.description")));
        return suggestions;
    }

    @Nullable
    protected MetaClass findMetaClass(@Nullable String entityName) {
        return StringUtils.isEmpty(entityName) ? null : metadata.findClass(entityName);
    }

    protected String getTextBeforeCursor(SuggestionContext context) {
        String text = context.getText();
        return text.substring(0, Math.max(0, Math.min(context.getCursorPosition(), text.length())));
    }

    /**
     * Returns the characters before the cursor up to the nearest whitespace.
     */
    protected String getWordBeforeCursor(SuggestionContext context) {
        String textBeforeCursor = getTextBeforeCursor(context);
        int start = textBeforeCursor.length();
        while (start > 0 && !Character.isWhitespace(textBeforeCursor.charAt(start - 1))) {
            start--;
        }
        return textBeforeCursor.substring(start);
    }
}
