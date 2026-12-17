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

package io.jmix.aitools.dataload.repair;

import io.jmix.aitools.AiToolsDataLoadProperties;
import io.jmix.aitools.dataload.execution.GeneratedJpqlParameter;
import io.jmix.aitools.dataload.execution.JpqlExecutionRequest;
import io.jmix.aitools.dataload.execution.GeneratedJpqlResult;
import io.jmix.aitools.dataload.validation.JpqlValidationResult;
import io.jmix.aitools.dataload.validation.JpqlValidationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

/**
 * Repairs an invalid query by running the configured {@link JpqlRepairer}, re-validating after each
 * attempt until the query becomes valid, an attempt returns the query unchanged, or the attempt limit is reached.
 * <p>
 * If no {@code JpqlRepairer} bean is available, the query is returned unchanged.
 */
@Component("aitls_JpqlRepairService")
public class JpqlRepairService {

    private static final Logger log = LoggerFactory.getLogger(JpqlRepairService.class);

    @Autowired
    protected AiToolsDataLoadProperties dataLoadProperties;

    @Autowired
    protected JpqlValidationService jpqlValidationService;

    @Autowired
    protected ObjectProvider<JpqlRepairer> jpqlRepairerProvider;

    /**
     * Repairs the query if its validation failed, using the configured maximum number of attempts.
     *
     * @param executionRequest    original execution request
     * @param generatedJpqlResult current query draft
     * @param validationResult    validation result of the current draft
     * @return repair result; the query is returned unchanged if it is already valid
     * @see AiToolsDataLoadProperties#getMaxRepairAttempts()
     */
    public JpqlRepairResult repairIfNeeded(JpqlExecutionRequest executionRequest,
                                           GeneratedJpqlResult generatedJpqlResult,
                                           JpqlValidationResult validationResult) {
        return repairIfNeeded(executionRequest, generatedJpqlResult, validationResult,
                dataLoadProperties.getMaxRepairAttempts());
    }

    /**
     * Repairs the query if its validation failed, retrying up to {@code maxRepairAttempts} times.
     * <p>
     * Repairing stops early when an attempt returns the same query and parameters it was given; that attempt's
     * result, with its warnings, is returned as the final one.
     * <p>
     * The query is returned unchanged (with {@code repaired = false}) if it is already valid, if
     * {@code maxRepairAttempts} is not positive, or if no {@link JpqlRepairer} bean is available.
     *
     * @param executionRequest    original execution request
     * @param generatedJpqlResult current query draft
     * @param validationResult    validation result of the current draft
     * @param maxRepairAttempts   maximum number of repair attempts
     * @return repair result with the final query draft and its validation result
     */
    public JpqlRepairResult repairIfNeeded(JpqlExecutionRequest executionRequest,
                                           GeneratedJpqlResult generatedJpqlResult,
                                           JpqlValidationResult validationResult,
                                           int maxRepairAttempts) {
        if (validationResult.isValid() || maxRepairAttempts <= 0) {
            return new JpqlRepairResult(generatedJpqlResult, validationResult, 0, false);
        }

        JpqlRepairer repairer = jpqlRepairerProvider.getIfAvailable();
        if (repairer == null) {
            return new JpqlRepairResult(generatedJpqlResult, validationResult, 0, false);
        }

        GeneratedJpqlResult currentResult = generatedJpqlResult;
        JpqlValidationResult currentValidation = validationResult;

        for (int attempt = 1; attempt <= maxRepairAttempts; attempt++) {
            GeneratedJpqlResult repairedResult = repairer.repair(
                    new JpqlRepairRequest(executionRequest, currentResult, currentValidation, attempt,
                            generatedJpqlResult, validationResult));
            if (repairedResult == null) {
                return new JpqlRepairResult(currentResult, currentValidation, attempt, true);
            }

            log.debug("JPQL repair attempt {} produced: {}", attempt, repairedResult.getJpql());

            if (isSameQuery(currentResult, repairedResult)) {
                // Another attempt would get the same query and issues, so it has nothing new to act on: it is a
                // retry for luck, and pressing for a change invites one that alters the meaning of the query.
                return new JpqlRepairResult(repairedResult, currentValidation, attempt, true);
            }

            currentResult = repairedResult;
            currentValidation = jpqlValidationService.validate(currentResult);

            if (currentValidation.isValid()) {
                return new JpqlRepairResult(currentResult, currentValidation, attempt, true);
            }
        }

        return new JpqlRepairResult(currentResult, currentValidation, maxRepairAttempts, true);
    }

    protected boolean isSameQuery(GeneratedJpqlResult draft, GeneratedJpqlResult repaired) {
        List<GeneratedJpqlParameter> draftParameters = draft.getParameters();
        List<GeneratedJpqlParameter> repairedParameters = repaired.getParameters();
        if (!Objects.equals(draft.getJpql(), repaired.getJpql())
                || draftParameters.size() != repairedParameters.size()) {
            return false;
        }
        for (int i = 0; i < draftParameters.size(); i++) {
            GeneratedJpqlParameter draftParameter = draftParameters.get(i);
            GeneratedJpqlParameter repairedParameter = repairedParameters.get(i);
            if (!Objects.equals(draftParameter.getName(), repairedParameter.getName())
                    || !Objects.equals(draftParameter.getType(), repairedParameter.getType())
                    || !Objects.equals(draftParameter.getValue(), repairedParameter.getValue())) {
                return false;
            }
        }
        return true;
    }
}
