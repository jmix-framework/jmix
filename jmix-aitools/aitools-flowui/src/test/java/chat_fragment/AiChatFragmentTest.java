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

import com.vaadin.flow.component.html.H3;
import io.jmix.aitools.tool.AiToolStatusUpdate;
import io.jmix.aitoolsflowui.fragment.chat.AiChatMessageLoader;
import io.jmix.aitoolsflowui.fragment.chat.AiChatFragment;
import io.jmix.aitoolsflowui.fragment.chat.AiConversationNotFoundEvent;
import io.jmix.aitoolsflowui.fragment.chat.AiConversationTitleChangeEvent;
import io.jmix.aitoolsflowui.generation.AiChatGenerationManager;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationCompletedEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationProgressEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationStartedEvent;
import io.jmix.aitoolsflowui.model.AiChatMessage;
import io.jmix.aitoolsflowui.model.AiChatMessageType;
import io.jmix.aitoolsflowui.model.AiConversation;
import io.jmix.aitoolsflowui.service.AiChatLlmProviderFactory;
import io.jmix.aitoolsflowui.service.AiConversationAutoTitleService;
import io.jmix.core.Metadata;
import io.jmix.core.security.AccessDeniedException;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.component.UiComponentUtils;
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
import test_support.TestAiChatPanel;
import test_support.TestAiChatPanelProvider;
import test_support.TestAiChatService;
import test_support.TestAiConversationService;
import test_support.TestGenerationSubscriptions;
import test_support.TestLlmProvider;
import test_support.view.ChatEmbedTestView;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * The chat fragment configures its panel, draws the title row and titles the conversation, while the panel runs
 * the chat.
 */
@UiTest(viewBasePackages = {"io.jmix.aitoolsflowui.view", "test_support.view"})
@SpringBootTest(classes = {AiToolsFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class,
        TestAiChatPanelProvider.Config.class})
class AiChatFragmentTest {

    @Autowired
    ViewNavigationSupport navigationSupport;
    @Autowired
    Metadata metadata;
    @Autowired
    TestAiConversationService conversationService;
    @Autowired
    TestAiChatMessageService messageService;
    @Autowired
    TestAiChatService chatService;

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
    TestAiChatPanel panel;

    @BeforeEach
    void setUp() {
        subscriptions = TestGenerationSubscriptions.install(manager);
        navigationSupport.navigate(ChatEmbedTestView.class);
        view = UiTestUtils.getCurrentView();
        fragment = UiTestUtils.getComponent(view, "chatFragment");
        panel = TestAiChatPanelProvider.lastChatPanel();
    }

    @AfterEach
    void tearDown() {
        conversationService.clear();
        messageService.clear();
        chatService.reset();
        TestAiChatPanelProvider.reset();
    }

    @Test
    void setConversation_givesThePanelANewProviderForEachConversation() {
        AiConversation first = conversationService.addConversation("First");
        AiConversation second = conversationService.addConversation("Second");
        panel.llmProviders.clear();

        fragment.setConversation(first);
        fragment.setConversation(second);

        assertEquals(2, panel.llmProviders.size());
        assertNotNull(panel.llmProviders.get(0));
        assertNotNull(panel.llmProviders.get(1));
        assertNotSame(panel.llmProviders.get(0), panel.llmProviders.get(1));
        assertSame(second, panel.conversation);
    }

    @Test
    void setConversation_aiUnavailable_panelGetsNoProvider() {
        AiConversation conversation = conversationService.addConversation("Chat");
        chatService.setAvailable(false);

        fragment.setConversation(conversation);

        assertNull(panel.llmProvider);
        assertSame(conversation, panel.conversation);
    }

    @Test
    void hostFactory_usedInsteadOfTheBean() {
        AiConversation conversation = conversationService.addConversation("Chat");
        TestLlmProvider mine = new TestLlmProvider();
        AiChatLlmProviderFactory factory = () -> mine;

        fragment.setLlmProviderFactory(factory);
        fragment.setConversation(conversation);

        assertSame(factory, fragment.getLlmProviderFactory());
        assertSame(mine, panel.llmProvider);

        // With a conversation bound, a new factory takes effect at once.
        TestLlmProvider other = new TestLlmProvider();
        fragment.setLlmProviderFactory(() -> other);

        assertSame(other, panel.llmProvider);
    }

    @Test
    void hostMethods_delegateToThePanel() {
        AiConversation conversation = conversationService.addConversation("Chat");
        fragment.setConversation(conversation);
        assertTrue(renameButtonVisible());

        fragment.sendMessage("Hi");
        fragment.setMessageInputEnabled(false);
        fragment.focusMessageInput();
        assertFalse(fragment.isAwaitingResponse());
        panel.generating = true;

        assertEquals(List.of("Hi"), panel.sentTexts);
        assertFalse(panel.inputEnabled);
        assertEquals(1, panel.focusCount);
        assertTrue(fragment.isAwaitingResponse());

        fragment.setReadOnly(true);

        assertTrue(panel.readOnly);
        assertFalse(renameButtonVisible());
    }

