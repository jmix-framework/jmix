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

package entity_groovy_properties

import io.jmix.core.EntityEntry
import io.jmix.core.EntityEntryExtraState
import io.jmix.core.EntityPropertyResolver
import io.jmix.core.entity.EntityGroovyMethods
import io.jmix.core.entity.EntitySystemAccess
import org.jspecify.annotations.Nullable
import spock.lang.Specification
import test_support.app.entity.generated_id.GFoo

class EntityGroovyPropertiesTest extends Specification {

    def "a property the entity class does not declare is read and written through the resolver"() {
        def foo = new GFoo(name: 'foo')
        def resolver = addResolver(foo, [note: 'first'])

        when:
        foo.note = 'second'

        then:
        resolver.values.note == 'second'
        foo.note == 'second'
        foo['note'] == 'second'
    }

    def "an entity without a resolver throws MissingPropertyException"() {
        def foo = new GFoo(name: 'foo')

        when:
        foo.note

        then:
        thrown(MissingPropertyException)
    }

    def "a property the resolver does not have throws MissingPropertyException on read and write"() {
        def foo = new GFoo(name: 'foo')
        addResolver(foo, [note: 'first'])

        when:
        foo.other

        then:
        thrown(MissingPropertyException)

        when:
        foo.other = 'value'

        then:
        thrown(MissingPropertyException)
    }

    def "writing a read-only property of the class throws ReadOnlyPropertyException, also when a resolver supports it"() {
        def foo = new TestReadOnlyFoo(name: 'foo')
        def resolver = addResolver(foo, [fullName: 'resolved'])

        when:
        foo.class = String

        then:
        thrown(ReadOnlyPropertyException)

        when:
        foo.fullName = 'changed'

        then:
        thrown(ReadOnlyPropertyException)
        resolver.values.fullName == 'resolved'
    }

    def "a property no resolver supports reaches propertyMissing of the entity class"() {
        def foo = new TestPropertyMissingFoo(name: 'foo')
        addResolver(foo, [note: 'first'])

        when:
        foo.extra = 'value'

        then:
        foo.extra == 'value'
        foo.extras == [extra: 'value']
        foo.note == 'first'
    }

    def "the extension module is reported as registered"() {
        expect:
        EntityGroovyMethods.isRegistered()
    }

    static TestResolver addResolver(Object entity, Map<String, Object> values) {
        def resolver = new TestResolver(EntitySystemAccess.getEntityEntry(entity))
        resolver.values.putAll(values)
        EntitySystemAccess.addExtraState(entity, resolver)
        return resolver
    }

    static class TestResolver implements EntityEntryExtraState, EntityPropertyResolver {

        EntityEntry entityEntry
        Map<String, Object> values = [:]

        TestResolver(EntityEntry entityEntry) {
            this.entityEntry = entityEntry
        }

        @Override
        EntityEntry getEntityEntry() {
            return entityEntry
        }

        @Override
        boolean supportsProperty(String name) {
            return values.containsKey(name)
        }

        @Override
        Object readProperty(String name) {
            return values.get(name)
        }

        @Override
        void writeProperty(String name, @Nullable Object value) {
            values.put(name, value)
        }
    }
}

class TestReadOnlyFoo extends GFoo {

    String getFullName() {
        return "full ${name}"
    }
}

class TestPropertyMissingFoo extends GFoo {

    Map<String, Object> extras = [:]

    def propertyMissing(String name) {
        return extras[name]
    }

    def propertyMissing(String name, Object value) {
        extras[name] = value
    }
}
