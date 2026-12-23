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

package io.jmix.autoconfigure.auditflowui;

import io.jmix.auditflowui.sessions.SessionInvalidationSupport;
import io.jmix.sessions.SessionInvalidator;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;

/**
 * Declares the bean through which the audit views invalidate HTTP sessions kept by the Sessions add-on.
 * <p>
 * The add-on is an optional dependency of Audit, so the bean exists only in applications where the add-on
 * provides its session invalidator.
 * <p>
 * {@code afterName} keeps this starter free of a dependency on the Sessions starter while still letting the
 * add-on's beans be defined before {@link ConditionalOnBean} is evaluated.
 */
@AutoConfiguration(afterName = "io.jmix.autoconfigure.sessions.SessionsAutoConfiguration")
@ConditionalOnClass(SessionInvalidator.class)
public class AuditFlowUiSessionsAutoConfiguration {

    @Bean("audit_SessionInvalidationSupport")
    @ConditionalOnBean(SessionInvalidator.class)
    public SessionInvalidationSupport sessionInvalidationSupport() {
        return new SessionInvalidationSupport();
    }
}
