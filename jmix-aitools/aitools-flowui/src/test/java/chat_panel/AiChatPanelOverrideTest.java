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

package chat_panel;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.function.SerializableSupplier;
import io.jmix.aitoolsflowui.fragment.chat.AiChatMessageLoader;
import io.jmix.aitoolsflowui.fragment.chat.AiChatFragment;
import io.jmix.aitoolsflowui.fragment.input.AiChatInputFragment;
import io.jmix.aitoolsflowui.generation.AiChatGenerationManager;
import io.jmix.aitoolsflowui.model.AiChatMessage;
import io.jmix.aitoolsflowui.model.AiChatMessageType;
import io.jmix.aitoolsflowui.model.AiConversation;
import io.jmix.aitoolsflowui.service.AiConversationAutoTitleService;
import io.jmix.aitoolsflowui.view.chat.AiChatView;
import io.jmix.aitoolsflowui.view.chathub.AiChatHubView;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.component.UiComponentUtils;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.navigation.RouteSupport;
import io.jmix.flowui.view.navigation.ViewNavigationSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import test_support.AiToolsFlowuiTestConfiguration;
import test_support.TestAiChatInputPanel;
import test_support.TestAiChatMessageService;
import test_support.TestAiChatPanel;
import test_support.TestAiChatPanelProvider;
import test_support.TestAiConversationService;
import test_support.TestGenerationSubscriptions;

import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A provider ordered before the add-on's own one draws the chat and the hub input with its panels, while the chat
 * fragment keeps the title row and configures the panel.
 */
@UiTest(viewBasePackages = {"io.jmix.aitoolsflowui.view", "test_support.view"})
@SpringBootTest(classes = {AiToolsFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class,
        TestAiChatPanelProvider.Config.class})
class AiChatPanelOverrideTest {

    @Autowired
    ViewNavigationSupport navigationSupport;
    @Autowired
    RouteSupport routeSupport;
    @Autowired
    TestAiConversationService conversationService;
    @Autowired
    TestAiChatMessageService messageService;

    @MockitoBean
    AiChatGenerationManager generationManager;
    @MockitoBean
    AiConversationAutoTitleService autoTitleService;
    // Deep stubs keep notifications a test does not look at from failing on a null builder.
    @MockitoBean(answers = Answers.RETURNS_DEEP_STUBS)
    Notifications notifications;

    @BeforeEach
    void setUp() {
        TestGenerationSubscriptions.install(generationManager);
    }

    @AfterEach
    void tearDown() {
        conversationService.clear();
        messageService.clear();
        TestAiChatPanelProvider.reset();
    }

    @Test
    void aiChatView_higherPriorityProvider_drawsWithItsPanel() {
        AiConversation conversation = conversationService.addConversation("Revenue by region");
        AiChatMessage message = messageService.createMessage(conversation, AiChatMessageType.USER, "Hi");

        AiChatView view = navigate(conversation);

        TestAiChatPanel panel = assertInstanceOf(TestAiChatPanel.class, panelOf(chatFragment(view)));
        AiConversation shown = Objects.requireNonNull(panel.conversation);
        assertEquals(conversation.getId(), shown.getId());
        assertEquals(List.of(message.getId()), Objects.requireNonNull(panel.messageLoader)
                .load(new AiChatMessageLoader.Context(shown)).stream()
                .map(AiChatMessage::getId)
                .toList());
    }

    @Test
    void titleRow_isDrawnByTheFragment_withAnyPanel() {
        AiConversation conversation = conversationService.addConversation("Revenue by region");

        AiChatFragment fragment = chatFragment(navigate(conversation));

        assertInstanceOf(TestAiChatPanel.class, panelOf(fragment));
        H3 title = assertInstanceOf(H3.class, UiComponentUtils.getComponent(fragment, "conversationTitle"));
        assertEquals("Revenue by region", title.getText());
        assertTrue(UiComponentUtils.getComponent(fragment, "renameConversationBtn").isVisible());
    }

    @Test
    void avatar_reachesPanelWithTheCapability() {
        AiConversation conversation = conversationService.addConversation("Chat");
        AiChatFragment fragment = chatFragment(navigate(conversation));
        SerializableSupplier<Component> avatarSupplier = Span::new;

        fragment.setAiAvatarIconSupplier(avatarSupplier);

        assertSame(avatarSupplier, TestAiChatPanelProvider.lastChatPanel().avatarIconSupplier);
    }

    @Test
    void hub_higherPriorityProvider_showsItsInput_andStartsAConversation() {
        navigationSupport.navigate(AiChatHubView.class);
        AiChatHubView hub = UiTestUtils.getCurrentView();
        AiChatInputFragment input = UiTestUtils.getComponent(hub, "hubFragment.chatInput");
        TestAiChatInputPanel inputPanel = assertInstanceOf(TestAiChatInputPanel.class,
                UiComponentUtils.getComponent(input, "inputPanelContainer").getChildren().findFirst().orElseThrow());

        inputPanel.submit("Revenue by region");

        assertInstanceOf(AiChatView.class, UiTestUtils.getCurrentView());
        // The view hands the initial prompt to the chat, which sends it through its panel.
        assertEquals(List.of("Revenue by region"), TestAiChatPanelProvider.lastChatPanel().sentTexts);
    }

    AiChatView navigate(AiConversation conversation) {
        navigationSupport.navigate(AiChatView.class,
                routeSupport.createRouteParameters(AiChatView.ROUTE_PARAM_ID, conversation.getId()));
        return UiTestUtils.getCurrentView();
    }

    AiChatFragment chatFragment(AiChatView view) {
        return UiTestUtils.getComponent(view, "chatFragment");
    }

    Component panelOf(AiChatFragment fragment) {
        return UiComponentUtils.getComponent(fragment, "chatPanelContainer")
                .getChildren().findFirst().orElseThrow();
    }
}
