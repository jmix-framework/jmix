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

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.ai.provider.LlmProvider;
import com.vaadin.flow.shared.Registration;
import io.jmix.aitoolsflowui.model.AiConversation;
import io.jmix.core.annotation.Experimental;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;


/**
 * A chat of one conversation that {@link AiChatFragment} embeds: it shows the conversation, sends the user's
 * messages, shows the running response and its outcome, and keeps itself in line with responses started elsewhere.
 * The fragment configures it and draws the title row around it.
 */
@Experimental
@NullMarked
public interface AiChatPanel {

    /**
     * Returns the component to add to the layout.
     *
     * @return the panel's component
     */
    Component asComponent();

    /**
     * Shows a conversation: its messages and, if one runs, its response. {@code null} clears the chat.
     *
     * @param conversation conversation to show, or {@code null}
     */
    void setConversation(@Nullable AiConversation conversation);

    /**
     * Sets how the panel loads the messages of its conversation, oldest first.
     *
     * @param loader loads the messages of a conversation
     */
    void setMessageLoader(AiChatMessageLoader loader);

    /**
     * Sets the model provider the conversation is answered with. It applies to the next answer and may be set before
     * or after the conversation. One instance serves one conversation at a time; {@code null} means AI is not
     * available, and the panel hides its input.
     *
     * @param provider the provider, or {@code null}
     */
    void setLlmProvider(@Nullable LlmProvider provider);

    /**
     * Sends a message on behalf of the host. Does nothing for a blank text, without a conversation or provider, or
     * while a response is shown as running. Before the panel is attached, the message waits for the attach.
     *
     * @param text text of the message
     */
    void sendMessage(String text);

    /**
     * Returns whether the panel shows a running response.
     *
     * @return {@code true} while a response runs
     */
    boolean isGenerating();

    /**
     * Enables or disables the input on behalf of the host. The panel also blocks sending while a response runs.
     *
     * @param enabled {@code false} to disable the input
     */
    void setInputEnabled(boolean enabled);

    /**
     * Makes the chat read-only: the input is hidden.
     *
     * @param readOnly {@code true} for a read-only chat
     */
    void setReadOnly(boolean readOnly);

    /**
     * Moves the focus to the input. Does nothing while the input is disabled.
     */
    void focusInput();

    /**
     * Adds a listener notified when the user's message is saved and the response to it started.
     *
     * @param listener the listener
     * @return a registration that removes the listener
     */
    Registration addMessageSentListener(ComponentEventListener<AiChatMessageSentEvent> listener);
}
