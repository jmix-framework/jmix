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

import io.jmix.aitoolsflowui.generation.AiChatGeneration;
import io.jmix.aitoolsflowui.generation.AiChatGenerationListener;
import io.jmix.aitoolsflowui.generation.AiChatGenerationLlmProvider;
import io.jmix.aitoolsflowui.generation.AiChatGenerationManager;
import io.jmix.aitoolsflowui.generation.AiChatGenerationSubscription;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationEvent;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Stands for the event transport of a mocked {@link AiChatGenerationManager}: records the listeners passed to
 * {@code subscribe}, hands them events and returns subscriptions carrying a preset snapshot.
 */
public class TestGenerationSubscriptions {

    protected final List<AiChatGenerationListener> listeners = new CopyOnWriteArrayList<>();
    protected final AtomicInteger subscribeCount = new AtomicInteger();
    protected final AtomicInteger removeCount = new AtomicInteger();
    @Nullable
    protected volatile AiChatGeneration snapshot;

    public static TestGenerationSubscriptions install(AiChatGenerationManager manager) {
        TestGenerationSubscriptions subscriptions = new TestGenerationSubscriptions();
        when(manager.subscribe(any(), any(), any())).thenAnswer(invocation -> {
            AiChatGenerationListener listener = invocation.getArgument(2);
            subscriptions.subscribeCount.incrementAndGet();
            subscriptions.listeners.add(listener);
            return new AiChatGenerationSubscription(() -> {
                subscriptions.listeners.remove(listener);
                subscriptions.removeCount.incrementAndGet();
            }, subscriptions.snapshot);
        });
        when(manager.createLlmProvider(any(), any())).thenAnswer(invocation ->
                new AiChatGenerationLlmProvider(invocation.getArgument(0), invocation.getArgument(1), manager) {
                });
        return subscriptions;
    }


    public void setSnapshot(@Nullable AiChatGeneration snapshot) {
        this.snapshot = snapshot;
    }

    public void deliver(AiChatGenerationEvent event) {
        listeners.forEach(listener -> listener.onEvent(event));
    }

    public int getActiveCount() {
        return listeners.size();
    }

    public int getSubscribeCount() {
        return subscribeCount.get();
    }

    public int getRemoveCount() {
        return removeCount.get();
    }
}
