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

package message_service;

import io.jmix.aitoolsflowui.model.AiChatMessage;
import io.jmix.aitoolsflowui.model.AiChatMessageType;
import io.jmix.aitoolsflowui.model.AiConversation;
import io.jmix.aitoolsflowui.service.AiChatMessageService;
import io.jmix.aitoolsflowui.service.AiConversationService;
import io.jmix.aitoolsflowuidata.entity.AiChatMessageEntity;
import io.jmix.aitoolsflowuidata.entity.AiChatMessageEntityType;
import io.jmix.aitoolsflowuidata.entity.AiConversationEntity;
import io.jmix.core.Metadata;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.SystemAuthenticator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import test_support.AiToolsFlowuiDataTestConfiguration;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Deleting a stored message of the current user's conversation.
 */
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = AiToolsFlowuiDataTestConfiguration.class)
@TestPropertySource(properties = {
        "eclipselink.ddl-generation=create-tables",
        "jmix.core.work-dir=build/test-home/work"})
class AiChatMessageDataServiceDeleteTest {

    @Autowired
    AiChatMessageService messageService;
    @Autowired
    AiConversationService conversationService;
    @Autowired
    SystemAuthenticator systemAuthenticator;
    @Autowired
    Metadata metadata;
    @Autowired
    UnconstrainedDataManager dataManager;

    @Test
    void deleteMessage_removesOnlyIt() {
        systemAuthenticator.runWithSystem(() -> {
            AiConversation conversation = conversationService.create();
            AiChatMessage question = messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
            AiChatMessage answer = messageService.createMessage(conversation, AiChatMessageType.ASSISTANT, "Hello");

            messageService.deleteMessage(answer);

            assertEquals(List.of(question.getId()),
                    messageService.loadMessages(conversation).stream().map(AiChatMessage::getId).toList());
        });
    }

    @Test
    void deleteMessage_ofAnotherUser_keptAsIs() {
        systemAuthenticator.runWithSystem(() -> {
            AiConversationEntity conversation = dataManager.create(AiConversationEntity.class);
            conversation.setTitle("Bob's chat");
            conversation.setUsername("bob");
            AiChatMessageEntity message = dataManager.create(AiChatMessageEntity.class);
            message.setConversation(conversation);
            message.setType(AiChatMessageEntityType.USER);
            message.setContent("Bob's question");
            dataManager.save(conversation, message);
            AiChatMessage model = metadata.create(AiChatMessage.class);
            model.setId(message.getId());

            messageService.deleteMessage(model);

            assertTrue(dataManager.load(AiChatMessageEntity.class).id(message.getId()).optional().isPresent());
        });
    }

    @Test
    void deleteMessage_notStored_leavesTheConversationAsIs() {
        systemAuthenticator.runWithSystem(() -> {
            AiConversation conversation = conversationService.create();
            messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
            AiChatMessage unsaved = metadata.create(AiChatMessage.class);
            unsaved.setConversation(conversation);

            messageService.deleteMessage(unsaved);

            assertEquals(1, messageService.loadMessages(conversation).size());
        });
    }
}
