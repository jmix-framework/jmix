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

package chat_generation;

import com.vaadin.flow.component.ai.common.ChatMessage;
import com.vaadin.flow.component.ai.provider.LLMProvider;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import test_support.AiToolsFlowuiDataTestConfiguration;
import reactor.core.publisher.Flux;
import test_support.TestChatModel;
import test_support.TestLlmProvider;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = AiToolsFlowuiDataTestConfiguration.class)
@TestPropertySource(properties = {
        "eclipselink.ddl-generation=create-tables",
        "jmix.core.work-dir=build/test-home/work"})
class AiChatDataServiceGenerationTest {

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
    void generateResponse_noProvider_answersWithTheDefaultProvider_andPersistsNothing() {
        systemAuthenticator.runWithSystem(() -> {
            AiConversation conversation = conversationService.create();
            AiChatMessage question = messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
            chatModel.setContent("Hello!");

            String answer = chatService.generateResponse(new AiChatResponseSpec(question).setCorrelationId("gen-1"));

            assertEquals("Hello!", answer);
            assertEquals(List.of(question.getId()), ids(messageService.loadMessages(conversation)));
        });
    }

    @Test
    void generateResponse_modelReturnsNull_returnsEmptyString() {
        systemAuthenticator.runWithSystem(() -> {
            AiConversation conversation = conversationService.create();
            AiChatMessage question = messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");

            assertEquals("", chatService.generateResponse(new AiChatResponseSpec(question).setCorrelationId("gen-1")));
        });
    }

    @Test
    void generateResponse_restoresHistoryAndAsksTheQuestion() {
        systemAuthenticator.runWithSystem(() -> {
            AiConversation conversation = conversationService.create();
            messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
            messageService.createMessage(conversation, AiChatMessageType.ASSISTANT, "Hello");
            AiChatMessage question = messageService.createMessage(conversation, AiChatMessageType.USER, "How are you?");
            TestLlmProvider provider = new TestLlmProvider();

            String answer = chatService.generateResponse(new AiChatResponseSpec(question).setLlmProvider(provider));

            assertEquals("Answer", answer);
            assertEquals(List.of("Hi", "Hello"), Objects.requireNonNull(provider.getHistory()).stream()
                    .map(ChatMessage::content).toList());
            LLMProvider.LLMRequest request = Objects.requireNonNull(provider.getLastRequest());
            assertEquals("How are you?", request.userMessage());
        });
    }

    @Test
    void generateResponse_systemPromptRendered() {
        systemAuthenticator.runWithSystem(() -> {
            AiConversation conversation = conversationService.create();
            AiChatMessage question = messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
            TestLlmProvider provider = new TestLlmProvider();

            chatService.generateResponse(new AiChatResponseSpec(question).setLlmProvider(provider));

            String systemPrompt = Objects.requireNonNull(provider.getLastRequest()).systemPrompt();
            assertFalse(systemPrompt.isBlank());
            assertFalse(systemPrompt.contains("{responseLanguage}"));
            assertFalse(systemPrompt.contains("{additionalInstructions}"));
        });
    }

    @Test
    void generateResponse_offersEveryRegisteredTool() {
        systemAuthenticator.runWithSystem(() -> {
            AiConversation conversation = conversationService.create();
            AiChatMessage question = messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
            TestLlmProvider provider = new TestLlmProvider();

            chatService.generateResponse(new AiChatResponseSpec(question).setLlmProvider(provider));

            assertEquals(aiToolRegistry.getAllCallbacks().size(),
                    Objects.requireNonNull(provider.getLastRequest()).explicitTools().size());
        });
    }

    @Test
    void generateResponse_providerWithoutHistorySupport_stillAnswers() {
        systemAuthenticator.runWithSystem(() -> {
            AiConversation conversation = conversationService.create();
            AiChatMessage question = messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
            LLMProvider provider = request -> Flux.just("Hel", "lo");

            assertEquals("Hello", chatService.generateResponse(new AiChatResponseSpec(question).setLlmProvider(provider)));
            assertEquals("Hello", chatService.generateResponse(new AiChatResponseSpec(question).setLlmProvider(provider)));
        });
    }

    @Test
    void generateResponse_providerAnswersNothing_returnsEmptyString() {
        systemAuthenticator.runWithSystem(() -> {
            AiConversation conversation = conversationService.create();
            AiChatMessage question = messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
            TestLlmProvider provider = new TestLlmProvider().answering(request -> Flux.empty());

            assertEquals("", chatService.generateResponse(new AiChatResponseSpec(question).setLlmProvider(provider)));
        });
    }

    @Test
    void generateResponse_providerFails_throws() {
        systemAuthenticator.runWithSystem(() -> {
            AiConversation conversation = conversationService.create();
            AiChatMessage question = messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
            TestLlmProvider provider = new TestLlmProvider()
                    .answering(request -> Flux.error(new IllegalStateException("model down")));

            assertThrows(IllegalStateException.class,
                    () -> chatService.generateResponse(new AiChatResponseSpec(question).setLlmProvider(provider)));
        });
    }

    @Test
    void generateResponse_interrupted_unsubscribesFromTheProvider() throws Exception {
        CountDownLatch subscribed = new CountDownLatch(1);
        CountDownLatch cancelled = new CountDownLatch(1);
        TestLlmProvider provider = new TestLlmProvider().answering(request -> Flux.<String>never()
                .doOnSubscribe(subscription -> subscribed.countDown())
                .doOnCancel(cancelled::countDown));
        AiChatMessage question = systemAuthenticator.withSystem(() -> {
            AiConversation conversation = conversationService.create();
            return messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
        });
        Thread worker = new Thread(() -> systemAuthenticator.runWithSystem(() -> {
            try {
                chatService.generateResponse(new AiChatResponseSpec(question).setLlmProvider(provider));
            } catch (RuntimeException ignored) {
                // The interrupt ends the call with an exception.
            }
        }));
        worker.start();
        assertTrue(subscribed.await(5, TimeUnit.SECONDS));

        worker.interrupt();

        assertTrue(cancelled.await(5, TimeUnit.SECONDS));
        worker.join(5000);
    }

    @Test
    void processMessage_persistsOneAssistantMessageAfterTheCall() {
        systemAuthenticator.runWithSystem(() -> {
            AiConversation conversation = conversationService.create();
            AiChatMessage question = messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
            chatModel.setContent("Hello!");

            chatService.processMessage(question);

            List<AiChatMessage> messages = List.copyOf(messageService.loadMessages(conversation));
            assertEquals(2, messages.size());
            assertEquals(AiChatMessageType.ASSISTANT, messages.get(1).getType());
            assertEquals("Hello!", messages.get(1).getContent());
        });
    }

    @Test
    void processMessage_blankAnswer_persistsNothing() {
        systemAuthenticator.runWithSystem(() -> {
            AiConversation conversation = conversationService.create();
            AiChatMessage question = messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
            chatModel.setContent("  ");

            chatService.processMessage(question);

            assertEquals(1, messageService.loadMessages(conversation).size());
        });
    }

    @Test
    void processMessage_modelFails_persistsNothing() {
        systemAuthenticator.runWithSystem(() -> {
            AiConversation conversation = conversationService.create();
            AiChatMessage question = messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
            chatModel.setFailure(new IllegalStateException("model down"));

            assertThrows(IllegalStateException.class, () -> chatService.processMessage(question));
            assertEquals(1, messageService.loadMessages(conversation).size());
        });
    }

    private List<UUID> ids(Collection<AiChatMessage> messages) {
        return messages.stream()
                .map(AiChatMessage::getId)
                .toList();
    }
}
