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

package io.jmix.auditflowui.sessions;

import io.jmix.core.annotation.Internal;
import io.jmix.sessions.SessionInvalidator;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Invalidates HTTP sessions through the Sessions add-on in applications that use it.
 * <p>
 * The only class of the module that depends on the add-on, and therefore the only one that must not be loaded
 * when the add-on is absent: its bean is declared by a conditional auto-configuration.
 */
@Internal
public class SessionInvalidationSupport {

    @Autowired
    protected SessionInvalidator sessionInvalidator;

    /**
     * Invalidates the session of any user, not only the one of the current request.
     *
     * @param sessionId id of the session to invalidate
     */
    @NullMarked
    public void invalidateSession(String sessionId) {
        sessionInvalidator.invalidate(sessionId);
    }
}
