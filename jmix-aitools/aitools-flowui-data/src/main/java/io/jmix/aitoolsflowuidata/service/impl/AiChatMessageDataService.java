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

package io.jmix.aitoolsflowuidata.service.impl;

import com.google.common.collect.Lists;
import io.jmix.aitoolsflowui.model.AiConversation;
import io.jmix.aitoolsflowui.model.AiChatMessage;
import io.jmix.aitoolsflowui.model.AiChatMessageType;
import io.jmix.aitoolsflowui.service.AiChatMessageService;
import io.jmix.aitoolsflowuidata.converter.AiChatMessageConverter;
import io.jmix.aitoolsflowuidata.entity.AiChatMessageEntity;
import io.jmix.aitoolsflowuidata.entity.AiConversationEntity;
import io.jmix.core.FetchPlan;
import io.jmix.core.Sort;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.common.util.Preconditions;
import io.jmix.core.querycondition.LogicalCondition;
import io.jmix.core.querycondition.PropertyCondition;
import io.jmix.core.security.AccessDeniedException;
import io.jmix.core.usersubstitution.CurrentUserSubstitution;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Default {@link AiChatMessageService} backed by persisted {@link AiChatMessageEntity} entities,
 * mapped to and from the {@link AiChatMessage} model.
 */
public class AiChatMessageDataService implements AiChatMessageService {

    protected static final int LATEST_MESSAGES_CHUNK_SIZE = 500;

    @Autowired
    protected UnconstrainedDataManager dataManager;
    @Autowired
    protected AiChatMessageConverter messageConverter;
    @Autowired
    protected CurrentUserSubstitution currentUserSubstitution;

    @Override
    public AiChatMessage createMessage(AiConversation conversation, AiChatMessageType type, String message) {
        Preconditions.checkNotNullArgument(conversation);
        Preconditions.checkNotNullArgument(type);
        Preconditions.checkNotEmptyString(message);

        AiConversationEntity aiConversation = loadAiConversation(conversation.getId());
        if (aiConversation == null) {
            throw new IllegalArgumentException("Conversation not found: " + conversation.getId());
        }
        checkOwner(aiConversation);

        AiChatMessageEntity chatMessage = dataManager.create(AiChatMessageEntity.class);
        chatMessage.setConversation(aiConversation);
        chatMessage.setType(messageConverter.convertToEntityType(type));
        chatMessage.setContent(message);

        return messageConverter.convertToModel(dataManager.save(chatMessage), conversation);
    }

    @Nullable
    @Override
    public AiChatMessage loadLatestMessage(AiConversation conversation, @Nullable AiChatMessageType type) {
        Preconditions.checkNotNullArgument(conversation);

        LogicalCondition condition = LogicalCondition.and(
                PropertyCondition.equal("conversation.id", conversation.getId()),
                PropertyCondition.equal("conversation.username", currentUsername()));
        if (type != null) {
            condition.add(PropertyCondition.equal("type", messageConverter.convertToEntityType(type)));
        }

        AiChatMessageEntity chatMessage = dataManager.load(AiChatMessageEntity.class)
                .condition(condition)
                .sort(Sort.by(Sort.Order.desc("createdDate"), Sort.Order.desc("id")))
                .fetchPlan(FetchPlan.BASE)
                .maxResults(1)
                .optional()
                .orElse(null);

        return chatMessage != null ? messageConverter.convertToModel(chatMessage, conversation) : null;
    }

    @Override
    public Collection<AiChatMessage> loadMessages(AiConversation conversation) {
        Preconditions.checkNotNullArgument(conversation);
        List<AiChatMessageEntity> messages = dataManager.load(AiChatMessageEntity.class)
                .condition(LogicalCondition.and(
                        PropertyCondition.equal("conversation.id", conversation.getId()),
                        PropertyCondition.equal("conversation.username", currentUsername())))
                .sort(Sort.by(Sort.Order.asc("createdDate"), Sort.Order.asc("id")))
                .fetchPlan(FetchPlan.BASE)
                .list();
        return messageConverter.convertToModel(messages, conversation);
    }

    @Override
    public void deleteMessage(AiChatMessage message) {
        Preconditions.checkNotNullArgument(message);

        if (message.getId() == null) {
            // Without the id condition the query would match any message of the user.
            return;
        }

        dataManager.load(AiChatMessageEntity.class)
                .condition(LogicalCondition.and(
                        PropertyCondition.equal("id", message.getId()),
                        PropertyCondition.equal("conversation.username", currentUsername())))
                .fetchPlan(FetchPlan.BASE)
                .optional()
                .ifPresent(entity -> dataManager.remove(entity));
    }

    @Override
    public Map<AiConversation, AiChatMessage> loadLatestMessages(Collection<AiConversation> conversations,
                                                                 @Nullable AiChatMessageType type) {
        Preconditions.checkNotNullArgument(conversations);
        Map<UUID, AiConversation> conversationsById = new HashMap<>();
        for (AiConversation conversation : conversations) {
            conversationsById.put(conversation.getId(), conversation);
        }

        // The type filter also goes into the correlated subquery: restricted to a type, "latest" means the
        // latest message of that type, not the latest message overall when it happens to match.
        String query = "select m from aitls_AiChatMessageEntity m "
                + "where m.conversation.id in :conversationIds "
                + "and m.conversation.username = :username "
                + (type != null ? "and m.type = :type " : "")
                + "and m.createdDate = (select max(m2.createdDate) from aitls_AiChatMessageEntity m2 "
                + "where m2.conversation.id = m.conversation.id"
                + (type != null ? " and m2.type = :type" : "") + ")";

        Map<UUID, AiChatMessageEntity> latestEntities = new HashMap<>();
        // Chunked so the IN list stays within what every supported database accepts.
        for (List<UUID> chunk : Lists.partition(new ArrayList<>(conversationsById.keySet()),
                LATEST_MESSAGES_CHUNK_SIZE)) {
            Map<String, Object> parameters = new HashMap<>();
            parameters.put("conversationIds", chunk);
            parameters.put("username", currentUsername());
            if (type != null) {
                parameters.put("type", messageConverter.convertToEntityType(type));
            }
            List<AiChatMessageEntity> candidates = dataManager.load(AiChatMessageEntity.class)
                    .query(query)
                    .parameters(parameters)
                    .fetchPlan(FetchPlan.BASE)
                    .list();
            for (AiChatMessageEntity candidate : candidates) {
                // Same-instant ties resolve like loadLatestMessage: the greater id wins.
                latestEntities.merge(candidate.getConversation().getId(), candidate,
                        (first, second) -> first.getId().compareTo(second.getId()) >= 0 ? first : second);
            }
        }

        Map<AiConversation, AiChatMessage> result = new HashMap<>();
        latestEntities.forEach((conversationId, entity) -> {
            AiConversation conversation = conversationsById.get(conversationId);
            result.put(conversation, messageConverter.convertToModel(entity, conversation));
        });
        return result;
    }

    protected void checkOwner(AiConversationEntity conversation) {
        if (!Objects.equals(conversation.getUsername(), currentUsername())) {
            throw new AccessDeniedException("entity", "aitls_AiConversationEntity");
        }
    }

    protected String currentUsername() {
        return currentUserSubstitution.getEffectiveUser().getUsername();
    }

    @Nullable
    protected AiConversationEntity loadAiConversation(@Nullable UUID conversationId) {
        if (conversationId == null) {
            return null;
        }
        return dataManager.load(AiConversationEntity.class)
                .id(conversationId)
                .fetchPlan(FetchPlan.BASE)
                .optional()
                .orElse(null);
    }
}
