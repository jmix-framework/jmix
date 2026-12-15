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

import io.jmix.aitools.tool.AiToolStatusPublisher;
import io.jmix.aitoolsflowui.generation.GenerationExecutionContext;
import io.jmix.aitoolsflowuidata.service.llm.ToolCallbackToolSpec;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class ToolCallbackToolSpecTest {

    final RecordingCallback callback = new RecordingCallback();

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void describesTheCallback() {
        ToolCallbackToolSpec spec = new ToolCallbackToolSpec(callback, Map.of());

        assertEquals("search", spec.getName());
        assertEquals("Searches", spec.getDescription());
        assertEquals("{\"type\":\"object\"}", spec.getParametersSchema());
    }

    @Test
    void execute_passesArgumentsAsJsonWithItsToolContext() {
        ToolCallbackToolSpec spec = new ToolCallbackToolSpec(callback,
                Map.of(AiToolStatusPublisher.CORRELATION_ID, "gen-1"));

        assertEquals("done", spec.execute(JsonMapper.builder().build().readTree("{\"q\":\"x\"}")));
        assertEquals("{\"q\":\"x\"}", callback.input.get());
        assertEquals("gen-1", Objects.requireNonNull(callback.context.get()).getContext()
                .get(AiToolStatusPublisher.CORRELATION_ID));
    }

    @Test
    void execute_onAnotherThread_runsInTheGenerationContext() throws Exception {
        Authentication alice = new TestingAuthenticationToken("alice", null);
        SecurityContextHolder.getContext().setAuthentication(alice);
        AtomicReference<ToolCallbackToolSpec> spec = new AtomicReference<>();
        GenerationExecutionContext.capture().run(() -> spec.set(new ToolCallbackToolSpec(callback, Map.of())));
        SecurityContextHolder.clearContext();

        CompletableFuture.runAsync(() -> spec.get().execute(JsonMapper.builder().build().createObjectNode())).get();

        assertSame(alice, callback.authentication.get());
    }

    @Test
    void execute_onTheGenerationThread_leavesItsContextInPlace() {
        Authentication alice = new TestingAuthenticationToken("alice", null);
        SecurityContextHolder.getContext().setAuthentication(alice);
        AtomicReference<Authentication> afterCall = new AtomicReference<>();

        GenerationExecutionContext.capture().run(() -> {
            new ToolCallbackToolSpec(callback, Map.of()).execute(JsonMapper.builder().build().createObjectNode());
            afterCall.set(SecurityContextHolder.getContext().getAuthentication());
        });

        assertSame(alice, afterCall.get());
    }

    @Test
    void execute_outsideAGeneration_runsDirectly() throws Exception {
        ToolCallbackToolSpec spec = new ToolCallbackToolSpec(callback, Map.of());

        CompletableFuture.runAsync(() -> spec.execute(JsonMapper.builder().build().createObjectNode())).get();

        assertNull(callback.authentication.get());
    }

    static class RecordingCallback implements ToolCallback {

        final AtomicReference<@Nullable String> input = new AtomicReference<>();
        final AtomicReference<@Nullable ToolContext> context = new AtomicReference<>();
        final AtomicReference<@Nullable Authentication> authentication = new AtomicReference<>();

        @Override
        public ToolDefinition getToolDefinition() {
            return DefaultToolDefinition.builder().name("search").description("Searches")
                    .inputSchema("{\"type\":\"object\"}").build();
        }

        @Override
        public String call(String toolInput) {
            throw new AssertionError("Expected a call with the tool context");
        }

        @Override
        public String call(String toolInput, @Nullable ToolContext toolContext) {
            input.set(toolInput);
            context.set(toolContext);
            authentication.set(SecurityContextHolder.getContext().getAuthentication());
            return "done";
        }
    }
}
