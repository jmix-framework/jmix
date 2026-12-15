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

package io.jmix.aitoolsflowuidata.service.llm;

import com.vaadin.flow.component.ai.common.AIAttachment;
import com.vaadin.flow.component.ai.common.ChatMessage;
import com.vaadin.flow.component.ai.provider.LLMProvider;
import io.jmix.core.common.util.Preconditions;
import org.jspecify.annotations.NullMarked;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Default model provider of AI Tools chats, answering through the application's Spring AI {@link ChatClient}.
 * The whole answer comes as one element. It does not remember the turns it answers: the history the model
 * sees is the one last set with {@link #setHistory}. The model call runs on the subscribing thread, blocking it.
 * Attachments of the request are not sent.
 */
@NullMarked
public class ChatClientLlmProvider implements LLMProvider {

    protected final ChatClient chatClient;

    protected volatile List<Message> history = List.of();

    public ChatClientLlmProvider(ChatClient chatClient) {
        Preconditions.checkNotNullArgument(chatClient);

        this.chatClient = chatClient;
    }

    @Override
    public Flux<String> stream(LLMRequest request) {
        Preconditions.checkNotNullArgument(request);

        return Flux.defer(() -> {
            String content = buildPrompt(request).call().content();
            return content == null || content.isEmpty() ? Flux.empty() : Flux.just(content);
        });
    }

    @Override
    public void setHistory(List<ChatMessage> history, Map<String, List<AIAttachment>> attachmentsByMessageId) {
        Preconditions.checkNotNullArgument(history);

        this.history = history.stream()
                .map(this::toMessage)
                .toList();
    }

    protected ChatClient.ChatClientRequestSpec buildPrompt(LLMRequest request) {
        ChatClient.ChatClientRequestSpec spec = chatClient.prompt()
                .messages(history)
                .user(user -> user.text(request.userMessage()));

        String systemPrompt = request.systemPrompt();
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            spec = spec.system(systemPrompt);
        }

        List<Object> tools = new ArrayList<>();
        request.explicitTools().forEach(tool -> tools.add(new ChatClientToolCallback(tool)));

        Object[] toolObjects = request.tools();
        if (toolObjects != null) {
            tools.addAll(Arrays.asList(toolObjects));
        }

        if (!tools.isEmpty()) {
            // Spring AI takes tool callbacks as well as @Tool-annotated objects here.
            spec = spec.tools(tools.toArray());
        }

        return spec;
    }

    protected Message toMessage(ChatMessage message) {
        return message.role() == ChatMessage.Role.ASSISTANT
                ? new AssistantMessage(message.content())
                : new UserMessage(message.content());
    }
}
