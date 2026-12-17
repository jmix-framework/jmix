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
import io.jmix.core.impl.QueryParamValuesManager;
import io.jmix.aitools.dataload.execution.GeneratedJpqlParameter;
import io.jmix.aitools.dataload.execution.GeneratedJpqlResult;
import io.jmix.aitools.dataload.validation.JpqlResultValidator;
import io.jmix.aitools.dataload.validation.JpqlValidationIssue;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;

import java.util.*;

import static io.jmix.aitools.dataload.validation.validator.JpqlValidatorSupport.UNDECLARED_APPLICATION_PARAMETERS;
import static io.jmix.aitools.dataload.validation.validator.JpqlValidatorSupport.referencedParameters;

/**
 * Checks that the JPQL named parameters and the declared parameters match — flagging both
 * parameters used in the query but missing from the declaration, and declared parameters that the
 * query never uses.
 * <p>
 * Of the parameters whose value the application supplies, only those in
 * {@link JpqlValidatorSupport#UNDECLARED_APPLICATION_PARAMETERS} may be referenced, and without a declaration. Any
 * other one may not be referenced at all, since its value bypasses the current user's permissions. A declared one is
 * always rejected: row-level policies refer to those, and a declared value would take the place of the application's.
 */
@Component("aitls_ParametersValidator")
public class ParametersValidator implements JpqlResultValidator, Ordered {

    public static final String PARAMETER_MISSING_CODE = "parameter.missingInDto";
    public static final String PARAMETER_MISSING_GUIDANCE = "Ensure every named JPQL parameter is declared in the" +
            " parameters array.";

    public static final String PARAMETER_UNUSED_CODE = "parameter.unusedInJpql";
    public static final String PARAMETER_UNUSED_GUIDANCE = "Remove parameters that are not used in the JPQL text.";

    public static final String PARAMETER_RESERVED_CODE = "parameter.reserved";
    public static final String PARAMETER_RESERVED_GUIDANCE = "The application supplies the value of this parameter."
            + " To use the application's value, remove its entry from the parameters array and keep its :name"
            + " reference in the query text. To pass a value of your own, give the parameter another name, the same"
            + " in the query text and in the parameters array.";
    public static final String PARAMETER_RESERVED_RENAME_GUIDANCE = "The application supplies the value of this"
            + " parameter. To pass a value of your own, give the parameter another name, the same in the query text"
            + " and in the parameters array.";

    public static final String PARAMETER_NOT_ALLOWED_CODE = "parameter.notAllowed";
    public static final String PARAMETER_NOT_ALLOWED_GUIDANCE = "The application supplies the value of this"
            + " parameter, and a query may not reference it. To pass a value of your own, replace its :name"
            + " reference with a parameter of another name and declare that one in the parameters array. Otherwise,"
            + " remove it from the query. Of the parameters the application supplies, only :current_user_id,"
            + " :current_user_username and :current_locale may be referenced, without declaring them.";

    @Autowired
    protected QueryParamValuesManager queryParamValuesManager;

    @Override
    public List<JpqlValidationIssue> validate(GeneratedJpqlResult result) {
        String jpql = result.getJpql();
        if (jpql == null || jpql.isBlank()) {
            return List.of();
        }

        List<JpqlValidationIssue> issues = new ArrayList<>();

        Set<String> jpqlParameters = referencedParameters(jpql);
        Set<String> dtoParameters = new LinkedHashSet<>();
        for (GeneratedJpqlParameter parameter : result.getParameters()) {
            dtoParameters.add(parameter.getName());
        }

        for (String parameterName : jpqlParameters) {
            if (dtoParameters.contains(parameterName)) {
                continue;
            }
            if (!queryParamValuesManager.supports(parameterName)) {
                issues.add(new JpqlValidationIssue(PARAMETER_MISSING_CODE,
                        "JPQL parameter is missing in DTO parameters: " + parameterName,
                        PARAMETER_MISSING_GUIDANCE));
            } else if (!UNDECLARED_APPLICATION_PARAMETERS.contains(parameterName)) {
                issues.add(new JpqlValidationIssue(PARAMETER_NOT_ALLOWED_CODE,
                        "Parameter cannot be used in a query: " + parameterName, PARAMETER_NOT_ALLOWED_GUIDANCE));
            }
        }

        for (String parameterName : dtoParameters) {
            if (!jpqlParameters.contains(parameterName)) {
                issues.add(new JpqlValidationIssue(PARAMETER_UNUSED_CODE,
                        "DTO parameter is not used in JPQL: " + parameterName, PARAMETER_UNUSED_GUIDANCE));
            }
        }

        for (String parameterName : dtoParameters) {
            if (queryParamValuesManager.supports(parameterName)) {
                issues.add(new JpqlValidationIssue(PARAMETER_RESERVED_CODE,
                        "Parameter is reserved: " + parameterName,
                        UNDECLARED_APPLICATION_PARAMETERS.contains(parameterName)
                                ? PARAMETER_RESERVED_GUIDANCE
                                : PARAMETER_RESERVED_RENAME_GUIDANCE));
            }
        }

        return issues;
    }

    @Override
    public int getOrder() {
        return JmixOrder.HIGHEST_PRECEDENCE + 1200;
    }
}
