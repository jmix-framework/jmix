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

import io.jmix.aitoolsflowui.generation.event.AiChatGenerationEvent;
import org.jspecify.annotations.NullMarked;

/**
 * Receives the events of the responses in a subscribed conversation, in the UI thread of the subscribing component
 * and as the user of its session.
 */
@NullMarked
@FunctionalInterface
public interface AiChatGenerationListener {

    /**
     * Called for every event of a response in the subscribed conversation. Events of one response come in the order
     * they were published.
     *
     * @param event the event
     */
    void onEvent(AiChatGenerationEvent event);
}
