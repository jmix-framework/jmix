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

package session_registry;

import io.jmix.core.security.SecurityContextHelper;
import io.jmix.sessions.SessionRepositoryWrapper;
import io.jmix.sessions.events.JmixSessionDestroyedEvent;
import io.jmix.sessions.events.JmixSessionRestoredEvent;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServlet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.session.MapSession;
import org.springframework.session.MapSessionRepository;
import org.springframework.session.Session;
import org.springframework.session.web.http.HeaderHttpSessionIdResolver;
import org.springframework.session.web.http.SessionRepositoryFilter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.web.context.HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY;

/**
 * Checks how a session that is in the store but unknown to the {@link SessionRegistryImpl} of this JVM, such as
 * a session that logged in on another cluster member, gets into the registry.
 */
class SessionRegistrationTest {

    GenericApplicationContext context;
    Map<String, Session> sessionMap = new ConcurrentHashMap<>();
    SessionRegistryImpl sessionRegistry = new SessionRegistryImpl();
    SessionRepositoryWrapper<MapSession> repository;
    List<String> restoredSessionIds = new CopyOnWriteArrayList<>();

    @BeforeEach
    void setUp() {
        context = new GenericApplicationContext();
        context.refresh();
        context.addApplicationListener(sessionRegistry);
        context.addApplicationListener((JmixSessionRestoredEvent<?> event) ->
                restoredSessionIds.add(event.getSession().getId()));
        repository = createRepository(new MapSessionRepository(sessionMap));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        context.close();
    }

    @Test
    void request_sessionFromAnotherMember_registersSessionOnce() {
        String id = storeSession("alice");

        assertThat(sendRequest(id).getName()).isEqualTo("alice");
        sendRequest(id);

        assertThat(sessionRegistry.getAllSessions("alice", false))
                .extracting(SessionInformation::getSessionId)
                .containsExactly(id);
        assertThat(restoredSessionIds).containsExactly(id);
    }

    @Test
    void findById_anotherUserIsCurrent_registersSessionOfItsOwnUser() {
        String id = storeSession("alice");
        SecurityContextHelper.setAuthentication(createAuthentication("admin"));

        repository.findById(id);

        assertThat(sessionRegistry.getAllPrincipals()).containsExactly("alice");
    }

    @Test
    void findById_sessionWithoutLogin_doesNotRegisterSession() {
        String id = storeSession(null);
        SecurityContextHelper.setAuthentication(createAuthentication("client"));

        repository.findById(id);

        assertThat(sessionRegistry.getAllPrincipals()).isEmpty();
        assertThat(restoredSessionIds).isEmpty();
    }

    @Test
    void findById_sessionEndsAfterItIsLoaded_doesNotLeaveItInRegistry() {
        String id = storeSession("alice");
        repository = createRepository(new MapSessionRepository(sessionMap) {
            @Override
            public MapSession findById(String id) {
                MapSession session = super.findById(id);
                sessionMap.remove(id);
                return session;
            }
        });

        repository.findById(id);

        assertThat(sessionRegistry.getAllPrincipals()).isEmpty();
        assertThat(restoredSessionIds).isEmpty();
    }

    @Test
    void findById_storeFailsDuringRegistration_nextRequestRestoresSession() {
        String id = storeSession("alice");
        AtomicInteger loads = new AtomicInteger();
        repository = createRepository(new MapSessionRepository(sessionMap) {
            @Override
            public MapSession findById(String id) {
                if (loads.incrementAndGet() == 2) {
                    throw new IllegalStateException("Store failure");
                }
                return super.findById(id);
            }
        });

        assertThatThrownBy(() -> repository.findById(id)).hasMessage("Store failure");
        repository.findById(id);

        assertThat(restoredSessionIds).containsExactly(id);
    }

