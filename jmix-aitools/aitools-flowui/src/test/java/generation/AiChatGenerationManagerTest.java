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

package generation;

import com.vaadin.flow.component.ai.provider.LLMProvider;
import io.jmix.aitools.tool.AiToolStatusUpdate;
import io.jmix.aitoolsflowui.generation.AiChatGeneration;
import io.jmix.aitoolsflowui.generation.AiChatGenerationManager;
import io.jmix.aitoolsflowui.generation.AiChatGenerationRejectedException;
import io.jmix.aitoolsflowui.generation.AiChatGenerationStartResult;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationCancelledEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationCompletedEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationFailedEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationProgressEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationStartedEvent;
import io.jmix.aitoolsflowui.model.AiChatMessage;
import io.jmix.aitoolsflowui.model.AiChatMessageType;
import io.jmix.aitoolsflowui.model.AiConversation;
import io.jmix.core.security.AccessDeniedException;
import io.jmix.flowui.UiEventPublisher;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEvent;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import test_support.AiToolsFlowuiTestConfiguration;
import test_support.TestAiChatMessageService;
import test_support.TestAiChatService;
import test_support.TestAiConversationService;
import test_support.TestAuthentication;
import test_support.TestGenerationWorkers;
import test_support.TestLlmProvider;
import test_support.TestUiUserEventCollector;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Background generation of assistant answers: persistence order, the one-per-conversation registry, tool status
 * relay, owner-only reads, failures, cancellation and the execution context of the worker.
 */
