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

package io.jmix.aitoolsflowui.fragment.chat;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.ai.provider.LLMProvider;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.shared.Tooltip;
import com.vaadin.flow.function.SerializableSupplier;
import com.vaadin.flow.shared.Registration;
import io.jmix.aitoolsflowui.AiToolsFlowuiProperties;
import io.jmix.aitoolsflowui.fragment.chat.support.ConversationTitleSupport;
import io.jmix.aitoolsflowui.generation.AiChatGenerationManager;
import io.jmix.aitoolsflowui.generation.AiChatGenerationSubscription;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationProgressEvent;
import io.jmix.aitoolsflowui.model.AiChatMessage;
import io.jmix.aitoolsflowui.model.AiConversation;
import io.jmix.aitoolsflowui.service.AiChatLlmProviderFactory;
import io.jmix.aitoolsflowui.service.AiChatMessageService;
import io.jmix.aitoolsflowui.service.AiChatService;
import io.jmix.aitoolsflowui.service.AiConversationAutoTitleService;
import io.jmix.aitoolsflowui.service.AiConversationService;
import io.jmix.core.Messages;
import io.jmix.core.annotation.Experimental;
import io.jmix.core.security.AccessDeniedException;
import io.jmix.flowui.Dialogs;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.app.inputdialog.DialogActions;
import io.jmix.flowui.app.inputdialog.DialogOutcome;
import io.jmix.flowui.app.inputdialog.InputDialog;
import io.jmix.flowui.app.inputdialog.InputParameter;
import io.jmix.flowui.component.UiComponentUtils;
import io.jmix.flowui.component.validation.ValidationErrors;
import io.jmix.flowui.fragment.Fragment;
import io.jmix.flowui.fragment.FragmentDescriptor;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.View;
import io.jmix.flowui.view.ViewComponent;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * The AI chat of one {@link AiConversation}. Embed it in a view or fragment and bind a conversation to it.
 * <p>
 * The chat itself — the messages, sending and the response that runs in the background, including after a page
 * refresh or reopen — is run by an {@link AiChatPanel} from the first {@link AiChatPanelProvider} by order. By
 * default, this is the add-on's timeline, and another add-on can replace it with its own chat. The fragment
 * configures the panel, shows the title row and titles the conversation.
 */
@Experimental
@FragmentDescriptor("ai-chat-fragment.xml")
public class AiChatFragment extends Fragment<VerticalLayout> {

    private static final Logger log = LoggerFactory.getLogger(AiChatFragment.class);

    @Autowired
    protected Messages messages;
    @Autowired
    protected Dialogs dialogs;
    @Autowired
    protected Notifications notifications;
    @Autowired
    protected AiChatMessageService messageService;
    @Autowired
    protected AiConversationService conversationService;
    @Autowired
    protected AiChatService chatService;
    @Autowired
    protected AiToolsFlowuiProperties properties;
    @Autowired
    protected ConversationTitleSupport titleSupport;
    @Autowired
    protected AiConversationAutoTitleService autoTitleService;
    @Autowired
    protected AiChatPanelFactory chatPanelFactory;
    @Autowired
    protected AiChatLlmProviderFactory defaultLlmProviderFactory;
    @Autowired
    protected AiChatGenerationManager generationManager;

    @ViewComponent
    protected H3 conversationTitle;
    @ViewComponent
    protected JmixButton renameConversationBtn;
    @ViewComponent
    protected VerticalLayout chatPanelContainer;

    @Nullable
    protected AiChatPanel chatPanel;

    @Nullable
    protected SerializableSupplier<Component> aiAvatarIconSupplier;

    @Nullable
    protected Tooltip conversationTitleTooltip;

    @Nullable
    protected AiConversation conversation;

    @Nullable
    protected AiChatLlmProviderFactory llmProviderFactory;

    /**
     * Follows the responses of the bound conversation for the title row while the fragment is attached.
     */
    @Nullable
    protected AiChatGenerationSubscription subscription;

    /**
     * Whether the bound conversation has no messages; {@code null} if they were not loaded since the conversation was
     * bound.
     */
    @Nullable
    protected Boolean conversationEmpty;

    protected boolean readOnly;

    protected boolean chatUnavailableWarned;

    @Nullable
    protected AiConversationTitleMode titleModeOverride;

