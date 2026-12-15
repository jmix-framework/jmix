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

package io.jmix.aitoolsflowui.fragment.chat.component.timeline;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.ai.common.AIAttachment;
import com.vaadin.flow.component.ai.provider.LLMProvider;
import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.function.SerializableSupplier;
import com.vaadin.flow.shared.Registration;
import io.jmix.aitools.tool.AiToolStatusUpdate;
import io.jmix.aitoolsflowui.fragment.chat.AiChatFragment;
import io.jmix.aitoolsflowui.fragment.chat.AiChatMessageLoader;
import io.jmix.aitoolsflowui.fragment.chat.AiChatMessageSentEvent;
import io.jmix.aitoolsflowui.fragment.chat.AiChatPanel;
import io.jmix.aitoolsflowui.fragment.chat.HasAiAvatarIcon;
import io.jmix.aitoolsflowui.fragment.chat.component.timeline.renderer.TimelineItemRenderer;
import io.jmix.aitoolsflowui.fragment.chat.support.TimelineItemFactory;
import io.jmix.aitoolsflowui.fragment.input.AiChatInputFragment;
import io.jmix.aitoolsflowui.generation.AiChatGenerationLlmProvider;
import io.jmix.aitoolsflowui.generation.AiChatGenerationLlmProvider.NotSentReason;
import io.jmix.aitoolsflowui.generation.AiChatGenerationManager;
import io.jmix.aitoolsflowui.model.AiChatMessage;
import io.jmix.aitoolsflowui.model.AiChatMessageType;
import io.jmix.aitoolsflowui.model.AiConversation;
import io.jmix.core.DataManager;
import io.jmix.core.Messages;
import io.jmix.core.TimeSource;
import io.jmix.flowui.Fragments;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.component.virtuallist.JmixVirtualList;
import io.jmix.flowui.fragment.Fragment;
import io.jmix.flowui.fragment.FragmentDescriptor;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import reactor.core.publisher.Flux;

import java.io.Serial;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The add-on's {@link AiChatPanel}: the conversation as a timeline of message rows with a thinking row for the
 * running response, and a message input below. The panel answers through an {@link AiChatGenerationLlmProvider}
 * wrapped around the host's provider: it sends with {@link LLMProvider#stream}, follows the response, including one
 * found running after a page refresh or started in another tab, and shows its outcome. It has no Stop and no Retry:
 * a failed response shows an error row, and the user asks again.
 */
@NullMarked
@FragmentDescriptor("timeline-chat-panel.xml")
@JsModule("./aitools/ai-chat-timeline-scroll.js")
public class TimelineChatPanel extends Fragment<VerticalLayout> implements AiChatPanel, HasAiAvatarIcon {

    private static final Logger log = LoggerFactory.getLogger(TimelineChatPanel.class);

    @Autowired
    protected DataManager dataManager;
    @Autowired
    protected TimeSource timeSource;
    @Autowired
    protected TimelineItemFactory timelineItemFactory;
    @Autowired
    protected Fragments fragments;
    @Autowired
    protected AiChatGenerationManager generationManager;
    @Autowired
    protected Notifications notifications;
    @Autowired
    protected Messages messages;

    @ViewComponent
    protected VerticalLayout chatInputContainer;
    @ViewComponent
    protected JmixVirtualList<TimelineItem> timelineList;
    @ViewComponent
    protected AiChatInputFragment chatInput;

    @ViewComponent
    protected CollectionContainer<TimelineItem> timelineItemsDc;

    @Nullable
    protected AiConversation conversation;
    @Nullable
    protected TimelineItem activeThinkingItem;

    @Nullable
    protected SerializableSupplier<Component> aiAvatarIconSupplier;

    @Nullable
    protected AiChatGenerationLlmProvider generationProvider;
    protected AiChatMessageLoader messageLoader = context -> List.of();

    protected boolean inputEnabled = true;
    protected boolean readOnly;

    /**
     * Whether the message being sent was saved, as the generation provider signals during the send.
     */
    protected boolean questionSaved;

    /**
     * The host's message sent before the panel was attached; it is sent on attach.
     */
    @Nullable
    protected String pendingHostText;

