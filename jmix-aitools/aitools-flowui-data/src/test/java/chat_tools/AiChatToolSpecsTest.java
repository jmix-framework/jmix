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

package chat_tools;

import com.vaadin.flow.component.ai.provider.LlmProvider;
import io.jmix.aitools.tool.AiToolRegistry;
import io.jmix.aitools.tool.AiToolStatusPublisher;
import io.jmix.aitoolsflowuidata.service.impl.AiChatDataService;
import io.jmix.aitoolsflowuidata.service.llm.ToolCallbackToolSpec;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.ai.tool.definition.ToolDefinition;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AiChatToolSpecsTest {

    final AtomicReference<@Nullable ToolContext> context = new AtomicReference<>();

    @Test
    void createToolSpecs_wrapsEveryRegisteredTool_withCorrelationIdAndDefaultMarker() {
        LlmProvider.ToolSpec spec = toolSpecs("gen-1").get(0);
        assertInstanceOf(ToolCallbackToolSpec.class, spec);

        spec.execute(JsonMapper.builder().build().createObjectNode());

        Map<String, Object> toolContext = context.get().getContext();
        assertEquals("gen-1", toolContext.get(AiToolStatusPublisher.CORRELATION_ID));
        assertEquals(Boolean.TRUE, toolContext.get(AiToolStatusPublisher.DEFAULT_TOOL_CONTEXT_MARKER));
    }

    @Test
    void createToolSpecs_withoutCorrelationId_noCorrelationIdInContext() {
        toolSpecs(null).get(0).execute(JsonMapper.builder().build().createObjectNode());

        assertFalse(context.get().getContext().containsKey(AiToolStatusPublisher.CORRELATION_ID));
    }

    List<LlmProvider.ToolSpec> toolSpecs(@Nullable String correlationId) {
        ToolCallback callback = new ToolCallback() {
            @Override
            public ToolDefinition getToolDefinition() {
                return DefaultToolDefinition.builder().name("t").description("d").inputSchema("{}").build();
            }

            @Override
            public String call(String toolInput) {
                return call(toolInput, null);
            }

            @Override
            public String call(String toolInput, @Nullable ToolContext toolContext) {
                context.set(toolContext);
                return "";
            }
        };
        AiToolRegistry registry = mock(AiToolRegistry.class);
        when(registry.getAllCallbacks()).thenReturn(List.of(callback));
        return new TestableChatDataService(registry).toolSpecs(correlationId);
    }

    static class TestableChatDataService extends AiChatDataService {

        TestableChatDataService(AiToolRegistry registry) {
            this.aiToolRegistry = registry;
        }

        List<LlmProvider.ToolSpec> toolSpecs(@Nullable String correlationId) {
            return createToolSpecs(correlationId);
        }
    }
}
