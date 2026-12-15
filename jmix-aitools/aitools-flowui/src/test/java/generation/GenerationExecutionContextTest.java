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

package generation;

import io.jmix.aitoolsflowui.generation.GenerationExecutionContext;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GenerationExecutionContextTest {

    @Test
    void current_duringRun_isTheRunningContext() {
        GenerationExecutionContext context = GenerationExecutionContext.capture();
        AtomicReference<GenerationExecutionContext> seen = new AtomicReference<>();

        context.run(() -> seen.set(GenerationExecutionContext.current()));

        assertSame(context, seen.get());
    }

    @Test
    void current_afterRun_cleared() {
        GenerationExecutionContext.capture().run(() -> {
        });

        assertNull(GenerationExecutionContext.current());
    }

    @Test
    void current_afterFailedRun_cleared() {
        // A context left on a pooled thread would let the next response's tools run as this response's user.
        assertThrows(IllegalStateException.class, () -> GenerationExecutionContext.capture().run(() -> {
            throw new IllegalStateException("task failed");
        }));

        assertNull(GenerationExecutionContext.current());
    }
}
