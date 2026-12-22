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

package io.jmix.aitoolsflowuidata.service.llm;

import com.vaadin.flow.component.ai.provider.LlmProvider;
import io.jmix.aitools.ChatClientFactory;
import io.jmix.aitoolsflowui.service.AiChatLlmProviderFactory;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Creates {@link ChatClientLlmProvider}s over the application's Spring AI model, with the same advisors and
 * {@code spring.ai.*} settings as the rest of AI Tools.
 */
@NullMarked
public class AiChatDataLlmProviderFactory implements AiChatLlmProviderFactory {

    @Autowired
    protected ChatClientFactory chatClientFactory;

    @Override
    public LlmProvider create() {
        return new ChatClientLlmProvider(chatClientFactory.createChatClientWithDefaultAdvisors()
                .orElseThrow(() -> new IllegalStateException(
                        "AI chat is not available: no Spring AI model is configured")));
    }
}
