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

package io.jmix.aitools.dataload.repair.impl;

import io.jmix.aitools.ChatClientFactory;
import io.jmix.aitools.dataload.execution.GeneratedJpqlParameter;
import io.jmix.aitools.dataload.execution.GeneratedJpqlResult;
import io.jmix.aitools.dataload.prompt.JpqlRepairerPromptProvider;
import io.jmix.aitools.dataload.repair.JpqlRepairRequest;
import io.jmix.aitools.dataload.repair.JpqlRepairSchemaComposer;
import io.jmix.aitools.dataload.repair.JpqlRepairer;
import io.jmix.aitools.dataload.validation.JpqlValidationIssue;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Default {@link JpqlRepairer} that re-prompts the LLM with the previous query, its validation
 * issues, on a later attempt the original query with its issues and, for issues about entity and
 * attribute names, the schema composed by {@link JpqlRepairSchemaComposer}, then parses the corrected
 * JPQL from the model's JSON reply.
 */
public class DefaultJpqlRepairer implements JpqlRepairer, InitializingBean {

    private static final Logger log = LoggerFactory.getLogger(DefaultJpqlRepairer.class);

    @Autowired
    protected JpqlRepairerPromptProvider jpqlRepairerPromptProvider;
    @Autowired
    protected ChatClientFactory chatClientFactory;
    @Autowired
    protected JpqlRepairSchemaComposer jpqlRepairSchemaComposer;

    protected ObjectMapper objectMapper;

    /**
     * Initializes the JSON object mapper after the bean is created.
     */
    @Override
    public void afterPropertiesSet() {
        objectMapper = createObjectMapper();
    }

    @NullMarked
    @Override
    @Nullable
    public GeneratedJpqlResult repair(JpqlRepairRequest request) {
        return executePrompt(request);
    }

    protected String formatValidationIssues(java.util.List<JpqlValidationIssue> issues) {
        StringBuilder builder = new StringBuilder();
        for (JpqlValidationIssue issue : issues) {
            if (!builder.isEmpty()) {
                builder.append('\n');
            }
            builder.append("- ")
                    .append(issue.getCode())
                    .append(": ")
                    .append(issue.getMessage());
        }
        return builder.toString();
    }

    /**
     * Formats the schema section of the prompt. The section is left out entirely when there is no schema.
     *
     * @param schema schema composed for the request, or {@code null} if the issues do not need one
     * @return schema section, or an empty string
     */
    protected String formatSchema(@Nullable String schema) {
        return schema == null ? "" : "Schema:\n" + schema;
    }

    /**
     * Formats the section with the query as it was before the first repair attempt and its validation issues, so
     * that a later attempt still sees what an earlier one changed. The section is left out when the current draft is
     * the original query, as on the first attempt.
     *
     * @param request repair request
     * @return original query section, or an empty string
     */
    protected String formatOriginalQuery(JpqlRepairRequest request) {
        GeneratedJpqlResult original = request.getOriginalGeneratedJpqlResult();
        if (Objects.equals(original.getJpql(), request.getGeneratedJpqlResult().getJpql())) {
            return "";
        }
        return "Original query, before the first repair attempt:\n" + toJson(original)
                + "\n\nIts validation errors:\n"
                + formatValidationIssues(request.getOriginalValidationResult().getIssues()) + "\n\n";
    }

    protected String formatRepairGuidance(java.util.List<JpqlValidationIssue> issues) {
        Set<String> guidance = new LinkedHashSet<>();
        guidance.add("Keep the same JSON contract as the previous result.");

        for (JpqlValidationIssue issue : issues) {
            String guidanceStr = issue.getGuidance();
            if (guidanceStr != null) {
                guidance.add(guidanceStr);
            }
        }

        StringBuilder builder = new StringBuilder();
        for (String line : guidance) {
            if (!builder.isEmpty()) {
                builder.append('\n');
            }
            builder.append("- ").append(line);
        }
        return builder.toString();
    }

    /**
     * Re-prompts the model with the previous query and its validation issues and parses the corrected
     * query from the reply.
     * <p>
     * Returns {@code null} when the reply yields no query draft (empty, or no parseable JSON object). The
     * caller then keeps the original validation issues instead of failing with a technical error, and the
     * raw reply is logged.
     *
     * @param request repair request with the previous query and its validation issues
     * @return repaired query draft, or {@code null} if the reply could not be parsed
     */
    @Nullable
    protected GeneratedJpqlResult executePrompt(JpqlRepairRequest request) {
        String repairPrompt = readPromptTemplate();
        String userPrompt = repairPrompt.formatted(
                request.getAttempt(),
                request.getExecutionRequest().getUserText(),
                toJson(request.getGeneratedJpqlResult()),
                formatValidationIssues(request.getValidationResult().getIssues()),
                formatRepairGuidance(request.getValidationResult().getIssues()),
                formatSchema(jpqlRepairSchemaComposer.compose(request)),
                formatOriginalQuery(request));

        String content = chatClientFactory.createChatClient(builder ->
                        builder.defaultAdvisors(SimpleLoggerAdvisor.builder().build()))
                .prompt(userPrompt)
                .call()
                .content();

        if (content == null || content.isBlank()) {
            log.warn("JPQL repair failed: the model returned an empty response");
            return null;
        }

        int jsonStart = content.indexOf('{');
        if (jsonStart < 0) {
            log.warn("JPQL repair failed: the model response contains no JSON object. Response: {}", content);
            return null;
        }

        GeneratedJpqlPayload payload;
        try {
            payload = objectMapper.readValue(content.substring(jsonStart), GeneratedJpqlPayload.class);
        } catch (JacksonException e) {
            log.warn("JPQL repair failed: cannot parse the model response as JSON. Response: {}", content, e);
            return null;
        }

        return mapToGeneratedJpqlResult(payload);
    }

    protected String readPromptTemplate() {
        try {
            return jpqlRepairerPromptProvider.getResource().getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read prompt resource", e);
        }
    }

    protected GeneratedJpqlResult mapToGeneratedJpqlResult(GeneratedJpqlPayload payload) {
        List<GeneratedJpqlParameter> parameters = payload.getParameters() == null
                ? Collections.emptyList()
                : payload.getParameters().stream()
                  .map(this::toGeneratedJpqlParameter)
                  .filter(Objects::nonNull)
                  .toList();

        return new GeneratedJpqlResult(
                Objects.requireNonNullElse(payload.getJpql(), ""),
                parameters,
                Objects.requireNonNullElse(payload.getExplanation(), ""),
                payload.getWarnings() == null ? Collections.emptyList() : payload.getWarnings(),
                payload.getMaxResults(),
                payload.getFirstResult()
        );
    }

    /**
     * Maps a parameter payload to a {@link GeneratedJpqlParameter}, or returns {@code null} to skip
     * it when the model provided no parameter name (such a parameter cannot be bound).
     *
     * @param payload raw parameter payload from the model
     * @return mapped parameter, or {@code null} if it has no usable name
     */
    @Nullable
    protected GeneratedJpqlParameter toGeneratedJpqlParameter(GeneratedJpqlParameterPayload payload) {
        String name = payload.getName();
        if (name == null || name.isBlank()) {
            return null;
        }
        return new GeneratedJpqlParameter(name, Objects.requireNonNullElse(payload.getType(), ""), payload.getValue());
    }

    protected ObjectMapper createObjectMapper() {
        return JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .build();
    }

    protected String toJson(Object object) {
        try {
            return objectMapper.writeValueAsString(object);
        } catch (JacksonException e) {
            throw new IllegalStateException("Cannot serialize object to JSON", e);
        }
    }
}
