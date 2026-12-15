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

package io.jmix.reports.libintegration;

import io.jmix.core.Metadata;
import io.jmix.core.annotation.Internal;
import io.jmix.core.metamodel.model.MetaClass;
import io.jmix.core.metamodel.model.MetaPropertyPath;
import io.jmix.data.QueryParser;
import io.jmix.reports.llm.LlmQueryParameterNames;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads what the select clause of a JPQL query returns, for the data sets that execute their query through
 * {@code DataManager}: a value load hands its columns back by position and masks the attributes the current user
 * may not read column by column, so what a query selects decides whether that can be done right.
 */
@Internal
@NullMarked
public final class JpqlSelectClauseUtils {

    private static final Pattern SELECT_PATTERN = Pattern.compile("\\s*select\\s+(distinct\\s+)?",
            Pattern.CASE_INSENSITIVE);
    private static final String ALIAS = "(as)?(\"[^\"]*\"|[\\w$]+)?";
    private static final Pattern ALIAS_PATTERN = Pattern.compile(ALIAS, Pattern.CASE_INSENSITIVE);
    private static final Pattern OBJECT_PATTERN = Pattern.compile("object\\(([\\w$]+)\\)" + ALIAS,
            Pattern.CASE_INSENSITIVE);
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");

    private JpqlSelectClauseUtils() {
    }

    /**
     * Names what a query selects whole instead of as a value: a column that is a variable alias
     * ({@code select p}) or its {@code object()}, or a column that is a path the data model says ends in a class
     * ({@code select g.publisher}, an embeddable too). Each hands back the entity itself, whose denied attributes
     * then read fine — masking is applied to the selected column, and the column here is the entity. A path to an
     * entity that is only a part of a column, as in {@code count(g.publisher)}, or that stands in the select clause
     * of a subquery yields values and is not named.
     * <p>
     * A property the entity does not have is deliberately not treated as one: {@code select p.noSuchAttribute} is a
     * query against another data model, which has its own and better failure.
     *
     * @param parser           parser of the query
     * @param entityValuedPath describes a selected path that ends in an entity or an embeddable, see
     *                         {@link #entityValuedPathOf}
     * @return description of each column selected whole, empty when the query selects values only
     */
    public static List<String> selectedEntities(QueryParser parser,
                                                Function<QueryParser.QueryPath, @Nullable String> entityValuedPath) {
        List<String> columns = parser.getSelectedExpressionsList().stream()
                .map(LlmQueryParameterNames::stripStringLiterals)
                .map(expression -> unwrap(WHITESPACE_PATTERN.matcher(expression).replaceAll("")))
                .toList();
        List<String> selected = new ArrayList<>();
        for (String column : columns) {
            Matcher object = OBJECT_PATTERN.matcher(column);
            if (object.matches()) {
                addOnce(selected, "object(" + object.group(1) + ")");
            }
        }

        for (QueryParser.QueryPath path : parser.getQueryPaths()) {
            int column = path.getSelectedItemIndex();
            if (column < 0 || !isWholeColumn(path.getFullPath(), columns.get(column))) {
                continue;
            }

            String selectedWhole = path.getPropertyPath().equals(path.getVariableName())
                    ? path.getEntityName()
                    : entityValuedPath.apply(path);
            if (selectedWhole != null) {
                addOnce(selected, selectedWhole);
            }
        }
        return selected;
    }

    /**
     * Returns the description of a selected path that ends in an entity or an embeddable, or {@code null} when it
     * ends in a value or cannot be placed in the data model at all.
     *
     * @param path     selected path
     * @param metadata metadata to place the path in
     * @return description of the path, or {@code null} for a path ending in a value
     */
    @Nullable
    public static String entityValuedPathOf(QueryParser.QueryPath path, Metadata metadata) {
        MetaClass entity = metadata.findClass(path.getEntityName());
        if (entity == null) {
            return null;
        }

        MetaPropertyPath propertyPath = entity.getPropertyPath(path.getPropertyPath());
        if (propertyPath == null || !propertyPath.getRange().isClass()) {
            return null;
        }
        return path.getVariableName() + "." + path.getPropertyPath()
                + " (" + propertyPath.getRange().asClass().getName() + ")";
    }

    /**
     * Counts the values the select clause of a query returns, by its top-level commas.
     *
     * @param jpql query text
     * @return number of selected values
     */
    public static int countSelectedValues(String jpql) {
        String text = LlmQueryParameterNames.stripStringLiterals(jpql);
        Matcher select = SELECT_PATTERN.matcher(text);
        int start = select.lookingAt() ? select.end() : 0;

        int count = 1;
        int depth = 0;
        for (int i = start; i < text.length(); i++) {
            char character = text.charAt(i);
            if (character == '(') {
                depth++;
            } else if (character == ')') {
                depth--;
            } else if (depth == 0 && character == ',') {
                count++;
            } else if (depth == 0 && isFromKeywordAt(text, i)) {
                break;
            }
        }
        return count;
    }

    /**
     * Tells whether a column is the path itself, with or without an alias. The parser renders a column without its
     * whitespace between a path and an alias written without {@code as} ({@code g.publisher p} comes as
     * {@code g.publisherp}), so the column is compared with its whitespace removed.
     */
    private static boolean isWholeColumn(String path, String column) {
        return column.startsWith(path) && ALIAS_PATTERN.matcher(column.substring(path.length())).matches();
    }

    /**
     * Removes the parentheses a column starts with, keeping its alias: {@code (g.publisher)} hands back the entity
     * just as {@code g.publisher} does.
     */
    private static String unwrap(String column) {
        String unwrapped = column;
        while (unwrapped.startsWith("(")) {
            int depth = 0;
            int closing = -1;
            for (int i = 0; i < unwrapped.length() && closing < 0; i++) {
                if (unwrapped.charAt(i) == '(') {
                    depth++;
                } else if (unwrapped.charAt(i) == ')' && --depth == 0) {
                    closing = i;
                }
            }
            if (closing < 0) {
                break;
            }
            unwrapped = unwrapped.substring(1, closing) + unwrapped.substring(closing + 1);
        }
        return unwrapped;
    }

    private static void addOnce(List<String> list, String value) {
        if (!list.contains(value)) {
            list.add(value);
        }
    }

    private static boolean isFromKeywordAt(String text, int index) {
        return text.regionMatches(true, index, "from", 0, 4)
                && (index == 0 || !isPartOfName(text.charAt(index - 1)))
                && (index + 4 == text.length() || !isPartOfName(text.charAt(index + 4)));
    }

    private static boolean isPartOfName(char character) {
        return Character.isLetterOrDigit(character) || character == '_' || character == '$' || character == '.';
    }
}