    @Subscribe
    protected void onReady(final ReadyEvent event) {
        timelineList.setRenderer(new ComponentRenderer<>(this::createTimelineRow, TimelineItemRenderer::setItem));
        chatInput.setSubmitHandler(this::onInputSubmit);

        // The generation provider registers its attach listener first, so a message deferred until attach is sent
        // once the conversation is shown.
        getGenerationProvider();
        addAttachListener(this::onAttachSendPending);

        refreshInput();
    }

    @Override
    public void setAiAvatarIconSupplier(@Nullable SerializableSupplier<Component> avatarIconSupplier) {
        this.aiAvatarIconSupplier = avatarIconSupplier;
    }

    /**
     * Returns the custom assistant avatar icon supplier, if one was set.
     *
     * @return the avatar icon supplier, or {@code null} when the default icon is used
     */
    @Nullable
    public SerializableSupplier<Component> getAiAvatarIconSupplier() {
        return aiAvatarIconSupplier;
    }

    @Override
    public Component asComponent() {
        return this;
    }

    @Override
    public void setConversation(@Nullable AiConversation conversation) {
        this.conversation = conversation;
        pendingHostText = null;

        activeThinkingItem = null;

        timelineItemsDc.setItems(List.of());

        getGenerationProvider().setConversation(conversation);

        refreshInput();
    }

    @Override
    public void setMessageLoader(AiChatMessageLoader loader) {
        this.messageLoader = loader;
    }

    @Override
    public void setLlmProvider(@Nullable LLMProvider provider) {
        getGenerationProvider().setTarget(provider);

        refreshInput();
    }

    /**
     * Returns the model provider the conversation is answered with.
     *
     * @return the provider, or {@code null} if none is set
     */
    @Nullable
    public LLMProvider getLlmProvider() {
        return getGenerationProvider().getTarget();
    }

    @Override
    public void sendMessage(String text) {
        String trimmed = text.trim();
        if (trimmed.isEmpty()) {
            return;
        }
        if (!isAttached()) {
            pendingHostText = trimmed;
        } else if (canSend()) {
            send(trimmed);
        }
    }

    @Override
    public boolean isGenerating() {
        return getGenerationProvider().isRunning();
    }

    @Override
    public void setInputEnabled(boolean enabled) {
        this.inputEnabled = enabled;
        refreshInput();
    }

    @Override
    public void setReadOnly(boolean readOnly) {
        this.readOnly = readOnly;
        refreshInput();
    }

    @Override
    public void focusInput() {
        chatInput.focus();
    }

    @Override
    public Registration addMessageSentListener(ComponentEventListener<AiChatMessageSentEvent> listener) {
        return addListener(AiChatMessageSentEvent.class, listener);
    }

    /**
     * Returns the provider the panel answers through, creating it on first use.
     *
     * @return the generation provider
     */
    protected AiChatGenerationLlmProvider getGenerationProvider() {
        if (generationProvider == null) {
            generationProvider = generationManager.createLlmProvider(this, new GenerationListener());
        }
        return generationProvider;
    }

    protected void onAttachSendPending(AttachEvent event) {
        String text = pendingHostText;
        pendingHostText = null;
        if (text != null && canSend()) {
            send(text);
        }
    }

    protected void onInputSubmit(String text) {
        // The input clears itself before calling back, so a text that was not sent is put back.
        if (!inputEnabled || !canSend() || !send(text)) {
            chatInput.restoreText(text);
        }
    }

    protected boolean canSend() {
        return conversation != null && getLlmProvider() != null && !getGenerationProvider().isRunning();
    }

    /**
     * Sends a non-blank message; once it is saved, the generation provider's signals show it with the running
     * response.
     *
     * @param text the trimmed text of the message
     * @return {@code true} if the message was saved and its answer started
     */
    protected boolean send(String text) {
        questionSaved = false;
        follow(getGenerationProvider().stream(new ChatRequest(text)));
        return questionSaved;
    }

    protected void follow(Flux<String> response) {
        // The answer and the error row come with the listener's signals; the Flux tells when the response ended.
        response.subscribe(text -> {
        }, error -> endResponse(), this::endResponse);
    }

    protected void endResponse() {
        hideResponseRunning();
        releaseInput();
    }

