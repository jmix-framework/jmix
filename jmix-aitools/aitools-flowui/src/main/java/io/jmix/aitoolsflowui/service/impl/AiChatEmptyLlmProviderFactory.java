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

package io.jmix.aitoolsflowui.service.impl;

import com.vaadin.flow.component.ai.common.AIAttachment;
import com.vaadin.flow.component.ai.common.ChatMessage;
import com.vaadin.flow.component.ai.provider.LLMProvider;
import io.jmix.aitoolsflowui.service.AiChatLlmProviderFactory;
import org.jspecify.annotations.NullMarked;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

/**
 * Fallback used when no persistence module provides a factory. It serves applications whose chat service answers
 * without a provider; a service that does use the provider gets an error from it.
 */
@NullMarked
public class AiChatEmptyLlmProviderFactory implements AiChatLlmProviderFactory {

    @Override
    public LLMProvider create() {
        return new LLMProvider() {
            @Override
            public Flux<String> stream(LLMRequest request) {
                return Flux.error(new IllegalStateException(
                        "No " + AiChatLlmProviderFactory.class.getSimpleName() + " is configured"));
            }

            @Override
            public void setHistory(List<ChatMessage> history,
                                   Map<String, List<AIAttachment>> attachmentsByMessageId) {
                // Nothing to restore: the provider never answers.
            }
        };
    }
}