    @Test
    void setConversation_appliesTheTitleOnce() {
        AiConversation conversation = conversationService.addConversation("Chat");
        List<AiConversationTitleChangeEvent> titleEvents = new ArrayList<>();
        fragment.addTitleChangeListener(titleEvents::add);

        fragment.setConversation(conversation);

        assertEquals(List.of("Chat"), titles(titleEvents));
        assertEquals("Chat", title().getText());
    }

    @Test
    void setConversation_staleInstance_showsTheStoredTitleOnce() {
        AiConversation stale = conversationService.addConversation("New AI Conversation");
        // The title was generated after the host loaded its instance.
        AiConversation generated = metadata.create(AiConversation.class);
        generated.setId(stale.getId());
        generated.setTitle("Generated title");
        generated.setCreatedDate(stale.getCreatedDate());
        conversationService.save(generated);
        List<AiConversationTitleChangeEvent> titleEvents = new ArrayList<>();
        fragment.addTitleChangeListener(titleEvents::add);

        fragment.setConversation(stale);

        assertEquals(List.of("Generated title"), titles(titleEvents));
        assertEquals("Generated title", title().getText());
    }

    @Test
    void messageSent_nothingLoadedBefore_onlyMessage_appliesAutoTitle() {
        AiConversation conversation = conversationService.addConversation("New AI Conversation");
        fragment.setConversation(conversation);

        // The saved question is already trimmed.
        panel.fireMessageSent(question(conversation, "Hello"));

        assertEquals("Hello", conversationService.loadConversation(conversation.getId()).getTitle());
        assertEquals("Hello", title().getText());
    }

    @Test
    void messageSent_nothingLoadedBefore_earlierMessages_keepsTitle() {
        AiConversation conversation = conversationService.addConversation("Earlier title");
        question(conversation, "Earlier question");
        fragment.setConversation(conversation);

        panel.fireMessageSent(question(conversation, "Hello"));

        assertEquals("Earlier title", conversationService.loadConversation(conversation.getId()).getTitle());
        assertEquals("Earlier title", title().getText());
    }

    @Test
    void messageSent_panelLoadedAnEmptyConversation_first_thenTheNextOneIsNot() {
        AiConversation conversation = conversationService.addConversation("New AI Conversation");
        fragment.setConversation(conversation);
        panel.messageLoader.load(new AiChatMessageLoader.Context(conversation));

        panel.fireMessageSent(question(conversation, "Hello"));
        panel.fireMessageSent(question(conversation, "And another one"));

        assertEquals("Hello", conversationService.loadConversation(conversation.getId()).getTitle());
        assertEquals("Hello", title().getText());
    }

    @Test
    void messageSent_panelLoadedMessages_notFirst() {
        AiConversation conversation = conversationService.addConversation("Earlier title");
        fragment.setConversation(conversation);
        question(conversation, "Earlier question");
        panel.messageLoader.load(new AiChatMessageLoader.Context(conversation));
        // What the panel loaded decides, not what is stored when the message is sent.
        messageService.clear();

        panel.fireMessageSent(question(conversation, "Hello"));

        assertEquals("Earlier title", conversationService.loadConversation(conversation.getId()).getTitle());
    }

    @Test
    void messageSent_loadOfAnotherConversation_ignored() {
        AiConversation conversation = conversationService.addConversation("Earlier title");
        AiConversation other = conversationService.addConversation("Other");
        question(conversation, "Earlier question");
        fragment.setConversation(conversation);
        panel.messageLoader.load(new AiChatMessageLoader.Context(conversation));

        panel.messageLoader.load(new AiChatMessageLoader.Context(other));
        panel.fireMessageSent(question(conversation, "Hello"));

        assertEquals("Earlier title", conversationService.loadConversation(conversation.getId()).getTitle());
    }

    @Test
    void messageSent_afterRebind_loadOfThePreviousConversationForgotten() {
        AiConversation previous = conversationService.addConversation("Previous");
        AiConversation conversation = conversationService.addConversation("Earlier title");
        question(conversation, "Earlier question");
        fragment.setConversation(previous);
        panel.messageLoader.load(new AiChatMessageLoader.Context(previous));

        fragment.setConversation(conversation);
        panel.fireMessageSent(question(conversation, "Hello"));

        assertEquals("Earlier title", conversationService.loadConversation(conversation.getId()).getTitle());
    }

    @Test
    void loader_loadsTheConversationsMessages() {
        AiConversation conversation = conversationService.addConversation("Chat");
        AiChatMessage question = messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
        AiChatMessage answer = messageService.createMessage(conversation, AiChatMessageType.ASSISTANT, "Hello!");
        fragment.setConversation(conversation);

        List<AiChatMessage> loaded = panel.messageLoader.load(new AiChatMessageLoader.Context(conversation));

        assertEquals(List.of(question.getId(), answer.getId()), loaded.stream().map(AiChatMessage::getId).toList());
    }

