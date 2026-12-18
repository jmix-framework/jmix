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

import org.quartz.DisallowConcurrentExecution;
import org.quartz.Job;
import org.quartz.JobExecutionContext;

import java.util.concurrent.CountDownLatch;

/**
 * A job that disallows concurrent execution. It either cannot be instantiated or runs until it is released,
 * depending on its static state.
 */
@DisallowConcurrentExecution
public class TestNonConcurrentJob implements Job {

    public static volatile boolean failing;
    public static volatile CountDownLatch started = new CountDownLatch(1);
    public static volatile CountDownLatch released = new CountDownLatch(1);

    public TestNonConcurrentJob() {
        if (failing) {
            throw new IllegalStateException("Simulated job instantiation failure");
        }
    }

    public static void reset() {
        failing = false;
        started = new CountDownLatch(1);
        released = new CountDownLatch(1);
    }

    @Override
    public void execute(JobExecutionContext context) {
        started.countDown();
        try {
            released.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
