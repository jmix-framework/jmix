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

package chat_panel;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.data.provider.DataProvider;
import com.vaadin.flow.data.provider.Query;
import com.vaadin.flow.internal.StateNode;
import io.jmix.aitools.tool.AiToolStatusUpdate;
import io.jmix.aitoolsflowui.fragment.chat.AiChatFragment;
import io.jmix.aitoolsflowui.fragment.chat.AiChatMessageSentEvent;
import io.jmix.aitoolsflowui.fragment.chat.component.timeline.TimelineChatPanel;
import io.jmix.aitoolsflowui.fragment.chat.component.timeline.TimelineItem;
import io.jmix.aitoolsflowui.fragment.chat.component.timeline.TimelineItemStatus;
import io.jmix.aitoolsflowui.fragment.chat.component.timeline.TimelineItemType;
import io.jmix.aitoolsflowui.fragment.input.AiChatInputFragment;
import io.jmix.aitoolsflowui.generation.AiChatGeneration;
import io.jmix.aitoolsflowui.generation.AiChatGenerationManager;
import io.jmix.aitoolsflowui.generation.AiChatGenerationStartResult;
import io.jmix.aitoolsflowui.generation.AiChatGenerationRejectedException;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationCancelledEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationCompletedEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationFailedEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationProgressEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationStartedEvent;
import io.jmix.aitoolsflowui.model.AiChatMessage;
import io.jmix.aitoolsflowui.model.AiChatMessageType;
import io.jmix.aitoolsflowui.model.AiConversation;
import io.jmix.core.Messages;
import io.jmix.core.Metadata;
import io.jmix.core.security.AccessDeniedException;
import io.jmix.flowui.Fragments;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.component.UiComponentUtils;
import io.jmix.flowui.component.textarea.JmixTextArea;
import io.jmix.flowui.component.virtuallist.JmixVirtualList;
import io.jmix.flowui.fragment.FragmentUtils;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.model.CollectionChangeType;
import io.jmix.flowui.model.CollectionContainer;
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
import test_support.TestLlmProvider;
import test_support.TestUiAccess;
import test_support.view.ChatEmbedTestView;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The add-on's timeline runs the chat of its conversation through its generation provider: it shows the messages,
 * sends, shows the running response and its outcome, and follows responses started elsewhere.
 */
