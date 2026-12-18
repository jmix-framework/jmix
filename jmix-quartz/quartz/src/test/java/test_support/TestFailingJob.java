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

import org.quartz.Job;
import org.quartz.JobExecutionContext;

/**
 * A job that cannot be instantiated: on an attempt to fire it, Quartz puts all its triggers into the error state.
 */
public class TestFailingJob implements Job {

    public TestFailingJob() {
        throw new IllegalStateException("Simulated job instantiation failure");
    }

    @Override
    public void execute(JobExecutionContext context) {
        //Never reached.
    }
}
