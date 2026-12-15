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
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationEvent;
import io.jmix.aitoolsflowui.generation.event.AiChatGenerationStartedEvent;
import io.jmix.aitoolsflowui.model.AiConversation;
import io.jmix.flowui.sys.event.UiEventsManager;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.navigation.ViewNavigationSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import test_support.AiToolsFlowuiTestConfiguration;
import test_support.TestAiConversationService;
import test_support.TestAuthentication;
import test_support.view.ChatEmbedTestView;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

@UiTest(viewBasePackages = {"io.jmix.aitoolsflowui.view", "test_support.view"})
@SpringBootTest(classes = {AiToolsFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
class AiChatGenerationSubscriptionOrderTest {

    @MockitoSpyBean AiChatGenerationManager manager;
    @Autowired ViewNavigationSupport navigationSupport;
    @Autowired TestAiConversationService conversationService;

    @AfterEach
    void tearDown() {
        conversationService.clear();
    }

    @Test
    void subscribe_registersTheListenerBeforeReadingTheSnapshot() {
        // An event published between the two would otherwise be lost.
        AiConversation conversation = conversationService.addConversation("Chat", "alice");
        navigationSupport.navigate(ChatEmbedTestView.class);
        ChatEmbedTestView view = UiTestUtils.getCurrentView();
        Div owner = new Div();
        view.getContent().add(owner);
        List<AiChatGenerationEvent> received = new CopyOnWriteArrayList<>();
        AiChatGenerationStartedEvent started = new AiChatGenerationStartedEvent(this, conversation.getId(),
                UUID.randomUUID());
        doAnswer(invocation -> {
            UI ui = UI.getCurrent();
            ui.getSession().getAttribute(UiEventsManager.class).publish(List.of(ui), started);
            return invocation.callRealMethod();
        }).when(manager).getGeneration(any());

        TestAuthentication.callAs("alice", () -> manager.subscribe(conversation, owner, received::add));

        assertEquals(List.of(started), received);
    }
}
