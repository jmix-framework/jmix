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

import com.vaadin.flow.shared.Registration;
import io.jmix.core.annotation.Internal;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * A subscription to the responses of a conversation, with the response that was running when it was made.
 */
@NullMarked
public class AiChatGenerationSubscription implements Registration {

    protected final Registration registration;
    @Nullable
    protected final AiChatGeneration generation;

    @Internal
    public AiChatGenerationSubscription(Registration registration, @Nullable AiChatGeneration generation) {
        this.registration = registration;
        this.generation = generation;
    }

    /**
     * Returns the response that was running when the subscription was made. It was read after the listener was
     * registered, so the events that follow may repeat a part of it: compare their status sequence with it.
     *
     * @return the running response, or empty if none ran
     */
    public Optional<AiChatGeneration> getGeneration() {
        return Optional.ofNullable(generation);
    }

    /**
     * Stops the delivery to the listener.
     */
    @Override
    public void remove() {
        registration.remove();
    }
}
