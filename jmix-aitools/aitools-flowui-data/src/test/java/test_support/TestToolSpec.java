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

package test_support;

import com.vaadin.flow.component.ai.provider.LlmProvider;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

public class TestToolSpec implements LlmProvider.ToolSpec {

    protected final String name;
    protected final String schema;
    @Nullable
    protected volatile JsonNode lastArguments;

    public TestToolSpec(String name, String schema) {
        this.name = name;
        this.schema = schema;
    }

    @Nullable
    public JsonNode getLastArguments() {
        return lastArguments;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getDescription() {
        return "Test tool " + name;
    }

    @Override
    public String getParametersSchema() {
        return schema;
    }

    @Override
    public String execute(JsonNode arguments) {
        lastArguments = arguments;
        return "ok";
    }
}
