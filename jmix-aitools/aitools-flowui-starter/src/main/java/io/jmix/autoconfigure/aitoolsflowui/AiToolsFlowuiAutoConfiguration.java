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

package io.jmix.autoconfigure.aitoolsflowui;

import io.jmix.aitoolsflowui.AiToolsFlowuiConfiguration;
import io.jmix.aitoolsflowui.icon.AiIconProvider;
import io.jmix.aitoolsflowui.icon.impl.DefaultAiIconProvider;
import io.jmix.aitoolsflowui.service.AiChatLlmProviderFactory;
import io.jmix.aitoolsflowui.service.AiChatService;
import io.jmix.aitoolsflowui.service.AiConversationService;
import io.jmix.aitoolsflowui.service.AiChatMessageService;
import io.jmix.aitoolsflowui.service.AiConversationTitleGenerator;
import io.jmix.aitoolsflowui.service.impl.AiChatEmptyLlmProviderFactory;
import io.jmix.aitoolsflowui.service.impl.AiChatEmptyService;
import io.jmix.aitoolsflowui.service.impl.AiConversationEmptyService;
import io.jmix.aitoolsflowui.service.impl.AiChatMessageEmptyService;
import io.jmix.aitoolsflowui.service.impl.AiConversationTitleEmptyGenerator;
import io.jmix.flowui.FlowuiConfiguration;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

@AutoConfiguration
@Import({AiToolsFlowuiConfiguration.class, FlowuiConfiguration.class})
public class AiToolsFlowuiAutoConfiguration {

    @Bean("aitls_DefaultAiIconProvider")
    @ConditionalOnMissingBean(AiIconProvider.class)
    public AiIconProvider aiIconProvider() {
        return new DefaultAiIconProvider();
    }

    @Bean("aitls_AiChatEmptyService")
    @ConditionalOnMissingBean(AiChatService.class)
    public AiChatService userAiChatService() {
        return new AiChatEmptyService();
    }

    @Bean("aitls_AiChatEmptyLlmProviderFactory")
    @ConditionalOnMissingBean(AiChatLlmProviderFactory.class)
    public AiChatLlmProviderFactory aiChatLlmProviderFactory() {
        return new AiChatEmptyLlmProviderFactory();
    }

    @Bean("aitls_AiConversationEmptyService")
    @ConditionalOnMissingBean(AiConversationService.class)
    public AiConversationService userAiConversationService() {
        return new AiConversationEmptyService();
    }

    @Bean("aitls_AiChatMessageEmptyService")
    @ConditionalOnMissingBean(AiChatMessageService.class)
    public AiChatMessageService userAiMessageService() {
        return new AiChatMessageEmptyService();
    }

    @Bean("aitls_AiConversationTitleEmptyGenerator")
    @ConditionalOnMissingBean(AiConversationTitleGenerator.class)
    public AiConversationTitleGenerator aiConversationTitleGenerator() {
        return new AiConversationTitleEmptyGenerator();
    }
}
