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

import io.jmix.aitools.tool.JmixAiTool;
import org.springframework.ai.tool.annotation.Tool;

/**
 * An AI tool for tests, so that the tool registry of the test context is not empty.
 */
public class TestAiTool implements JmixAiTool {

    @Tool(name = "test_echo", description = "Returns the given text")
    public String echo(String text) {
        return text;
    }
}
