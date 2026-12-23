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

package sessions_addon;

import io.jmix.auditflowui.sessions.SessionInvalidationSupport;
import io.jmix.autoconfigure.auditflowui.AuditFlowUiSessionsAutoConfiguration;
import io.jmix.sessions.SessionInvalidator;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.MapSession;
import org.springframework.session.MapSessionRepository;

import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The bean through which the audit views invalidate sessions exists only while the Sessions add-on provides its
 * session invalidator. Without the bean the views invalidate the session of the servlet container.
 */
class AuditFlowUiSessionsAutoConfigurationTest {

    ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AuditFlowUiSessionsAutoConfiguration.class));

    @Test
    void sessionInvalidationSupport_sessionInvalidatorBean_invalidatesSessionThroughIt() {
        contextRunner.withUserConfiguration(SessionsAddonConfiguration.class)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    MapSessionRepository repository = context.getBean(MapSessionRepository.class);
                    MapSession session = repository.createSession();
                    repository.save(session);

                    context.getBean(SessionInvalidationSupport.class).invalidateSession(session.getId());

                    assertThat(repository.findById(session.getId())).isNull();
                });
    }

    @Test
    void sessionInvalidationSupport_noSessionInvalidatorBean_isNotDeclared() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(SessionInvalidationSupport.class);
        });
    }

    @Test
    void sessionInvalidationSupport_addonNotOnClasspath_isNotDeclared() {
        contextRunner.withClassLoader(new FilteredClassLoader(SessionInvalidator.class))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(SessionInvalidationSupport.class);
                });
    }

    @Configuration(proxyBeanMethods = false)
    static class SessionsAddonConfiguration {

        @Bean
        MapSessionRepository sessionRepository() {
            return new MapSessionRepository(new ConcurrentHashMap<>());
        }

        @Bean
        SessionInvalidator sessionInvalidator(MapSessionRepository sessionRepository) {
            return new SessionInvalidator(sessionRepository);
        }
    }
}
