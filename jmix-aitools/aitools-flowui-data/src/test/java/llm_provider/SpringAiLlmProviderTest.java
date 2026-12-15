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

package llm_provider;

import com.vaadin.flow.component.ai.provider.SpringAILLMProvider;
import io.jmix.aitools.tool.AiToolRegistry;
import io.jmix.aitoolsflowui.model.AiChatMessage;
import io.jmix.aitoolsflowui.model.AiChatMessageType;
import io.jmix.aitoolsflowui.model.AiConversation;
import io.jmix.aitoolsflowui.service.AiChatMessageService;
import io.jmix.aitoolsflowui.service.AiChatResponseSpec;
import io.jmix.aitoolsflowui.service.AiChatService;
import io.jmix.aitoolsflowui.service.AiConversationService;
import io.jmix.core.security.SystemAuthenticator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import test_support.AiToolsFlowuiDataTestConfiguration;
import test_support.TestChatModel;

import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Checks that a stock Vaadin {@link SpringAILLMProvider} works through
 * {@link AiChatService#generateResponse(AiChatResponseSpec)}.
 */
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = AiToolsFlowuiDataTestConfiguration.class)
@TestPropertySource(properties = {
        "eclipselink.ddl-generation=create-tables",
        "jmix.core.work-dir=build/test-home/work"})
class SpringAiLlmProviderTest {

    @Autowired
    AiChatService chatService;
    @Autowired
    AiConversationService conversationService;
    @Autowired
    AiChatMessageService messageService;
    @Autowired
    TestChatModel chatModel;
    @Autowired
    SystemAuthenticator systemAuthenticator;
    @Autowired
    AiToolRegistry aiToolRegistry;

    @AfterEach
    void tearDown() {
        chatModel.reset();
    }

    @Test
    void generateResponse_withSpringAiProvider_historyAndQuestionReachTheModel() {
        systemAuthenticator.runWithSystem(() -> {
            AiConversation conversation = conversationService.create();
            messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
            messageService.createMessage(conversation, AiChatMessageType.ASSISTANT, "Hello");
            AiChatMessage question = messageService.createMessage(conversation, AiChatMessageType.USER, "How are you?");
            chatModel.setContent("Fine");

            String answer = chatService.generateResponse(new AiChatResponseSpec(question)
                    .setLlmProvider(createProvider()));

            assertEquals("Fine", answer);
            List<Message> sent = Objects.requireNonNull(chatModel.getLastPrompt()).getInstructions();
            assertEquals(MessageType.SYSTEM, sent.get(0).getMessageType());
            assertFalse(Objects.requireNonNull(sent.get(0).getText()).isBlank());
            List<Message> conversationPart = sent.subList(1, sent.size());
            assertEquals(List.of(MessageType.USER, MessageType.ASSISTANT, MessageType.USER),
                    conversationPart.stream().map(Message::getMessageType).toList());
            assertEquals(List.of("Hi", "Hello", "How are you?"),
                    conversationPart.stream().map(Message::getText).toList());
        });
    }

    @Test
    void generateResponse_withSpringAiProvider_offersTheRegisteredTools() {
        systemAuthenticator.runWithSystem(() -> {
            AiConversation conversation = conversationService.create();
            AiChatMessage question = messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
            chatModel.setContent("Fine");

            chatService.generateResponse(new AiChatResponseSpec(question).setLlmProvider(createProvider()));

            ToolCallingChatOptions options =
                    (ToolCallingChatOptions) Objects.requireNonNull(chatModel.getLastPrompt()).getOptions();
            List<String> offered = options.getToolCallbacks().stream()
                    .map(callback -> callback.getToolDefinition().name())
                    .sorted()
                    .toList();
            List<String> registered = aiToolRegistry.getAllCallbacks().stream()
                    .map(ToolCallback::getToolDefinition)
                    .map(definition -> definition.name())
                    .sorted()
                    .toList();
            assertFalse(registered.isEmpty());
            assertEquals(registered, offered);
        });
    }

    private SpringAILLMProvider createProvider() {
        SpringAILLMProvider provider = new SpringAILLMProvider(chatModel);
        // TestChatModel has no streaming support.
        provider.setStreaming(false);
        return provider;
    }
}