    /**
     * Shows the messages of the conversation in place of everything shown, the thinking row included.
     */
    protected void showMessages() {
        List<AiChatMessage> loaded = conversation != null
                ? messageLoader.load(new AiChatMessageLoader.Context(conversation))
                : List.of();

        activeThinkingItem = null;
        timelineItemsDc.setItems(timelineItemFactory.buildTimelineItems(loaded));

        scrollToBottom();
        refreshInput();
    }

    protected boolean isShown(AiChatMessage message) {
        Object id = message.getId();
        return id != null && timelineItemsDc.getItems().stream()
                .map(TimelineItem::getMessage)
                .anyMatch(shown -> shown != null && id.equals(shown.getId()));
    }

    protected void showResponseRunning(List<AiToolStatusUpdate> statuses) {
        if (activeThinkingItem == null) {
            activeThinkingItem = timelineItemFactory.createThinkingItem(createTransientAssistantMessage(""));
            appendTimelineItem(activeThinkingItem);
        }

        showStatuses(statuses);
        refreshInput();
    }

    protected void showStatuses(List<AiToolStatusUpdate> statuses) {
        if (activeThinkingItem == null) {
            return;
        }

        List<TimelineItemStatus> timelineStatuses = statuses.stream()
                .map(this::createTimelineStatus)
                .collect(Collectors.toCollection(ArrayList::new));

        activeThinkingItem.setStatusUpdates(timelineStatuses);
        refreshTimelineItem(activeThinkingItem);
        scrollToBottom(false);
    }

    protected void hideResponseRunning() {
        if (activeThinkingItem != null) {
            timelineItemsDc.getMutableItems().remove(activeThinkingItem);
            activeThinkingItem = null;
        }
    }

    protected void releaseInput() {
        refreshInput();

        if (inputEnabled) {
            chatInput.focus();
        }
    }

    protected void refreshInput() {
        chatInputContainer.setVisible(conversation != null && getLlmProvider() != null && !readOnly);
        chatInput.setInputEnabled(inputEnabled && !getGenerationProvider().isRunning());
    }

    protected void appendTimelineItem(TimelineItem item) {
        timelineItemsDc.getMutableItems().add(item);
        scrollToBottom();
    }

    protected void refreshTimelineItem(TimelineItem item) {
        // replaceItem fires SET_ITEM on the container, which makes the
        // virtual list re-render this single row — needed when in-place
        // mutations on the item (e.g. statusUpdates of the thinking row)
        // wouldn't otherwise be observable to the data provider.
        timelineItemsDc.replaceItem(item);
    }

    /**
     * Scrolls the timeline to the latest row, forcing the move regardless of
     * where the user is currently looking. Use for discrete, user-initiated
     * events (opening a conversation, sending a message, the assistant's final
     * answer) where the bottom must be shown.
     */
    protected void scrollToBottom() {
        scrollToBottom(true);
    }

    /**
     * Scrolls the timeline to the latest row.
     *
     * @param force when {@code true}, always scrolls to the bottom and resets
     *              the "stick to bottom" intent. When {@code false}, scrolls
     *              only if the user is already at (or near) the bottom — used
     *              for streaming status updates so a user who scrolled up to
     *              read is not yanked back down on every minor update.
     */
    protected void scrollToBottom(boolean force) {
        int size = timelineItemsDc.getItems().size();
        if (size == 0) {
            return;
        }
        if (force) {
            // Coarse positioning from Java: makes the virtualizer render the
            // rows near the end so their real heights get measured. Skipped
            // for the conditional case — it would yank a user who scrolled up.
            timelineList.scrollToIndex(size - 1);
        }
        // The client-side sticking (pin to the bottom while the answer's markdown
        // lays out asynchronously; detach synchronously on a user scroll gesture)
        // lives in the ai-chat-timeline-scroll.js module (imported via @JsModule),
        // which registers window.jmixAiTools.stickToBottom. Called here with the
        // list element and the force flag.
        timelineList.getElement().executeJs("window.jmixAiTools.stickToBottom(this, $0)", force);
    }

    protected AiChatMessage createTransientAssistantMessage(String content) {
        AiChatMessage message = dataManager.create(AiChatMessage.class);
        message.setContent(content);
        message.setType(AiChatMessageType.ASSISTANT);
        message.setCreatedDate(timeSource.now().toOffsetDateTime());
        return message;
    }