    @Test
    void findById_concurrentRequestIsRegisteringSession_restoresSessionOnce() {
        String id = storeSession("alice");
        List<CompletableFuture<?>> concurrentRequests = new ArrayList<>();
        sessionRegistry = new SessionRegistryImpl() {
            @Override
            public void registerNewSession(String sessionId, Object principal) {
                if (concurrentRequests.isEmpty()) {
                    CompletableFuture<?> request = new CompletableFuture<>();
                    concurrentRequests.add(request);
                    request.completeAsync(() -> {
                        repository.findById(sessionId);
                        return null;
                    }, task -> new Thread(task).start());
                    // The other request must wait for this registration
                    assertThat(request).failsWithin(300, MILLISECONDS)
                            .withThrowableOfType(TimeoutException.class);
                }
                super.registerNewSession(sessionId, principal);
            }
        };
        repository = createRepository(new MapSessionRepository(sessionMap));

        repository.findById(id);

        assertThat(concurrentRequests.get(0)).succeedsWithin(10, SECONDS);
        assertThat(restoredSessionIds).containsExactly(id);
    }

    @Test
    void save_afterChangeSessionId_removesOriginalIdFromRegistry() {
        String originalId = storeSession("alice");
        SessionRepositoryWrapper<MapSession>.SessionWrapper session = repository.findById(originalId);

        String newId = session.changeSessionId();
        repository.save(session);
        repository.findById(newId);

        assertThat(sessionRegistry.getAllSessions("alice", true))
                .extracting(SessionInformation::getSessionId)
                .containsExactly(newId);
    }

    @Test
    void deleteById_sessionFromAnotherMember_doesNotRestoreSession() {
        String id = storeSession("alice");

        repository.deleteById(id);

        assertThat(sessionMap).isEmpty();
        assertThat(restoredSessionIds).isEmpty();
    }

    @Test
    void deleteById_sessionIsLoadedDuringDeletion_doesNotRestoreSession() {
        String id = storeSession("alice");
        // A concurrent request loads the session after the registry has forgotten it and before the store deletes it
        context.addApplicationListener((JmixSessionDestroyedEvent<?> event) -> repository.findById(id));

        repository.deleteById(id);

        assertThat(sessionRegistry.getAllPrincipals()).isEmpty();
        assertThat(restoredSessionIds).isEmpty();
    }

    @Test
    void deleteById_anotherDeletionFails_doesNotRestoreSession() {
        String id = storeSession("alice");
        AtomicInteger deletions = new AtomicInteger();
        context.addApplicationListener((JmixSessionDestroyedEvent<?> event) -> {
            if (deletions.incrementAndGet() == 2) {
                throw new IllegalStateException("Listener failure");
            }
            // The other deletion fails while this one is still running, and then a request loads the session
            assertThatThrownBy(() -> repository.deleteById(id)).hasMessage("Listener failure");
            repository.findById(id);
        });

        repository.deleteById(id);

        assertThat(sessionRegistry.getAllPrincipals()).isEmpty();
        assertThat(restoredSessionIds).isEmpty();
    }

    private SessionRepositoryWrapper<MapSession> createRepository(MapSessionRepository storeRepository) {
        return new SessionRepositoryWrapper<>(sessionRegistry, context, storeRepository);
    }

    private String storeSession(String username) {
        MapSession session = new MapSession();
        if (username != null) {
            session.setAttribute(SPRING_SECURITY_CONTEXT_KEY,
                    new SecurityContextImpl(createAuthentication(username)));
        }
        sessionMap.put(session.getId(), session);
        return session.getId();
    }

    private Authentication createAuthentication(String username) {
        return UsernamePasswordAuthenticationToken.authenticated(username, null, List.of());
    }

    /**
     * Sends a request with the given session in a thread of its own, as a servlet container does.
     *
     * @return authentication of the request
     */
    private Authentication sendRequest(String sessionId) {
        SessionRepositoryFilter<?> sessionRepositoryFilter = new SessionRepositoryFilter<>(repository);
        sessionRepositoryFilter.setHttpSessionIdResolver(HeaderHttpSessionIdResolver.xAuthToken());

        return CompletableFuture.supplyAsync(() -> {
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.addHeader("X-Auth-Token", sessionId);
            List<Authentication> authentications = new ArrayList<>();
            MockFilterChain filterChain = new MockFilterChain(
                    new HttpServlet() {
                        @Override
                        public void service(ServletRequest req, ServletResponse res) {
                            authentications.add(SecurityContextHelper.getAuthentication());
                        }
                    },
                    sessionRepositoryFilter,
                    new SecurityContextHolderFilter(new HttpSessionSecurityContextRepository()));
            try {
                filterChain.doFilter(request, new MockHttpServletResponse());
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
            return authentications.get(0);
        }, task -> new Thread(task).start()).join();
    }
}
