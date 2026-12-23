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
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;

/**
 * Keeps the one {@link SessionRepositoryWrapper} of the application, so that the session repository filter and the
 * beans that end sessions outside of their requests work with the same wrapper: only that wrapper knows the
 * non-persistent attributes of the sessions and which of them have been deleted.
 * <p>
 * The wrapper is not a bean itself: it is a {@link SessionRepository}, and a second bean of that type would compete
 * with the session store.
 *
 * @param <S> type of the sessions of the session store
 */
@Internal
@NullMarked
public class SessionRepositoryWrapperHolder<S extends Session> {

    protected final SessionRepositoryWrapper<S> repositoryWrapper;

    public SessionRepositoryWrapperHolder(SessionRepositoryWrapper<S> repositoryWrapper) {
        this.repositoryWrapper = repositoryWrapper;
    }

    public SessionRepositoryWrapper<S> getRepositoryWrapper() {
        return repositoryWrapper;
    }
}
