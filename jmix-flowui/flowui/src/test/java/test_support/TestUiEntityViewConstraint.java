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

package test_support;

import io.jmix.core.constraint.AccessConstraint;
import io.jmix.flowui.accesscontext.UiEntityContext;
import org.jspecify.annotations.NullMarked;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Test constraint that denies viewing of explicitly registered entities in the UI.
 * <p>
 * Does nothing until an entity is registered via {@link #denyView(String)}, so it is safe
 * to keep in a shared test context. Tests must call {@link #clear()} after use.
 */
@NullMarked
public class TestUiEntityViewConstraint implements AccessConstraint<UiEntityContext> {

    protected final Set<String> deniedViewEntities = ConcurrentHashMap.newKeySet();

    /**
     * Denies viewing of the given entity.
     *
     * @param entityName Jmix entity name
     */
    public void denyView(String entityName) {
        deniedViewEntities.add(entityName);
    }

    /**
     * Removes all registered denials.
     */
    public void clear() {
        deniedViewEntities.clear();
    }

    @Override
    public Class<UiEntityContext> getContextType() {
        return UiEntityContext.class;
    }

    @Override
    public void applyTo(UiEntityContext context) {
        if (deniedViewEntities.contains(context.getEntityClass().getName())) {
            context.setViewDenied();
        }
    }
}