    /**
     * Binds a conversation to the chat: the panel shows it, with a model provider of its own, and the title row shows
     * its title.
     *
     * @param conversation conversation to show, or {@code null} to clear the chat
     */
    public void setConversation(@Nullable AiConversation conversation) {
        unsubscribe();

        this.conversation = conversation;
        conversationEmpty = null;

        AiChatPanel panel = getChatPanel();
        // Each conversation gets a provider instance of its own:
        // a response of the previous conversation may still use the previous one.
        panel.setLlmProvider(createLlmProvider());
        panel.setConversation(conversation);

        if (isAttached()) {
            if (!subscribe()) {
                // The conversation is gone, and the chat is already cleared.
                return;
            }
            // The host's instance may be stale, e.g. kept in a list since before the title was generated.
            reloadConversation();
        }
        applyConversationTitleText(this.conversation != null ? this.conversation.getTitle() : null);
        refreshRenameButton();
        warnIfAiUnavailable();
    }

    /**
     * Binds a conversation to the chat by id.
     *
     * @param conversationId id of the conversation to show; {@code null} or an id that does not resolve clears the chat
     */
    public void setConversationId(@Nullable UUID conversationId) {
        setConversation(conversationId != null ? loadConversation(conversationId) : null);
    }

    /**
     * Sets the factory of the model providers this chat answers with; {@code null} restores the default. The
     * fragment takes a new provider from it for every conversation it shows.
     *
     * @param llmProviderFactory the factory, or {@code null} for the default one
     */
    public void setLlmProviderFactory(@Nullable AiChatLlmProviderFactory llmProviderFactory) {
        this.llmProviderFactory = llmProviderFactory;

        if (chatPanel != null && conversation != null) {
            chatPanel.setLlmProvider(createLlmProvider());
        }
    }

    /**
     * Returns the factory the host set.
     *
     * @return the factory, or {@code null} if the default one is used
     */
    @Nullable
    public AiChatLlmProviderFactory getLlmProviderFactory() {
        return llmProviderFactory;
    }

    /**
     * Makes the chat read-only: the panel hides its message input, and the rename control is hidden.
     *
     * @param readOnly {@code true} for a read-only chat
     */
    public void setReadOnly(boolean readOnly) {
        this.readOnly = readOnly;

        getChatPanel().setReadOnly(readOnly);
        refreshRenameButton();
    }

    /**
     * Shows or hides the conversation title, for a host that names the conversation in its own chrome. The rename
     * control stays, and {@link AiConversationTitleChangeEvent} fires either way. The fragment stores no flag of its
     * own, so the choice survives conversation reloads.
     *
     * @param titleVisible {@code false} to hide the title; visible by default
     */
    public void setTitleVisible(boolean titleVisible) {
        conversationTitle.setVisible(titleVisible);
    }

    /**
     * Adds a listener notified whenever the title of the shown conversation changes.
     *
     * @param listener listener to add
     * @return a registration for removing the listener
     */
    public Registration addTitleChangeListener(ComponentEventListener<AiConversationTitleChangeEvent> listener) {
        return getEventBus().addListener(AiConversationTitleChangeEvent.class, listener);
    }

    /**
     * Adds a listener notified when the bound conversation no longer exists or is no longer accessible.
     *
     * @param listener the listener
     * @return a registration that removes the listener
     */
    public Registration addConversationNotFoundListener(ComponentEventListener<AiConversationNotFoundEvent> listener) {
        return getEventBus().addListener(AiConversationNotFoundEvent.class, listener);
    }

    /**
     * Overrides the application-level {@code jmix.aitools.ui.conversation-title-mode} for this chat.
     *
     * @param titleMode the title mode for this chat, or {@code null} to use the application-level setting
     */
    public void setTitleMode(@Nullable AiConversationTitleMode titleMode) {
        this.titleModeOverride = titleMode;
    }

    /**
     * Enables or disables the message input for the host's own reasons. The panel keeps sending blocked while a
     * response runs regardless, and the end of a response never enables an input the host disabled.
     *
     * @param enabled {@code false} to disable the input; {@code true} to enable it unless a response is running
     */
    public void setMessageInputEnabled(boolean enabled) {
        getChatPanel().setInputEnabled(enabled);
    }

    /**
     * Returns whether the panel shows an assistant response as running in the bound conversation. The response
     * itself runs in the background and is not lost when the host view closes.
     *
     * @return {@code true} while an assistant response is shown as running
     */
    public boolean isAwaitingResponse() {
        return chatPanel != null && chatPanel.isGenerating();
    }