@UiTest(viewBasePackages = {"io.jmix.aitoolsflowui.view", "test_support.view"})
@SpringBootTest(classes = {AiToolsFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
class TimelineChatPanelTest {

    static final UUID GENERATION_ID = UUID.randomUUID();

    @Autowired
    ViewNavigationSupport navigationSupport;
    @Autowired
    Fragments fragments;
    @Autowired
    Messages messages;
    @Autowired
    Metadata metadata;
    @Autowired
    TestAiConversationService conversationService;
    @Autowired
    TestAiChatMessageService messageService;

    @MockitoBean
    AiChatGenerationManager manager;
    // Deep stubs keep notifications a test does not look at from failing on a null builder.
    @MockitoBean(answers = Answers.RETURNS_DEEP_STUBS)
    Notifications notifications;

    TestGenerationSubscriptions subscriptions;
    ChatEmbedTestView view;
    TimelineChatPanel panel;
    AiConversation conversation;
    final TestLlmProvider provider = new TestLlmProvider();
    final List<AiChatMessageSentEvent> sentEvents = new ArrayList<>();
    final AtomicInteger loads = new AtomicInteger();

    @BeforeEach
    void setUp() {
        subscriptions = TestGenerationSubscriptions.install(manager);
        conversation = conversationService.addConversation("Chat");
        navigationSupport.navigate(ChatEmbedTestView.class);
        view = UiTestUtils.getCurrentView();
        // A panel of its own rather than the embedded fragment's: the fragment would also follow the conversation.
        panel = createPanel();
        view.getContent().add(panel);
    }

    @AfterEach
    void tearDown() {
        conversationService.clear();
        messageService.clear();
    }

    @Test
    void setConversation_showsHistoryAtOnce() {
        messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
        messageService.createMessage(conversation, AiChatMessageType.ASSISTANT, "Hello!");

        bind();

        assertEquals(List.of(TimelineItemType.USER, TimelineItemType.ASSISTANT), timelineTypes());
    }

    @Test
    void input_hiddenWithoutConversationOrProvider_orReadOnly() {
        panel.setLlmProvider(provider);
        assertFalse(inputContainer().isVisible());

        panel.setConversation(conversation);
        assertTrue(inputContainer().isVisible());

        panel.setLlmProvider(null);
        assertFalse(inputContainer().isVisible());

        panel.setLlmProvider(provider);
        panel.setReadOnly(true);
        assertFalse(inputContainer().isVisible());
    }

    @Test
    void setLlmProvider_isTheTargetOfTheGeneration() {
        panel.setLlmProvider(provider);

        assertSame(provider, panel.getLlmProvider());
    }

    @Test
    void send_accepted_appendsQuestionAndThinking_locksInput_firesMessageSent() {
        startReturnsSavedQuestion();
        bind();

        submit("Hi");

        assertEquals(List.of(TimelineItemType.USER, TimelineItemType.ASSISTANT_THINKING), timelineTypes());
        assertEquals("Hi", timelineItems().get(0).getMessage().getContent());
        assertFalse(messageInput().isInputEnabled());
        assertTrue(panel.isGenerating());
        assertEquals(1, sentEvents.size());
        assertEquals("Hi", sentEvents.get(0).getMessage().getContent());
        verify(manager).start(eq(conversation), eq("Hi"), same(provider));
    }

    @Test
    void conversationThenProvider_sendsAndShowsTheAnswer() {
        startReturnsSavedQuestion();
        // The reverse of bind(): the order does not matter.
        panel.setConversation(conversation);
        panel.setLlmProvider(provider);

        submit("Hi");

        verify(manager).start(eq(conversation), eq("Hi"), same(provider));
        assertEquals(List.of(TimelineItemType.USER, TimelineItemType.ASSISTANT_THINKING), timelineTypes());

        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION_ID,
                answer("Hello!")));

        assertEquals(List.of(TimelineItemType.USER, TimelineItemType.ASSISTANT), timelineTypes());
        assertEquals("Hello!", timelineItems().get(1).getMessage().getContent());
        assertFalse(panel.isGenerating());
    }

    @Test
    void sendMessage_beforeAttach_sentOnAttach() {
        startReturnsSavedQuestion();
        TimelineChatPanel detached = createPanel();
        detached.setLlmProvider(provider);
        detached.setConversation(conversation);

        detached.sendMessage("Hi");
        verify(manager, never()).start(any(), any(), any());

        view.getContent().add(detached);

        verify(manager).start(eq(conversation), eq("Hi"), same(provider));
        assertEquals(List.of(TimelineItemType.USER, TimelineItemType.ASSISTANT_THINKING), timelineTypes(detached));
        assertTrue(detached.isGenerating());
        assertEquals(1, sentEvents.size());

        // Sent once: a re-attach does not send it again.
        view.getContent().remove(detached);
        view.getContent().add(detached);
        verify(manager).start(any(), any(), any());
    }

    @Test
    void sendMessage_beforeAttach_thenAnotherConversation_dropsIt() {
        AiConversation second = conversationService.addConversation("Second");
        startReturnsSavedQuestion();
        TimelineChatPanel detached = createPanel();
        detached.setLlmProvider(provider);
        detached.setConversation(conversation);
        detached.sendMessage("Hi");

        detached.setConversation(second);
        view.getContent().add(detached);

        verify(manager, never()).start(any(), any(), any());
    }

    @Test
    void send_rejected_putsTheTextBack_andRestores() {
        when(manager.start(any(), any(), any())).thenThrow(new AiChatGenerationRejectedException(conversation.getId()));
        bind();

        submit("Mine");
        // Saved by the other tab meanwhile: only the restore's reload shows it.
        messageService.createMessage(conversation, AiChatMessageType.USER, "Meanwhile");

        assertEquals("Mine", messageField().getValue());
        TestUiAccess.roundtrip();
        assertEquals(List.of("Meanwhile"), timelineItems().stream()
                .map(item -> item.getMessage().getContent())
                .toList());
        assertTrue(messageInput().isInputEnabled());
        assertFalse(panel.isGenerating());
        assertTrue(sentEvents.isEmpty());
        verify(notifications).create(messages.getMessage(AiChatFragment.class, "aiChatFragment.alreadyResponding"));
    }

    @Test
    void send_startFails_showsError_andPutsTheTextBack() {
        when(manager.start(any(), any(), any())).thenThrow(new IllegalStateException("Model is down"));
        bind();

        submit("Mine");
        TestUiAccess.roundtrip();

        assertEquals("Mine", messageField().getValue());
        assertTrue(timelineItems().isEmpty());
        assertFalse(panel.isGenerating());
        assertTrue(sentEvents.isEmpty());
        verify(notifications).create(errorText());
    }

    @Test
    void sendMessage_fromHost_rejected_leavesTheInputEmpty() {
        when(manager.start(any(), any(), any())).thenThrow(new AiChatGenerationRejectedException(conversation.getId()));
        bind();

        panel.sendMessage("Mine");

        assertEquals("", messageField().getValue());
        assertTrue(sentEvents.isEmpty());
    }

    @Test
    void sendMessage_fromHost_blankOrWhileRunning_ignored() {
        startReturnsSavedQuestion();
        bind();

        panel.sendMessage("   ");
        verify(manager, never()).start(any(), any(), any());

        panel.sendMessage("  Hi  ");
        panel.sendMessage("Again");

        verify(manager).start(any(), eq("Hi"), any());
        verify(manager, never()).start(any(), eq("Again"), any());
        assertEquals(List.of(TimelineItemType.USER, TimelineItemType.ASSISTANT_THINKING), timelineTypes());
    }

    @Test
    void sendMessage_withoutConversationOrProvider_ignored() {
        startReturnsSavedQuestion();
        panel.setLlmProvider(provider);
        panel.sendMessage("No conversation");

        panel.setLlmProvider(null);
        panel.setConversation(conversation);
        panel.sendMessage("No provider");

        verify(manager, never()).start(any(), any(), any());
        assertTrue(timelineItems().isEmpty());
    }

    @Test
    void running_fromAnotherTab_reloadThenThinkingWithStatuses_andFollowsIt() {
        bind();
        messageService.createMessage(conversation, AiChatMessageType.USER, "From the other tab");

        subscriptions.deliver(new AiChatGenerationStartedEvent(this, conversation.getId(), GENERATION_ID));
        subscriptions.deliver(new AiChatGenerationProgressEvent(this, conversation.getId(), GENERATION_ID,
                new AiToolStatusUpdate("Searching", "3 found"), 1));

        assertEquals(List.of(TimelineItemType.USER, TimelineItemType.ASSISTANT_THINKING), timelineTypes());
        assertEquals("From the other tab", timelineItems().get(0).getMessage().getContent());
        List<TimelineItemStatus> statuses = timelineItems().get(1).getStatusUpdates();
        assertEquals(List.of("Searching"), statuses.stream().map(TimelineItemStatus::getMessage).toList());
        assertEquals("3 found", statuses.get(0).getResultSnippet());
        assertFalse(messageInput().isInputEnabled());
        assertTrue(panel.isGenerating());

        int loadsBeforeAnswer = loads.get();
        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION_ID,
                answer("Hello!")));

        // Followed: the answer comes with the outcome, not with a reload.
        assertEquals(List.of(TimelineItemType.USER, TimelineItemType.ASSISTANT), timelineTypes());
        assertEquals("Hello!", timelineItems().get(1).getMessage().getContent());
        assertEquals(loadsBeforeAnswer, loads.get());
        assertTrue(messageInput().isInputEnabled());
        verify(manager, never()).start(any(), any(), any());
    }

    @Test
    void setConversation_responseRunning_showsThinkingWithSnapshotStatusesOnce_andFollowsIt() {
        messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
        subscriptions.setSnapshot(new AiChatGeneration(conversation.getId(), GENERATION_ID,
                List.of(new AiToolStatusUpdate("Searching", "3 found"), new AiToolStatusUpdate("Sorting")), 2));
        CollectionContainer<TimelineItem> timelineItemsDc =
                FragmentUtils.getFragmentData(panel).getContainer("timelineItemsDc");
        AtomicInteger rowRenders = new AtomicInteger();
        timelineItemsDc.addCollectionChangeListener(event -> {
            if (event.getChangeType() == CollectionChangeType.SET_ITEM) {
                rowRenders.incrementAndGet();
            }
        });

        bind();

        assertEquals(List.of(TimelineItemType.USER, TimelineItemType.ASSISTANT_THINKING), timelineTypes());
        assertEquals(List.of("Searching", "Sorting"), timelineItems().get(1).getStatusUpdates().stream()
                .map(TimelineItemStatus::getMessage)
                .toList());
        assertEquals(1, rowRenders.get());
        assertFalse(messageInput().isInputEnabled());
        assertTrue(panel.isGenerating());

        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION_ID,
                answer("Hello!")));

        assertEquals(List.of(TimelineItemType.USER, TimelineItemType.ASSISTANT), timelineTypes());
        assertEquals("Hello!", timelineItems().get(1).getMessage().getContent());
        assertFalse(panel.isGenerating());
        verify(manager, never()).start(any(), any(), any());
    }

    @Test
    void started_late_answerAlreadyLoaded_completedShowsItOnce() {
        bind();
        messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
        AiChatMessage saved = messageService.createMessage(conversation, AiChatMessageType.ASSISTANT, "Hello!");

        subscriptions.deliver(new AiChatGenerationStartedEvent(this, conversation.getId(), GENERATION_ID));
        assertEquals(List.of(TimelineItemType.USER, TimelineItemType.ASSISTANT, TimelineItemType.ASSISTANT_THINKING),
                timelineTypes());

        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION_ID, saved));

        assertEquals(List.of(TimelineItemType.USER, TimelineItemType.ASSISTANT), timelineTypes());
        assertTrue(messageInput().isInputEnabled());
        assertFalse(panel.isGenerating());
    }

    @Test
    void snapshot_answerSavedMeanwhile_completedShowsItOnce() {
        messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
        AiChatMessage saved = messageService.createMessage(conversation, AiChatMessageType.ASSISTANT, "Hello!");
        subscriptions.setSnapshot(new AiChatGeneration(conversation.getId(), GENERATION_ID, List.of(), 0));

        bind();
        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION_ID, saved));

        assertEquals(List.of(TimelineItemType.USER, TimelineItemType.ASSISTANT), timelineTypes());
        assertTrue(messageInput().isInputEnabled());
        assertFalse(panel.isGenerating());
    }

    @Test
    void responseFoundRunning_isFollowedWithoutARequest() {
        messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
        subscriptions.setSnapshot(new AiChatGeneration(conversation.getId(), GENERATION_ID, List.of(), 0));

        bind();
        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION_ID,
                answer("Hello!")));

        verify(manager, never()).start(any(), any(), any());
        verify(manager, never()).retry(any(), any(), any());
        assertEquals(List.of(TimelineItemType.USER, TimelineItemType.ASSISTANT), timelineTypes());
        assertTrue(messageInput().isInputEnabled());
        assertFalse(panel.isGenerating());
    }

    @Test
    void send_thenItsStarted_keepsTheRows_withoutReload() {
        startReturnsSavedQuestion();
        bind();
        submit("Hi");
        // A reload would now show an empty conversation.
        messageService.clear();

        subscriptions.deliver(new AiChatGenerationStartedEvent(this, conversation.getId(), GENERATION_ID));

        assertEquals(List.of(TimelineItemType.USER, TimelineItemType.ASSISTANT_THINKING), timelineTypes());
    }

    @Test
    void setConversation_rebindWhileRunning_clearsThinking_andUnlocks() {
        AiConversation second = conversationService.addConversation("Second");
        bind();
        subscriptions.deliver(new AiChatGenerationStartedEvent(this, conversation.getId(), GENERATION_ID));

        panel.setConversation(second);

        assertTrue(timelineItems().isEmpty());
        assertFalse(panel.isGenerating());
        assertTrue(messageInput().isInputEnabled());
    }

    @Test
    void reattach_responseCompletedWhileDetached_showsAnswerAtOnce_andUnlocks() {
        bind();
        subscriptions.deliver(new AiChatGenerationStartedEvent(this, conversation.getId(), GENERATION_ID));
        view.getContent().remove(panel);
        messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
        messageService.createMessage(conversation, AiChatMessageType.ASSISTANT, "Hello!");

        view.getContent().add(panel);

        assertEquals(List.of(TimelineItemType.USER, TimelineItemType.ASSISTANT), timelineTypes());
        assertFalse(panel.isGenerating());
        assertTrue(messageInput().isInputEnabled());
    }

    @Test
    void completed_showsTheAnswerWithoutReload_marksItFresh_unlocksAndFocuses() {
        startReturnsSavedQuestion();
        bind();
        submit("Hi");
        subscriptions.deliver(new AiChatGenerationStartedEvent(this, conversation.getId(), GENERATION_ID));
        int loadsBeforeAnswer = loads.get();
        // Not in the store: only the outcome can show it.
        AiChatMessage answer = answer("Hello!");
        focusCalls();

        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION_ID, answer));

        assertEquals(List.of(TimelineItemType.USER, TimelineItemType.ASSISTANT), timelineTypes());
        TimelineItem answerItem = timelineItems().get(1);
        assertSame(answer, answerItem.getMessage());
        // TRUE until the renderer draws the row, FALSE after it consumed the marker; null means never marked.
        assertNotNull(answerItem.getFresh());
        assertEquals(loadsBeforeAnswer, loads.get());
        assertTrue(messageInput().isInputEnabled());
        assertFalse(panel.isGenerating());
        assertFalse(focusCalls().isEmpty());
    }

    @Test
    void messageSentListenerFails_theAnswerIsStillFollowed() {
        startReturnsSavedQuestion();
        bind();
        panel.addMessageSentListener(event -> {
            throw new IllegalStateException("Listener failure");
        });
        submit("Hi");
        AiChatMessage answer = answer("Hello!");

        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION_ID, answer));

        assertEquals(List.of(TimelineItemType.USER, TimelineItemType.ASSISTANT), timelineTypes());
        assertTrue(messageInput().isInputEnabled());
        assertFalse(panel.isGenerating());
    }

    @Test
    void failed_showsErrorRow_andUnlocks() {
        bind();
        subscriptions.deliver(new AiChatGenerationStartedEvent(this, conversation.getId(), GENERATION_ID));

        subscriptions.deliver(new AiChatGenerationFailedEvent(this, conversation.getId(), GENERATION_ID));

        assertEquals(List.of(TimelineItemType.ASSISTANT), timelineTypes());
        assertEquals(errorText(), timelineItems().get(0).getMessage().getContent());
        assertTrue(messageInput().isInputEnabled());
        assertFalse(panel.isGenerating());
    }

    @Test
    void cancelled_dropsThinking_andUnlocks_withoutErrorRow() {
        bind();
        subscriptions.deliver(new AiChatGenerationStartedEvent(this, conversation.getId(), GENERATION_ID));

        subscriptions.deliver(new AiChatGenerationCancelledEvent(this, conversation.getId(), GENERATION_ID));

        assertTrue(timelineItems().isEmpty());
        assertTrue(messageInput().isInputEnabled());
        assertFalse(panel.isGenerating());
    }

    @Test
    void hostDisabledInput_staysDisabledAfterOutcome() {
        bind();
        panel.setInputEnabled(false);
        subscriptions.deliver(new AiChatGenerationStartedEvent(this, conversation.getId(), GENERATION_ID));
        focusCalls();

        subscriptions.deliver(new AiChatGenerationFailedEvent(this, conversation.getId(), GENERATION_ID));

        assertFalse(panel.isGenerating());
        assertFalse(messageInput().isInputEnabled());
        assertTrue(focusCalls().isEmpty());

        panel.setInputEnabled(true);
        assertTrue(messageInput().isInputEnabled());
    }

    @Test
    void noStopControl() {
        startReturnsSavedQuestion();
        bind();

        submit("Hi");

        // While the response runs, the only button of the panel is the input's Send.
        Component sendButton = UiComponentUtils.getComponent(inputPanel(), "sendButton");
        assertEquals(List.of(sendButton), descendants(panel)
                .filter(Button.class::isInstance)
                .toList());
    }

    @Test
    void conversationNotFound_onReattach_clearsTheTimeline_andHidesInput() {
        messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
        bind();
        assertEquals(1, timelineItems().size());
        when(manager.subscribe(any(), any(), any())).thenThrow(new AccessDeniedException("entity", "AiConversation"));

        // A re-attach brings the panel in line with the conversation, as a Tabbed Mode tab switch does.
        view.getContent().remove(panel);
        view.getContent().add(panel);

        assertTrue(timelineItems().isEmpty());
        assertFalse(panel.isGenerating());
        assertFalse(inputContainer().isVisible());
    }

    @Test
    void conversationDeletedWhileOpen_send_clearsTheTimeline_andHidesInput() {
        messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
        bind();
        when(manager.start(any(), any(), any())).thenThrow(new AccessDeniedException("entity", "AiConversation"));
        doThrow(new AccessDeniedException("entity", "AiConversation")).when(manager).subscribe(any(), any(), any());

        submit("Hi");
        TestUiAccess.roundtrip();

        assertFalse(inputContainer().isVisible());
        assertTrue(timelineItems().isEmpty());
        assertTrue(sentEvents.isEmpty());
        verifyNoInteractions(notifications);
    }

    TimelineChatPanel createPanel() {
        TimelineChatPanel created = fragments.create(view, TimelineChatPanel.class);
        created.setMessageLoader(context -> {
            loads.incrementAndGet();
            return List.copyOf(messageService.loadMessages(context.getConversation()));
        });
        created.addMessageSentListener(sentEvents::add);
        return created;
    }

    void bind() {
        panel.setLlmProvider(provider);
        panel.setConversation(conversation);
    }

    void startReturnsSavedQuestion() {
        when(manager.start(any(), any(), any())).thenAnswer(inv ->
                new AiChatGenerationStartResult(GENERATION_ID, messageService.createMessage(
                        inv.getArgument(0), AiChatMessageType.USER, inv.getArgument(1))));
    }

    AiChatMessage answer(String text) {
        AiChatMessage answer = metadata.create(AiChatMessage.class);
        answer.setConversation(conversation);
        answer.setType(AiChatMessageType.ASSISTANT);
        answer.setContent(text);
        return answer;
    }

    String errorText() {
        return messages.getMessage(AiChatFragment.class, "aiChatFragment.errorProcessingMessage");
    }

    Component inputContainer() {
        return UiComponentUtils.getComponent(panel, "chatInputContainer");
    }

    AiChatInputFragment messageInput() {
        return (AiChatInputFragment) UiComponentUtils.getComponent(panel, "chatInput");
    }

    Composite<?> inputPanel() {
        return (Composite<?>) UiComponentUtils.getComponent(messageInput(), "inputPanelContainer")
                .getChildren().findFirst().orElseThrow();
    }

    JmixTextArea messageField() {
        return (JmixTextArea) UiComponentUtils.getComponent(inputPanel(), "messageField");
    }

    void submit(String text) {
        messageField().setValue(text);
        ((JmixButton) UiComponentUtils.getComponent(inputPanel(), "sendButton")).click();
    }

    /**
     * Takes the focus calls on the message field queued since the last call, as the end of a request would.
     */
    List<String> focusCalls() {
        StateNode field = messageField().getElement().getNode();
        UI ui = UI.getCurrent();
        // An element's JavaScript call is queued only before the response is written.
        ui.getInternals().getStateTree().runExecutionsBeforeClientResponse();
        return ui.getInternals().dumpPendingJavaScriptInvocations().stream()
                .filter(invocation -> invocation.getOwner() == field)
                .map(invocation -> invocation.getInvocation().getExpression())
                .filter(expression -> expression.contains("focus"))
                .toList();
    }

    List<TimelineItem> timelineItems() {
        return timelineItems(panel);
    }

    List<TimelineItem> timelineItems(TimelineChatPanel timelinePanel) {
        @SuppressWarnings("unchecked")
        JmixVirtualList<TimelineItem> list =
                (JmixVirtualList<TimelineItem>) UiComponentUtils.getComponent(timelinePanel, "timelineList");
        @SuppressWarnings("unchecked")
        DataProvider<TimelineItem, Object> dataProvider =
                (DataProvider<TimelineItem, Object>) (DataProvider<?, ?>) list.getDataProvider();
        return dataProvider.fetch(new Query<>()).toList();
    }

    List<TimelineItemType> timelineTypes() {
        return timelineTypes(panel);
    }

    List<TimelineItemType> timelineTypes(TimelineChatPanel timelinePanel) {
        return timelineItems(timelinePanel).stream().map(TimelineItem::getType).toList();
    }

    Stream<Component> descendants(Component component) {
        return Stream.concat(Stream.of(component), component.getChildren().flatMap(this::descendants));
    }
}
