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

import io.jmix.core.JmixOrder;
import io.jmix.data.QueryTransformerFactory;
import io.jmix.aitools.dataload.execution.GeneratedJpqlResult;
import io.jmix.aitools.dataload.validation.JpqlValidationIssue;
import io.jmix.aitools.dataload.validation.JpqlResultValidator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Checks that the query is syntactically valid JPQL by parsing it. A join that names an unknown entity fails the
 * parser too, but that is reported by {@link UsedEntitiesValidator} as an unknown entity.
 */
@Component("aitls_JpqlSyntaxValidator")
public class JpqlSyntaxValidator implements JpqlResultValidator, Ordered {

    public static final String JPQL_SYNTAX_INVALID_CODE = "jpql.syntax.invalid";
    public static final String JPQL_SYNTAX_INVALID_GUIDANCE = "Rewrite the JPQL into valid JPQL syntax only. Do not" +
            " keep SQL keywords or malformed JPQL fragments.";

    @Autowired(required = false)
    protected QueryTransformerFactory queryTransformerFactory;

    @Override
    public List<JpqlValidationIssue> validate(GeneratedJpqlResult result) {
        String jpql = result.getJpql();
        if (jpql == null || jpql.isBlank() || queryTransformerFactory == null) {
            return List.of();
        }

        try {
            queryTransformerFactory.parser(jpql).getEntityName();
        } catch (RuntimeException e) {
            if (JpqlValidatorSupport.failsOnlyOnUnknownJoinedEntities(e)) {
                // A name to correct from the data model, not a syntax to rewrite: UsedEntitiesValidator reports it.
                return List.of();
            }
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            return List.of(new JpqlValidationIssue(JPQL_SYNTAX_INVALID_CODE,
                    "Invalid JPQL syntax: " + cause.getMessage(), JPQL_SYNTAX_INVALID_GUIDANCE));
        }
        return List.of();
    }

    @Override
    public int getOrder() {
        return JmixOrder.HIGHEST_PRECEDENCE + 700;
    }
}