    /**
     * Sends a user message to the bound conversation through the panel, which starts the assistant's response and
     * shows both. Nothing is sent when no conversation is bound, the text is blank, a response is already shown as
     * running, or the AI is not available.
     * <p>
     * Used by hosts that start a conversation with an initial prompt (the chat-hub flow). The message input is not
     * touched, so a message that is not sent is not put into it.
     *
     * @param message message text to send; a {@code null} or blank value is ignored
     */
    public void sendMessage(@Nullable String message) {
        if (message != null) {
            getChatPanel().sendMessage(message);
        }
    }

    /**
     * Moves keyboard focus to the message input. Does nothing while the input is disabled.
     */
    public void focusMessageInput() {
        getChatPanel().focusInput();
    }

    /**
     * Sets a supplier of the avatar icon shown next to assistant messages, letting the host override the default
     * add-on icon. Applies when the panel shows avatars ({@link HasAiAvatarIcon}). The supplier must return a fresh
     * component on every call.
     *
     * @param avatarIconSupplier supplier of the assistant avatar icon, or {@code null} to use the default
     */
    public void setAiAvatarIconSupplier(@Nullable SerializableSupplier<Component> avatarIconSupplier) {
        this.aiAvatarIconSupplier = avatarIconSupplier;
        if (chatPanel instanceof HasAiAvatarIcon avatarPanel) {
            avatarPanel.setAiAvatarIconSupplier(avatarIconSupplier);
        }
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

    @Subscribe
    public void onReady(final ReadyEvent event) {
        renameConversationBtn.addClickListener(clickEvent -> openTitleEditDialog());

        // A fragment declared in XML shows its panel even if the host binds nothing.
        getChatPanel();
        refreshRenameButton();
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);

        if (conversation != null && subscribe()) {
            // The title may have changed while the fragment was detached.
            refreshConversationTitle();
        }
    }

    @Override
    protected void onDetach(DetachEvent detachEvent) {
        unsubscribe();

        super.onDetach(detachEvent);
    }

    /**
     * Returns the panel that runs the chat, creating it on first use.
     *
     * @return the panel
     */
    protected AiChatPanel getChatPanel() {
        if (chatPanel == null) {
            chatPanel = createChatPanel();
        }
        return chatPanel;
    }

    /**
     * Creates the panel that runs the chat and wires it to this fragment.
     *
     * @return the new panel
     */
    protected AiChatPanel createChatPanel() {
        AiChatPanel createdChatPanel = chatPanelFactory.createChatPanel(this);
        createdChatPanel.setMessageLoader(this::loadMessages);
        createdChatPanel.addMessageSentListener(this::onMessageSent);
        if (aiAvatarIconSupplier != null && createdChatPanel instanceof HasAiAvatarIcon avatarPanel) {
            avatarPanel.setAiAvatarIconSupplier(aiAvatarIconSupplier);
        }
        Component chatPanelComponent = createdChatPanel.asComponent();
        if (chatPanelComponent instanceof HasSize sized) {
            sized.setSizeFull();
        }
        chatPanelContainer.add(chatPanelComponent);
        return createdChatPanel;
    }

    /**
     * Loads the messages the panel shows, oldest first. Remembers whether the bound conversation has any, to tell
     * whether the next message sent is its first.
     *
     * @param context what the panel asks to load
     * @return the messages
     */
    protected List<AiChatMessage> loadMessages(AiChatMessageLoader.Context context) {
        List<AiChatMessage> loaded = List.copyOf(messageService.loadMessages(context.getConversation()));
        if (conversation != null && Objects.equals(conversation.getId(), context.getConversation().getId())) {
            conversationEmpty = loaded.isEmpty();
        }
        return loaded;
    }

    @Nullable
    protected LLMProvider createLlmProvider() {
        if (conversation == null || !chatService.isAvailable()) {
            return null;
        }
        AiChatLlmProviderFactory factory = llmProviderFactory != null ? llmProviderFactory : defaultLlmProviderFactory;
        return factory.create();
    }

    protected void onMessageSent(AiChatMessageSentEvent event) {
        if (!isFirstMessageSent()) {
            return;
        }
        // Auto-titling is optional and must never break sending.
        try {
            applyAutoTitle(Objects.requireNonNullElse(event.getMessage().getContent(), "").trim());
        } catch (RuntimeException e) {
            log.warn("Automatic conversation titling failed; continuing with the message", e);
        }
    }

