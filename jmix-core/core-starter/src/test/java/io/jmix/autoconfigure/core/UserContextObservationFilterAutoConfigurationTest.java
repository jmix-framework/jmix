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

package io.jmix.autoconfigure.core;

import io.jmix.autoconfigure.core.cluster.LocalApplicationEventChannelAutoConfiguration;
import io.jmix.core.observation.JmixUserContextObservationFilter;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.cache.autoconfigure.CacheAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

public class UserContextObservationFilterAutoConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(CacheAutoConfiguration.class, CoreAutoConfiguration.class,
                    LocalApplicationEventChannelAutoConfiguration.class))
            .withPropertyValues("spring.cache.type=simple");

    @Test
    public void doesNotRegisterFilterWhenPropertyIsMissing() {
        contextRunner.run(context ->
                assertThat(context).doesNotHaveBean(JmixUserContextObservationFilter.class));
    }

    @Test
    public void doesNotRegisterFilterWhenPropertyIsFalse() {
        contextRunner.withPropertyValues("jmix.core.use-user-info-for-observation=false")
                .run(context ->
                        assertThat(context).doesNotHaveBean(JmixUserContextObservationFilter.class));
    }

    @Test
    public void registersFilterWhenPropertyIsTrue() {
        contextRunner.withPropertyValues("jmix.core.use-user-info-for-observation=true")
                .run(context ->
                        assertThat(context).hasSingleBean(JmixUserContextObservationFilter.class));
    }
}
