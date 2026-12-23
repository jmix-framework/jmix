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

package io.jmix.sessions;

import io.jmix.core.annotation.Internal;
import org.jspecify.annotations.NullMarked;
import org.springframework.session.SessionRepository;

/**
 * Invalidates HTTP sessions by id for callers outside the requests of those sessions, such as an administrator
 * who ends the session of another user.
 * <p>
 * {@code HttpSession#invalidate()} works only within a request of its own session: an {@code HttpSession} taken
 * from another request stays bound to that request and fails once the request has finished.
 */
@Internal
@NullMarked
public class SessionInvalidator {

    protected final SessionRepository<?> sessionRepository;

    public SessionInvalidator(SessionRepository<?> sessionRepository) {
        this.sessionRepository = sessionRepository;
    }

    /**
     * Ends the session the way a logout does. Does nothing if there is no such session.
     *
     * @param sessionId id of the session to invalidate
     */
    public void invalidate(String sessionId) {
        sessionRepository.deleteById(sessionId);
    }
}
