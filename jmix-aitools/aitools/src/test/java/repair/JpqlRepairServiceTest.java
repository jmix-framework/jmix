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

package repair;

import io.jmix.aitools.dataload.execution.JpqlExecutionRequest;
import io.jmix.aitools.dataload.execution.GeneratedJpqlParameter;
import io.jmix.aitools.dataload.execution.GeneratedJpqlResult;
import io.jmix.aitools.dataload.repair.JpqlRepairRequest;
import io.jmix.aitools.dataload.repair.JpqlRepairResult;
import io.jmix.aitools.dataload.repair.JpqlRepairService;
import io.jmix.aitools.dataload.repair.JpqlRepairer;
import io.jmix.aitools.dataload.validation.JpqlValidationResult;
import io.jmix.aitools.dataload.validation.JpqlValidationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import test_support.AiToolsTestConfiguration;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = {AiToolsTestConfiguration.class, JpqlRepairServiceTest.TestConfiguration.class})
class JpqlRepairServiceTest {

    @Autowired
    JpqlRepairService jpqlRepairService;

    @Autowired
    JpqlValidationService jpqlValidationService;

    @Test
    @DisplayName("Repairs invalid result on the first successful attempt")
    void testRepairsInvalidResult() {
        JpqlExecutionRequest executionRequest = executionRequest("repair once");
        GeneratedJpqlResult invalidResult = invalidResult();
        JpqlValidationResult validationResult = jpqlValidationService.validate(invalidResult);

        JpqlRepairResult repairResult = jpqlRepairService.repairIfNeeded(executionRequest, invalidResult, validationResult);

        assertTrue(repairResult.isRepaired());
        assertEquals(1, repairResult.getRepairAttempts());
        assertTrue(repairResult.getValidationResult().isValid());
        assertEquals("select e.number as n from aitls_Order e where e.customer.name like :customerName",
                repairResult.getGeneratedJpqlResult().getJpql());
    }

    @Test
    @DisplayName("Stops repairing when repairer returns null")
    void testStopsWhenRepairerReturnsNull() {
        JpqlExecutionRequest executionRequest = executionRequest("return null");
        GeneratedJpqlResult invalidResult = invalidResult();
        JpqlValidationResult validationResult = jpqlValidationService.validate(invalidResult);

        JpqlRepairResult repairResult = jpqlRepairService.repairIfNeeded(executionRequest, invalidResult, validationResult);

        assertTrue(repairResult.isRepaired());
        assertEquals(1, repairResult.getRepairAttempts());
        assertFalse(repairResult.getValidationResult().isValid());
        assertEquals(invalidResult.getJpql(), repairResult.getGeneratedJpqlResult().getJpql());
    }

    @Test
    @DisplayName("Respects max repair attempts when result stays invalid")
    void testRespectsMaxRepairAttempts() {
        JpqlExecutionRequest executionRequest = executionRequest("always invalid");
        GeneratedJpqlResult invalidResult = invalidResult();
        JpqlValidationResult validationResult = jpqlValidationService.validate(invalidResult);

        JpqlRepairResult repairResult = jpqlRepairService.repairIfNeeded(executionRequest, invalidResult, validationResult, 2);

        assertTrue(repairResult.isRepaired());
        assertEquals(2, repairResult.getRepairAttempts());
        assertFalse(repairResult.getValidationResult().isValid());
        assertEquals("select e.number as n from aitls_Order e where e.customer.fullTitle2 like :customerName",
                repairResult.getGeneratedJpqlResult().getJpql());
    }

    @Test
    @DisplayName("Passes the original query and its validation result to a later attempt")
    void testPassesOriginalQueryToLaterAttempt() {
        JpqlExecutionRequest executionRequest = executionRequest("record original");
        GeneratedJpqlResult invalidResult = invalidResult();
        JpqlValidationResult validationResult = jpqlValidationService.validate(invalidResult);

        jpqlRepairService.repairIfNeeded(executionRequest, invalidResult, validationResult, 2);

        JpqlRepairRequest secondAttempt = TestConfiguration.LAST_REQUEST.get();
        assertEquals(2, secondAttempt.getAttempt());
        assertEquals("select e.number as n from aitls_Order e where e.customer.fullTitle1 like :customerName",
                secondAttempt.getGeneratedJpqlResult().getJpql());
        assertEquals(invalidResult.getJpql(), secondAttempt.getOriginalGeneratedJpqlResult().getJpql());
        assertEquals(validationResult.getIssues(), secondAttempt.getOriginalValidationResult().getIssues());
    }

