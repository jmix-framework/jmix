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
import com.vaadin.flow.component.ComponentEvent;
import io.jmix.aitoolsflowui.model.AiChatMessage;
import io.jmix.core.annotation.Experimental;
import org.jspecify.annotations.NullMarked;

/**
 * Fired by a chat panel when its user's message is saved and the assistant's response to it started.
 */
@Experimental
@NullMarked
public class AiChatMessageSentEvent extends ComponentEvent<Component> {

    protected final AiChatMessage message;

    /**
     * Creates the event.
     *
     * @param source  the panel's component
     * @param message the saved user message
     */
    public AiChatMessageSentEvent(Component source, AiChatMessage message) {
        super(source, false);
        this.message = message;
    }

    /**
     * Returns the saved user message.
     *
     * @return the message
     */
    public AiChatMessage getMessage() {
        return message;
    }
}
