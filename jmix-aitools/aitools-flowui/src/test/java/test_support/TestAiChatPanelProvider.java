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

import io.jmix.aitoolsflowui.fragment.chat.AiChatPanel;
import io.jmix.aitoolsflowui.fragment.chat.AiChatPanelProvider;
import io.jmix.aitoolsflowui.fragment.input.AiChatInputPanel;
import io.jmix.core.JmixOrder;
import io.jmix.flowui.fragment.FragmentOwner;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.Objects;

/**
 * A provider ordered before the add-on's own one: draws the chat with {@link TestAiChatPanel} and the hub input with
 * {@link TestAiChatInputPanel}, and remembers the last panels it created. Register it with {@link Config}.
 */
public class TestAiChatPanelProvider implements AiChatPanelProvider {

    @Nullable
    public static TestAiChatPanel lastChatPanel;
    @Nullable
    public static TestAiChatInputPanel lastInputPanel;

    public static TestAiChatPanel lastChatPanel() {
        return Objects.requireNonNull(lastChatPanel, "No chat panel created");
    }

    public static void reset() {
        lastChatPanel = null;
        lastInputPanel = null;
    }

    @Override
    public AiChatPanel createChatPanel(FragmentOwner owner) {
        lastChatPanel = new TestAiChatPanel();
        return lastChatPanel;
    }

    @Override
    public AiChatInputPanel createInputPanel(FragmentOwner owner) {
        lastInputPanel = new TestAiChatInputPanel();
        return lastInputPanel;
    }

    @Override
    public int getOrder() {
        return JmixOrder.HIGHEST_PRECEDENCE;
    }

    /**
     * Registers the provider in a test context.
     */
    @TestConfiguration
    public static class Config {

        @Bean
        TestAiChatPanelProvider testAiChatPanelProvider() {
            return new TestAiChatPanelProvider();
        }
    }
}
