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

import com.vaadin.flow.component.Composite;
import io.jmix.aitoolsflowui.fragment.chat.AiChatPanelFactory;
import io.jmix.aitoolsflowui.fragment.chat.component.timeline.TimelineChatPanel;
import io.jmix.aitoolsflowui.fragment.input.AiChatInputPanel;
import io.jmix.aitoolsflowui.fragment.input.TextAreaChatInputPanel;
import io.jmix.aitoolsflowui.view.chathub.AiChatHubView;
import io.jmix.flowui.component.UiComponentUtils;
import io.jmix.flowui.component.textarea.JmixTextArea;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.navigation.ViewNavigationSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import test_support.AiToolsFlowuiTestConfiguration;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * With no other provider registered, the add-on's own panels draw the chat: the timeline and the text area input.
 */
@UiTest(viewBasePackages = {"io.jmix.aitoolsflowui.view", "test_support.view"})
@SpringBootTest(classes = {AiToolsFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
class DefaultPanelsTest {

    @Autowired
    AiChatPanelFactory chatPanelFactory;
    @Autowired
    ViewNavigationSupport navigationSupport;

    @Test
    void onlyDefaultProvider_panelsAreTimelineAndTextArea() {
        AiChatHubView hub = navigateToHub();

        assertInstanceOf(TimelineChatPanel.class, chatPanelFactory.createChatPanel(hub));
        assertInstanceOf(TextAreaChatInputPanel.class, chatPanelFactory.createInputPanel(hub));
    }

    @Test
    void textAreaPanel_submitHandsTrimmedText_blankIgnored() {
        AiChatHubView hub = navigateToHub();
        AiChatInputPanel panel = chatPanelFactory.createInputPanel(hub);
        hub.getContent().add(panel.asComponent());
        List<String> submitted = new ArrayList<>();
        panel.setSubmitHandler(submitted::add);
        Composite<?> panelComponent = (Composite<?>) panel.asComponent();
        JmixTextArea messageField = (JmixTextArea) UiComponentUtils.getComponent(panelComponent, "messageField");
        JmixButton sendButton = (JmixButton) UiComponentUtils.getComponent(panelComponent, "sendButton");

        messageField.setValue("  Hi  ");
        sendButton.click();
        messageField.setValue("   ");
        sendButton.click();

        assertEquals(List.of("Hi"), submitted);
    }

    @Test
    void textAreaPanel_submitClearsTheField() {
        AiChatHubView hub = navigateToHub();
        AiChatInputPanel panel = chatPanelFactory.createInputPanel(hub);
        hub.getContent().add(panel.asComponent());
        List<String> submitted = new ArrayList<>();
        panel.setSubmitHandler(submitted::add);
        Composite<?> panelComponent = (Composite<?>) panel.asComponent();
        JmixTextArea messageField = (JmixTextArea) UiComponentUtils.getComponent(panelComponent, "messageField");
        JmixButton sendButton = (JmixButton) UiComponentUtils.getComponent(panelComponent, "sendButton");

        messageField.setValue("Hi");
        sendButton.click();

        assertEquals(List.of("Hi"), submitted);
        assertEquals("", messageField.getValue());
    }

    @Test
    void textAreaPanel_handlerRestoringTheText_leavesItInTheField() {
        AiChatHubView hub = navigateToHub();
        AiChatInputPanel panel = chatPanelFactory.createInputPanel(hub);
        hub.getContent().add(panel.asComponent());
        // A host that cannot take the message puts the text back from inside the handler.
        panel.setSubmitHandler(panel::restoreText);
        Composite<?> panelComponent = (Composite<?>) panel.asComponent();
        JmixTextArea messageField = (JmixTextArea) UiComponentUtils.getComponent(panelComponent, "messageField");
        JmixButton sendButton = (JmixButton) UiComponentUtils.getComponent(panelComponent, "sendButton");

        messageField.setValue("Mine");
        sendButton.click();

        assertEquals("Mine", messageField.getValue());
    }

    AiChatHubView navigateToHub() {
        navigationSupport.navigate(AiChatHubView.class);
        return UiTestUtils.getCurrentView();
    }
}
