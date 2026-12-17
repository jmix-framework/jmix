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

package io.jmix.aitools.dataload.validation.validator;

import io.jmix.aitools.dataload.execution.GeneratedJpqlResult;
import io.jmix.aitools.dataload.validation.JpqlResultValidator;
import io.jmix.aitools.dataload.validation.JpqlValidationIssue;
import io.jmix.core.JmixOrder;
import io.jmix.data.impl.jpql.Parser;
import io.jmix.data.impl.jpql.tree.FromNode;
import io.jmix.data.impl.jpql.tree.IdentificationVariableNode;
import io.jmix.data.impl.jpql.tree.JoinVariableNode;
import io.jmix.data.impl.jpql.tree.PathNode;
import org.antlr.runtime.RecognitionException;
import org.antlr.runtime.tree.CommonTree;
import org.antlr.runtime.tree.Tree;
import org.jspecify.annotations.Nullable;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Checks that every join of the query, subqueries included, either follows an association or relates the entity it
 * names in an {@code ON} condition, and that no entity is declared after a comma ({@code from Customer c, Order o}).
 * Such a join without a stated relation pairs every row with every record of the entity, so the query would run and
 * silently compute its result over a cartesian product. A comma declaration is rejected even when the {@code where}
 * clause relates the entity: {@code ON} is where a join states its relation.
 */
@Component("aitls_EntityJoinValidator")
public class EntityJoinValidator implements JpqlResultValidator, Ordered {

    public static final String ENTITY_JOIN_NO_CONDITION_CODE = "entityJoin.noCondition";
    public static final String ENTITY_JOIN_NO_CONDITION_GUIDANCE = "Join an association of the root or of a joined"
            + " entity, for example join c.orders o. When only the joined entity holds the reference, relate it in an"
            + " ON condition, for example join Order o on o.customer = c, or select from that entity and join its"
            + " reference.";
    public static final String ENTITY_JOIN_COMMA_CODE = "entityJoin.comma";
    public static final String ENTITY_JOIN_COMMA_GUIDANCE = "Declare the entity with a join instead of a comma: join an"
            + " association of the root or of a joined entity, for example join c.orders o, or join the entity with"
            + " an ON condition that relates it, for example join Order o on o.customer = c. Move a condition that"
            + " relates the entity from the where clause to ON.";

    @Override
    public List<JpqlValidationIssue> validate(GeneratedJpqlResult result) {
        String jpql = result.getJpql();
        if (jpql.isBlank()) {
            return List.of();
        }

        CommonTree tree;
        try {
            tree = Parser.parse(jpql, true);
        } catch (RecognitionException | RuntimeException e) {
            // Unreadable JPQL is reported by JpqlSyntaxValidator.
            return List.of();
        }

        List<JpqlValidationIssue> issues = new ArrayList<>();
        collectIssues(tree, issues);
        return issues;
    }

    protected void collectIssues(Tree node, List<JpqlValidationIssue> issues) {
        if (node instanceof FromNode) {
            // The first source declares the root; an entity declared in any later one is joined by a comma.
            for (int i = 1; i < node.getChildCount(); i++) {
                IdentificationVariableNode entity = findEntityDeclaration(node.getChild(i));
                if (entity != null) {
                    issues.add(new JpqlValidationIssue(ENTITY_JOIN_COMMA_CODE,
                            "Entity declared after a comma: " + entityText(entity), ENTITY_JOIN_COMMA_GUIDANCE));
                }
            }
        }
        if (node instanceof JoinVariableNode join && isEntityJoinWithoutCondition(join)) {
            issues.add(new JpqlValidationIssue(ENTITY_JOIN_NO_CONDITION_CODE,
                    "Entity join without an ON condition: " + joinText(join), ENTITY_JOIN_NO_CONDITION_GUIDANCE));
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            collectIssues(node.getChild(i), issues);
        }
    }

    /**
     * Finds the entity a FROM source declares by its name ({@code Order o}), as opposed to a collection member
     * ({@code in(c.orders) o}) or a path of an outer variable in a subquery ({@code c.orders o}).
     *
     * @param source one source of a FROM clause
     * @return the entity declaration, or {@code null} if the source declares none or declares it without a variable,
     * which JpqlSyntaxValidator reports
     */
    @Nullable
    protected IdentificationVariableNode findEntityDeclaration(Tree source) {
        if (source instanceof IdentificationVariableNode entity) {
            return entity.getVariableName() != null ? entity : null;
        }
        if (source instanceof JoinVariableNode) {
            // A subquery in an ON condition declares its own entities.
            return null;
        }
        for (int i = 0; i < source.getChildCount(); i++) {
            IdentificationVariableNode entity = findEntityDeclaration(source.getChild(i));
            if (entity != null) {
                return entity;
            }
        }
        return null;
    }

    protected boolean isEntityJoinWithoutCondition(JoinVariableNode join) {
        // The first child is what the join reaches: a path (`c.orders`, `treat(o.customer as X)`) or an entity name.
        // The ON condition, if there is one, follows it. A join without a variable is left to JpqlSyntaxValidator.
        return join.getVariableName() != null
                && join.getChildCount() == 1
                && !(join.getChild(0) instanceof PathNode);
    }

    protected String joinText(JoinVariableNode join) {
        return join.getJoinSpec() + " " + join.getChild(0).getText() + " " + join.getVariableName();
    }

    protected String entityText(IdentificationVariableNode entity) {
        return entity.getEntityNameFromQuery() + " " + entity.getVariableName();
    }

    @Override
    public int getOrder() {
        return JmixOrder.HIGHEST_PRECEDENCE + 1050;
    }
}
