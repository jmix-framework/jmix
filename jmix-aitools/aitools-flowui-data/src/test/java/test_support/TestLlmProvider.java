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

import com.vaadin.flow.component.ai.common.AiAttachment;
import com.vaadin.flow.component.ai.common.ChatMessage;
import com.vaadin.flow.component.ai.provider.LlmProvider;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

public class TestLlmProvider implements LlmProvider {

    protected volatile Function<LlmRequest, Flux<String>> answer = request -> Flux.just("Answer");
    @Nullable
    protected volatile List<ChatMessage> history;
    @Nullable
    protected volatile LlmRequest lastRequest;

    public TestLlmProvider answering(Function<LlmRequest, Flux<String>> answer) {
        this.answer = answer;
        return this;
    }

    @Nullable
    public List<ChatMessage> getHistory() {
        return history;
    }

    @Nullable
    public LlmRequest getLastRequest() {
        return lastRequest;
    }

    @Override
    public Flux<String> stream(LlmRequest request) {
        lastRequest = request;
        return answer.apply(request);
    }

    @Override
    public void setHistory(List<ChatMessage> history, Map<String, List<AiAttachment>> attachmentsByMessageId) {
        this.history = history;
    }
}
