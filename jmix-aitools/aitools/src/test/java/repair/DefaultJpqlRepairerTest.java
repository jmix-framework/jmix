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
import io.jmix.aitools.dataload.repair.impl.DefaultJpqlRepairer;
import io.jmix.aitools.dataload.execution.GeneratedJpqlParameter;
import io.jmix.aitools.dataload.execution.GeneratedJpqlResult;
import io.jmix.aitools.dataload.repair.JpqlRepairRequest;
import io.jmix.aitools.dataload.validation.JpqlValidationIssue;
import io.jmix.aitools.dataload.validation.JpqlValidationResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import repair.test_support.SpringAiJpqlRepairerTestConfiguration;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import repair.test_support.StubChatModel;
import test_support.AiToolsTestConfiguration;

import java.util.List;

import static io.jmix.aitools.dataload.validation.validator.UsedPropertyPathsValidator.PROPERTY_PATH_INVALID_CODE;
import static io.jmix.aitools.dataload.validation.validator.ReservedWordAliasValidator.RESERVED_ALIAS_CODE;
import static io.jmix.aitools.dataload.validation.validator.SelectedValuesValidator.SELECTED_ENTITY_CODE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = {AiToolsTestConfiguration.class, SpringAiJpqlRepairerTestConfiguration.class})
class DefaultJpqlRepairerTest {

    @Autowired
    DefaultJpqlRepairer repairer;

    @Autowired
    StubChatModel stubChatModel;

    @BeforeEach
    void resetChatModel() {
        stubChatModel.reset();
    }

    @Test
    @DisplayName("Repairs invalid JPQL result from validation feedback")
    void testRepairsFromValidationFeedback() {
        String content = """
                {
                  "jpql": "select e from aitls_Order e where e.customer.name like :customerName",
                  "parameters": [
                    {"name": "customerName", "type": "String", "value": "%Acme%"}
                  ],
                  "explanation": "Fixed property path",
                  "warnings": []
                }
                """;

        stubChatModel.setContent(content);


        JpqlExecutionRequest executionRequest = new JpqlExecutionRequest();
        executionRequest.setUserText("orders by customer name");

        GeneratedJpqlResult repaired = repairer.repair(new JpqlRepairRequest(
                executionRequest,
                new GeneratedJpqlResult(
                        "select e from aitls_Order e where e.customer.fullTitle like :customerName",
                        List.of(new GeneratedJpqlParameter("customerName", "String", "%Acme%")),
                        "Broken query",
                        List.of()
                ),
                new JpqlValidationResult(false, List.of(
                        new JpqlValidationIssue(PROPERTY_PATH_INVALID_CODE, "Unknown property path: customer.fullTitle")
                )),
                1
        ));

        assertEquals("select e from aitls_Order e where e.customer.name like :customerName", repaired.getJpql());
    }

    @Test
    @DisplayName("Tolerates empty object emitted instead of empty array for parameters")
    void testToleratesEmptyObjectForParameters() {
        String content = """
                {
                  "jpql": "select c from aitls_Customer c",
                  "parameters": {},
                  "explanation": "All customers",
                  "warnings": {}
                }
                """;

        stubChatModel.setContent(content);

        JpqlExecutionRequest executionRequest = new JpqlExecutionRequest();
        executionRequest.setUserText("all customers");

        GeneratedJpqlResult repaired = repairer.repair(new JpqlRepairRequest(
                executionRequest,
                new GeneratedJpqlResult(
                        "select c from aitls_Customer c where c.missing = :p",
                        List.of(new GeneratedJpqlParameter("p", "String", "x")),
                        "Broken query",
                        List.of()
                ),
                new JpqlValidationResult(false, List.of(
                        new JpqlValidationIssue(PROPERTY_PATH_INVALID_CODE, "Unknown property path: missing")
                )),
                1
        ));

        assertEquals("select c from aitls_Customer c", repaired.getJpql());
        assertEquals(List.of(), repaired.getParameters());
        assertEquals(List.of(), repaired.getWarnings());
    }

    @Test
    @DisplayName("Parses a repair response wrapped in a Markdown code fence")
    void testParsesResponseWrappedInCodeFence() {
        String content = """
                Sure, here is the corrected query:
                ```json
                {
                  "jpql": "select e from aitls_Order e where e.customer.name like :customerName",
                  "parameters": [
                    {"name": "customerName", "type": "String", "value": "%Acme%"}
                  ],
                  "explanation": "Fixed property path",
                  "warnings": []
                }
                ```
                """;

        stubChatModel.setContent(content);

        JpqlExecutionRequest executionRequest = new JpqlExecutionRequest();
        executionRequest.setUserText("orders by customer name");

        GeneratedJpqlResult repaired = repairer.repair(new JpqlRepairRequest(
                executionRequest,
                new GeneratedJpqlResult(
                        "select e from aitls_Order e where e.customer.fullTitle like :customerName",
                        List.of(new GeneratedJpqlParameter("customerName", "String", "%Acme%")),
                        "Broken query",
                        List.of()
                ),
                new JpqlValidationResult(false, List.of(
                        new JpqlValidationIssue(PROPERTY_PATH_INVALID_CODE, "Unknown property path: customer.fullTitle")
                )),
                1
        ));

        assertEquals("select e from aitls_Order e where e.customer.name like :customerName", repaired.getJpql());
    }

