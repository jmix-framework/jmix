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

package chat_fragment;

import io.jmix.aitoolsflowui.fragment.chat.AiChatFragment;
import io.jmix.aitoolsflowui.generation.AiChatGenerationManager;
import io.jmix.aitoolsflowui.generation.AiChatGenerationStartResult;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationCompletedEvent;
import io.jmix.aitoolsflowui.model.AiChatMessage;
import io.jmix.aitoolsflowui.model.AiChatMessageType;
import io.jmix.aitoolsflowui.model.AiConversation;
import io.jmix.aitoolsflowui.service.AiConversationAutoTitleService;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.navigation.ViewNavigationSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import test_support.AiToolsFlowuiTestConfiguration;
import test_support.TestAiChatMessageService;
import test_support.TestAiConversationService;
import test_support.TestGenerationSubscriptions;
import test_support.view.ChatEmbedTestView;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The chat fragment, not its panel, tells whether a message sent with the add-on's timeline is the first one of the
 * conversation, which titles it.
 */
@UiTest(viewBasePackages = {"io.jmix.aitoolsflowui.view", "test_support.view"})
@SpringBootTest(classes = {AiToolsFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
class AiChatFragmentFirstMessageTest {

    static final UUID GENERATION_ID = UUID.randomUUID();

    @Autowired
    ViewNavigationSupport navigationSupport;
    @Autowired
    TestAiConversationService conversationService;
    @Autowired
    TestAiChatMessageService messageService;

    @MockitoBean
    AiChatGenerationManager manager;
    @MockitoBean
    AiConversationAutoTitleService autoTitleService;
    // Deep stubs keep notifications a test does not look at from failing on a null builder.
    @MockitoBean(answers = Answers.RETURNS_DEEP_STUBS)
    Notifications notifications;

    TestGenerationSubscriptions subscriptions;
    ChatEmbedTestView view;
    AiChatFragment fragment;

    @BeforeEach
    void setUp() {
        subscriptions = TestGenerationSubscriptions.install(manager);
        when(manager.start(any(), any(), any())).thenAnswer(inv ->
                new AiChatGenerationStartResult(GENERATION_ID, messageService.createMessage(
                        inv.getArgument(0), AiChatMessageType.USER, inv.getArgument(1))));
        navigationSupport.navigate(ChatEmbedTestView.class);
        view = UiTestUtils.getCurrentView();
        fragment = UiTestUtils.getComponent(view, "chatFragment");
    }

    @AfterEach
    void tearDown() {
        conversationService.clear();
        messageService.clear();
    }

    @Test
    void sendMessage_rightAfterSetConversation_newConversation_titlesIt() {
        AiConversation conversation = conversationService.addConversation("New AI Conversation");

        // The host sends in the same request it binds the conversation in.
        fragment.setConversation(conversation);
        fragment.sendMessage("Show revenue");

        verify(manager).start(eq(conversation), eq("Show revenue"), any());
        assertEquals("Show revenue", storedTitle(conversation));
    }

    @Test
    void sendMessage_rightAfterSetConversation_existingConversation_keepsTitle() {
        AiConversation conversation = conversationService.addConversation("Earlier title");
        messageService.createMessage(conversation, AiChatMessageType.USER, "Earlier question");

        fragment.setConversation(conversation);
        fragment.sendMessage("Show revenue");

        verify(manager).start(eq(conversation), eq("Show revenue"), any());
        assertEquals("Earlier title", storedTitle(conversation));
    }

    @Test
    void sendMessage_secondMessage_keepsTheFirstMessagesTitle() {
        AiConversation conversation = conversationService.addConversation("New AI Conversation");
        fragment.setConversation(conversation);
        fragment.sendMessage("Show revenue");
        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION_ID,
                answer(conversation)));

        fragment.sendMessage("Now by region");

        verify(manager).start(eq(conversation), eq("Now by region"), any());
        assertEquals("Show revenue", storedTitle(conversation));
    }

    @Test
    void sendMessage_secondMessage_loadsNoHistory() {
        AiConversation conversation = conversationService.addConversation("New AI Conversation");
        fragment.setConversation(conversation);
        fragment.sendMessage("Show revenue");
        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION_ID,
                answer(conversation)));
        int loads = messageService.getLoadCount();

        fragment.sendMessage("Now by region");

        verify(manager).start(eq(conversation), eq("Now by region"), any());
        assertEquals(loads, messageService.getLoadCount());
    }

    @Test
    void sendMessage_beforeAttach_sentOnAttach_titlesIt() {
        AiConversation conversation = conversationService.addConversation("New AI Conversation");
        view.getContent().remove(fragment);
        fragment.setConversation(conversation);

        fragment.sendMessage("Show revenue");
        verify(manager, never()).start(any(), any(), any());

        view.getContent().add(fragment);

        verify(manager).start(eq(conversation), eq("Show revenue"), any());
        assertEquals("Show revenue", storedTitle(conversation));
    }

    String storedTitle(AiConversation conversation) {
        return conversationService.loadConversation(conversation.getId()).getTitle();
    }

    AiChatMessage answer(AiConversation conversation) {
        return messageService.createMessage(conversation, AiChatMessageType.ASSISTANT, "Revenue is up");
    }
}