    /**
     * Returns whether the message just sent is the first one of the bound conversation.
     *
     * @return {@code true} if the conversation had no messages before
     */
    protected boolean isFirstMessageSent() {
        Boolean loadedEmpty = conversationEmpty;
        boolean first;
        if (loadedEmpty != null) {
            first = loadedEmpty;
        } else {
            // Not loaded since binding: the message is already saved, so it is the first one if it is the only one.
            first = conversation != null
                    && loadMessages(new AiChatMessageLoader.Context(conversation)).size() == 1;
        }
        // A chat never empties a conversation: a question it answers again stays.
        conversationEmpty = false;
        return first;
    }

    /**
     * Subscribes to the responses of the bound conversation, which keep the title row in line with it.
     *
     * @return {@code false} if the conversation is gone, and the chat was cleared
     */
    protected boolean subscribe() {
        unsubscribe();
        if (conversation == null) {
            return true;
        }
        try {
            subscription = generationManager.subscribe(conversation, this, this::onGenerationEvent);
        } catch (AccessDeniedException e) {
            log.debug("Conversation {} is no longer accessible", conversation.getId());
            handleConversationNotFound();
            return false;
        }
        return true;
    }

    protected void unsubscribe() {
        if (subscription != null) {
            subscription.remove();
            subscription = null;
        }
    }

    protected void onGenerationEvent(AiChatGenerationEvent event) {
        // A tool status says nothing about the title. A new question may come with the first message's title,
        // and by the end of a response the title may have been generated or renamed in another tab.
        if (!(event instanceof AiChatGenerationProgressEvent)) {
            refreshConversationTitle();
        }
    }

    protected void handleConversationNotFound() {
        if (conversation == null) {
            // Nothing is bound: the loss is already handled.
            return;
        }
        conversation = null;
        conversationEmpty = null;

        unsubscribe();

        AiChatPanel panel = getChatPanel();
        panel.setLlmProvider(null);
        panel.setConversation(null);

        applyConversationTitleText(null);
        refreshRenameButton();

        fireEvent(new AiConversationNotFoundEvent(this));
    }

    protected void refreshRenameButton() {
        renameConversationBtn.setVisible(conversation != null && !readOnly && chatService.isAvailable());
    }

    protected String getMessage(String key) {
        // By this class rather than getClass(), so that a subclass in another package resolves them too.
        return messages.getMessage(AiChatFragment.class, key);
    }

    protected String formatMessage(String key, Object... params) {
        return messages.formatMessage(AiChatFragment.class, key, params);
    }

    /**
     * Titles the conversation by its first message according to the effective {@link AiConversationTitleMode}.
     *
     * @param trimmedMessage the trimmed first user message
     */
    protected void applyAutoTitle(String trimmedMessage) {
        if (conversation == null) {
            return;
        }
        AiConversationTitleMode mode = resolveTitleMode();
        if (mode == AiConversationTitleMode.NONE) {
            return;
        }
        String initialTitle = applyFirstMessageTitle(trimmedMessage);
        if (initialTitle != null && mode == AiConversationTitleMode.GENERATED) {
            startTitleGeneration(trimmedMessage, initialTitle);
        }
    }

    @Nullable
    protected String applyFirstMessageTitle(String trimmedMessage) {
        if (conversation == null) {
            return null;
        }
        String title = titleSupport.buildInitialTitle(trimmedMessage);
        if (title.isBlank()) {
            return null;
        }
        conversation.setTitle(title);
        conversation = conversationService.save(conversation);
        applyConversationTitleText(title);
        return title;
    }

    protected void startTitleGeneration(String trimmedMessage, String expectedTitle) {
        UUID conversationId = Objects.requireNonNull(Objects.requireNonNull(conversation).getId());

        autoTitleService.generateAndApplyAsync(conversationId, trimmedMessage, expectedTitle,
                appliedTitle -> reflectGeneratedTitle(conversationId, expectedTitle, appliedTitle));
    }