    /**
     * Creates a row of the timeline, owned by this panel, the way a {@code fragmentRenderer} declared in a descriptor
     * does, and gives it the avatar of this panel.
     *
     * @return the new row
     */
    protected TimelineItemRenderer createTimelineRow() {
        TimelineItemRenderer row = fragments.create(this, TimelineItemRenderer.class);
        row.setAiAvatarIconSupplier(aiAvatarIconSupplier);
        return row;
    }

    protected void showNotSent(NotSentReason reason) {
        switch (reason) {
            case ALREADY_RESPONDING -> notifications.create(getMessage("aiChatFragment.alreadyResponding"))
                    .withType(Notifications.Type.WARNING)
                    .show();
            case START_FAILED -> notifications.create(getMessage("aiChatFragment.errorProcessingMessage"))
                    .withType(Notifications.Type.ERROR)
                    .show();
            case SHOWN_RESPONSE_RUNNING, CONVERSATION_NOT_ACCESSIBLE -> {
                // Nothing to tell: the shown response still runs, or the chat is cleared as the conversation is gone.
            }
        }
    }

    protected String getMessage(String key) {
        // The texts belong to the chat fragment's message group.
        return messages.getMessage(AiChatFragment.class, key);
    }

    protected TimelineItemStatus createTimelineStatus(AiToolStatusUpdate statusUpdate) {
        TimelineItemStatus timelineStatus = dataManager.create(TimelineItemStatus.class);
        timelineStatus.setMessage(statusUpdate.getMessage());
        timelineStatus.setResultSnippet(statusUpdate.getResultSnippet());
        return timelineStatus;
    }

    /**
     * The panel's request to the generation provider: only the user's text, since the provider takes nothing else.
     */
    protected static class ChatRequest implements LLMProvider.LLMRequest {

        @Serial
        private static final long serialVersionUID = 2063594465560392828L;

        protected final String userMessage;

        protected ChatRequest(String userMessage) {
            this.userMessage = userMessage;
        }

        @Override
        public String userMessage() {
            return userMessage;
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
            return new Object[0];
        }
    }

    /**
     * Draws the signals of the panel's {@link AiChatGenerationLlmProvider} on the timeline.
     */
    protected class GenerationListener implements AiChatGenerationLlmProvider.Listener {

        @Override
        public void onReload() {
            showMessages();
        }

        @Override
        public void onRunning(List<AiToolStatusUpdate> statuses) {
            showResponseRunning(statuses);

            AiChatGenerationLlmProvider provider = getGenerationProvider();
            if (provider.isRunning() && !provider.isStreaming()) {
                follow(provider.follow());
            }
        }

        @Override
        public void onStatuses(List<AiToolStatusUpdate> statuses) {
            showStatuses(statuses);
        }

        @Override
        public void onQuestionSaved(AiChatMessage question) {
            questionSaved = true;

            appendTimelineItem(timelineItemFactory.createUserItem(question));

            showResponseRunning(List.of());

            try {
                fireEvent(new AiChatMessageSentEvent(TimelineChatPanel.this, question));
            } catch (RuntimeException e) {
                // The question is saved and its answer runs: a failing listener must not stop following it.
                log.error("A message sent listener failed", e);
            }
        }

        @Override
        public void onNotSent(NotSentReason reason) {
            showNotSent(reason);
        }

        @Override
        public void onCompleted(AiChatMessage answer) {
            hideResponseRunning();

            // A reload may have loaded the answer already: it is shown once.
            if (!isShown(answer)) {
                TimelineItem answerItem = timelineItemFactory.createAssistantItem(answer);
                answerItem.setFresh(true);
                appendTimelineItem(answerItem);
            }
        }

        @Override
        public void onFailed() {
            hideResponseRunning();
            String errorText = getMessage("aiChatFragment.errorProcessingMessage");
            appendTimelineItem(timelineItemFactory.createAssistantItem(createTransientAssistantMessage(errorText)));
            // The input is released when the followed Flux ends with an error.
        }

        @Override
        public void onConversationNotFound() {
            conversation = null;
            activeThinkingItem = null;

            timelineItemsDc.setItems(List.of());

            refreshInput();
        }
    }
}
