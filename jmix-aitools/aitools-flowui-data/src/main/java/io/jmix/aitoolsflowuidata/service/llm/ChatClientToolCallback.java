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

import com.vaadin.flow.component.ai.provider.LLMProvider;
import io.jmix.core.annotation.Internal;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.execution.ToolExecutionException;
import org.springframework.ai.tool.metadata.ToolMetadata;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Offers a tool of an {@link LLMProvider.LLMRequest} to the Spring AI model of {@link ChatClientLlmProvider}.
 */
@Internal
@NullMarked
public class ChatClientToolCallback implements ToolCallback {

    /**
     * Schema declared for a tool without parameters: some model APIs reject a tool with no schema.
     */
    public static final String NO_PARAMETERS_SCHEMA = "{\"type\":\"object\",\"properties\":{}}";

    protected static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    protected final LLMProvider.ToolSpec tool;
    protected final ToolDefinition definition;

    public ChatClientToolCallback(LLMProvider.ToolSpec tool) {
        this.tool = tool;

        String schema = tool.getParametersSchema();

        this.definition = DefaultToolDefinition.builder()
                .name(tool.getName())
                .description(tool.getDescription())
                .inputSchema(schema == null || schema.isBlank() ? NO_PARAMETERS_SCHEMA : schema)
                .build();
    }

    @Override
    public ToolDefinition getToolDefinition() {
        return definition;
    }

    @Override
    public ToolMetadata getToolMetadata() {
        // A tool spec carries no metadata; an AI Tools tool keeps its own, e.g. returnDirect.
        return tool instanceof ToolCallbackToolSpec toolCallbackSpec
                ? toolCallbackSpec.getToolMetadata()
                : ToolCallback.super.getToolMetadata();
    }

    @Override
    public String call(String toolInput) {
        JsonNode arguments;
        try {
            arguments = parse(toolInput);
        } catch (JacksonException e) {
            // Spring AI reports a tool failure back to the model, which can retry with valid arguments.
            throw new ToolExecutionException(definition, e);
        }
        return tool.execute(arguments);
    }

    @Override
    public String call(String toolInput, @Nullable ToolContext toolContext) {
        // The tool spec carries its own context; the client's one is not for it.
        return call(toolInput);
    }

    protected JsonNode parse(String toolInput) {
        return toolInput.isBlank() ? JSON_MAPPER.createObjectNode() : JSON_MAPPER.readTree(toolInput);
    }
}
