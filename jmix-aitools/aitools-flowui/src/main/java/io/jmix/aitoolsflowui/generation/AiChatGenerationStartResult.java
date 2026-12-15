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

import io.jmix.aitoolsflowui.model.AiChatMessage;
import org.jspecify.annotations.NullMarked;

import java.util.UUID;

/**
 * What {@link AiChatGenerationManager} returns when it starts a response: the response to follow and the stored
 * question it answers.
 */
@NullMarked
public class AiChatGenerationStartResult {

    protected final UUID generationId;

    protected final AiChatMessage question;

    /**
     * Creates the result of a started response.
     *
     * @param generationId id of the response, as its events carry it
     * @param question     the stored question the response answers
     */
    public AiChatGenerationStartResult(UUID generationId, AiChatMessage question) {
        this.generationId = generationId;
        this.question = question;
    }

    /**
     * @return id of the response, as its events carry it
     */
    public UUID getGenerationId() {
        return generationId;
    }

    /**
     * @return the stored question the response answers
     */
    public AiChatMessage getQuestion() {
        return question;
    }
}
