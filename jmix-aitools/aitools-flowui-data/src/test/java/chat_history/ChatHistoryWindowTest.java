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

package chat_history;

import com.vaadin.flow.component.ai.common.ChatMessage;
import io.jmix.aitoolsflowuidata.AiToolsFlowuiDataProperties;
import io.jmix.aitoolsflowuidata.entity.AiChatMessageEntity;
import io.jmix.aitoolsflowuidata.entity.AiChatMessageEntityType;
import io.jmix.aitoolsflowuidata.entity.AiConversationEntity;
import io.jmix.aitoolsflowuidata.service.impl.AiChatDataService;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import test_support.TestLlmProvider;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChatHistoryWindowTest {

    @Test
    void history_windowWithoutTheQuestion_inOrder() {
        AiChatMessageEntity question = message(AiChatMessageEntityType.USER, "q");
        TestableChatDataService service = new TestableChatDataService(20, List.of(
                message(AiChatMessageEntityType.USER, "a"),
                message(AiChatMessageEntityType.ASSISTANT, "b"),
                question));

        List<ChatMessage> history = service.history(question);

        assertEquals(List.of(ChatMessage.Role.USER, ChatMessage.Role.ASSISTANT),
                history.stream().map(ChatMessage::role).toList());
        assertEquals(List.of("a", "b"), history.stream().map(ChatMessage::content).toList());
    }

    @Test
    void history_toolMessagesAsAssistant_systemAndUntypedLeftOut() {
        AiChatMessageEntity question = message(AiChatMessageEntityType.USER, "q");
        TestableChatDataService service = new TestableChatDataService(20, List.of(
                message(AiChatMessageEntityType.TOOL, "tool"),
                message(AiChatMessageEntityType.SYSTEM, "system"),
                message(null, "untyped"),
                question));

        assertEquals(List.of("tool"), service.history(question).stream().map(ChatMessage::content).toList());
        assertEquals(ChatMessage.Role.ASSISTANT, service.history(question).get(0).role());
    }

    @Test
    void history_nonPositiveWindow_empty() {
        AiChatMessageEntity question = message(AiChatMessageEntityType.USER, "q");

        assertEquals(List.of(), new TestableChatDataService(0, List.of()).history(question));
    }

    AiChatMessageEntity message(@Nullable AiChatMessageEntityType type, String content) {
        AiConversationEntity conversation = new AiConversationEntity();
        conversation.setId(UUID.randomUUID());
        AiChatMessageEntity message = new AiChatMessageEntity();
        message.setId(UUID.randomUUID());
        message.setConversation(conversation);
        message.setType(type);
        message.setContent(content);
        return message;
    }

    static class TestableChatDataService extends AiChatDataService {

        final List<AiChatMessageEntity> windowed;

        TestableChatDataService(int window, List<AiChatMessageEntity> windowed) {
            this.dataProperties = new AiToolsFlowuiDataProperties(true, window);
            this.windowed = windowed;
        }

        @Override
        protected List<AiChatMessageEntity> loadRecentMessages(UUID conversationId, int limit) {
            return limit <= 0 ? List.of() : windowed;
        }

        List<ChatMessage> history(AiChatMessageEntity question) {
            TestLlmProvider provider = new TestLlmProvider();
            restoreHistory(provider, question);
            return Objects.requireNonNull(provider.getHistory());
        }
    }
}
