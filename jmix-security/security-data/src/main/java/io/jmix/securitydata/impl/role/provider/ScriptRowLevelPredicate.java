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

package io.jmix.securitydata.impl.role.provider;

import io.jmix.security.model.RowLevelBiPredicate;
import org.jspecify.annotations.NullMarked;
import org.springframework.context.ApplicationContext;

/**
 * Predicate of a database row-level policy that evaluates its Groovy script.
 * <p>
 * Holds only the script and gets {@link SecurityDataGroovyFeatureSupport} from the application context passed to
 * {@link #test(Object, ApplicationContext)}, so a role with this predicate can be stored in a cache that serializes
 * its values.
 */
@NullMarked
public class ScriptRowLevelPredicate implements RowLevelBiPredicate<Object, ApplicationContext> {

    private static final long serialVersionUID = 6057287462239188474L;

    private final String script;

    public ScriptRowLevelPredicate(String script) {
        this.script = script;
    }

    public String getScript() {
        return script;
    }

    @Override
    public boolean test(Object entity, ApplicationContext applicationContext) {
        return applicationContext.getBean(SecurityDataGroovyFeatureSupport.class)
                .evaluatePredicate(script, entity, applicationContext);
    }
}
