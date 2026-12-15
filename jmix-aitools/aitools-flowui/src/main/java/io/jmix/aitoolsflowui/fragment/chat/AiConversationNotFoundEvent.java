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

package io.jmix.aitoolsflowui.fragment.chat;

import com.vaadin.flow.component.ComponentEvent;
import io.jmix.core.annotation.Experimental;
import org.jspecify.annotations.NullMarked;

/**
 * Fired by {@link AiChatFragment} when the bound conversation no longer exists or is no longer accessible, as the
 * fragment learns on subscribing to it; the fragment has cleared its chat by then.
 */
@Experimental
@NullMarked
public class AiConversationNotFoundEvent extends ComponentEvent<AiChatFragment> {

    /**
     * Creates the event.
     *
     * @param source the fragment that lost its conversation
     */
    public AiConversationNotFoundEvent(AiChatFragment source) {
        super(source, false);
    }
}
