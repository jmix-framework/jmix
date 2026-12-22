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

package generation_llm_provider;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.ai.provider.LlmProvider;
import com.vaadin.flow.component.html.Div;
import io.jmix.aitools.tool.AiToolStatusUpdate;
import io.jmix.aitoolsflowui.generation.AiChatGeneration;
import io.jmix.aitoolsflowui.generation.AiChatGenerationLlmProvider;
import io.jmix.aitoolsflowui.generation.AiChatGenerationManager;
import io.jmix.aitoolsflowui.generation.AiChatGenerationRejectedException;
import io.jmix.aitoolsflowui.generation.AiChatGenerationStartResult;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationCancelledEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationCompletedEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationFailedEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationProgressEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationStartedEvent;
import io.jmix.aitoolsflowui.model.AiChatMessage;
import io.jmix.aitoolsflowui.model.AiConversation;
import io.jmix.core.security.AccessDeniedException;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import test_support.AiToolsFlowuiTestConfiguration;
import test_support.TestAiConversationService;
import test_support.TestGenerationLlmProviderListener;
import test_support.TestGenerationSubscriptions;
import test_support.TestLlmProvider;
import test_support.TestUiAccess;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@UiTest(viewBasePackages = {"io.jmix.aitoolsflowui.view", "test_support.view"})
@SpringBootTest(classes = {AiToolsFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
class AiChatGenerationLlmProviderTest {

    static final UUID GENERATION = UUID.randomUUID();
    static final UUID OTHER_GENERATION = UUID.randomUUID();

    @MockitoBean AiChatGenerationManager manager;
    @Autowired TestAiConversationService conversationService;

    TestGenerationSubscriptions subscriptions;
    final TestGenerationLlmProviderListener listener = new TestGenerationLlmProviderListener();
    final Div owner = new Div();
    final LlmProvider target = new TestLlmProvider();
    AiConversation conversation;
    AiChatGenerationLlmProvider provider;
    final AiChatMessage retried = message("Hi");

    @BeforeEach
    void setUp() {
        subscriptions = TestGenerationSubscriptions.install(manager);
        conversation = conversationService.addConversation("Chat");
        UI.getCurrent().add(owner);
        provider = manager.createLlmProvider(owner, listener);
        provider.setTarget(target);
    }

    @Test
    void setConversation_restoresAtOnce() {
        provider.setConversation(conversation);

        assertEquals(List.of("reload"), listener.signals);
        assertEquals(1, subscriptions.getActiveCount());
    }

    @Test
    void setConversation_responseRunning_reloadThenRunningWithSnapshotStatuses() {
        subscriptions.setSnapshot(new AiChatGeneration(conversation.getId(), GENERATION,
                List.of(new AiToolStatusUpdate("Searching")), 2));

        provider.setConversation(conversation);

        assertEquals(List.of("reload", "running[Searching]"), listener.signals);
        assertTrue(provider.isRunning());
        assertFalse(provider.isStreaming());
    }

    @Test
    void setConversation_ownerDetached_restoresOnAttach_atOnce() {
        UI.getCurrent().remove(owner);
        provider.setConversation(conversation);
        TestUiAccess.roundtrip();
        assertEquals(0, subscriptions.getSubscribeCount());

        UI.getCurrent().add(owner);

        assertEquals(List.of("reload"), listener.signals);
        assertEquals(1, subscriptions.getActiveCount());
    }

    @Test
    void detach_removesTheSubscription_attachRestoresAgain() {
        provider.setConversation(conversation);

        UI.getCurrent().remove(owner);
        assertEquals(0, subscriptions.getActiveCount());

        UI.getCurrent().add(owner);
        assertEquals(List.of("reload", "reload"), listener.signals);
        assertEquals(1, subscriptions.getActiveCount());
    }

    @Test
    void detach_endsTheFluxEmpty() {
        provider.setConversation(conversation);
        startAccepted("Hi");
        follow(provider.stream(request("Hi")));

        UI.getCurrent().remove(owner);

        assertEquals(List.of("reload", "questionSaved:Hi", "flux:complete"), listener.signals);
        assertFalse(provider.isStreaming());
    }

    @Test
    void setConversation_null_unsubscribes_andSignalsNothing() {
        provider.setConversation(conversation);

        provider.setConversation(null);
        TestUiAccess.roundtrip();

        assertEquals(0, subscriptions.getActiveCount());
        assertEquals(List.of("reload"), listener.signals);
    }

    @Test
    void subscribe_accessDenied_conversationNotFound() {
        when(manager.subscribe(any(), any(), any())).thenThrow(new AccessDeniedException("entity", "x"));

        provider.setConversation(conversation);

        assertEquals(List.of("notFound"), listener.signals);
    }

    @Test
    void stream_newQuestion_startsWithTheRequestText_questionSaved_andMirrorsTheResponse() {
        provider.setConversation(conversation);
        startAccepted("Hi");

        follow(provider.stream(request("Hi")));

        verify(manager).start(conversation, "Hi", target);
        assertEquals(List.of("reload", "questionSaved:Hi"), listener.signals);
        assertTrue(provider.isRunning());

        subscriptions.deliver(new AiChatGenerationStartedEvent(this, conversation.getId(), GENERATION));
        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION, answer()));

        assertEquals(List.of("reload", "questionSaved:Hi", "running[]", "completed:Answer", "flux:Answer",
                "flux:complete"), listener.signals);
        assertFalse(provider.isRunning());
        assertFalse(provider.isStreaming());
    }

    @Test
    void stream_takesOnlyTheUserMessage() {
        provider.setConversation(conversation);
        startAccepted("Hi");
        LlmProvider.LlmRequest request = request("Hi");
        when(request.systemPrompt()).thenReturn("Be brief");
        when(request.tools()).thenReturn(new Object[]{new Object()});

        provider.stream(request);

        verify(manager).start(conversation, "Hi", target);
        verify(request, never()).systemPrompt();
        verify(request, never()).tools();
        verify(request, never()).attachments();
    }

    @Test
    void stream_rejected_notSentAsAlreadyResponding_emptyFlux_andRestoresLater() {
        provider.setConversation(conversation);
        when(manager.start(any(), any(), any())).thenThrow(new AiChatGenerationRejectedException(conversation.getId()));

        follow(provider.stream(request("Hi")));

        assertEquals(List.of("reload", "notSent:ALREADY_RESPONDING", "flux:complete"), listener.signals);
        assertFalse(provider.isRunning());

        TestUiAccess.roundtrip();
        assertEquals(List.of("reload", "notSent:ALREADY_RESPONDING", "flux:complete", "reload"), listener.signals);
    }

    @Test
    void stream_accessDenied_notSent_restoreReportsNotFound() {
        provider.setConversation(conversation);
        when(manager.start(any(), any(), any())).thenThrow(new AccessDeniedException("entity", "AiConversation"));
        doThrow(new AccessDeniedException("entity", "AiConversation")).when(manager).subscribe(any(), any(), any());

        follow(provider.stream(request("Hi")));
        TestUiAccess.roundtrip();

        assertEquals(List.of("reload", "notSent:CONVERSATION_NOT_ACCESSIBLE", "flux:complete", "notFound"),
                listener.signals);
    }

    @Test
    void stream_fails_notSentAsStartFailed_andRestores() {
        provider.setConversation(conversation);
        when(manager.start(any(), any(), any())).thenThrow(new IllegalStateException("down"));

        follow(provider.stream(request("Hi")));
        TestUiAccess.roundtrip();

        assertEquals(List.of("reload", "notSent:START_FAILED", "flux:complete", "reload"), listener.signals);
        assertFalse(provider.isRunning());
    }

    @Test
    void stream_withoutConversationOrTarget_emptyFlux_noManagerCall() {
        follow(provider.stream(request("Hi")));

        provider.setConversation(conversation);
        provider.setTarget(null);
        follow(provider.stream(request("Hi")));

        verify(manager, never()).start(any(), any(), any());
        verify(manager, never()).retry(any(), any(), any());
        assertEquals(List.of("flux:complete", "reload", "flux:complete"), listener.signals);
        assertFalse(provider.isRunning());
    }

    @Test
    void retryNext_retriesTheGivenQuestion_onlyOnce() {
        provider.setConversation(conversation);
        when(manager.retry(any(), any(), any())).thenReturn(started(retried));
        startAccepted("Next");

        provider.retryNext(retried);
        follow(provider.stream(request("Hi")));

        verify(manager).retry(conversation, retried, target);
        verify(manager, never()).start(any(), any(), any());
        verify(manager, never()).regenerate(any(), any(), any(), any());
        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION, answer()));

        follow(provider.stream(request("Next")));

        verify(manager).start(conversation, "Next", target);
        verify(manager, times(1)).retry(any(), any(), any());
        assertEquals(List.of("reload", "questionSaved:Hi", "completed:Answer", "flux:Answer", "flux:complete",
                "questionSaved:Next"), listener.signals);
    }

    @Test
    void regenerateNext_regeneratesTheGivenQuestion_withTheDroppedMessages_onlyOnce() {
        provider.setConversation(conversation);
        when(manager.regenerate(any(), any(), any(), any())).thenReturn(started(retried));
        startAccepted("Next");
        List<AiChatMessage> dropped = List.of(answer());

        provider.regenerateNext(retried, dropped);
        follow(provider.stream(request("")));

        verify(manager).regenerate(conversation, retried, dropped, target);
        verify(manager, never()).start(any(), any(), any());
        verify(manager, never()).retry(any(), any(), any());
        assertTrue(provider.isRunning());
        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION, answer()));

        follow(provider.stream(request("Next")));

        verify(manager).start(conversation, "Next", target);
        verify(manager, times(1)).regenerate(any(), any(), any(), any());
        assertEquals(List.of("reload", "questionSaved:Hi", "completed:Answer", "flux:Answer", "flux:complete",
                "questionSaved:Next"), listener.signals);
    }

    @Test
    void regenerateNext_rejected_silentRestore() {
        provider.setConversation(conversation);
        when(manager.regenerate(any(), any(), any(), any()))
                .thenThrow(new AiChatGenerationRejectedException(conversation.getId()));

        provider.regenerateNext(retried, List.of());
        follow(provider.stream(request("Hi")));
        TestUiAccess.roundtrip();

        assertEquals(List.of("reload", "flux:complete", "reload"), listener.signals);
        assertFalse(provider.isRunning());
    }

    @Test
    void retryNext_nothingToAnswer_silentRestore() {
        provider.setConversation(conversation);
        when(manager.retry(any(), any(), any())).thenReturn(null);

        provider.retryNext(retried);
        follow(provider.stream(request("Hi")));
        TestUiAccess.roundtrip();

        assertEquals(List.of("reload", "flux:complete", "reload"), listener.signals);
        assertFalse(provider.isRunning());
    }

    @Test
    void retryNext_rejected_silentRestore() {
        provider.setConversation(conversation);
        when(manager.retry(any(), any(), any())).thenThrow(new AiChatGenerationRejectedException(conversation.getId()));

        provider.retryNext(retried);
        follow(provider.stream(request("Hi")));
        TestUiAccess.roundtrip();

        assertEquals(List.of("reload", "flux:complete", "reload"), listener.signals);
    }

    @Test
    void retryNext_startFails_signalledAsStartFailed() {
        provider.setConversation(conversation);
        when(manager.retry(any(), any(), any())).thenThrow(new IllegalStateException("AI chat is not available"));

        provider.retryNext(retried);
        follow(provider.stream(request("Hi")));
        TestUiAccess.roundtrip();

        assertEquals(List.of("reload", "notSent:START_FAILED", "flux:complete", "reload"), listener.signals);
    }

    @Test
    void stream_whileRunningWithoutFlux_attaches() {
        subscriptions.setSnapshot(new AiChatGeneration(conversation.getId(), GENERATION, List.of(), 0));
        provider.setConversation(conversation);

        follow(provider.stream(request("Hi")));

        verify(manager, never()).start(any(), any(), any());
        verify(manager, never()).retry(any(), any(), any());
        assertTrue(provider.isStreaming());

        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION, answer()));

        assertEquals(List.of("reload", "running[]", "completed:Answer", "flux:Answer", "flux:complete"),
                listener.signals);
        assertFalse(provider.isRunning());
    }

    @Test
    void stream_whileAlreadyStreaming_emptyFlux_noManagerCall() {
        provider.setConversation(conversation);
        startAccepted("Hi");
        provider.stream(request("Hi"));

        follow(provider.stream(request("Again")));

        verify(manager, times(1)).start(any(), any(), any());
        verify(manager, never()).retry(any(), any(), any());
        assertEquals(List.of("reload", "questionSaved:Hi", "notSent:SHOWN_RESPONSE_RUNNING", "flux:complete"),
                listener.signals);
        assertTrue(provider.isStreaming());
    }

    @Test
    void stream_attach_clearsTheRerun() {
        subscriptions.setSnapshot(new AiChatGeneration(conversation.getId(), GENERATION, List.of(), 0));
        provider.setConversation(conversation);
        startAccepted("Next");

        provider.regenerateNext(retried, List.of());
        provider.stream(request("Hi"));
        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION, answer()));
        provider.stream(request("Next"));

        verify(manager, never()).regenerate(any(), any(), any(), any());
        verify(manager, never()).retry(any(), any(), any());
        verify(manager).start(conversation, "Next", target);
    }

    @Test
    void follow_responseShownWithoutFlux_attaches() {
        subscriptions.setSnapshot(new AiChatGeneration(conversation.getId(), GENERATION, List.of(), 0));
        provider.setConversation(conversation);

        follow(provider.follow());

        verify(manager, never()).start(any(), any(), any());
        verify(manager, never()).retry(any(), any(), any());
        verify(manager, never()).regenerate(any(), any(), any(), any());
        assertTrue(provider.isStreaming());

        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION, answer()));

        assertEquals(List.of("reload", "running[]", "completed:Answer", "flux:Answer", "flux:complete"),
                listener.signals);
        assertFalse(provider.isRunning());
    }

    @Test
    void follow_nothingShown_emptyFlux_noManagerCall() {
        follow(provider.follow());
        provider.setConversation(conversation);

        follow(provider.follow());

        verify(manager, never()).start(any(), any(), any());
        verify(manager, never()).retry(any(), any(), any());
        verify(manager, never()).regenerate(any(), any(), any(), any());
        assertEquals(List.of("flux:complete", "reload", "flux:complete"), listener.signals);
        assertFalse(provider.isRunning());
        assertFalse(provider.isStreaming());
    }

    @Test
    void follow_alreadyStreaming_emptyFlux() {
        provider.setConversation(conversation);
        startAccepted("Hi");
        follow(provider.stream(request("Hi")));

        follow(provider.follow());

        assertEquals(List.of("reload", "questionSaved:Hi", "flux:complete"), listener.signals);
        assertTrue(provider.isStreaming());

        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION, answer()));

        assertEquals(List.of("reload", "questionSaved:Hi", "flux:complete", "completed:Answer", "flux:Answer",
                "flux:complete"), listener.signals);
    }

    @Test
    void refresh_endsTheMirror_reloads_andReportsTheRunningResponse() {
        provider.setConversation(conversation);
        startAccepted("Hi");
        follow(provider.stream(request("Hi")));
        subscriptions.setSnapshot(new AiChatGeneration(conversation.getId(), GENERATION,
                List.of(new AiToolStatusUpdate("Searching")), 1));

        provider.refresh();

        assertEquals(List.of("reload", "questionSaved:Hi", "flux:complete", "reload", "running[Searching]"),
                listener.signals);
        assertTrue(provider.isRunning());
        assertFalse(provider.isStreaming());
        assertEquals(1, subscriptions.getActiveCount());
    }

    @Test
    void failed_withFlux_failedThenError() {
        provider.setConversation(conversation);
        startAccepted("Hi");
        follow(provider.stream(request("Hi")));

        subscriptions.deliver(new AiChatGenerationFailedEvent(this, conversation.getId(), GENERATION));

        assertEquals(List.of("reload", "questionSaved:Hi", "failed"), listener.signals.subList(0, 3));
        assertEquals(4, listener.signals.size());
        assertTrue(listener.signals.get(3).startsWith("flux:error"));
        assertFalse(provider.isRunning());
        assertFalse(provider.isStreaming());
    }

    @Test
    void failed_withoutFlux_failedSignalOnly() {
        subscriptions.setSnapshot(new AiChatGeneration(conversation.getId(), GENERATION, List.of(), 0));
        provider.setConversation(conversation);

        subscriptions.deliver(new AiChatGenerationFailedEvent(this, conversation.getId(), GENERATION));

        assertEquals(List.of("reload", "running[]", "failed"), listener.signals);
        assertFalse(provider.isRunning());
    }

    @Test
    void outcomes_nothingShown_completedReloads_failedIgnored() {
        provider.setConversation(conversation);

        subscriptions.deliver(new AiChatGenerationFailedEvent(this, conversation.getId(), GENERATION));
        assertEquals(List.of("reload"), listener.signals);

        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION, answer()));
        assertEquals(List.of("reload", "reload"), listener.signals);
        assertFalse(provider.isRunning());
    }

    @Test
    void completed_withoutFlux_reloadOnly() {
        provider.setConversation(conversation);
        subscriptions.deliver(new AiChatGenerationStartedEvent(this, conversation.getId(), GENERATION));

        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION, answer()));

        assertEquals(List.of("reload", "reload", "running[]", "reload"), listener.signals);
        assertFalse(provider.isRunning());
    }

    @Test
    void cancelled_withFlux_cancelledThenEmptyCompletion() {
        provider.setConversation(conversation);
        startAccepted("Hi");
        follow(provider.stream(request("Hi")));

        subscriptions.deliver(new AiChatGenerationCancelledEvent(this, conversation.getId(), GENERATION));

        assertEquals(List.of("reload", "questionSaved:Hi", "cancelled", "flux:complete"), listener.signals);
        assertFalse(provider.isRunning());
        assertFalse(provider.isStreaming());
    }

    @Test
    void cancelled_notRunning_ignored() {
        provider.setConversation(conversation);

        subscriptions.deliver(new AiChatGenerationCancelledEvent(this, conversation.getId(), GENERATION));

        assertEquals(List.of("reload"), listener.signals);
    }

    @Test
    void started_nothingShown_reloadThenRunning() {
        provider.setConversation(conversation);

        subscriptions.deliver(new AiChatGenerationStartedEvent(this, conversation.getId(), GENERATION));

        assertEquals(List.of("reload", "reload", "running[]"), listener.signals);
        assertTrue(provider.isRunning());
    }

    @Test
    void started_ownStart_adoptsTheGeneration_withoutReload() {
        provider.setConversation(conversation);
        startAccepted("Hi");
        provider.stream(request("Hi"));

        subscriptions.deliver(new AiChatGenerationStartedEvent(this, conversation.getId(), GENERATION));

        assertEquals(List.of("reload", "questionSaved:Hi", "running[]"), listener.signals);
    }

    @Test
    void started_lateStartOfAnEarlierResponse_ignored() {
        provider.setConversation(conversation);
        startAccepted(OTHER_GENERATION, "Hi");
        follow(provider.stream(request("Hi")));
        when(manager.getGeneration(conversation))
                .thenReturn(Optional.of(new AiChatGeneration(conversation.getId(), OTHER_GENERATION, List.of(), 0)));

        subscriptions.deliver(new AiChatGenerationStartedEvent(this, conversation.getId(), GENERATION));
        TestUiAccess.roundtrip();

        assertEquals(List.of("reload", "questionSaved:Hi"), listener.signals);
        assertTrue(provider.isRunning());
        assertTrue(provider.isStreaming());

        // Still the shown response: its outcome ends the Flux.
        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), OTHER_GENERATION,
                answer()));
        assertEquals(List.of("reload", "questionSaved:Hi", "completed:Answer", "flux:Answer", "flux:complete"),
                listener.signals);
    }

    @Test
    void started_nextResponseBeforeTheShownOutcome_restores() {
        subscriptions.setSnapshot(new AiChatGeneration(conversation.getId(), GENERATION,
                List.of(new AiToolStatusUpdate("Searching")), 1));
        provider.setConversation(conversation);
        when(manager.getGeneration(conversation)).thenReturn(Optional.empty());
        subscriptions.setSnapshot(new AiChatGeneration(conversation.getId(), OTHER_GENERATION, List.of(), 0));

        subscriptions.deliver(new AiChatGenerationStartedEvent(this, conversation.getId(), OTHER_GENERATION));
        assertEquals(List.of("reload", "running[Searching]"), listener.signals);

        TestUiAccess.roundtrip();

        assertEquals(List.of("reload", "running[Searching]", "reload", "running[]"), listener.signals);
        assertEquals(2, subscriptions.getSubscribeCount());
        assertEquals(1, subscriptions.getActiveCount());
        assertTrue(provider.isRunning());
    }

    @Test
    void progress_alreadyInSnapshot_ignored_nextApplied() {
        subscriptions.setSnapshot(new AiChatGeneration(conversation.getId(), GENERATION,
                List.of(new AiToolStatusUpdate("Searching", "3 found")), 2));
        provider.setConversation(conversation);

        deliverProgress(GENERATION, new AiToolStatusUpdate("Searching", "3 found"), 2);
        deliverProgress(GENERATION, new AiToolStatusUpdate("Sorting"), 3);

        assertEquals(List.of("reload", "running[Searching]", "statuses[Searching, Sorting]"), listener.signals);
    }

    @Test
    void progress_notRunningOrOtherGeneration_ignored() {
        provider.setConversation(conversation);
        deliverProgress(GENERATION, new AiToolStatusUpdate("Searching"), 1);
        subscriptions.deliver(new AiChatGenerationStartedEvent(this, conversation.getId(), GENERATION));
        deliverProgress(OTHER_GENERATION, new AiToolStatusUpdate("Other"), 5);

        assertEquals(List.of("reload", "reload", "running[]"), listener.signals);
    }

    @Test
    void lateOutcomesOfAnotherResponse_ignored() {
        subscriptions.setSnapshot(new AiChatGeneration(conversation.getId(), OTHER_GENERATION, List.of(), 0));
        provider.setConversation(conversation);
        follow(provider.follow());

        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION, answer()));
        subscriptions.deliver(new AiChatGenerationFailedEvent(this, conversation.getId(), GENERATION));
        subscriptions.deliver(new AiChatGenerationCancelledEvent(this, conversation.getId(), GENERATION));
        TestUiAccess.roundtrip();

        assertEquals(List.of("reload", "running[]"), listener.signals);
        assertTrue(provider.isRunning());
        assertTrue(provider.isStreaming());
    }

    @Test
    void cancel_callsTheManager() {
        provider.setConversation(conversation);

        provider.cancel();

        verify(manager).cancel(conversation);
    }

    @Test
    void cancel_accessDenied_restoresLater() {
        provider.setConversation(conversation);
        when(manager.cancel(any())).thenThrow(new AccessDeniedException("entity", "x"));

        provider.cancel();
        assertEquals(List.of("reload"), listener.signals);

        TestUiAccess.roundtrip();
        assertEquals(List.of("reload", "reload"), listener.signals);
    }

    @Test
    void restore_whileStreaming_endsTheFluxEmpty() {
        provider.setConversation(conversation);
        startAccepted("Hi");
        follow(provider.stream(request("Hi")));
        when(manager.cancel(any())).thenThrow(new AccessDeniedException("entity", "x"));

        provider.cancel();
        assertTrue(provider.isStreaming());
        TestUiAccess.roundtrip();

        assertEquals(List.of("reload", "questionSaved:Hi", "flux:complete", "reload"), listener.signals);
        assertFalse(provider.isStreaming());
        assertFalse(provider.isRunning());
    }

    @Test
    void unsubscribingTheFlux_cancelsNothing() {
        provider.setConversation(conversation);
        startAccepted("Hi");
        Disposable subscription = follow(provider.stream(request("Hi")));

        subscription.dispose();

        verify(manager, never()).cancel(any());
        assertTrue(provider.isRunning());
    }

    @Test
    void setHistory_ignored() {
        LlmProvider realProvider = mock(LlmProvider.class);
        provider.setTarget(realProvider);
        clearInvocations(manager);

        provider.setHistory(List.of(), Map.of());

        verifyNoInteractions(manager, realProvider);
    }

    @Test
    void isStreaming_reflectsTheMirroredResponse() {
        provider.setConversation(conversation);
        assertFalse(provider.isStreaming());
        startAccepted("Hi");

        follow(provider.stream(request("Hi")));
        assertTrue(provider.isStreaming());

        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION, answer()));
        assertFalse(provider.isStreaming());
    }

    @Test
    void stream_fromOnRunningDuringSetConversation_attaches() {
        // The panels' attach path: they call stream() from onRunning while setConversation brings them in line.
        subscriptions.setSnapshot(new AiChatGeneration(conversation.getId(), GENERATION, List.of(), 0));
        AtomicReference<AiChatGenerationLlmProvider> following = new AtomicReference<>();
        TestGenerationLlmProviderListener attaching = new TestGenerationLlmProviderListener() {
            @Override
            public void onRunning(List<AiToolStatusUpdate> statuses) {
                super.onRunning(statuses);
                Flux<String> response = following.get().stream(request(""));
                response.subscribe(text -> signals.add("flux:" + text), error -> signals.add("flux:error"),
                        () -> signals.add("flux:complete"));
            }
        };
        following.set(manager.createLlmProvider(owner, attaching));
        following.get().setTarget(target);

        following.get().setConversation(conversation);
        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION, answer()));

        verify(manager, never()).start(any(), any(), any());
        assertEquals(List.of("reload", "running[]", "completed:Answer", "flux:Answer", "flux:complete"),
                attaching.signals);
    }

    @Test
    void completedBeforeSubscribing_isKeptForTheSubscriber() {
        startAccepted("Hi");
        provider.setConversation(conversation);
        Flux<String> response = provider.stream(request("Hi"));

        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), GENERATION, answer()));
        follow(response);

        assertEquals(List.of("flux:Answer", "flux:complete"),
                listener.signals.stream().filter(signal -> signal.startsWith("flux:")).toList());
    }

    @Test
    void setConversation_whileStreaming_endsTheOldFluxEmpty() {
        startAccepted("Hi");
        provider.setConversation(conversation);
        follow(provider.stream(request("Hi")));

        provider.setConversation(conversationService.addConversation("Other"));

        assertTrue(listener.signals.contains("flux:complete"));
        assertFalse(listener.signals.contains("flux:Answer"));
        assertFalse(provider.isStreaming());
    }

    @Test
    void setConversation_clearsTheRerun() {
        startAccepted("Hi");
        provider.setConversation(conversation);
        provider.retryNext(retried);
        provider.setConversation(conversation);
        follow(provider.stream(request("Hi")));

        provider.regenerateNext(retried, List.of());
        provider.setConversation(conversation);
        follow(provider.stream(request("Hi")));

        verify(manager, times(2)).start(any(), eq("Hi"), any());
        verify(manager, never()).retry(any(), any(), any());
        verify(manager, never()).regenerate(any(), any(), any(), any());
    }

    @Test
    void stream_trimsTheQuestion_blankSendsNothing() {
        startAccepted("Hi");
        provider.setConversation(conversation);

        follow(provider.stream(request("  Hi  ")));
        verify(manager).start(any(), eq("Hi"), any());

        LlmProvider.LlmRequest blank = request("   ");
        assertTrue(provider.isRunning());
        subscriptions.deliver(new AiChatGenerationCancelledEvent(this, conversation.getId(), GENERATION));
        follow(provider.stream(blank));
        verify(manager, times(1)).start(any(), any(), any());
    }

    @Test
    void cancel_accepted_lateCancelledOfTheOldResponse_doesNotEndTheNewOne() {
        startAccepted("Hi");
        when(manager.cancel(any())).thenReturn(true);
        provider.setConversation(conversation);
        follow(provider.stream(request("Hi")));
        subscriptions.deliver(new AiChatGenerationStartedEvent(this, conversation.getId(), GENERATION));

        provider.cancel();

        assertFalse(provider.isRunning());
        assertFalse(provider.isStreaming());
        assertEquals(List.of("reload", "questionSaved:Hi", "running[]", "cancelled", "flux:complete"),
                listener.signals);

        startAccepted(OTHER_GENERATION, "Next");
        follow(provider.stream(request("Next")));
        verify(manager).start(conversation, "Next", target);

        subscriptions.deliver(new AiChatGenerationCancelledEvent(this, conversation.getId(), GENERATION));

        assertTrue(provider.isRunning());
        assertTrue(provider.isStreaming());
        assertEquals(List.of("reload", "questionSaved:Hi", "running[]", "cancelled", "flux:complete",
                "questionSaved:Next"), listener.signals);

        subscriptions.deliver(new AiChatGenerationCompletedEvent(this, conversation.getId(), OTHER_GENERATION,
                answer()));

        assertEquals(List.of("reload", "questionSaved:Hi", "running[]", "cancelled", "flux:complete",
                "questionSaved:Next", "completed:Answer", "flux:Answer", "flux:complete"), listener.signals);
        assertFalse(provider.isRunning());
        assertFalse(provider.isStreaming());
    }

    @Test
    void cancel_refused_keepsTheResponseRunning() {
        startAccepted("Hi");
        when(manager.cancel(any())).thenReturn(false);
        provider.setConversation(conversation);
        follow(provider.stream(request("Hi")));

        provider.cancel();

        assertTrue(provider.isRunning());
        assertTrue(provider.isStreaming());
    }

    Disposable follow(Flux<String> flux) {
        return flux.subscribe(
                text -> listener.signals.add("flux:" + text),
                error -> listener.signals.add("flux:error:" + error.getMessage()),
                () -> listener.signals.add("flux:complete"));
    }

    void startAccepted(String text) {
        startAccepted(GENERATION, text);
    }

    void startAccepted(UUID generationId, String text) {
        when(manager.start(any(), any(), any()))
                .thenReturn(new AiChatGenerationStartResult(generationId, question(text)));
    }

    LlmProvider.LlmRequest request(String text) {
        LlmProvider.LlmRequest request = mock(LlmProvider.LlmRequest.class);
        when(request.userMessage()).thenReturn(text);
        return request;
    }

    void deliverProgress(UUID generationId, AiToolStatusUpdate update, long sequence) {
        subscriptions.deliver(new AiChatGenerationProgressEvent(this, conversation.getId(), generationId,
                update, sequence));
    }

    AiChatGenerationStartResult started(AiChatMessage question) {
        return new AiChatGenerationStartResult(GENERATION, question);
    }

    AiChatMessage question(String text) {
        return message(text);
    }

    AiChatMessage answer() {
        return message("Answer");
    }

    AiChatMessage message(String text) {
        AiChatMessage message = new AiChatMessage();
        message.setId(UUID.randomUUID());
        message.setContent(text);
        return message;
    }
}
