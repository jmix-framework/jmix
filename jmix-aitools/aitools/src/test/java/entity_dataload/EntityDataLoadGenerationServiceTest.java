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

package entity_dataload;

import io.jmix.aitools.dataload.EntityDataLoadQuery;
import io.jmix.aitools.dataload.generation.EntityDataLoadGenerationRequest;
import io.jmix.aitools.dataload.generation.EntityDataLoadGenerationService;
import io.jmix.aitools.dataload.generation.EntityDataLoadQueryParameter;
import io.jmix.aitools.dataload.tool.DomainModelDiscoveryTool;
import io.jmix.core.security.SystemAuthenticator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import repair.test_support.StubChatModel;
import test_support.AiToolsTestConfiguration;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = AiToolsTestConfiguration.class)
class EntityDataLoadGenerationServiceTest {

    @Autowired
    EntityDataLoadGenerationService generationService;

    @Autowired
    StubChatModel stubChatModel;

    @BeforeEach
    void resetChatModel() {
        stubChatModel.reset();
    }

    @Autowired
    SystemAuthenticator systemAuthenticator;

    @Test
    @DisplayName("Generates a query when the model calls a tool that takes a ToolContext")
    void testGeneratesQueryWhenModelCallsToolTakingToolContext() {
        stubChatModel.enqueueToolCall(DomainModelDiscoveryTool.AVAILABLE_ENTITIES_TOOL, "{}");
        stubChatModel.setContent("""
                {
                  "jpql": "select e.number as number from aitls_Order e",
                  "resultProperties": ["number"],
                  "parameters": [],
                  "explanation": "All orders"
                }
                """);

        systemAuthenticator.begin();
        try {
            EntityDataLoadQuery query = generationService.generate("list orders");

            assertEquals("select e.number as number from aitls_Order e", query.getJpql());
        } finally {
            systemAuthenticator.end();
        }

        assertTrue(stubChatModel.getLastPrompt().getInstructions().stream()
                        .map(Message::getMessageType)
                        .anyMatch(MessageType.TOOL::equals),
                "The tool result should have been sent back to the model");
    }

    @Test
    @DisplayName("Parses a generation response wrapped in a Markdown code fence")
    void testParsesResponseWrappedInCodeFence() {
        stubChatModel.setContent("""
                Here is the query:
                ```json
                {
                  "jpql": "select e.number as number from aitls_Order e",
                  "resultProperties": ["number"],
                  "parameters": [],
                  "explanation": "All orders"
                }
                ```
                """);

        systemAuthenticator.begin();
        try {
            EntityDataLoadQuery query = generationService.generate("list orders");

            assertEquals("select e.number as number from aitls_Order e", query.getJpql());
        } finally {
            systemAuthenticator.end();
        }
    }

    @Test
    @DisplayName("A structured request's constraints reach the user message")
    void testRequestConstraintsReachTheUserMessage() {
        stubChatModel.setContent("""
                {
                  "jpql": "select e.number as number from aitls_Order e",
                  "resultProperties": ["number"],
                  "parameters": [],
                  "explanation": "All orders"
                }
                """);

        systemAuthenticator.begin();
        try {
            generationService.generate(new EntityDataLoadGenerationRequest("list orders")
                    .setAvailableParameters(List.of(new EntityDataLoadQueryParameter("dateFrom", "java.time.LocalDate")))
                    .setRequiredResultProperties(List.of("year")));
        } finally {
            systemAuthenticator.end();
        }

        String userMessage = stubChatModel.getLastPrompt().getInstructions().stream()
                .filter(message -> message.getMessageType() == MessageType.USER)
                .map(Message::getText)
                .collect(Collectors.joining("\n"));

        assertTrue(userMessage.contains("list orders"));
        assertTrue(userMessage.contains("AVAILABLE PARAMETERS:"));
        assertTrue(userMessage.contains(":dateFrom"));
        assertTrue(userMessage.contains("REQUIRED RESULT COLUMNS"));
    }

    @Test
    @DisplayName("The system prompt asks to leave out requested data that has no counterpart in the model")
    void testSystemPromptAsksToLeaveOutDataWithoutCounterpart() {
        stubChatModel.setContent("""
                {
                  "jpql": "select e.number as number from aitls_Order e",
                  "resultProperties": ["number"],
                  "parameters": [],
                  "explanation": "Orders",
                  "warnings": ["The requested data is not available"]
                }
                """);

        systemAuthenticator.begin();
        try {
            generationService.generate("list orders with their delivery cities");
        } finally {
            systemAuthenticator.end();
        }

        String systemMessage = stubChatModel.getLastPrompt().getInstructions().stream()
                .filter(message -> message.getMessageType() == MessageType.SYSTEM)
                .map(Message::getText)
                .collect(Collectors.joining("\n"));

        assertTrue(systemMessage.contains("the requested data is not available"), systemMessage);
        assertTrue(systemMessage.contains("a technical identifier is not a business number or code"), systemMessage);
        assertTrue(systemMessage.contains("never with the name of data it does not hold"), systemMessage);
        assertTrue(systemMessage.contains("say in a warning what it is instead"), systemMessage);
    }
}
