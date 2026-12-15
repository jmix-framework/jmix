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

import com.vaadin.flow.component.ai.common.AIAttachment;
import com.vaadin.flow.component.ai.common.ChatMessage;
import com.vaadin.flow.component.ai.provider.LLMProvider;
import io.jmix.aitoolsflowuidata.service.llm.ChatClientLlmProvider;
import io.jmix.aitoolsflowuidata.service.llm.ChatClientToolCallback;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import test_support.TestChatModel;
import test_support.TestLlmRequest;
import test_support.TestToolSpec;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ChatClientLlmProviderTest {

    final TestChatModel chatModel = new TestChatModel();
    final ChatClientLlmProvider provider = new ChatClientLlmProvider(ChatClient.builder(chatModel).build());

    @Test
    void stream_sendsSystemPromptHistoryThenQuestion() {
        chatModel.setContent("Fine");
        provider.setHistory(List.of(
                new ChatMessage(ChatMessage.Role.USER, "Hi", "1", null),
                new ChatMessage(ChatMessage.Role.ASSISTANT, "Hello", "2", null)), Map.of());

        List<String> answer = provider.stream(new TestLlmRequest("How are you?", "Be brief", List.of()))
                .collectList().block();

        assertEquals(List.of("Fine"), answer);
        List<Message> sent = sentMessages();
        assertEquals(List.of(MessageType.SYSTEM, MessageType.USER, MessageType.ASSISTANT, MessageType.USER),
                sent.stream().map(Message::getMessageType).toList());
        assertEquals(List.of("Be brief", "Hi", "Hello", "How are you?"),
                sent.stream().map(Message::getText).toList());
    }

    @Test
    void setHistory_replacesThePreviousHistory() {
        chatModel.setContent("Fine");
        provider.setHistory(List.of(new ChatMessage(ChatMessage.Role.USER, "Old", "1", null)), Map.of());
        provider.setHistory(List.of(new ChatMessage(ChatMessage.Role.USER, "New", "2", null)), Map.of());

        provider.stream(TestLlmRequest.of("Q")).blockLast();

        assertEquals(List.of("New", "Q"), sentMessages().stream().map(Message::getText).toList());
    }

    @Test
    void stream_blankSystemPrompt_sendsNoSystemMessage() {
        chatModel.setContent("Fine");

        provider.stream(TestLlmRequest.of("Q")).blockLast();

        assertEquals(List.of(MessageType.USER), sentMessages().stream().map(Message::getMessageType).toList());
    }

    @Test
    void stream_explicitTools_offeredToTheModel() {
        chatModel.setContent("Fine");
        TestLlmRequest request = new TestLlmRequest("Q", "",
                List.of(new TestToolSpec("search", "{\"type\":\"object\",\"properties\":{}}")));

        provider.stream(request).blockLast();

        ToolCallingChatOptions options =
                (ToolCallingChatOptions) Objects.requireNonNull(chatModel.getLastPrompt()).getOptions();
        assertEquals(List.of("search"), options.getToolCallbacks().stream()
                .map(callback -> callback.getToolDefinition().name()).toList());
    }

    @Test
    void stream_requestToolObjects_offeredWithTheExplicitTools() {
        chatModel.setContent("Fine");
        String schema = "{\"type\":\"object\",\"properties\":{}}";
        LLMProvider.LLMRequest request = new LLMProvider.LLMRequest() {
            @Override
            public String userMessage() {
                return "Q";
            }

            @Override
            public List<AIAttachment> attachments() {
                return List.of();
            }

            @Override
            public String systemPrompt() {
                return "";
            }

            @Override
            public Object[] tools() {
                return new Object[]{new ChatClientToolCallback(new TestToolSpec("lookup", schema))};
            }

            @Override
            public List<LLMProvider.ToolSpec> explicitTools() {
                return List.of(new TestToolSpec("search", schema));
            }
        };

        provider.stream(request).blockLast();

        ToolCallingChatOptions options =
                (ToolCallingChatOptions) Objects.requireNonNull(chatModel.getLastPrompt()).getOptions();
        assertEquals(List.of("search", "lookup"), options.getToolCallbacks().stream()
                .map(callback -> callback.getToolDefinition().name()).toList());
    }

    @Test
    void stream_emptyAnswer_completesEmpty() {
        chatModel.setContent("");

        assertEquals(List.of(), provider.stream(TestLlmRequest.of("Q")).collectList().block());
    }

    @Test
    void stream_modelFails_errors() {
        chatModel.setFailure(new IllegalStateException("model down"));

        assertThrows(IllegalStateException.class, () -> provider.stream(TestLlmRequest.of("Q")).blockLast());
    }

    @Test
    void stream_callsTheModelOnlyOnSubscribe() {
        chatModel.setContent("Fine");

        provider.stream(TestLlmRequest.of("Q"));

        assertNull(chatModel.getLastPrompt());
    }

    List<Message> sentMessages() {
        return Objects.requireNonNull(chatModel.getLastPrompt()).getInstructions();
    }
}
