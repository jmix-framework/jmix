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
import io.jmix.aitoolsflowui.generation.GenerationExecutionContext;
import io.jmix.core.annotation.Internal;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.metadata.ToolMetadata;
import tools.jackson.databind.JsonNode;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Offers an AI Tools tool to any {@link LlmProvider}. The tool gets the context it reports its statuses with, and
 * runs as the user who started the response even when the provider calls it on a thread of its own.
 */
@Internal
@NullMarked
public class ToolCallbackToolSpec implements LlmProvider.ToolSpec {

    protected final ToolCallback callback;
    protected final ToolContext toolContext;
    @Nullable
    protected final GenerationExecutionContext executionContext;
    protected final Thread generationThread;

    /**
     * Creates the spec on the thread that runs the response, whose execution context it keeps.
     *
     * @param callback    the tool
     * @param toolContext the context passed to every call of the tool
     */
    public ToolCallbackToolSpec(ToolCallback callback, Map<String, Object> toolContext) {
        this.callback = callback;
        this.toolContext = new ToolContext(Map.copyOf(toolContext));
        this.executionContext = GenerationExecutionContext.current();
        this.generationThread = Thread.currentThread();
    }

    @Override
    public String getName() {
        return callback.getToolDefinition().name();
    }

    @Override
    public String getDescription() {
        return callback.getToolDefinition().description();
    }

    @Override
    public String getParametersSchema() {
        return callback.getToolDefinition().inputSchema();
    }

    /**
     * Returns the metadata of the tool, which a {@link LlmProvider.ToolSpec} cannot carry, so that a provider
     * offering the tool to Spring AI keeps it, e.g. the {@code returnDirect} flag.
     *
     * @return the tool's metadata
     */
    public ToolMetadata getToolMetadata() {
        return callback.getToolMetadata();
    }

    @Override
    public String execute(JsonNode arguments) {
        String input = arguments.toString();
        GenerationExecutionContext context = executionContext;

        if (context == null || Thread.currentThread() == generationThread) {
            return callback.call(input, toolContext);
        }

        // run() clears the thread afterwards, so it is used only on a thread that is not the generation's.
        AtomicReference<@Nullable String> result = new AtomicReference<>();
        context.run(() -> result.set(callback.call(input, toolContext)));

        return Objects.requireNonNull(result.get());
    }
}
