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

package io.jmix.core.impl;

import io.jmix.core.entity.EntityGroovyMethods;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Logs an error at startup if Groovy has not registered {@link EntityGroovyMethods}, so that Groovy code cannot
 * read the entity properties that an {@link io.jmix.core.EntityPropertyResolver} resolves.
 */
@Component("core_EntityGroovyMethodsChecker")
public class EntityGroovyMethodsChecker {

    private static final Logger log = LoggerFactory.getLogger(EntityGroovyMethodsChecker.class);

    @EventListener(ContextRefreshedEvent.class)
    public void checkRegistered() {
        if (!EntityGroovyMethods.isRegistered()) {
            log.error("Groovy has not registered the extension methods of entities ({}), so Groovy code cannot read "
                    + "entity properties resolved by an EntityPropertyResolver. Groovy loads extension modules "
                    + "through the class loader that loaded Groovy: load jmix-core with the same class loader.",
                    EntityGroovyMethods.class.getName());
        }
    }
}
