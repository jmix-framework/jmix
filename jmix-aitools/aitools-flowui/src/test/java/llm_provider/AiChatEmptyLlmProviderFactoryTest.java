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

package llm_provider;

import com.vaadin.flow.component.ai.provider.LLMProvider;
import io.jmix.aitoolsflowui.service.impl.AiChatEmptyLlmProviderFactory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class AiChatEmptyLlmProviderFactoryTest {

    final AiChatEmptyLlmProviderFactory factory = new AiChatEmptyLlmProviderFactory();

    @Test
    void create_returnsANewProviderEachCall() {
        assertNotSame(factory.create(), factory.create());
    }

    @Test
    void stream_failsWithIllegalState() {
        LLMProvider provider = factory.create();

        assertThrows(IllegalStateException.class,
                () -> provider.stream(mock(LLMProvider.LLMRequest.class)).blockLast());
    }

    @Test
    void setHistory_doesNotThrow() {
        LLMProvider provider = factory.create();

        assertDoesNotThrow(() -> provider.setHistory(List.of(), Map.of()));
    }
}
