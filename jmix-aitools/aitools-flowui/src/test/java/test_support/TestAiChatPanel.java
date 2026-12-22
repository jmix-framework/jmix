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

package test_support;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.ai.provider.LlmProvider;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.function.SerializableSupplier;
import com.vaadin.flow.shared.Registration;
import io.jmix.aitoolsflowui.fragment.chat.AiChatMessageLoader;
import io.jmix.aitoolsflowui.fragment.chat.AiChatMessageSentEvent;
import io.jmix.aitoolsflowui.fragment.chat.AiChatPanel;
import io.jmix.aitoolsflowui.fragment.chat.HasAiAvatarIcon;
import io.jmix.aitoolsflowui.model.AiChatMessage;
import io.jmix.aitoolsflowui.model.AiConversation;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A chat panel that only records what the chat fragment told it.
 */
public class TestAiChatPanel extends Div implements AiChatPanel, HasAiAvatarIcon {

    @Nullable
    public AiConversation conversation;
    public final List<@Nullable AiConversation> conversations = new ArrayList<>();
    @Nullable
    public AiChatMessageLoader messageLoader;
    @Nullable
    public LlmProvider llmProvider;
    public final List<@Nullable LlmProvider> llmProviders = new ArrayList<>();
    public final List<String> sentTexts = new ArrayList<>();
    public boolean generating;
    public boolean inputEnabled = true;
    public boolean readOnly;
    public int focusCount;
    @Nullable
    public SerializableSupplier<Component> avatarIconSupplier;

    /**
     * Fires {@link AiChatMessageSentEvent} as a real panel does after a message is saved.
     *
     * @param message the saved user message
     */
    public void fireMessageSent(AiChatMessage message) {
        fireEvent(new AiChatMessageSentEvent(this, message));
    }

    @Override
    public Component asComponent() {
        return this;
    }

    @Override
    public void setConversation(@Nullable AiConversation conversation) {
        this.conversation = conversation;
        conversations.add(conversation);
    }

    @Override
    public void setMessageLoader(AiChatMessageLoader loader) {
        this.messageLoader = loader;
    }

    @Override
    public void setLlmProvider(@Nullable LlmProvider provider) {
        this.llmProvider = provider;
        llmProviders.add(provider);
    }

    @Override
    public void sendMessage(String text) {
        sentTexts.add(text);
    }

    @Override
    public boolean isGenerating() {
        return generating;
    }

    @Override
    public void setInputEnabled(boolean enabled) {
        this.inputEnabled = enabled;
    }

    @Override
    public void setReadOnly(boolean readOnly) {
        this.readOnly = readOnly;
    }

    @Override
    public void focusInput() {
        focusCount++;
    }

    @Override
    public Registration addMessageSentListener(ComponentEventListener<AiChatMessageSentEvent> listener) {
        return addListener(AiChatMessageSentEvent.class, listener);
    }

    @Override
    public void setAiAvatarIconSupplier(@Nullable SerializableSupplier<Component> avatarIconSupplier) {
        this.avatarIconSupplier = avatarIconSupplier;
    }
}
