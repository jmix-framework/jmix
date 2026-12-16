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
import io.jmix.data.impl.jpql.tree.JoinVariableNode;
import io.jmix.data.impl.jpql.tree.PathNode;
import org.antlr.runtime.RecognitionException;
import org.antlr.runtime.tree.CommonTree;
import org.antlr.runtime.tree.Tree;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Checks that every join of the query, subqueries included, either follows an association or relates the entity it
 * names in an {@code ON} condition. An entity join without one ({@code join Order o}) pairs every row with every
 * record of that entity, so the query would run and silently compute its result over a cartesian product.
 */
@Component("aitls_EntityJoinValidator")
public class EntityJoinValidator implements JpqlResultValidator, Ordered {

    public static final String ENTITY_JOIN_NO_CONDITION_CODE = "entityJoin.noCondition";
    public static final String ENTITY_JOIN_NO_CONDITION_GUIDANCE = "Join an association of the root or of a joined"
            + " entity, for example join c.orders o. When only the joined entity holds the reference, relate it in an"
            + " ON condition, for example join Order o on o.customer = c, or select from that entity and join its"
            + " reference.";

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

        List<JoinVariableNode> joins = new ArrayList<>();
        collectEntityJoinsWithoutCondition(tree, joins);

        List<JpqlValidationIssue> issues = new ArrayList<>(joins.size());
        for (JoinVariableNode join : joins) {
            issues.add(new JpqlValidationIssue(ENTITY_JOIN_NO_CONDITION_CODE,
                    "Entity join without an ON condition: " + joinText(join), ENTITY_JOIN_NO_CONDITION_GUIDANCE));
        }
        return issues;
    }

    protected void collectEntityJoinsWithoutCondition(Tree node, List<JoinVariableNode> joins) {
        if (node instanceof JoinVariableNode join && isEntityJoinWithoutCondition(join)) {
            joins.add(join);
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            collectEntityJoinsWithoutCondition(node.getChild(i), joins);
        }
    }

    protected boolean isEntityJoinWithoutCondition(JoinVariableNode join) {
        // The first child is what the join reaches: a path (`c.orders`, `treat(o.customer as X)`) or an entity name.
        // The ON condition, if there is one, follows it.
        return join.getChildCount() == 1 && !(join.getChild(0) instanceof PathNode);
    }

    protected String joinText(JoinVariableNode join) {
        return join.getJoinSpec() + " " + join.getChild(0).getText() + " " + join.getVariableName();
    }

    @Override
    public int getOrder() {
        return JmixOrder.HIGHEST_PRECEDENCE + 1050;
    }
}
