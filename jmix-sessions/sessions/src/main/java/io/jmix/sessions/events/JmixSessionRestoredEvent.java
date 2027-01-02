/*
 * Copyright 2004, 2005, 2006 Acegi Technology Pty Limited
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.jmix.sessions.events;

import io.jmix.sessions.SessionRepositoryWrapper;
import org.springframework.context.ApplicationEvent;
import org.springframework.security.core.session.SessionCreationEvent;
import org.springframework.session.Session;

/**
 * Published by the {@link SessionRepositoryWrapper} when a {@code Session} of a logged-in user is
 * restored from the Spring session repository: the session registry of this JVM did not know it, for example because
 * the user logged in on another cluster member.
 * <p>
 * The request is still loading the session at this moment. A listener that changes the session must do it through
 * {@link #getSession()}: changes made through the {@code HttpSession} of the current request are lost.
 */
public class JmixSessionRestoredEvent<S extends Session> extends ApplicationEvent {

	public JmixSessionRestoredEvent(S session) {
		super(session);
	}

	@SuppressWarnings("unchecked")
	public S getSession() {
		return (S) getSource();
	}
}
