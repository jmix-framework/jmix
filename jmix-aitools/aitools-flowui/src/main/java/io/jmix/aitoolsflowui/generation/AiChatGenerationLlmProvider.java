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

package io.jmix.aitoolsflowui.generation;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ai.common.AIAttachment;
import com.vaadin.flow.component.ai.common.ChatMessage;
import com.vaadin.flow.component.ai.provider.LLMProvider;
import io.jmix.aitools.tool.AiToolStatusUpdate;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationCancelledEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationCompletedEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationFailedEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationProgressEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationStartedEvent;
import io.jmix.aitoolsflowui.model.AiChatMessage;
import io.jmix.aitoolsflowui.model.AiConversation;
import io.jmix.core.security.AccessDeniedException;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;
import reactor.core.publisher.Sinks.Many;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The model provider a chat panel answers with. It runs each answer in {@link AiChatGenerationManager} with the
 * real provider ({@linkplain #setTarget target}), so the answer keeps running in the background and survives a page
 * refresh, and mirrors it as the {@code Flux} of {@link #stream}: the answer's text, then completion. It also keeps
 * the panel in line with the conversation — after a refresh, in another tab, when another tab starts an answer —
 * through {@link Listener} signals. Only the request's user message is used: the history, the system prompt and the
 * tools of the actual request come from {@link AiChatGenerationManager}.
 * <p>
 * The panel shows at most one running response, known by its id from the start on: only that response's progress
 * and outcome change what the panel shows.
 * <p>
 * Signals come in the panel's UI thread. Some come during the panel's own calls: {@link #stream} sends
 * {@link Listener#onQuestionSaved} and {@link Listener#onNotSent}; {@link #cancel} sends
 * {@link Listener#onCancelled}; {@link #setConversation}, {@link #refresh} and the owner's attach
 * bring the panel in line at once, with {@link Listener#onReload}, {@link Listener#onRunning} and
 * {@link Listener#onConversationNotFound}. The rest come later, from the conversation's events or from bringing the
 * panel in line after a command failed.
 */
@NullMarked
public class AiChatGenerationLlmProvider implements LLMProvider {

    private static final Logger log = LoggerFactory.getLogger(AiChatGenerationLlmProvider.class);

    protected final Component owner;
    protected final Listener listener;
    protected final AiChatGenerationManager manager;

    @Nullable
    protected AiConversation conversation;
    @Nullable
    protected LLMProvider target;
    @Nullable
    protected AiChatGenerationSubscription subscription;

    /**
     * The response the panel shows as running, or {@code null} if none.
     */
    @Nullable
    protected UUID shownGenerationId;
    protected long shownStatusSequence;
    protected final List<AiToolStatusUpdate> statuses = new ArrayList<>();

    /**
     * Mirrors the shown response for the {@code Flux} returned by {@link #stream} or {@link #follow}.
     */
    @Nullable
    protected Many<String> sink;

    /**
     * The question the next {@link #stream} answers again instead of sending the request's text.
     */
    @Nullable
    protected Rerun rerun;

    protected AiChatGenerationLlmProvider(Component owner, Listener listener, AiChatGenerationManager manager) {
        this.owner = owner;
        this.listener = listener;
        this.manager = manager;

        owner.addAttachListener(event -> {
            if (this.conversation != null) {
                restore();
            }
        });
        owner.addDetachListener(event -> {
            unsubscribe();
            endStream();
        });
    }

    /**
     * Follows another conversation. If the owner is attached, the panel gets {@link Listener#onReload()} and, if a
     * response runs, {@link Listener#onRunning(List)} at once; otherwise on the next attach. A {@code Flux} still
     * mirroring a response ends empty.
     *
     * @param conversation conversation to follow, or {@code null} to follow none
     */
    public void setConversation(@Nullable AiConversation conversation) {
        unsubscribe();
        endStream();

        rerun = null;
        this.conversation = conversation;

        resetShown();

        if (conversation != null && owner.isAttached()) {
            restore();
        }
    }

    /**
     * Sets the real provider the answers are generated with.
     *
     * @param target the real provider, or {@code null} if none is set yet
     */
    public void setTarget(@Nullable LLMProvider target) {
        this.target = target;
    }

    /**
     * Returns the real provider the answers are generated with.
     *
     * @return the real provider, or {@code null} if none is set
     */
    @Nullable
    public LLMProvider getTarget() {
        return target;
    }

    /**
     * Makes the next {@link #stream} answer the given question again instead of sending the request's text, e.g.
     * for Retry after a failed response. Nothing is deleted: nothing starts if the question is no longer the latest
     * one awaiting an answer.
     *
     * @param question the question to answer again
     */
    public void retryNext(AiChatMessage question) {
        rerun = new Rerun(question, false, List.of());
    }

    /**
     * Makes the next {@link #stream} answer the given question anew instead of sending the request's text, e.g. for
     * Regenerate: the messages after the question are deleted first. Nothing is deleted or started if a user message
     * stored after the question is not among the dropped ones: the panel is brought in line instead.
     *
     * @param question the question to answer anew
     * @param dropped  the messages after the question that the panel showed and dropped
     */
    public void regenerateNext(AiChatMessage question, Collection<AiChatMessage> dropped) {
        rerun = new Rerun(question, true, List.copyOf(dropped));
    }

    /**
     * Returns whether the panel is to show a running response: from an accepted start, retry or regenerate, or
     * once a response's start or snapshot was seen. It is already {@code false} when the response's outcome is
     * signalled.
     *
     * @return {@code true} while a response is shown as running
     */
    public boolean isRunning() {
        return shownGenerationId != null;
    }

    /**
     * Returns whether a {@code Flux} returned by {@link #stream} or {@link #follow} mirrors the shown response and
     * has not ended yet. It stays {@code true} after the panel unsubscribes, until the response ends or the panel is
     * brought in line anew.
     *
     * @return {@code true} while the mirrored response has not ended
     */
    public boolean isStreaming() {
        return sink != null;
    }

    /**
     * Returns the response as a {@code Flux}: the saved answer's text, then completion; an error if the response
     * fails; an empty completion if it is cancelled or the panel is brought in line with the conversation anew.
     * <ul>
     *     <li>
     *         If a response is shown and no {@code Flux} mirrors it yet (found after a refresh, in another tab, or
     *         started elsewhere), attaches to it, as {@link #follow()} does.
     *     </li>
     *     <li>
     *         After {@link #retryNext} or {@link #regenerateNext}, answers the given question again.
     *     </li>
     *     <li>
     *         Otherwise saves the request's text as a new question and starts the answer to it.
     *     </li>
     * </ul>
     * Only {@link LLMRequest#userMessage()} is used: the history, the system prompt and the tools come from
     * {@link AiChatGenerationManager}. If nothing starts, the {@code Flux} is empty, a new question is signalled with
     * {@link Listener#onNotSent(NotSentReason)} (a retry or regenerate only if starting failed), and the panel is
     * brought in line later. Unsubscribing from the {@code Flux} cancels nothing: the response keeps running in the
     * background; {@link #cancel()} stops it.
     *
     * @param request the panel's request
     * @return the mirrored response, or an empty {@code Flux} if nothing was started or attached
     */
    @Override
    public Flux<String> stream(LLMRequest request) {
        Rerun rerun = this.rerun;
        this.rerun = null;

        if (shownGenerationId != null) {
            if (sink == null) {
                // Following a response found running: after a refresh, in another tab, or started elsewhere.
                return openStream();
            }
            // The panel's own response still runs: nothing more is sent.
            return notSent(rerun != null, NotSentReason.SHOWN_RESPONSE_RUNNING);
        }

        AiConversation shown = conversation;
        LLMProvider model = target;
        String text = request.userMessage().trim();

        if (shown == null || model == null || (rerun == null && text.isEmpty())) {
            return Flux.empty();
        }

        AiChatGenerationStartResult start;
        try {
            if (rerun == null) {
                start = manager.start(shown, text, model);
            } else if (rerun.regenerate()) {
                start = manager.regenerate(shown, rerun.question(), rerun.dropped(), model);
            } else {
                start = manager.retry(shown, rerun.question(), model);
            }
        } catch (AiChatGenerationRejectedException e) {
            log.debug("Not sent: a response is already running in conversation {}", e.getConversationId());
            return notSent(rerun != null, NotSentReason.ALREADY_RESPONDING);
        } catch (AccessDeniedException e) {
            log.debug("Not sent: conversation {} is no longer accessible", shown.getId());
            return notSent(rerun != null, NotSentReason.CONVERSATION_NOT_ACCESSIBLE);
        } catch (RuntimeException e) {
            log.error("Failed to start an assistant response", e);
            return notSent(rerun != null, NotSentReason.START_FAILED);
        }
        if (start == null) {
            // Nothing to answer again: the question got its answer meanwhile, is no longer the latest one, or the
            // history after it changed.
            scheduleRestore();
            return Flux.empty();
        }

        show(start.getGenerationId());

        Flux<String> response = openStream();

        listener.onQuestionSaved(start.getQuestion());

        return response;
    }

    /**
     * Mirrors the shown response if no {@code Flux} mirrors it yet, e.g. one found running after a refresh, in
     * another tab, or started elsewhere. Starts nothing.
     *
     * @return the mirrored response as {@link #stream} returns it, or an empty {@code Flux} if no response is shown
     * or a {@code Flux} already mirrors it
     */
    public Flux<String> follow() {
        if (shownGenerationId == null || sink != null) {
            return Flux.empty();
        }
        return openStream();
    }

    /**
     * Brings the panel in line with the conversation anew: a {@code Flux} mirroring a response ends empty. Then, only
     * while the owner is attached and a conversation is set, {@link Listener#onReload()} and
     * {@link Listener#onRunning(List)} if a response runs, or {@link Listener#onConversationNotFound()} if the
     * conversation is gone.
     */
    public void refresh() {
        restore();
    }

    /**
     * Cancels the response running in the conversation. If the cancel is accepted, the shown response ends at once
     * with {@link Listener#onCancelled()}. If the answer was already being saved, the cancel is refused and the
     * response ends as usual, with {@link Listener#onCompleted}.
     */
    public void cancel() {
        AiConversation conversation = this.conversation;
        if (conversation == null) {
            return;
        }
        boolean cancelled;
        try {
            cancelled = manager.cancel(conversation);
        } catch (AccessDeniedException e) {
            log.debug("Nothing to cancel: conversation {} is no longer accessible", conversation.getId());
            scheduleRestore();
            return;
        }
        if (cancelled && shownGenerationId != null) {
            // Ended at once, so a question sent before the cancelled event arrives is not refused; the late event
            // is then ignored, as its response is no longer shown.
            endCancelled();
        }
    }

    @Override
    public void setHistory(List<ChatMessage> history, Map<String, List<AIAttachment>> attachmentsByMessageId) {
        // AiChatGenerationManager restores the history into the target before every answer.
    }

    protected Flux<String> notSent(boolean rerun, NotSentReason reason) {
        if (!rerun || reason == NotSentReason.START_FAILED) {
            listener.onNotSent(reason);
        }
        scheduleRestore();
        return Flux.empty();
    }

    protected Flux<String> openStream() {
        Many<String> newSink = Sinks.many().unicast().onBackpressureBuffer();
        sink = newSink;
        return newSink.asFlux();
    }

    /**
     * Ends the mirrored response without text, e.g. when the panel shows another state.
     */
    protected void endStream() {
        Many<String> current = sink;
        sink = null;
        if (current != null) {
            current.tryEmitComplete();
        }
    }

    protected void endCancelled() {
        Many<String> current = sink;
        resetShown();
        listener.onCancelled();
        sink = null;
        if (current != null) {
            current.tryEmitComplete();
        }
    }

    protected void onEvent(AiChatGenerationEvent event) {
        UUID generationId = event.getGenerationId();
        boolean shown = generationId.equals(shownGenerationId);
        if (event instanceof AiChatGenerationStartedEvent) {
            onStarted(generationId);
        } else if (event instanceof AiChatGenerationProgressEvent progress) {
            if (shown && progress.getSequence() > shownStatusSequence) {
                shownStatusSequence = progress.getSequence();
                if (AiToolStatusUtils.fold(statuses, progress.getUpdate())) {
                    listener.onStatuses(List.copyOf(statuses));
                }
            }
            // Outcome signals come while the Flux is still attached, so isStreaming() tells a listener whether a Flux
            // ends with this outcome; then the state is reset and the Flux ends.
        } else if (event instanceof AiChatGenerationCompletedEvent completed) {
            if (shown) {
                Many<String> current = sink;
                resetShown();
                if (current != null) {
                    AiChatMessage answer = completed.getAssistantMessage();
                    listener.onCompleted(answer);
                    sink = null;
                    current.tryEmitNext(Objects.requireNonNullElse(answer.getContent(), ""));
                    current.tryEmitComplete();
                } else {
                    // An answer no Flux mirrored: it comes with the messages.
                    listener.onReload();
                }
            } else if (shownGenerationId == null) {
                // An answer this panel did not show: it comes with the messages.
                listener.onReload();
            }
        } else if (event instanceof AiChatGenerationFailedEvent) {
            if (shown) {
                Many<String> current = sink;
                resetShown();
                listener.onFailed();
                sink = null;
                if (current != null) {
                    current.tryEmitError(new IllegalStateException("The assistant response failed"));
                }
            }
        } else if (event instanceof AiChatGenerationCancelledEvent) {
            if (shown) {
                endCancelled();
            }
        }
    }

    protected void onStarted(UUID generationId) {
        UUID shown = shownGenerationId;
        if (shown == null) {
            // A question from another tab, or the next response after the shown one.
            listener.onReload();
            show(generationId);
            listener.onRunning(List.of());
        } else if (shown.equals(generationId)) {
            listener.onRunning(List.copyOf(statuses));
        } else if (!isStillRunning(shown)) {
            // The shown response ended and the next one started before its outcome arrived. Not restored at once:
            // the event comes while the subscription's listener runs.
            scheduleRestore();
        }
        // Otherwise a late start of an earlier response: the shown one still runs.
    }

    protected boolean isStillRunning(UUID generationId) {
        AiConversation conversation = this.conversation;
        return conversation != null && manager.getGeneration(conversation)
                .map(AiChatGeneration::getGenerationId)
                .filter(generationId::equals)
                .isPresent();
    }

    protected void show(UUID generationId) {
        shownGenerationId = generationId;
        shownStatusSequence = 0;
        statuses.clear();
    }

    protected void resetShown() {
        shownGenerationId = null;
        shownStatusSequence = 0;
        statuses.clear();
    }

    /**
     * Restores once the current call is over, so the panel is not called back from inside its own call.
     */
    protected void scheduleRestore() {
        owner.getUI().ifPresent(ui -> ui.access(this::restore));
    }

    /**
     * Subscribes again and brings the panel in line with the conversation: a mirrored response ends empty, then
     * reload, then the running response if any. The snapshot is read after the listener is registered, so no event
     * between the two is lost.
     */
    protected void restore() {
        unsubscribe();
        endStream();
        resetShown();

        AiConversation conversation = this.conversation;
        if (conversation == null || !owner.isAttached()) {
            return;
        }

        AiChatGeneration snapshot;

        try {
            AiChatGenerationSubscription newSubscription = manager.subscribe(conversation, owner, this::onEvent);
            subscription = newSubscription;
            snapshot = newSubscription.getGeneration().orElse(null);
        } catch (AccessDeniedException e) {
            log.debug("Conversation {} is no longer accessible", conversation.getId());
            listener.onConversationNotFound();
            return;
        }

        listener.onReload();

        if (snapshot != null) {
            show(snapshot.getGenerationId());
            shownStatusSequence = snapshot.getStatusSequence();
            statuses.addAll(snapshot.getStatuses());
            listener.onRunning(List.copyOf(statuses));
        }
    }

    protected void unsubscribe() {
        AiChatGenerationSubscription current = subscription;
        subscription = null;
        if (current != null) {
            current.remove();
        }
    }

    /**
     * What a chat panel draws, as the provider learns it. All methods do nothing by default.
     */
    public interface Listener {

        /**
         * Shows the conversation's messages loaded anew: on (re)subscribing, when a response starts while none is
         * shown, and after a response completed that no {@code Flux} mirrored.
         */
        default void onReload() {
        }

        /**
         * Shows a response as running. If {@link AiChatGenerationLlmProvider#isStreaming()} is {@code false}, the
         * panel attaches to it with {@link AiChatGenerationLlmProvider#follow()}, or with
         * {@link AiChatGenerationLlmProvider#stream}, which attaches the same way.
         *
         * @param statuses folded tool statuses so far, oldest first
         */
        default void onRunning(List<AiToolStatusUpdate> statuses) {
        }

        /**
         * Shows the new folded tool statuses of the running response.
         *
         * @param statuses folded tool statuses, oldest first
         */
        default void onStatuses(List<AiToolStatusUpdate> statuses) {
        }

        /**
         * The question is saved and its answer is running. Comes synchronously inside
         * {@link AiChatGenerationLlmProvider#stream}, before it returns the {@code Flux}.
         *
         * @param question the saved question; for a retry or regenerate, the question being answered again
         */
        default void onQuestionSaved(AiChatMessage question) {
        }

        /**
         * A new question was not sent, or a retry or regenerate failed to start ({@link NotSentReason#START_FAILED}
         * only). Comes synchronously inside {@link AiChatGenerationLlmProvider#stream}, before it returns an empty
         * {@code Flux}. The provider tells the user nothing: the panel decides what to show.
         *
         * @param reason why the question was not sent
         */
        default void onNotSent(NotSentReason reason) {
        }

        /**
         * The response's answer is saved. Comes only for a response a {@code Flux} mirrors, while it still does,
         * before the answer's text goes to the {@code Flux}; an answer no {@code Flux} mirrors comes with
         * {@link #onReload()}. Don't call {@link AiChatGenerationLlmProvider#stream} from here: react to the end of
         * the {@code Flux}. The answer is shared with other tabs: treat it as read-only.
         *
         * @param answer the saved answer
         */
        default void onCompleted(AiChatMessage answer) {
        }

        /**
         * The shown response failed. Comes before the {@code Flux} that mirrors it, if any, ends with an error
         * ({@link AiChatGenerationLlmProvider#isStreaming()} tells whether one does). The provider tells the user
         * nothing: the panel decides what to show. Don't call {@link AiChatGenerationLlmProvider#stream} from here.
         */
        default void onFailed() {
        }

        /**
         * The shown response was cancelled. Comes before the {@code Flux} that mirrors it, if any, ends empty
         * ({@link AiChatGenerationLlmProvider#isStreaming()} tells whether one does). Don't call
         * {@link AiChatGenerationLlmProvider#stream} from here.
         */
        default void onCancelled() {
        }

        /**
         * The conversation no longer exists or is no longer accessible.
         */
        default void onConversationNotFound() {
        }
    }

    /**
     * Why a new question was not sent.
     */
    public enum NotSentReason {

        /**
         * The response the panel shows still runs, e.g. its answer was already being saved when Stop came.
         */
        SHOWN_RESPONSE_RUNNING,

        /**
         * {@link AiChatGenerationManager} refused the question: another response already runs in the conversation,
         * e.g. one started in another tab.
         */
        ALREADY_RESPONDING,

        /**
         * The conversation no longer exists or is no longer accessible.
         */
        CONVERSATION_NOT_ACCESSIBLE,

        /**
         * Starting the response failed.
         */
        START_FAILED
    }

    /**
     * A question the next {@link #stream} answers again.
     *
     * @param question   the question to answer again
     * @param regenerate whether the messages after the question are deleted first
     * @param dropped    for a regenerate, the messages after the question that the panel dropped
     */
    protected record Rerun(AiChatMessage question, boolean regenerate, List<AiChatMessage> dropped) {
    }
}