@SpringBootTest(classes = {AiToolsFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
class AiChatGenerationManagerTest {

    @Autowired AiChatGenerationManager manager;
    @Autowired TestAiChatService chatService;
    @Autowired TestAiConversationService conversationService;
    @Autowired TestAiChatMessageService messageService;
    @Autowired TestUiUserEventCollector events;

    final CountDownLatch release = new CountDownLatch(1);

    @Nullable TestGenerationWorkers ownWorkers;

    @BeforeEach
    void setUp() {
        events.clear();
    }

    @AfterEach
    void tearDown() {
        release.countDown();
        // A worker still running would write into the next test.
        events.awaitAllFinished();
        if (ownWorkers != null) {
            ownWorkers.restore();
        }
        chatService.reset();
        conversationService.clear();
        messageService.clear();
        events.clear();
    }

    @Test
    void start_persistsQuestionThenAnswer_andPublishesStartedCompleted() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");

        AiChatMessage question = TestAuthentication.callAs("alice",
                () -> manager.start(conversation, "Hi", new TestLlmProvider())).getQuestion();

        UiEventPublisher.UiUserEvent completed = events.await(AiChatGenerationCompletedEvent.class);
        List<AiChatMessage> messages = List.copyOf(messageService.loadMessages(conversation));
        assertEquals(List.of(AiChatMessageType.USER, AiChatMessageType.ASSISTANT),
                messages.stream().map(AiChatMessage::getType).toList());
        assertEquals(question.getId(), messages.get(0).getId());
        assertEquals(messages.get(1).getId(),
                ((AiChatGenerationCompletedEvent) completed.getEvent()).getAssistantMessageId());
        assertInstanceOf(AiChatGenerationStartedEvent.class, events.eventsOf(conversation.getId()).get(0));
        assertEquals(List.of("alice"), List.copyOf(completed.getUsernames()));
    }

    @Test
    void start_completed_answerPersistedAndEntryRemovedBeforeEvent() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        AtomicReference<Boolean> generatingAtEvent = new AtomicReference<>();
        AtomicInteger messagesAtEvent = new AtomicInteger();
        events.setOnEvent(event -> {
            if (event.getEvent() instanceof AiChatGenerationCompletedEvent) {
                generatingAtEvent.set(TestAuthentication.callAs("alice", () -> manager.isGenerating(conversation)));
                messagesAtEvent.set(messageService.loadMessages(conversation).size());
            }
        });

        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider()));
        events.await(AiChatGenerationCompletedEvent.class);

        assertEquals(Boolean.FALSE, generatingAtEvent.get());
        assertEquals(2, messagesAtEvent.get());
    }

    @Test
    void start_whileRunning_rejectedAndPersistsNothing() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        chatService.setResponder(spec -> awaitRelease());

        TestAuthentication.runAs("alice", () -> manager.start(conversation, "First", new TestLlmProvider()));

        assertThrows(AiChatGenerationRejectedException.class,
                () -> TestAuthentication.runAs("alice", () -> manager.start(conversation, "Second", new TestLlmProvider())));
        assertEquals(1, messageService.loadMessages(conversation).size());
    }

    @Test
    void start_otherUsersConversation_deniedAndPersistsNothing() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");

        assertThrows(AccessDeniedException.class,
                () -> TestAuthentication.runAs("bob", () -> manager.start(conversation, "Hi", new TestLlmProvider())));

        assertTrue(events.isEmpty());
        assertTrue(messageService.loadMessages(conversation).isEmpty());
        assertFalse(TestAuthentication.callAs("alice", () -> manager.isGenerating(conversation)));
    }

    @Test
    void start_conversationWithoutUsername_accessDecidedByConversationService() {
        // A custom AiConversationService may keep the owner elsewhere; returning the conversation grants access.
        AiConversation conversation = conversationService.addConversation("Chat");

        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider()));

        events.await(AiChatGenerationCompletedEvent.class);
        assertEquals(2, messageService.loadMessages(conversation).size());
    }

    @Test
    void start_conversationNotFound_deniedAndPersistsNothing() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        conversationService.remove(conversation);

        assertThrows(AccessDeniedException.class,
                () -> TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider())));

        assertTrue(events.isEmpty());
        assertTrue(messageService.loadMessages(conversation).isEmpty());
    }

    @Test
    void onToolStatus_running_foldedIntoSnapshot_andPublishedAsProgress() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        chatService.setResponder(spec -> {
            String id = spec.getCorrelationId();
            chatService.publishStatus(id, new AiToolStatusUpdate("Searching"));
            chatService.publishStatus(id, new AiToolStatusUpdate("Searching", "3 found"));
            return awaitRelease();
        });

        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider()));
        awaitEventCount(conversation, AiChatGenerationProgressEvent.class, 2);

        AiChatGeneration snapshot = TestAuthentication.callAs("alice",
                () -> manager.getGeneration(conversation)).orElseThrow();
        assertEquals(1, snapshot.getStatuses().size());
        assertTrue(snapshot.getStatuses().get(0).isCompleted());
    }

    @Test
    void onToolStatus_numbersEveryUpdate_progressInOrder_andSnapshotCarriesLastNumber() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        chatService.setResponder(spec -> {
            String id = spec.getCorrelationId();
            chatService.publishStatus(id, new AiToolStatusUpdate("Searching"));
            // A repeated in-flight update changes nothing and is not published, but still takes a number.
            chatService.publishStatus(id, new AiToolStatusUpdate("Searching"));
            chatService.publishStatus(id, new AiToolStatusUpdate("Searching", "3 found"));
            chatService.publishStatus(id, new AiToolStatusUpdate("Sorting"));
            return awaitRelease();
        });

        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider()));
        awaitEventCount(conversation, AiChatGenerationProgressEvent.class, 3);

        assertEquals(List.of(1L, 3L, 4L), events.eventsOf(conversation.getId()).stream()
                .filter(AiChatGenerationProgressEvent.class::isInstance)
                .map(event -> ((AiChatGenerationProgressEvent) event).getSequence())
                .toList());
        AiChatGeneration snapshot = TestAuthentication.callAs("alice",
                () -> manager.getGeneration(conversation)).orElseThrow();
        assertEquals(4L, snapshot.getStatusSequence());
        assertEquals(2, snapshot.getStatuses().size());
    }

    @Test
    void onToolStatus_progressPublishBlocked_snapshotStillReadable() throws Exception {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        chatService.setResponder(spec -> {
            chatService.publishStatus(spec.getCorrelationId(), new AiToolStatusUpdate("Searching"));
            return awaitRelease();
        });
        CountDownLatch publishing = new CountDownLatch(1);
        CountDownLatch publishReleased = new CountDownLatch(1);
        events.setOnEvent(event -> {
            if (event.getEvent() instanceof AiChatGenerationProgressEvent) {
                publishing.countDown();
                await(publishReleased);
            }
        });
        ExecutorService reader = Executors.newSingleThreadExecutor();
        try {
            TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider()));
            assertTrue(publishing.await(5, TimeUnit.SECONDS));

            Future<Optional<AiChatGeneration>> snapshot = reader.submit(
                    () -> TestAuthentication.callAs("alice", () -> manager.getGeneration(conversation)));

            assertEquals(1L, snapshot.get(2, TimeUnit.SECONDS).orElseThrow().getStatusSequence());
        } finally {
            publishReleased.countDown();
            reader.shutdownNow();
        }
    }

    @Test
    void start_userMessageNotSavedYet_hiddenFromReads_butRejectsSecondStart() throws Exception {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        chatService.setResponder(spec -> awaitRelease());
        CountDownLatch saving = new CountDownLatch(1);
        CountDownLatch saveReleased = new CountDownLatch(1);
        messageService.setBeforeSave(AiChatMessageType.USER, () -> {
            saving.countDown();
            await(saveReleased);
        });
        ExecutorService starter = Executors.newSingleThreadExecutor();
        try {
            Future<?> firstStart = starter.submit(
                    () -> TestAuthentication.runAs("alice", () -> manager.start(conversation, "First", new TestLlmProvider())));
            assertTrue(saving.await(5, TimeUnit.SECONDS));

            assertTrue(TestAuthentication.callAs("alice", () -> manager.getGeneration(conversation)).isEmpty());
            assertFalse(TestAuthentication.callAs("alice", () -> manager.isGenerating(conversation)));
            assertThrows(AiChatGenerationRejectedException.class,
                    () -> TestAuthentication.runAs("alice", () -> manager.start(conversation, "Second", new TestLlmProvider())));

            saveReleased.countDown();
            firstStart.get(5, TimeUnit.SECONDS);

            assertTrue(TestAuthentication.callAs("alice", () -> manager.getGeneration(conversation)).isPresent());
        } finally {
            saveReleased.countDown();
            starter.shutdownNow();
        }
    }

    @Test
    void start_eventsSnapshotAndCorrelationId_carrySameGenerationId() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        AtomicReference<String> correlationId = new AtomicReference<>();
        chatService.setResponder(spec -> {
            String id = spec.getCorrelationId();
            correlationId.set(id);
            chatService.publishStatus(id, new AiToolStatusUpdate("Searching"));
            return awaitRelease();
        });

        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider()));
        awaitEventCount(conversation, AiChatGenerationProgressEvent.class, 1);
        UUID generationId = TestAuthentication.callAs("alice",
                () -> manager.getGeneration(conversation)).orElseThrow().getGenerationId();
        release.countDown();
        events.await(AiChatGenerationCompletedEvent.class);

        assertEquals(List.of(AiChatGenerationStartedEvent.class, AiChatGenerationProgressEvent.class,
                        AiChatGenerationCompletedEvent.class),
                events.eventsOf(conversation.getId()).stream().map(Object::getClass).toList());
        assertEquals(List.of(generationId, generationId, generationId), generationIds(conversation));
        assertEquals(generationId.toString(), correlationId.get());
    }

    @Test
    void start_nextResponseInConversation_getsNewGenerationId() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");

        TestAuthentication.runAs("alice", () -> manager.start(conversation, "First", new TestLlmProvider()));
        awaitEventCount(conversation, AiChatGenerationCompletedEvent.class, 1);
        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Second", new TestLlmProvider()));
        awaitEventCount(conversation, AiChatGenerationCompletedEvent.class, 2);

        List<UUID> ids = generationIds(conversation);
        assertEquals(4, ids.size());
        assertEquals(ids.get(0), ids.get(1));
        assertEquals(ids.get(2), ids.get(3));
        assertNotEquals(ids.get(0), ids.get(2));
    }

    @Test
    void onToolStatus_unknownCorrelationId_ignored() {
        chatService.publishStatus("unknown", new AiToolStatusUpdate("Searching"));

        assertTrue(events.isEmpty());
    }

    @Test
    void getGeneration_otherUser_seesNothing() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        chatService.setResponder(spec -> awaitRelease());
        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider()));

        assertTrue(TestAuthentication.callAs("bob", () -> manager.getGeneration(conversation)).isEmpty());
        assertFalse(TestAuthentication.callAs("bob", () -> manager.isGenerating(conversation)));
    }

    @Test
    void start_underSubstitution_ownedBySubstitutedUser_andSentToBoth() {
        AiConversation conversation = conversationService.addConversation("Chat", "boris");
        chatService.setResponder(spec -> awaitRelease());

        TestAuthentication.callAsSubstituting("anna", "boris", () -> manager.start(conversation, "Hi", new TestLlmProvider()));

        UiEventPublisher.UiUserEvent started = events.await(AiChatGenerationStartedEvent.class);
        assertEquals(List.of("boris", "anna"), List.copyOf(started.getUsernames()));
        assertTrue(TestAuthentication.callAs("boris", () -> manager.isGenerating(conversation)));
        assertFalse(TestAuthentication.callAs("anna", () -> manager.isGenerating(conversation)));
    }

    @Test
    void start_generationFails_publishesFailed_andPersistsNoAnswer() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        chatService.setResponder(spec -> {
            throw new IllegalStateException("model down");
        });

        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider()));

        events.await(AiChatGenerationFailedEvent.class);
        assertEquals(1, messageService.loadMessages(conversation).size());
        assertFalse(TestAuthentication.callAs("alice", () -> manager.isGenerating(conversation)));
    }

    @Test
    void start_blankAnswer_publishesFailed_andPersistsNoAnswer() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        chatService.setResponder(spec -> "  ");

        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider()));

        events.await(AiChatGenerationFailedEvent.class);
        assertEquals(1, messageService.loadMessages(conversation).size());
    }

    @Test
    void retry_unansweredQuestion_answersItWithoutSavingAnotherMessage() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        chatService.setResponder(spec -> {
            throw new IllegalStateException("model down");
        });
        AiChatMessage question = TestAuthentication.callAs("alice",
                () -> manager.start(conversation, "Hi", new TestLlmProvider())).getQuestion();
        events.await(AiChatGenerationFailedEvent.class);
        chatService.reset();
        events.clear();

        AiChatGenerationStartResult retried = TestAuthentication.callAs("alice",
                () -> manager.retry(conversation, question, new TestLlmProvider()));

        UiEventPublisher.UiUserEvent completed = events.await(AiChatGenerationCompletedEvent.class);
        assertNotNull(retried);
        assertEquals(question.getId(), retried.getQuestion().getId());
        List<AiChatMessage> messages = List.copyOf(messageService.loadMessages(conversation));
        assertEquals(List.of(AiChatMessageType.USER, AiChatMessageType.ASSISTANT),
                messages.stream().map(AiChatMessage::getType).toList());
        assertEquals(messages.get(1).getId(),
                ((AiChatGenerationCompletedEvent) completed.getEvent()).getAssistantMessageId());
        assertInstanceOf(AiChatGenerationStartedEvent.class, events.eventsOf(conversation.getId()).get(0));
    }

    @Test
    void start_returnsTheIdTheEventsCarry() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");

        AiChatGenerationStartResult started = TestAuthentication.callAs("alice",
                () -> manager.start(conversation, "Hi", new TestLlmProvider()));

        events.await(AiChatGenerationCompletedEvent.class);
        AiChatGenerationStartedEvent startedEvent = assertInstanceOf(AiChatGenerationStartedEvent.class,
                events.eventsOf(conversation.getId()).get(0));
        assertEquals(startedEvent.getGenerationId(), started.getGenerationId());
        assertEquals(messageService.loadMessages(conversation).iterator().next().getId(),
                started.getQuestion().getId());
    }

    @Test
    void retry_expectedQuestionIsLatest_startsAndReturnsItsId() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        AiChatMessage question = messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");

        AiChatGenerationStartResult started = TestAuthentication.callAs("alice",
                () -> manager.retry(conversation, question, new TestLlmProvider()));

        events.await(AiChatGenerationCompletedEvent.class);
        assertNotNull(started);
        assertEquals(question.getId(), started.getQuestion().getId());
        assertEquals(((AiChatGenerationEvent) events.eventsOf(conversation.getId()).get(0)).getGenerationId(),
                started.getGenerationId());
    }

    @Test
    void retry_expectedQuestionAnsweredMeanwhile_returnsNull_releasesTheConversation_deletesNothing() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        AiChatMessage question = messageService.createMessage(conversation, AiChatMessageType.USER, "Q");
        messageService.createMessage(conversation, AiChatMessageType.ASSISTANT, "A");

        assertNull(TestAuthentication.callAs("alice",
                () -> manager.retry(conversation, question, new TestLlmProvider())));

        assertEquals(2, messageService.loadMessages(conversation).size());
        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Next", new TestLlmProvider()));
        events.await(AiChatGenerationCompletedEvent.class);
        assertEquals(4, messageService.loadMessages(conversation).size());
    }

    @Test
    void retry_anotherQuestionIsLatest_returnsNull() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        AiChatMessage first = messageService.createMessage(conversation, AiChatMessageType.USER, "Q1");
        messageService.createMessage(conversation, AiChatMessageType.ASSISTANT, "A1");
        messageService.createMessage(conversation, AiChatMessageType.USER, "Q2");

        assertNull(TestAuthentication.callAs("alice",
                () -> manager.retry(conversation, first, new TestLlmProvider())));

        assertTrue(events.isEmpty());
        assertEquals(3, messageService.loadMessages(conversation).size());
    }

    @Test
    void regenerate_deletesEveryMessageAfterTheQuestion_undroppedHiddenOnesIncluded_thenStarts() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        AiChatMessage first = messageService.createMessage(conversation, AiChatMessageType.USER, "Q1");
        AiChatMessage firstAnswer = messageService.createMessage(conversation, AiChatMessageType.ASSISTANT, "A1");
        // Not shown by a chat, so never among the dropped messages.
        messageService.createMessage(conversation, AiChatMessageType.TOOL, "{}");
        AiChatMessage second = messageService.createMessage(conversation, AiChatMessageType.USER, "Q2");
        AiChatMessage secondAnswer = messageService.createMessage(conversation, AiChatMessageType.ASSISTANT, "A2");
        AtomicReference<List<UUID>> storedAtStarted = new AtomicReference<>();
        events.setOnEvent(event -> {
            if (event.getEvent() instanceof AiChatGenerationStartedEvent) {
                storedAtStarted.set(messageService.loadMessages(conversation).stream()
                        .map(AiChatMessage::getId).toList());
            }
        });

        AiChatGenerationStartResult started = TestAuthentication.callAs("alice", () -> manager.regenerate(conversation,
                first, List.of(firstAnswer, second, secondAnswer), new TestLlmProvider()));

        events.await(AiChatGenerationCompletedEvent.class);
        assertNotNull(started);
        assertEquals(first.getId(), started.getQuestion().getId());
        assertEquals(List.of(first.getId()), storedAtStarted.get());
        List<AiChatMessage> messages = List.copyOf(messageService.loadMessages(conversation));
        assertEquals(List.of(AiChatMessageType.USER, AiChatMessageType.ASSISTANT),
                messages.stream().map(AiChatMessage::getType).toList());
        assertEquals(first.getId(), messages.get(0).getId());
    }

    @Test
    void regenerate_tailChangedMeanwhile_returnsNull_deletesNothing() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        AiChatMessage first = messageService.createMessage(conversation, AiChatMessageType.USER, "Q1");
        AiChatMessage firstAnswer = messageService.createMessage(conversation, AiChatMessageType.ASSISTANT, "A1");
        // Stored from another tab after the caller showed [Q1, A1].
        messageService.createMessage(conversation, AiChatMessageType.USER, "Q2");
        messageService.createMessage(conversation, AiChatMessageType.ASSISTANT, "A2");

        assertNull(TestAuthentication.callAs("alice", () -> manager.regenerate(conversation, first,
                List.of(firstAnswer), new TestLlmProvider())));

        assertEquals(List.of("Q1", "A1", "Q2", "A2"), messageService.loadMessages(conversation).stream()
                .map(AiChatMessage::getContent)
                .toList());
        assertTrue(events.isEmpty());
        assertFalse(TestAuthentication.callAs("alice", () -> manager.isGenerating(conversation)));
        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Next", new TestLlmProvider()));
        events.await(AiChatGenerationCompletedEvent.class);
    }

    @Test
    void regenerate_lastQuestionWithoutAnswer_deletesNothing_andStarts() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        AiChatMessage question = messageService.createMessage(conversation, AiChatMessageType.USER, "Q");

        AiChatGenerationStartResult started = TestAuthentication.callAs("alice",
                () -> manager.regenerate(conversation, question, List.of(), new TestLlmProvider()));

        events.await(AiChatGenerationCompletedEvent.class);
        assertNotNull(started);
        assertEquals(question.getId(), started.getQuestion().getId());
        assertEquals(2, messageService.loadMessages(conversation).size());
    }

    @Test
    void regenerate_whileAResponseRuns_rejected_nothingDeleted() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        AiChatMessage earlier = messageService.createMessage(conversation, AiChatMessageType.USER, "Earlier");
        chatService.setResponder(spec -> awaitRelease());
        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider()));

        assertThrows(AiChatGenerationRejectedException.class,
                () -> TestAuthentication.runAs("alice",
                        () -> manager.regenerate(conversation, earlier, List.of(), new TestLlmProvider())));
        assertEquals(2, messageService.loadMessages(conversation).size());
    }

    @Test
    void regenerate_questionOfAnotherConversation_illegalArgument() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        AiConversation other = conversationService.addConversation("Other", "alice");
        AiChatMessage question = messageService.createMessage(other, AiChatMessageType.USER, "Hi");

        assertThrows(IllegalArgumentException.class,
                () -> TestAuthentication.runAs("alice",
                        () -> manager.regenerate(conversation, question, List.of(), new TestLlmProvider())));
        assertEquals(1, messageService.loadMessages(other).size());
        assertFalse(TestAuthentication.callAs("alice", () -> manager.isGenerating(conversation)));
    }

    @Test
    void regenerate_questionNeverStored_returnsNull() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");
        AiChatMessage unsaved = new AiChatMessage();

        assertNull(TestAuthentication.callAs("alice",
                () -> manager.regenerate(conversation, unsaved, List.of(), new TestLlmProvider())));

        assertEquals(1, messageService.loadMessages(conversation).size());
        assertTrue(events.isEmpty());
    }

    @Test
    void regenerate_questionNoLongerStored_returnsNull_releases() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        AiChatMessage question = messageService.createMessage(conversation, AiChatMessageType.USER, "Q");
        messageService.createMessage(conversation, AiChatMessageType.ASSISTANT, "A");
        messageService.deleteMessage(question);

        assertNull(TestAuthentication.callAs("alice",
                () -> manager.regenerate(conversation, question, List.of(), new TestLlmProvider())));

        assertEquals(1, messageService.loadMessages(conversation).size());
        assertTrue(events.isEmpty());
        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Next", new TestLlmProvider()));
        events.await(AiChatGenerationCompletedEvent.class);
    }

    @Test
    void regenerate_notAUserMessage_illegalArgument() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        messageService.createMessage(conversation, AiChatMessageType.USER, "Q");
        AiChatMessage answer = messageService.createMessage(conversation, AiChatMessageType.ASSISTANT, "A");

        assertThrows(IllegalArgumentException.class,
                () -> TestAuthentication.runAs("alice",
                        () -> manager.regenerate(conversation, answer, List.of(), new TestLlmProvider())));

        assertEquals(2, messageService.loadMessages(conversation).size());
    }

    @Test
    void regenerate_deletionFails_releasesAndRethrows() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        AiChatMessage first = messageService.createMessage(conversation, AiChatMessageType.USER, "Q1");
        List<AiChatMessage> dropped = List.of(
                messageService.createMessage(conversation, AiChatMessageType.ASSISTANT, "A1"),
                messageService.createMessage(conversation, AiChatMessageType.USER, "Q2"),
                messageService.createMessage(conversation, AiChatMessageType.ASSISTANT, "A2"));
        IllegalStateException deleteError = new IllegalStateException("database down");
        messageService.setDeleteFailure(2, deleteError);

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> TestAuthentication.runAs("alice",
                        () -> manager.regenerate(conversation, first, dropped, new TestLlmProvider())));

        assertEquals(deleteError, thrown);
        // Newest first: the answer went, the history stays a consistent prefix.
        assertEquals(3, messageService.loadMessages(conversation).size());
        assertTrue(events.isEmpty());
        assertFalse(TestAuthentication.callAs("alice", () -> manager.isGenerating(conversation)));
        messageService.setDeleteFailure(0, null);
        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Next", new TestLlmProvider()));
        events.await(AiChatGenerationCompletedEvent.class);
    }

    @Test
    void regenerate_accessDenied_nothingDeleted() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        AiChatMessage first = messageService.createMessage(conversation, AiChatMessageType.USER, "Q");
        messageService.createMessage(conversation, AiChatMessageType.ASSISTANT, "A");

        assertThrows(AccessDeniedException.class,
                () -> TestAuthentication.runAs("bob",
                        () -> manager.regenerate(conversation, first, List.of(), new TestLlmProvider())));

        assertEquals(2, messageService.loadMessages(conversation).size());
        assertTrue(events.isEmpty());
    }

    @Test
    void regenerate_providerAnsweringInAnotherConversation_illegalState_nothingDeleted() {
        AiConversation first = conversationService.addConversation("First", "alice");
        AiConversation second = conversationService.addConversation("Second", "alice");
        AiChatMessage question = messageService.createMessage(second, AiChatMessageType.USER, "Q");
        messageService.createMessage(second, AiChatMessageType.ASSISTANT, "A");
        chatService.setResponder(spec -> awaitRelease());
        TestLlmProvider provider = new TestLlmProvider();
        TestAuthentication.runAs("alice", () -> manager.start(first, "Hi", provider));

        assertThrows(IllegalStateException.class,
                () -> TestAuthentication.runAs("alice",
                        () -> manager.regenerate(second, question, List.of(), provider)));

        assertEquals(2, messageService.loadMessages(second).size());
    }

    @Test
    void retry_whileRunning_rejectedAndPersistsNothing() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        chatService.setResponder(spec -> awaitRelease());
        AiChatMessage question = TestAuthentication.callAs("alice",
                () -> manager.start(conversation, "Hi", new TestLlmProvider())).getQuestion();

        assertThrows(AiChatGenerationRejectedException.class,
                () -> TestAuthentication.runAs("alice",
                        () -> manager.retry(conversation, question, new TestLlmProvider())));
        assertEquals(1, messageService.loadMessages(conversation).size());
    }

    @Test
    void retry_lastQuestionAnswered_returnsNull_startsNothing_andKeepsConversationOpen() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        AiChatMessage question = TestAuthentication.callAs("alice",
                () -> manager.start(conversation, "Hi", new TestLlmProvider())).getQuestion();
        events.await(AiChatGenerationCompletedEvent.class);
        events.clear();

        AiChatGenerationStartResult retried = TestAuthentication.callAs("alice",
                () -> manager.retry(conversation, question, new TestLlmProvider()));

        assertNull(retried);
        assertTrue(events.isEmpty());
        assertFalse(TestAuthentication.callAs("alice", () -> manager.isGenerating(conversation)));
        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Next", new TestLlmProvider()));
        events.await(AiChatGenerationCompletedEvent.class);
        assertEquals(4, messageService.loadMessages(conversation).size());
    }

    @Test
    void retry_emptyConversation_returnsNull_andStartsNothing() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");

        AiChatMessage neverStored = new AiChatMessage();
        neverStored.setConversation(conversation);
        AiChatGenerationStartResult retried = TestAuthentication.callAs("alice",
                () -> manager.retry(conversation, neverStored, new TestLlmProvider()));

        assertNull(retried);
        assertTrue(events.isEmpty());
        assertTrue(messageService.loadMessages(conversation).isEmpty());
    }

    @Test
    void retry_otherUsersConversation_deniedAndStartsNothing() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        AiChatMessage question = messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");

        assertThrows(AccessDeniedException.class,
                () -> TestAuthentication.runAs("bob",
                        () -> manager.retry(conversation, question, new TestLlmProvider())));

        assertTrue(events.isEmpty());
        assertEquals(1, messageService.loadMessages(conversation).size());
    }

    @Test
    void start_userMessageSaveFails_rethrowsAndReleasesConversation() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        IllegalStateException saveError = new IllegalStateException("database down");
        messageService.setFailure(AiChatMessageType.USER, saveError);

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider())));

        assertEquals(saveError, thrown);
        assertTrue(events.isEmpty());
        assertTrue(messageService.loadMessages(conversation).isEmpty());
        assertFalse(TestAuthentication.callAs("alice", () -> manager.isGenerating(conversation)));

        messageService.setFailure(AiChatMessageType.USER, null);
        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Again", new TestLlmProvider()));
        events.await(AiChatGenerationCompletedEvent.class);
        assertEquals(2, messageService.loadMessages(conversation).size());
    }

    @Test
    void start_answerSaveFails_publishesFailed_andReleasesConversation() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        messageService.setFailure(AiChatMessageType.ASSISTANT, new IllegalStateException("database down"));

        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider()));

        events.await(AiChatGenerationFailedEvent.class);
        assertEquals(List.of(AiChatMessageType.USER),
                messageService.loadMessages(conversation).stream().map(AiChatMessage::getType).toList());
        assertFalse(TestAuthentication.callAs("alice", () -> manager.isGenerating(conversation)));
    }

    @Test
    void start_executorRejects_rethrowsPublishesFailed_andReleasesConversation() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        Object poolExecutor = ReflectionTestUtils.getField(manager, "executor");
        ExecutorService stopped = Executors.newSingleThreadExecutor();
        stopped.shutdown();
        ReflectionTestUtils.setField(manager, "executor", stopped);
        try {
            assertThrows(RejectedExecutionException.class,
                    () -> TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider())));
        } finally {
            ReflectionTestUtils.setField(manager, "executor", poolExecutor);
        }

        assertEquals(List.of(AiChatGenerationStartedEvent.class, AiChatGenerationFailedEvent.class),
                events.eventsOf(conversation.getId()).stream().map(Object::getClass).toList());
        assertFalse(TestAuthentication.callAs("alice", () -> manager.isGenerating(conversation)));
        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Again", new TestLlmProvider()));
        events.await(AiChatGenerationCompletedEvent.class);
    }

    @Test
    void start_submitFailsUnexpectedly_rethrowsPublishesFailed_andReleasesConversation() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        Object poolExecutor = ReflectionTestUtils.getField(manager, "executor");
        ReflectionTestUtils.setField(manager, "executor", null);
        try {
            assertThrows(NullPointerException.class,
                    () -> TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider())));
        } finally {
            ReflectionTestUtils.setField(manager, "executor", poolExecutor);
        }

        assertEquals(List.of(AiChatGenerationStartedEvent.class, AiChatGenerationFailedEvent.class),
                events.eventsOf(conversation.getId()).stream().map(Object::getClass).toList());
        assertFalse(TestAuthentication.callAs("alice", () -> manager.isGenerating(conversation)));
        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Again", new TestLlmProvider()));
        events.await(AiChatGenerationCompletedEvent.class);
    }

    @Test
    void start_worker_runsAsStartingUser() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        AtomicReference<String> workerUser = new AtomicReference<>();
        chatService.setResponder(spec -> {
            workerUser.set(SecurityContextHolder.getContext().getAuthentication().getName());
            return "ok";
        });

        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider()));
        events.await(AiChatGenerationCompletedEvent.class);

        assertEquals("alice", workerUser.get());
    }

    @Test
    void cancel_running_discardsLateAnswer_andPublishesCancelled() throws Exception {
        assertLateOutcomeDiscarded(() -> "late answer");
    }

    @Test
    void cancel_running_lateModelFailure_publishesNothingMore() throws Exception {
        assertLateOutcomeDiscarded(() -> {
            throw new IllegalStateException("model down");
        });
    }

    @Test
    void cancel_running_lateBlankAnswer_publishesNothingMore() throws Exception {
        assertLateOutcomeDiscarded(() -> "  ");
    }

    @Test
    void start_afterCancel_conversationAcceptsNextQuestion() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        chatService.setResponder(spec -> awaitRelease());
        TestAuthentication.runAs("alice", () -> manager.start(conversation, "First", new TestLlmProvider()));
        assertTrue(TestAuthentication.callAs("alice", () -> manager.cancel(conversation)));

        chatService.reset();
        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Second", new TestLlmProvider()));

        events.await(AiChatGenerationCompletedEvent.class);
        assertEquals(List.of(AiChatMessageType.USER, AiChatMessageType.USER, AiChatMessageType.ASSISTANT),
                messageService.loadMessages(conversation).stream().map(AiChatMessage::getType).toList());
    }

    @Test
    void cancel_otherUserWhileRunning_accessDenied_andKeepsResponseRunning() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        chatService.setResponder(spec -> awaitRelease());
        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider()));

        assertThrows(AccessDeniedException.class,
                () -> TestAuthentication.callAs("bob", () -> manager.cancel(conversation)));
        assertTrue(TestAuthentication.callAs("alice", () -> manager.isGenerating(conversation)));
    }

    @Test
    void cancel_otherUserNothingRunning_accessDenied() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");

        assertThrows(AccessDeniedException.class,
                () -> TestAuthentication.callAs("bob", () -> manager.cancel(conversation)));
    }

    @Test
    void cancel_nothingRunning_returnsFalse() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");

        assertFalse(TestAuthentication.callAs("alice", () -> manager.cancel(conversation)));
        assertTrue(events.isEmpty());
    }

    @Test
    void cancel_answerBeingSaved_refused_andAnswerCompletes() throws Exception {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        CountDownLatch saving = new CountDownLatch(1);
        CountDownLatch saveReleased = new CountDownLatch(1);
        messageService.setBeforeSave(AiChatMessageType.ASSISTANT, () -> {
            saving.countDown();
            await(saveReleased);
        });
        try {
            TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider()));
            assertTrue(saving.await(5, TimeUnit.SECONDS));

            assertFalse(TestAuthentication.callAs("alice", () -> manager.cancel(conversation)));
        } finally {
            saveReleased.countDown();
        }

        events.await(AiChatGenerationCompletedEvent.class);
        assertEquals(List.of(AiChatGenerationStartedEvent.class, AiChatGenerationCompletedEvent.class),
                eventTypes(conversation));
        assertEquals(2, messageService.loadMessages(conversation).size());
    }

    @Test
    void cancel_beforeUserMessageSaved_startsNothing_andPublishesCancelled() throws Exception {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        CountDownLatch saving = new CountDownLatch(1);
        CountDownLatch saveReleased = new CountDownLatch(1);
        messageService.setBeforeSave(AiChatMessageType.USER, () -> {
            saving.countDown();
            await(saveReleased);
        });
        ExecutorService starter = Executors.newSingleThreadExecutor();
        try {
            Future<?> start = starter.submit(
                    () -> TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider())));
            assertTrue(saving.await(5, TimeUnit.SECONDS));

            assertTrue(TestAuthentication.callAs("alice", () -> manager.cancel(conversation)));
            // The starting thread reports it, once it is past the save.
            assertTrue(events.isEmpty());
            saveReleased.countDown();
            start.get(5, TimeUnit.SECONDS);
        } finally {
            saveReleased.countDown();
            starter.shutdownNow();
        }

        assertEquals(List.of(AiChatGenerationCancelledEvent.class), eventTypes(conversation));
        assertFalse(TestAuthentication.callAs("alice", () -> manager.isGenerating(conversation)));
    }

    @Test
    void cancel_whileStartedIsPublished_singleCancelledFollowsStarted_andModelIsNotCalled() throws Exception {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        AtomicBoolean modelCalled = new AtomicBoolean();
        chatService.setResponder(spec -> {
            modelCalled.set(true);
            return "answer";
        });
        CountDownLatch publishing = new CountDownLatch(1);
        CountDownLatch publishReleased = new CountDownLatch(1);
        events.setOnEvent(event -> {
            if (event.getEvent() instanceof AiChatGenerationStartedEvent) {
                publishing.countDown();
                await(publishReleased);
            }
        });
        ExecutorService starter = Executors.newSingleThreadExecutor();
        try {
            Future<?> start = starter.submit(
                    () -> TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider())));
            assertTrue(publishing.await(5, TimeUnit.SECONDS));

            assertTrue(TestAuthentication.callAs("alice", () -> manager.cancel(conversation)));
            publishReleased.countDown();
            start.get(5, TimeUnit.SECONDS);
        } finally {
            publishReleased.countDown();
            starter.shutdownNow();
        }

        assertEquals(List.of(AiChatGenerationStartedEvent.class, AiChatGenerationCancelledEvent.class),
                eventTypes(conversation));
        assertFalse(modelCalled.get());
    }

    @Test
    void stop_responseFailedMeanwhile_refused_andPublishingWorkerNotInterrupted() throws Exception {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        CountDownLatch calling = new CountDownLatch(1);
        CountDownLatch failNow = new CountDownLatch(1);
        chatService.setResponder(spec -> {
            calling.countDown();
            await(failNow);
            throw new IllegalStateException("model down");
        });
        CountDownLatch publishing = new CountDownLatch(1);
        CountDownLatch publishReleased = new CountDownLatch(1);
        AtomicBoolean interruptedWhilePublishing = new AtomicBoolean();
        events.setOnEvent(event -> {
            if (event.getEvent() instanceof AiChatGenerationFailedEvent) {
                publishing.countDown();
                await(publishReleased);
                interruptedWhilePublishing.set(Thread.currentThread().isInterrupted());
            }
        });
        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider()));
        assertTrue(calling.await(5, TimeUnit.SECONDS));
        // A cancel that looked the response up just before it failed.
        Object generation = runningGeneration(conversation);
        failNow.countDown();
        try {
            assertTrue(publishing.await(5, TimeUnit.SECONDS));

            assertEquals(Boolean.FALSE, ReflectionTestUtils.invokeMethod(manager, "stop", generation));
        } finally {
            publishReleased.countDown();
        }

        events.await(AiChatGenerationFailedEvent.class);
        assertFalse(interruptedWhilePublishing.get());
    }

    @Test
    void start_running_schedulesTimeout_andCancelDropsIt() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        chatService.setResponder(spec -> awaitRelease());
        int queued = timeoutQueue().size();

        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider()));
        assertEquals(queued + 1, timeoutQueue().size());

        TestAuthentication.runAs("alice", () -> manager.cancel(conversation));
        assertEquals(queued, timeoutQueue().size());
    }

    @Test
    void start_completed_dropsItsTimeout() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        int queued = timeoutQueue().size();
        AtomicInteger queuedAtEvent = new AtomicInteger(-1);
        events.setOnEvent(event -> {
            if (event.getEvent() instanceof AiChatGenerationCompletedEvent) {
                queuedAtEvent.set(timeoutQueue().size());
            }
        });

        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider()));
        events.await(AiChatGenerationCompletedEvent.class);

        assertEquals(queued, queuedAtEvent.get());
    }

    @Test
    void start_failed_dropsItsTimeout() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        chatService.setResponder(spec -> {
            throw new IllegalStateException("model down");
        });
        int queued = timeoutQueue().size();
        AtomicInteger queuedAtEvent = new AtomicInteger(-1);
        events.setOnEvent(event -> {
            if (event.getEvent() instanceof AiChatGenerationFailedEvent) {
                queuedAtEvent.set(timeoutQueue().size());
            }
        });

        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider()));
        events.await(AiChatGenerationFailedEvent.class);

        assertEquals(queued, queuedAtEvent.get());
    }

    /**
     * Cancels a response whose model call ignores the interruption, lets the call end with the given outcome and
     * checks that nothing of it is saved or published.
     *
     * @param lateOutcome how the model call ends after the cancel: returns an answer or throws
     * @throws Exception if waiting for the worker fails
     */
    void assertLateOutcomeDiscarded(Supplier<String> lateOutcome) throws Exception {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        ownWorkers = TestGenerationWorkers.install(manager);
        CountDownLatch calling = new CountDownLatch(1);
        chatService.setResponder(spec -> {
            calling.countDown();
            TestAiChatService.awaitIgnoringInterrupt(release);
            return lateOutcome.get();
        });
        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider()));
        assertTrue(calling.await(5, TimeUnit.SECONDS));

        assertTrue(TestAuthentication.callAs("alice", () -> manager.cancel(conversation)));
        release.countDown();
        ownWorkers.awaitIdle();

        assertEquals(List.of(AiChatGenerationStartedEvent.class, AiChatGenerationCancelledEvent.class),
                eventTypes(conversation));
        assertEquals(List.of(AiChatMessageType.USER),
                messageService.loadMessages(conversation).stream().map(AiChatMessage::getType).toList());
        assertFalse(TestAuthentication.callAs("alice", () -> manager.isGenerating(conversation)));
    }

    Object runningGeneration(AiConversation conversation) {
        Map<?, ?> generations = (Map<?, ?>) ReflectionTestUtils.getField(manager, "generationsByConversation");
        return Objects.requireNonNull(Objects.requireNonNull(generations).get(conversation.getId()));
    }

    BlockingQueue<Runnable> timeoutQueue() {
        Object scheduler = ReflectionTestUtils.getField(manager, "timeoutScheduler");
        return ((ScheduledThreadPoolExecutor) Objects.requireNonNull(scheduler)).getQueue();
    }

    List<Class<?>> eventTypes(AiConversation conversation) {
        return events.eventsOf(conversation.getId()).stream()
                .<Class<?>>map(Object::getClass)
                .toList();
    }

    @Test
    void start_providerReachesTheResponse() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        AtomicReference<LLMProvider> used = new AtomicReference<>();
        chatService.setResponder(spec -> {
            used.set(spec.getLlmProvider());
            return "Answer";
        });
        TestLlmProvider provider = new TestLlmProvider();

        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", provider));

        events.await(AiChatGenerationCompletedEvent.class);
        assertSame(provider, used.get());
    }

    @Test
    void start_providerAnsweringInAnotherConversation_illegalState_andSavesNothing() {
        AiConversation first = conversationService.addConversation("First", "alice");
        AiConversation second = conversationService.addConversation("Second", "alice");
        chatService.setResponder(spec -> awaitRelease());
        TestLlmProvider provider = new TestLlmProvider();
        TestAuthentication.runAs("alice", () -> manager.start(first, "Hi", provider));

        assertThrows(IllegalStateException.class,
                () -> TestAuthentication.runAs("alice", () -> manager.start(second, "Hi", provider)));

        assertEquals(List.of(), List.copyOf(messageService.loadMessages(second)));
        assertFalse(TestAuthentication.callAs("alice", () -> manager.isGenerating(second)));
        // The conversation is not left locked.
        TestAuthentication.runAs("alice", () -> manager.start(second, "Hi", new TestLlmProvider()));
    }

    @Test
    void retry_providerAnsweringInAnotherConversation_illegalState() {
        AiConversation first = conversationService.addConversation("First", "alice");
        AiConversation second = conversationService.addConversation("Second", "alice");
        AiChatMessage unanswered = messageService.createMessage(second, AiChatMessageType.USER, "Unanswered");
        chatService.setResponder(spec -> awaitRelease());
        TestLlmProvider provider = new TestLlmProvider();
        TestAuthentication.runAs("alice", () -> manager.start(first, "Hi", provider));

        assertThrows(IllegalStateException.class,
                () -> TestAuthentication.runAs("alice", () -> manager.retry(second, unanswered, provider)));
        assertFalse(TestAuthentication.callAs("alice", () -> manager.isGenerating(second)));
    }

    @Test
    void start_providerFreedWhenTheResponseEnds() {
        AiConversation first = conversationService.addConversation("First", "alice");
        AiConversation second = conversationService.addConversation("Second", "alice");
        TestLlmProvider provider = new TestLlmProvider();
        TestAuthentication.runAs("alice", () -> manager.start(first, "Hi", provider));
        events.awaitAllFinished();

        TestAuthentication.runAs("alice", () -> manager.start(second, "Hi", provider));

        events.awaitAllFinished();
        assertEquals(2, messageService.loadMessages(second).size());
    }

    @Test
    void cancel_freesTheProvider() {
        AiConversation first = conversationService.addConversation("First", "alice");
        AiConversation second = conversationService.addConversation("Second", "alice");
        chatService.setResponder(spec -> awaitRelease());
        TestLlmProvider provider = new TestLlmProvider();
        TestAuthentication.runAs("alice", () -> manager.start(first, "Hi", provider));
        assertTrue(TestAuthentication.callAs("alice", () -> manager.cancel(first)));

        chatService.reset();
        TestAuthentication.runAs("alice", () -> manager.start(second, "Hi", provider));

        events.awaitAllFinished();
        assertEquals(2, messageService.loadMessages(second).size());
    }

    @Test
    void retry_nothingToAnswer_freesTheProvider() {
        AiConversation empty = conversationService.addConversation("Empty", "alice");
        AiConversation second = conversationService.addConversation("Second", "alice");
        TestLlmProvider provider = new TestLlmProvider();
        AiChatMessage neverStored = new AiChatMessage();
        neverStored.setConversation(empty);
        assertNull(TestAuthentication.callAs("alice", () -> manager.retry(empty, neverStored, provider)));

        TestAuthentication.runAs("alice", () -> manager.start(second, "Hi", provider));

        events.awaitAllFinished();
        assertEquals(2, messageService.loadMessages(second).size());
    }

    @Test
    void start_generationFails_freesTheProvider() {
        AiConversation first = conversationService.addConversation("First", "alice");
        AiConversation second = conversationService.addConversation("Second", "alice");
        chatService.setResponder(spec -> {
            throw new IllegalStateException("model down");
        });
        TestLlmProvider provider = new TestLlmProvider();
        TestAuthentication.runAs("alice", () -> manager.start(first, "Hi", provider));
        events.await(AiChatGenerationFailedEvent.class);

        chatService.reset();
        TestAuthentication.runAs("alice", () -> manager.start(second, "Hi", provider));

        events.awaitAllFinished();
        assertEquals(2, messageService.loadMessages(second).size());
    }

    @Test
    void start_conversationBusy_rejectedEvenWithTheBusyProvider() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        chatService.setResponder(spec -> awaitRelease());
        TestLlmProvider provider = new TestLlmProvider();
        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", provider));

        assertThrows(AiChatGenerationRejectedException.class,
                () -> TestAuthentication.runAs("alice", () -> manager.start(conversation, "Again", provider)));
    }

    String awaitRelease() {
        await(release);
        return "late answer";
    }

    void await(CountDownLatch latch) {
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    void awaitEventCount(AiConversation conversation, Class<? extends ApplicationEvent> type, int count) {
        long deadline = System.currentTimeMillis() + 5000;
        while (events.eventsOf(conversation.getId()).stream().filter(type::isInstance).count() < count) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("Expected " + count + " " + type.getSimpleName() + " events");
            }
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10));
        }
    }

    List<UUID> generationIds(AiConversation conversation) {
        return events.eventsOf(conversation.getId()).stream()
                .map(event -> ((AiChatGenerationEvent) event).getGenerationId())
                .toList();
    }
}