    @Test
    @DisplayName("Stops repairing when repairer returns the query unchanged")
    void testStopsWhenRepairerKeepsQueryUnchanged() {
        // The repairer keeps a name that has no counterpart in the schema; a further attempt would replace it.
        JpqlExecutionRequest executionRequest = executionRequest("keep unchanged");
        GeneratedJpqlResult invalidResult = invalidResult();
        JpqlValidationResult validationResult = jpqlValidationService.validate(invalidResult);

        JpqlRepairResult repairResult = jpqlRepairService.repairIfNeeded(executionRequest, invalidResult, validationResult, 2);

        assertTrue(repairResult.isRepaired());
        assertEquals(1, repairResult.getRepairAttempts());
        assertFalse(repairResult.getValidationResult().isValid());
        assertEquals(invalidResult.getJpql(), repairResult.getGeneratedJpqlResult().getJpql());
        assertEquals(List.of("The requested data is not available"),
                repairResult.getGeneratedJpqlResult().getWarnings());
    }

    @Test
    @DisplayName("Does not call repairer for already valid result")
    void testSkipsRepairForValidResult() {
        JpqlExecutionRequest executionRequest = executionRequest("already valid");
        GeneratedJpqlResult validResult = validResult();
        JpqlValidationResult validationResult = jpqlValidationService.validate(validResult);

        JpqlRepairResult repairResult = jpqlRepairService.repairIfNeeded(executionRequest, validResult, validationResult);

        assertFalse(repairResult.isRepaired());
        assertEquals(0, repairResult.getRepairAttempts());
        assertTrue(repairResult.getValidationResult().isValid());
        assertEquals(validResult.getJpql(), repairResult.getGeneratedJpqlResult().getJpql());
    }

    protected JpqlExecutionRequest executionRequest(String userText) {
        JpqlExecutionRequest executionRequest = new JpqlExecutionRequest();
        executionRequest.setUserText(userText);
        return executionRequest;
    }

    protected GeneratedJpqlResult validResult() {
        return new GeneratedJpqlResult(
                "select e.number as n from aitls_Order e where e.customer.name like :customerName",
                List.of(new GeneratedJpqlParameter("customerName", "String", "%Acme%")),
                "Valid test result",
                List.of()
        );
    }

    protected GeneratedJpqlResult invalidResult() {
        return new GeneratedJpqlResult(
                "select e.number as n from aitls_Order e where e.customer.fullTitle like :customerName",
                List.of(new GeneratedJpqlParameter("customerName", "String", "%Acme%")),
                "Invalid test result",
                List.of()
        );
    }

    @Configuration
    static class TestConfiguration {

        static final AtomicReference<JpqlRepairRequest> LAST_REQUEST = new AtomicReference<>();

        @Bean
        JpqlRepairer testTextToJpqlRepairer() {
            return request -> {
                String userText = request.getExecutionRequest().getUserText();
                if (userText.contains("return null")) {
                    return null;
                }
                if (userText.contains("always invalid")) {
                    return invalidResultStatic(request.getAttempt());
                }
                if (userText.contains("record original")) {
                    LAST_REQUEST.set(request);
                    return invalidResultStatic(request.getAttempt());
                }
                if (userText.contains("keep unchanged") && request.getAttempt() == 1) {
                    GeneratedJpqlResult draft = request.getGeneratedJpqlResult();
                    return new GeneratedJpqlResult(draft.getJpql(), draft.getParameters(), "Kept the name",
                            List.of("The requested data is not available"));
                }
                return validResultStatic();
            };
        }

        protected static GeneratedJpqlResult validResultStatic() {
            return new GeneratedJpqlResult(
                    "select e.number as n from aitls_Order e where e.customer.name like :customerName",
                    List.of(new GeneratedJpqlParameter("customerName", "String", "%Acme%")),
                    "Valid test result",
                    List.of()
            );
        }

        // Each attempt returns another invalid query, so that the repair keeps changing it.
        protected static GeneratedJpqlResult invalidResultStatic(int attempt) {
            return new GeneratedJpqlResult(
                    "select e.number as n from aitls_Order e where e.customer.fullTitle" + attempt
                            + " like :customerName",
                    List.of(new GeneratedJpqlParameter("customerName", "String", "%Acme%")),
                    "Invalid test result",
                    List.of()
            );
        }
    }
}
