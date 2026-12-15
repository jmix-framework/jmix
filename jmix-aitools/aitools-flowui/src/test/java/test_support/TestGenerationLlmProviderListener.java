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

import io.jmix.aitools.tool.AiToolStatusUpdate;
import io.jmix.aitoolsflowui.generation.AiChatGenerationLlmProvider;
import io.jmix.aitoolsflowui.model.AiChatMessage;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Records the signals of an {@link AiChatGenerationLlmProvider} as short strings, e.g. {@code reload},
 * {@code running[Searching]}, {@code questionSaved:Hi}, {@code notSent:START_FAILED}, {@code completed:Answer},
 * {@code failed}.
 */
public class TestGenerationLlmProviderListener implements AiChatGenerationLlmProvider.Listener {

    public final List<String> signals = new CopyOnWriteArrayList<>();

    @Override
    public void onReload() {
        signals.add("reload");
    }

    @Override
    public void onRunning(List<AiToolStatusUpdate> statuses) {
        signals.add("running" + texts(statuses));
    }

    @Override
    public void onStatuses(List<AiToolStatusUpdate> statuses) {
        signals.add("statuses" + texts(statuses));
    }

    @Override
    public void onQuestionSaved(AiChatMessage question) {
        signals.add("questionSaved:" + question.getContent());
    }

    @Override
    public void onNotSent(AiChatGenerationLlmProvider.NotSentReason reason) {
        signals.add("notSent:" + reason);
    }

    @Override
    public void onCompleted(AiChatMessage answer) {
        signals.add("completed:" + answer.getContent());
    }

    @Override
    public void onFailed() {
        signals.add("failed");
    }

    @Override
    public void onCancelled() {
        signals.add("cancelled");
    }

    @Override
    public void onConversationNotFound() {
        signals.add("notFound");
    }

    protected List<String> texts(List<AiToolStatusUpdate> statuses) {
        return statuses.stream().map(AiToolStatusUpdate::getMessage).toList();
    }
}
