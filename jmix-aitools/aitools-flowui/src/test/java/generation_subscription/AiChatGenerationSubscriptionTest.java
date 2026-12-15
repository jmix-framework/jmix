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

package generation_subscription;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import io.jmix.aitoolsflowui.generation.AiChatGenerationManager;
import io.jmix.aitoolsflowui.generation.AiChatGenerationSubscription;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationCompletedEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationStartedEvent;
import io.jmix.aitoolsflowui.model.AiChatMessage;
import io.jmix.aitoolsflowui.model.AiConversation;
import io.jmix.core.security.AccessDeniedException;
import io.jmix.flowui.sys.event.UiEventsManager;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.navigation.ViewNavigationSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEvent;
import test_support.AiToolsFlowuiTestConfiguration;
import test_support.TestAiChatMessageService;
import test_support.TestAiChatService;
import test_support.TestAiConversationService;
import test_support.TestAuthentication;
import test_support.TestLlmProvider;
import test_support.TestUiUserEventCollector;
import test_support.view.ChatEmbedTestView;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@UiTest(viewBasePackages = {"io.jmix.aitoolsflowui.view", "test_support.view"})
@SpringBootTest(classes = {AiToolsFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
class AiChatGenerationSubscriptionTest {

    @Autowired AiChatGenerationManager manager;
    @Autowired ViewNavigationSupport navigationSupport;
    @Autowired TestAiChatService chatService;
    @Autowired TestAiConversationService conversationService;
    @Autowired TestAiChatMessageService messageService;
    @Autowired TestUiUserEventCollector events;

    final CountDownLatch release = new CountDownLatch(1);
    final List<AiChatGenerationEvent> received = new CopyOnWriteArrayList<>();

    ChatEmbedTestView view;
    Div owner;

    @BeforeEach
    void setUp() {
        events.clear();
        navigationSupport.navigate(ChatEmbedTestView.class);
        view = UiTestUtils.getCurrentView();
        owner = new Div();
        view.getContent().add(owner);
    }

    @AfterEach
    void tearDown() {
        release.countDown();
        events.awaitAllFinished();
        chatService.reset();
        conversationService.clear();
        messageService.clear();
        events.clear();
    }

    @Test
    void subscribe_deliversEventsOfTheConversation() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        subscribeAs("alice", conversation);
        AiChatGenerationStartedEvent started = new AiChatGenerationStartedEvent(this, conversation.getId(),
                UUID.randomUUID());
        AiChatGenerationCompletedEvent completed = new AiChatGenerationCompletedEvent(this, conversation.getId(),
                started.getGenerationId(), answer());

        publish(started);
        publish(completed);

        assertEquals(List.of(started, completed), received);
    }

    @Test
    void subscribe_otherConversation_notDelivered() {
        AiConversation shown = conversationService.addConversation("Shown", "alice");
        subscribeAs("alice", shown);

        publish(new AiChatGenerationStartedEvent(this, UUID.randomUUID(), UUID.randomUUID()));
        publish(new ApplicationEvent(this) {
        });

        assertTrue(received.isEmpty());
    }

    @Test
    void remove_stopsDelivery() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        subscribeAs("alice", conversation).remove();

        publish(new AiChatGenerationStartedEvent(this, conversation.getId(), UUID.randomUUID()));

        assertTrue(received.isEmpty());
    }

    @Test
    void subscribe_ownerDetached_nothingDelivered() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        subscribeAs("alice", conversation);
        view.getContent().remove(owner);

        publish(new AiChatGenerationStartedEvent(this, conversation.getId(), UUID.randomUUID()));

        assertTrue(received.isEmpty());
    }

    @Test
    void subscribe_ownerNotAttached_illegalState() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        Div notAttached = new Div();

        assertThrows(IllegalStateException.class, () -> TestAuthentication.callAs("alice",
                () -> manager.subscribe(conversation, notAttached, received::add)));
        publish(new AiChatGenerationStartedEvent(this, conversation.getId(), UUID.randomUUID()));

        assertTrue(received.isEmpty());
    }

    @Test
    void subscribe_inaccessibleConversation_deniedAndRegistersNothing() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");

        assertThrows(AccessDeniedException.class, () -> subscribeAs("bob", conversation));
        publish(new AiChatGenerationStartedEvent(this, conversation.getId(), UUID.randomUUID()));

        assertTrue(received.isEmpty());
    }

    @Test
    void subscribe_responseRunning_subscriptionCarriesItsSnapshot() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        chatService.setResponder(spec -> awaitRelease());
        TestAuthentication.runAs("alice", () -> manager.start(conversation, "Hi", new TestLlmProvider()));
        AiChatGenerationStartedEvent started =
                (AiChatGenerationStartedEvent) events.await(AiChatGenerationStartedEvent.class).getEvent();

        AiChatGenerationSubscription subscription = subscribeAs("alice", conversation);

        assertEquals(started.getGenerationId(), subscription.getGeneration().orElseThrow().getGenerationId());
    }

    @Test
    void subscribe_nothingRunning_noSnapshot() {
        AiConversation conversation = conversationService.addConversation("Chat", "alice");

        assertTrue(subscribeAs("alice", conversation).getGeneration().isEmpty());
    }

    AiChatGenerationSubscription subscribeAs(String username, AiConversation conversation) {
        return TestAuthentication.callAs(username, () -> manager.subscribe(conversation, owner, received::add));
    }

    AiChatMessage answer() {
        AiChatMessage message = new AiChatMessage();
        message.setId(UUID.randomUUID());
        message.setContent("Hello!");
        return message;
    }

    void publish(ApplicationEvent event) {
        UI ui = UI.getCurrent();
        ui.getSession().getAttribute(UiEventsManager.class).publish(List.of(ui), event);
    }

    String awaitRelease() {
        try {
            release.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return "late answer";
    }
}
