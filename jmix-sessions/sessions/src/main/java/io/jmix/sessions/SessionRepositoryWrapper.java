/*
 * Copyright 2020 Haulmont.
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

import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;
import io.jmix.core.annotation.Internal;
import io.jmix.sessions.events.JmixSessionCreatedEvent;
import io.jmix.sessions.events.JmixSessionDestroyedEvent;
import io.jmix.sessions.events.JmixSessionRestoredEvent;
import io.jmix.sessions.validators.SessionAttributePersistenceValidator;
import io.jmix.sessions.validators.VaadinSessionAttributesValidator;
import jakarta.servlet.http.HttpSessionBindingEvent;
import jakarta.servlet.http.HttpSessionBindingListener;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.ApplicationListener;
import org.springframework.core.Ordered;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.session.events.SessionDestroyedEvent;

import java.lang.ref.Reference;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

@Internal
public class SessionRepositoryWrapper<S extends Session>
        implements FindByIndexNameSessionRepository<SessionRepositoryWrapper<S>.SessionWrapper>,
        ApplicationListener<SessionDestroyedEvent>, Ordered {

    private List<SessionAttributePersistenceValidator> attributePersistenceValidators = new ArrayList<>();

    protected Map<String, Map<String, Object>> nonPersistentSessionAttributesMap = new ConcurrentHashMap<>();

    // Tells whether a session has been deleted by deleteById(): one flag for all the copies of the session that are
    // in use. A request holds its own copy of the session from loading to saving it, and the copy of a deleted
    // session must not bring the session back. The values are weak, so a flag lives as long as some copy has it.
    protected LoadingCache<String, DeletedFlag> deletedFlags = CacheBuilder.newBuilder()
            .weakValues()
            .build(CacheLoader.from(() -> new DeletedFlag()));

    protected SessionRepository<S> delegate;

    protected SessionRegistry sessionRegistry;

    protected ApplicationEventPublisher applicationEventPublisher;

    public List<SessionAttributePersistenceValidator> getAttributePersistenceValidators() {
        return attributePersistenceValidators;
    }

    public void addAttributePersistenceValidators(SessionAttributePersistenceValidator... validators) {
        attributePersistenceValidators.addAll(Arrays.asList(validators));
    }

    public void setAttributePersistenceValidators(List<SessionAttributePersistenceValidator> attributePersistenceValidators) {
        this.attributePersistenceValidators = attributePersistenceValidators;
    }

    public SessionRepositoryWrapper(SessionRegistry sessionRegistry, ApplicationEventPublisher applicationEventPublisher, SessionRepository<S> delegate) {
        this.delegate = delegate;
        this.sessionRegistry = sessionRegistry;
        this.applicationEventPublisher = applicationEventPublisher;
    }

    @Override
    public SessionWrapper createSession() {
        SessionWrapper sessionWrapper = new SessionWrapper(delegate.createSession());
        applicationEventPublisher.publishEvent(new JmixSessionCreatedEvent<>(sessionWrapper));
        return sessionWrapper;
    }

    @Override
    public void save(SessionWrapper session) {
        DeletedFlag deleted = session.deleted;
        String id = session.getId();
        // A copy that got a new id is saved under it, and it is the new id that can be deleted from now on. The flag
        // of the new id is taken before the write: the copy keeps it, so a deletion right after the write sets it.
        DeletedFlag newIdDeleted = session.originalId.equals(id) ? deleted : deletedFlags.getUnchecked(id);

        // The check and the write are one step for deleteById(), which takes the same lock to set the flag
        deleted.lock.lock();
        try {
            if (deleted.deleted) {
                // The session was invalidated while the request that saves it was running. A store may re-create
                // a saved session (the default one does), and an invalidated session must not become usable again.
                return;
            }

            // Must go before the delegate's save: a store may report the removal of the original id as a deleted
            // session (Hazelcast does), and the Vaadin session that lives on under the new id must not be unbound
            // then.
            saveNonPersistenceAttributes(session);
            delegate.save(session.getSession());
            if (!session.originalId.equals(id)) {
                // The default store does not report the removal of the original id
                sessionRegistry.removeSessionInformation(session.originalId);
            }
        } finally {
            deleted.lock.unlock();
        }

        session.deleted = newIdDeleted;
        session.originalId = id;
    }

    private void restoreNonPersistentAttributes(SessionWrapper session) {
        Map<String, Object> nonPersistentAttributes = nonPersistentSessionAttributesMap.get(session.getId());
        if (nonPersistentAttributes != null) {
            for (Map.Entry<String, Object> entry : nonPersistentAttributes.entrySet()) {
                session.setAttribute(entry.getKey(), entry.getValue());
            }
            session.nonPersistentAttributesStored = true;
        }
    }

    private void saveNonPersistenceAttributes(SessionWrapper session) {
        Map<String, Object> nonPersistentAttributes = session.getNonPersistentAttributes();
        String id = session.getId();
        if (!session.originalId.equals(id)) {
            // The id has been changed, e.g. by session fixation protection of Spring Security. The Vaadin session
            // lives on under the new id, so the entry of the original id is dropped without unbinding it.
            nonPersistentSessionAttributesMap.remove(session.originalId);
            if (!nonPersistentAttributes.isEmpty()) {
                nonPersistentSessionAttributesMap.put(id, nonPersistentAttributes);
                session.nonPersistentAttributesStored = true;
            }
        } else if (session.nonPersistentAttributesStored) {
            // The session may have ended while this request was running (expired, invalidated or got a new id in
            // a concurrent request). Its entry has been dropped then and must not come back: nothing would drop it
            // again, or the Vaadin session that lives on under a new id would be unbound when this id expires.
            nonPersistentSessionAttributesMap.replace(id, nonPersistentAttributes);
        } else if (!nonPersistentAttributes.isEmpty()) {
            nonPersistentSessionAttributesMap.put(id, nonPersistentAttributes);
            session.nonPersistentAttributesStored = true;
        }
    }

    @Override
    public SessionWrapper findById(String id) {
        SessionWrapper session = loadSession(id);
        if (session != null) {
            registerRestoredSession(session);
        }
        return session;
    }

    @Nullable
    private SessionWrapper loadSession(String id) {
        // Taken before the session is loaded: a copy that is loaded while the session is being deleted gets the flag
        // that the deletion sets
        DeletedFlag deleted = deletedFlags.getUnchecked(id);
        S session = delegate.findById(id);
        if (session == null) {
            return null;
        }
        SessionWrapper sessionWrapper = new SessionWrapper(session, deleted);
        restoreNonPersistentAttributes(sessionWrapper);
        return sessionWrapper;
    }

    /**
     * Registers a session of a logged-in user that the session registry of this JVM does not know: the user logged in
     * on another cluster member, or the store kept the session over a restart.
     * <p>
     * The user is taken from the session itself. The current authentication may belong to somebody else, e.g. to
     * an OAuth2 client that refreshes a token, or may be not loaded yet, because it is loaded from this session.
     */
    private void registerRestoredSession(SessionWrapper session) {
        String id = session.getId();
        if (sessionRegistry.getSessionInformation(id) != null) {
            return;
        }
        Object principal = getPrincipal(session);
        if (principal == null) {
            return;
        }

        // Only one of the concurrent requests registers the session, and none does while deleteById() is ending it
        DeletedFlag deleted = session.deleted;
        deleted.lock.lock();
        try {
            if (deleted.runningDeletions > 0 || sessionRegistry.getSessionInformation(id) != null) {
                return;
            }
            sessionRegistry.registerNewSession(id, principal);
            boolean alive = false;
            try {
                alive = delegate.findById(id) != null;
            } finally {
                if (!alive) {
                    // The session ended after it had been loaded. The registry was told about that before
                    // the registration and will not be told again.
                    sessionRegistry.removeSessionInformation(id);
                }
            }
            if (!alive) {
                return;
            }
        } finally {
            deleted.lock.unlock();
        }
        applicationEventPublisher.publishEvent(new JmixSessionRestoredEvent<>(session));
    }

    @Nullable
    private Object getPrincipal(SessionWrapper session) {
        Object securityContext = session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        if (securityContext instanceof SecurityContext context && context.getAuthentication() != null) {
            return context.getAuthentication().getPrincipal();
        }
        return null;
    }

    @Override
    public void deleteById(String id) {
        DeletedFlag deleted = deletedFlags.getUnchecked(id);
        try {
            // Must go before the event, on which the registry forgets the session: a request that loads the session
            // until the store deletes it must not register it again
            deleted.deletionStarted();

            SessionWrapper session = loadSession(id);
            if (session != null) {
                applicationEventPublisher.publishEvent(new JmixSessionDestroyedEvent<>(session));
            }

            // Must go before the deletion, so that no request can save the session after it. The lock waits for
            // a save that has checked the flag already, so its write cannot come after the deletion.
            deleted.lock.lock();
            try {
                deleted.deleted = true;
            } finally {
                deleted.lock.unlock();
            }
            try {
                // Must go before the delegate's deletion: a store may report it from its own thread (Hazelcast
                // does), and the Vaadin session must be unbound in this request, where Vaadin can keep it alive for
                // a new HTTP session on login.
                destroyNonPersistentAttributes(id);
            } finally {
                // The session is deleted even if unbinding fails, so that an invalidated session does not stay
                // usable
                if (session != null) {
                    delegate.deleteById(id);
                }
            }
        } finally {
            // The session is either gone from the store or, if a listener has failed, still alive
            deleted.deletionFinished();

            // deletedFlags holds the flags weakly. Without this fence the flag could be garbage collected before
            // delegate.deleteById() returns, while the store still has the session: a request that loaded the
            // session then would get a new, unset flag and could save the session back.
            Reference.reachabilityFence(deleted);
        }
    }

    /**
     * Reacts to a session that the delegate repository reports as expired or deleted, so that its non-persistent
     * attributes do not outlive it.
     *
     * @param event the event of the ended session
     */
    @Override
    public void onApplicationEvent(SessionDestroyedEvent event) {
        destroyNonPersistentAttributes(event.getSessionId());
    }

    /**
     * Puts this listener before the others, so that an exception in another listener of the same event does not
     * leave the ended session's Vaadin session behind.
     *
     * @return the highest precedence
     */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    /**
     * Drops the non-persistent attributes of an ended session and unbinds its Vaadin session, as a servlet container
     * does when it destroys an HTTP session. Repeated calls for the same session do nothing, so the Vaadin session
     * is unbound only once whichever way the session ends first.
     *
     * @param sessionId id of the ended session
     */
    protected void destroyNonPersistentAttributes(String sessionId) {
        Map<String, Object> nonPersistentAttributes = nonPersistentSessionAttributesMap.remove(sessionId);
        if (nonPersistentAttributes == null) {
            return;
        }
        // Workaround for Vaadin and sessions compatibility: Spring Session does not notify attributes on unbinding.
        Object vaadinSession = nonPersistentAttributes.get(VaadinSessionAttributesValidator.VAADIN_SESSION_KEY);
        if (vaadinSession instanceof HttpSessionBindingListener listener) {
            listener.valueUnbound(null);
        }
    }

    @Override
    public Map<String, SessionWrapper> findByIndexNameAndIndexValue(String indexName, String indexValue) {
        if (delegate instanceof FindByIndexNameSessionRepository) {
            return wrapMap(((FindByIndexNameSessionRepository<S>) delegate).findByIndexNameAndIndexValue(indexName, indexValue));
        }
        return Collections.emptyMap();
    }

    private Map<String, SessionWrapper> wrapMap(Map<String, S> map) {
        return map.entrySet().stream()
                .map(e -> new AbstractMap.SimpleEntry<>(e.getKey(), new SessionWrapper(e.getValue())))
                .collect(Collectors.toMap(AbstractMap.SimpleEntry::getKey, AbstractMap.SimpleEntry::getValue));
    }

    /**
     * Whether the session with a given id has been deleted, shared by all the copies of the session that are in use.
     * Its lock makes the check of the flag and the write of the session in {@code save()} one step for
     * {@code deleteById()}, which sets the flag under the same lock. The registration of a restored session goes under
     * this lock too.
     */
    protected static final class DeletedFlag {

        private final ReentrantLock lock = new ReentrantLock();

        // Guarded by the lock
        private boolean deleted;

        // The number of deleteById() calls that are running for the session. Guarded by the lock.
        private int runningDeletions;

        private void deletionStarted() {
            lock.lock();
            try {
                runningDeletions++;
            } finally {
                lock.unlock();
            }
        }

        private void deletionFinished() {
            lock.lock();
            try {
                runningDeletions--;
            } finally {
                lock.unlock();
            }
        }
    }

    public final class SessionWrapper implements Session {
        private final S session;
        private final Map<String, Object> nonPersistentAttributes = new HashMap<>();
        private String originalId;
        private boolean nonPersistentAttributesStored;
        private DeletedFlag deleted;

        public SessionWrapper(S session) {
            this(session, deletedFlags.getUnchecked(session.getId()));
        }

        private SessionWrapper(S session, DeletedFlag deleted) {
            this.session = session;
            this.originalId = session.getId();
            this.deleted = deleted;
        }

        public Map<String, Object> getNonPersistentAttributes() {
            return nonPersistentAttributes;
        }

        private boolean isNotPersistent(String attributeName, Object attributeValue) {
            for (SessionAttributePersistenceValidator validator : attributePersistenceValidators) {
                if (!validator.isPersistent(attributeName, attributeValue)) {
                    return true;
                }
            }
            return false;
        }

        public S getSession() {
            return session;
        }

        @Override
        public String getId() {
            return session.getId();
        }

        @Override
        public String changeSessionId() {
            return session.changeSessionId();
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> T getAttribute(String attributeName) {
            return (T) nonPersistentAttributes.getOrDefault(attributeName, session.getAttribute(attributeName));
        }

        @Override
        public Set<String> getAttributeNames() {
            Set<String> sessionAttributes = new HashSet<>(session.getAttributeNames());
            sessionAttributes.addAll(nonPersistentAttributes.keySet());
            return sessionAttributes;
        }

        @Override
        public void setAttribute(String attributeName, Object attributeValue) {
            if (isNotPersistent(attributeName, attributeValue)) {
                nonPersistentAttributes.put(attributeName, attributeValue);
            } else {
                session.setAttribute(attributeName, attributeValue);
            }
        }

        @Override
        public void removeAttribute(String attributeName) {
            nonPersistentAttributes.remove(attributeName);
            session.removeAttribute(attributeName);
        }

        @Override
        public Instant getCreationTime() {
            return session.getCreationTime();
        }

        @Override
        public void setLastAccessedTime(Instant lastAccessedTime) {
            session.setLastAccessedTime(lastAccessedTime);
        }

        @Override
        public Instant getLastAccessedTime() {
            return session.getLastAccessedTime();
        }

        @Override
        public void setMaxInactiveInterval(Duration interval) {
            session.setMaxInactiveInterval(interval);
        }

        @Override
        public Duration getMaxInactiveInterval() {
            return session.getMaxInactiveInterval();
        }

        @Override
        public boolean isExpired() {
            return session.isExpired();
        }
    }
}