    /**
     * Shows the generated title, which is already persisted, unless the fragment was detached or the
     * conversation was renamed meanwhile.
     *
     * @param conversationId id of the conversation that was titled
     * @param expectedTitle  first-message title the conversation must still carry
     * @param appliedTitle   the generated title, or {@code null} when nothing was applied
     */
    protected void reflectGeneratedTitle(UUID conversationId, String expectedTitle, @Nullable String appliedTitle) {
        if (appliedTitle == null
                || !isAttached()
                || conversation == null
                || !conversationId.equals(conversation.getId())
                || !Objects.equals(expectedTitle, conversation.getTitle())) {
            return;
        }
        conversation.setTitle(appliedTitle);
        applyConversationTitleText(appliedTitle);
    }

    protected AiConversationTitleMode resolveTitleMode() {
        return titleModeOverride != null ? titleModeOverride : properties.getConversationTitleMode();
    }

    /**
     * Re-reads the bound conversation and shows its title if it changed, e.g. in another tab or by the title
     * generation in the background.
     */
    protected void refreshConversationTitle() {
        reloadConversation();

        String title = conversation != null ? conversation.getTitle() : null;

        // Compared with the text shown: the instance may be shared and changed in place.
        if (!Objects.requireNonNullElse(title, "").equals(conversationTitle.getText())) {
            applyConversationTitleText(title);
        }
    }

    /**
     * Re-reads the bound conversation, e.g. to pick up a title set in another tab. Keeps the current instance when
     * the conversation no longer exists.
     */
    protected void reloadConversation() {
        if (conversation == null || conversation.getId() == null) {
            return;
        }
        AiConversation reloaded = loadConversation(conversation.getId());
        if (reloaded != null) {
            conversation = reloaded;
        }
    }

    protected void applyConversationTitleText(@Nullable String title) {
        String text = title != null ? title : "";
        conversationTitle.setText(text);
        if (conversationTitleTooltip == null) {
            conversationTitleTooltip = Tooltip.forComponent(conversationTitle);
        }
        // An empty tooltip text is not displayed, so a cleared header shows none.
        conversationTitleTooltip.setText(text);

        fireEvent(new AiConversationTitleChangeEvent(this, title));
    }

    protected void warnIfAiUnavailable() {
        if (conversation == null || chatUnavailableWarned || chatService.isAvailable()) {
            return;
        }
        chatUnavailableWarned = true;
        notifications.create(getMessage("aiChatFragment.chatUnavailable"))
                .withType(Notifications.Type.WARNING)
                .show();
    }

    @Nullable
    protected AiConversation loadConversation(UUID conversationId) {
        return conversationService.loadConversation(conversationId);
    }

    protected void openTitleEditDialog() {
        if (conversation == null) {
            return;
        }
        String currentTitle = conversation.getTitle() == null ? "" : conversation.getTitle();

        View<?> view = UiComponentUtils.findView(this);
        if (view == null) {
            throw new IllegalStateException("Fragment is not attached to a view");
        }

        dialogs.createInputDialog(view)
                .withHeader(getMessage("aiChatFragment.editConversationTitleDialog.header"))
                .withLabelsPosition(Dialogs.InputDialogBuilder.LabelsPosition.TOP)
                .withParameters(
                        InputParameter.stringParameter("title")
                                .withLabel(getMessage("aiChatFragment.editConversationTitleDialog.titleField"))
                                .withRequired(true)
                                .withDefaultValue(currentTitle)
                )
                .withValidator(this::validateTitle)
                .withActions(DialogActions.OK_CANCEL)
                .withCloseListener(closeEvent -> {
                    if (!closeEvent.closedWith(DialogOutcome.OK)) {
                        return;
                    }
                    String updatedTitle = closeEvent.getValue("title");
                    if (updatedTitle == null || updatedTitle.isBlank()) {
                        return;
                    }
                    if (conversation == null) {
                        return;
                    }
                    conversation.setTitle(updatedTitle.trim());
                    // Persist only the title and refresh just the header.
                    // Reloading conversation while awaiting LLM answer
                    // may break UI.
                    conversation = conversationService.save(conversation);
                    applyConversationTitleText(Objects.requireNonNull(conversation).getTitle());
                })
                .open();
    }

    protected ValidationErrors validateTitle(InputDialog.ValidationContext context) {
        String title = context.getValue("title");
        if (title != null && title.trim().length() > AiConversation.TITLE_MAX_LENGTH) {
            return ValidationErrors.of(formatMessage(
                    "aiChatFragment.editConversationTitleDialog.titleTooLong", AiConversation.TITLE_MAX_LENGTH));
        }
        return ValidationErrors.none();
    }
}
