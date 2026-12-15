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

import io.jmix.aitoolsflowuidata.service.llm.ToolCallbackToolSpec;
import io.jmix.aitoolsflowuidata.service.llm.ChatClientToolCallback;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.execution.ToolExecutionException;
import org.springframework.ai.tool.metadata.ToolMetadata;
import test_support.TestToolSpec;

import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatClientToolCallbackTest {

    static final String SCHEMA = "{\"type\":\"object\",\"properties\":{\"q\":{\"type\":\"string\"}}}";

    @Test
    void definition_takenFromTheSpec() {
        ChatClientToolCallback callback = new ChatClientToolCallback(new TestToolSpec("search", SCHEMA));

        assertEquals("search", callback.getToolDefinition().name());
        assertEquals("Test tool search", callback.getToolDefinition().description());
        assertEquals(SCHEMA, callback.getToolDefinition().inputSchema());
    }

    @Test
    void definition_blankSchema_declaresAnEmptyObject() {
        ChatClientToolCallback callback = new ChatClientToolCallback(new TestToolSpec("ping", " "));

        assertEquals(ChatClientToolCallback.NO_PARAMETERS_SCHEMA, callback.getToolDefinition().inputSchema());
    }

    @Test
    void call_passesParsedArguments() {
        TestToolSpec spec = new TestToolSpec("search", SCHEMA);

        assertEquals("ok", new ChatClientToolCallback(spec).call("{\"q\":\"x\"}"));
        assertEquals("x", Objects.requireNonNull(spec.getLastArguments()).get("q").asString());
    }

    @Test
    void call_blankInput_passesEmptyObject() {
        TestToolSpec spec = new TestToolSpec("ping", " ");

        new ChatClientToolCallback(spec).call("");

        assertEquals(0, Objects.requireNonNull(spec.getLastArguments()).size());
    }

    @Test
    void call_withToolContext_sameAsWithout() {
        TestToolSpec spec = new TestToolSpec("search", SCHEMA);

        assertEquals("ok", new ChatClientToolCallback(spec).call("{\"q\":\"y\"}", new ToolContext(Map.of("k", "v"))));
        assertEquals("y", Objects.requireNonNull(spec.getLastArguments()).get("q").asString());
    }

    @Test
    void call_malformedInput_reportedAsToolFailure() {
        // Spring AI hands a ToolExecutionException back to the model, which can retry with valid arguments.
        TestToolSpec spec = new TestToolSpec("search", SCHEMA);

        assertThrows(ToolExecutionException.class, () -> new ChatClientToolCallback(spec).call("{not json"));
    }

    @Test
    void metadata_ofAnyToolSpec_default() {
        assertFalse(new ChatClientToolCallback(new TestToolSpec("search", SCHEMA)).getToolMetadata().returnDirect());
    }

    @Test
    void metadata_ofAnAiToolsTool_keptFromItsCallback() {
        ToolCallback returnDirectTool = new ToolCallback() {
            @Override
            public ToolDefinition getToolDefinition() {
                return DefaultToolDefinition.builder().name("report").description("Reports")
                        .inputSchema(SCHEMA).build();
            }

            @Override
            public ToolMetadata getToolMetadata() {
                return ToolMetadata.builder().returnDirect(true).build();
            }

            @Override
            public String call(String toolInput) {
                return "done";
            }

            @Override
            public String call(String toolInput, @Nullable ToolContext toolContext) {
                return "done";
            }
        };

        ChatClientToolCallback callback = new ChatClientToolCallback(new ToolCallbackToolSpec(returnDirectTool, Map.of()));

        assertTrue(callback.getToolMetadata().returnDirect());
    }
}