    @Test
    void repair_invalidPropertyPath_promptCarriesSchemaOfUsedEntities() {
        stubChatModel.setContent("""
                {"jpql": "select c.name as name from aitls_Customer c", "parameters": [], "explanation": "", "warnings": []}
                """);

        repairer.repair(repairRequest("select c.nam as name from aitls_Customer c", PROPERTY_PATH_INVALID_CODE));

        String prompt = stubChatModel.getLastPrompt().getContents();
        assertTrue(prompt.contains("Schema:\nEntities the query uses, with their attributes:\naitls_Customer: "),
                prompt);
        assertTrue(prompt.contains("name String"), prompt);
        assertFalse(prompt.contains("Original query"), prompt);
    }

    @Test
    void repair_laterAttempt_promptCarriesOriginalQueryAndItsIssues() {
        // The first attempt replaced an invalid name with an embedded object; the next one must still see the name.
        stubChatModel.setContent("""
                {"jpql": "select c.name as n, c.cty as city from aitls_Customer c", "parameters": [], "explanation": "", "warnings": []}
                """);
        JpqlExecutionRequest executionRequest = new JpqlExecutionRequest();
        executionRequest.setUserText("Customer list");
        GeneratedJpqlResult original = new GeneratedJpqlResult(
                "select c.name as n, c.cty as city from aitls_Customer c", List.of(), "", List.of());
        JpqlValidationResult originalValidation = new JpqlValidationResult(false, List.of(
                new JpqlValidationIssue(PROPERTY_PATH_INVALID_CODE, "Invalid property path for entity aitls_Customer: cty")));

        repairer.repair(new JpqlRepairRequest(
                executionRequest,
                new GeneratedJpqlResult("select c.name as n, c.address as city from aitls_Customer c", List.of(), "",
                        List.of()),
                new JpqlValidationResult(false, List.of(new JpqlValidationIssue(SELECTED_ENTITY_CODE, "Issue"))),
                2,
                original,
                originalValidation));

        String prompt = stubChatModel.getLastPrompt().getContents();
        assertTrue(prompt.contains("Original query, before the first repair attempt:"), prompt);
        assertTrue(prompt.contains("select c.name as n, c.cty as city from aitls_Customer c"), prompt);
        assertTrue(prompt.contains("- propertyPath.invalid: Invalid property path for entity aitls_Customer: cty"),
                prompt);
    }

    @Test
    void repair_promptAsksToKeepNameWithoutCounterpartInSchema() {
        stubChatModel.setContent("""
                {"jpql": "select c.cty as city from aitls_Customer c", "parameters": [], "explanation": "", "warnings": []}
                """);

        repairer.repair(repairRequest("select c.cty as city from aitls_Customer c", PROPERTY_PATH_INVALID_CODE));

        String prompt = stubChatModel.getLastPrompt().getContents();
        assertTrue(prompt.contains("keep the invalid name"), prompt);
        assertTrue(prompt.contains("the requested data is not available"), prompt);
        assertTrue(prompt.contains("a technical identifier is not a business number or code"), prompt);
        assertTrue(prompt.contains("its invalid names count as well"), prompt);
    }

    @Test
    void repair_issueNotAboutNames_promptHasNoSchema() {
        stubChatModel.setContent("""
                {"jpql": "select c.name as name from aitls_Customer c", "parameters": [], "explanation": "", "warnings": []}
                """);

        repairer.repair(repairRequest("select c.name as user from aitls_Customer c", RESERVED_ALIAS_CODE));

        String prompt = stubChatModel.getLastPrompt().getContents();
        assertFalse(prompt.contains("Schema:"), prompt);
        assertFalse(prompt.contains("aitls_Customer: "), prompt);
    }

    JpqlRepairRequest repairRequest(String jpql, String issueCode) {
        JpqlExecutionRequest executionRequest = new JpqlExecutionRequest();
        executionRequest.setUserText("customer names");
        return new JpqlRepairRequest(
                executionRequest,
                new GeneratedJpqlResult(jpql, List.of(), "Broken query", List.of()),
                new JpqlValidationResult(false, List.of(new JpqlValidationIssue(issueCode, "Issue"))),
                1);
    }

    @Test
    @DisplayName("Returns null when the repair response cannot be parsed as JSON")
    void testReturnsNullForUnparseableResponse() {
        stubChatModel.setContent("I could not repair this query, sorry.");

        JpqlExecutionRequest executionRequest = new JpqlExecutionRequest();
        executionRequest.setUserText("orders by customer name");

        GeneratedJpqlResult repaired = repairer.repair(new JpqlRepairRequest(
                executionRequest,
                new GeneratedJpqlResult(
                        "select e from aitls_Order e where e.customer.fullTitle like :customerName",
                        List.of(new GeneratedJpqlParameter("customerName", "String", "%Acme%")),
                        "Broken query",
                        List.of()
                ),
                new JpqlValidationResult(false, List.of(
                        new JpqlValidationIssue(PROPERTY_PATH_INVALID_CODE, "Unknown property path: customer.fullTitle")
                )),
                1
        ));

        assertNull(repaired);
    }
}