    @Test
    void conversationDeleted_clearsThePanel_andFiresNotFoundOnce() {
        AiConversation conversation = conversationService.addConversation("Chat");
        List<AiConversationNotFoundEvent> notFoundEvents = new ArrayList<>();
        fragment.addConversationNotFoundListener(notFoundEvents::add);
        when(manager.subscribe(any(), any(), any())).thenThrow(new AccessDeniedException("entity", "AiConversation"));

        // The fragment learns of the loss when it subscribes to the conversation on binding.
        fragment.setConversation(conversation);

        assertEquals(1, notFoundEvents.size());
        assertSame(fragment, notFoundEvents.get(0).getSource());
        assertNull(panel.conversation);
        assertNull(panel.conversations.getLast());
        assertNull(panel.llmProvider);
        assertEquals("", title().getText());
        assertFalse(renameButtonVisible());
    }

    @Test
    void titleReloaded_whenAnotherTabStartsAResponse() {
        AiConversation conversation = conversationService.addConversation("Chat");
        fragment.setConversation(conversation);
        // Another tab renamed the conversation.
        AiConversation renamed = metadata.create(AiConversation.class);
        renamed.setId(conversation.getId());
        renamed.setTitle("Renamed elsewhere");
        renamed.setCreatedDate(conversation.getCreatedDate());
        conversationService.save(renamed);

        subscriptions.deliver(new AiChatGenerationStartedEvent(this, conversation.getId(), UUID.randomUUID()));

        assertEquals("Renamed elsewhere", title().getText());
    }

    @Test
    void titleReloaded_whenAResponseEnds_notOnToolStatuses() {
        AiConversation conversation = conversationService.addConversation("Chat");
        UUID generationId = UUID.randomUUID();
        fragment.setConversation(conversation);
        List<AiConversationTitleChangeEvent> titleEvents = new ArrayList<>();
        fragment.addTitleChangeListener(titleEvents::add);
        // The title is the same: no change is reported.
        subscriptions.deliver(new AiChatGenerationStartedEvent(this, conversation.getId(), generationId));
        renameElsewhere(conversation, "Titled in the background");

        subscriptions.deliver(new AiChatGenerationProgressEvent(this, conversation.getId(), generationId,
                new AiToolStatusUpdate("Searching"), 1));

        assertEquals("Chat", title().getText());

        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), generationId,
                question(conversation, "Answer")));

        assertEquals("Titled in the background", title().getText());
        assertEquals(List.of("Titled in the background"), titles(titleEvents));
    }

    @Test
    void detach_unsubscribes_reattach_subscribesAgain_andShowsTheTitleChangedMeanwhile() {
        AiConversation conversation = conversationService.addConversation("Chat");
        fragment.setConversation(conversation);
        assertEquals(1, subscriptions.getActiveCount());

        view.getContent().remove(fragment);

        assertEquals(0, subscriptions.getActiveCount());

        renameElsewhere(conversation, "Renamed elsewhere");
        view.getContent().add(fragment);

        assertEquals(1, subscriptions.getActiveCount());
        assertEquals("Renamed elsewhere", title().getText());
    }

    @Test
    void setConversation_beforeAttach_subscribesOnAttach_appliesTheTitleOnce() {
        AiConversation conversation = conversationService.addConversation("Chat");
        view.getContent().remove(fragment);
        List<AiConversationTitleChangeEvent> titleEvents = new ArrayList<>();
        fragment.addTitleChangeListener(titleEvents::add);

        fragment.setConversation(conversation);
        assertEquals(0, subscriptions.getActiveCount());
        view.getContent().add(fragment);

        assertEquals(1, subscriptions.getActiveCount());
        assertEquals(List.of("Chat"), titles(titleEvents));
    }

    @Test
    void rebind_replacesTheSubscription() {
        AiConversation first = conversationService.addConversation("First");
        AiConversation second = conversationService.addConversation("Second");

        fragment.setConversation(first);
        fragment.setConversation(second);
        assertEquals(1, subscriptions.getActiveCount());

        fragment.setConversation(null);

        assertEquals(2, subscriptions.getSubscribeCount());
        assertEquals(0, subscriptions.getActiveCount());
    }

    void renameElsewhere(AiConversation conversation, String title) {
        AiConversation renamed = metadata.create(AiConversation.class);
        renamed.setId(conversation.getId());
        renamed.setTitle(title);
        renamed.setCreatedDate(conversation.getCreatedDate());
        conversationService.save(renamed);
    }

    List<String> titles(List<AiConversationTitleChangeEvent> titleEvents) {
        return titleEvents.stream().map(AiConversationTitleChangeEvent::getTitle).toList();
    }

    AiChatMessage question(AiConversation conversation, String text) {
        return messageService.createMessage(conversation, AiChatMessageType.USER, text);
    }

    H3 title() {
        return (H3) UiComponentUtils.getComponent(fragment, "conversationTitle");
    }

    boolean renameButtonVisible() {
        return UiComponentUtils.getComponent(fragment, "renameConversationBtn").isVisible();
    }
}
