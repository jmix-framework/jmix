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

import io.jmix.aitoolsflowui.model.AiChatMessage;
import io.jmix.aitoolsflowui.model.AiConversation;
import io.jmix.core.annotation.Experimental;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * Loads the messages a chat panel shows.
 */
@Experimental
@NullMarked
@FunctionalInterface
public interface AiChatMessageLoader {

    /**
     * Loads the messages of the conversation the panel shows.
     *
     * @param context what to load
     * @return the messages, oldest first
     */
    List<AiChatMessage> load(Context context);

    /**
     * What a panel asks {@link AiChatMessageLoader} to load.
     */
    class Context {

        protected final AiConversation conversation;

        /**
         * Creates the context.
         *
         * @param conversation the conversation to load the messages of
         */
        public Context(AiConversation conversation) {
            this.conversation = conversation;
        }

        /**
         * Returns the conversation to load the messages of.
         *
         * @return the conversation
         */
        public AiConversation getConversation() {
            return conversation;
        }
    }
}
