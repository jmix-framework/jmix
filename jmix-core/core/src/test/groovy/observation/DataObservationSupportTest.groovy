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

package observation

import io.jmix.core.LoadContext
import io.jmix.core.Metadata
import io.jmix.core.SaveContext
import io.jmix.core.ValueLoadContext
import io.jmix.core.metamodel.model.MetaClass
import io.jmix.core.observation.DataObservationSupport
import io.micrometer.observation.Observation
import io.micrometer.observation.tck.TestObservationRegistry
import io.micrometer.observation.tck.TestObservationRegistryAssert
import spock.lang.Specification
import test_support.TestCoreProperties
import test_support.app.entity.Owner
import test_support.app.entity.Pet

class DataObservationSupportTest extends Specification {

    static final String QUERY = 'select e from app_Pet e where e.name = :name'

    TestObservationRegistry registry = TestObservationRegistry.create()
    MetaClass petMetaClass = Mock(MetaClass) { getName() >> 'app_Pet' }
    MetaClass ownerMetaClass = Mock(MetaClass) { getName() >> 'app_Owner' }

    def "entity load observations have the operation name, method and entity name"() {
        given:
        def support = createSupport(false)

        when:
        stop(support.createEntityLoadObservation(petMetaClass, null))
        stop(support.createEntityListLoadObservation(petMetaClass, null))
        stop(support.createEntityCountObservation(petMetaClass, null))

        then:
        def observations = TestObservationRegistryAssert.assertThat(registry)
        observations.hasNumberOfObservationsWithNameEqualTo('jmix.data.load', 3)
        observations.hasHandledContextsThatSatisfy { contexts ->
            assert contexts*.contextualName == ['load entity', 'load list of entities', 'count entities']
            assert contexts.collect { it.getLowCardinalityKeyValue('method').value } == ['load', 'loadList', 'getCount']
            assert contexts.every { it.getLowCardinalityKeyValue('entity.name').value == 'app_Pet' }
        }
    }

    def "value load and value count observations have their own span names"() {
        given:
        def support = createSupport(false)
        def context = ValueLoadContext.create()
                .setQuery(new ValueLoadContext.Query('select e.name from app_Pet e'))
                .addProperty('name')

        when:
        stop(support.createValuesLoadObservation(context))
        stop(support.createValuesCountObservation(context))

        then:
        TestObservationRegistryAssert.assertThat(registry).hasHandledContextsThatSatisfy { contexts ->
            assert contexts*.contextualName == ['load values', 'count values']
            assert contexts.collect { it.getLowCardinalityKeyValue('method').value } == ['loadValues', 'getCount']
            assert contexts.every { it.getHighCardinalityKeyValue('properties').value == '[name]' }
        }
    }

    def "query parameter names are written and values are not by default"() {
        given:
        def support = createSupport(false)
        def query = new LoadContext.Query(QUERY).setParameter('name', 'Rex')

        when:
        stop(support.createEntityListLoadObservation(petMetaClass, query))

        then:
        TestObservationRegistryAssert.assertThat(registry)
                .hasSingleObservationThat()
                .hasHighCardinalityKeyValue('jpql.query', QUERY)
                .hasHighCardinalityKeyValue('jpql.parameter_names', '[name]')
                .doesNotHaveHighCardinalityKeyValueWithKey('jpql.parameters')
    }

    def "query parameter values are written when enabled"() {
        given:
        def support = createSupport(true)
        def query = new LoadContext.Query(QUERY).setParameter('name', 'Rex')

        when:
        stop(support.createEntityListLoadObservation(petMetaClass, query))

        then:
        TestObservationRegistryAssert.assertThat(registry)
                .hasSingleObservationThat()
                .hasHighCardinalityKeyValue('jpql.parameter_names', '[name]')
                .hasHighCardinalityKeyValue('jpql.parameters', '{name=Rex}')
    }

    def "save observation has the store name and the counts of saved and removed entities"() {
        given:
        def support = createSupport(false)
        def pet = new Pet()
        def owner = new Owner()
        support.metadata = Mock(Metadata) {
            getClass(pet) >> petMetaClass
            getClass(owner) >> ownerMetaClass
        }
        def context = new SaveContext().saving(pet).removing(owner)

        when:
        stop(support.createEntitiesSaveObservation(context, 'main'))

        then:
        TestObservationRegistryAssert.assertThat(registry)
                .hasSingleObservationThat()
                .hasNameEqualTo('jmix.data.save')
                .hasContextualNameEqualTo('save entities')
                .hasLowCardinalityKeyValue('method', 'saveContextToStore')
                .hasLowCardinalityKeyValue('store.name', 'main')
                .hasHighCardinalityKeyValue('entities_to_save.count', '{app_Pet=1}')
                .hasHighCardinalityKeyValue('entities_to_remove.count', '{app_Owner=1}')
    }

    def "no observation when data observation is disabled"() {
        given:
        def support = new DataObservationSupport(TestCoreProperties.builder().build())
        support.observationRegistry = registry

        expect:
        support.createEntityLoadObservation(petMetaClass, null).isNoop()
    }

    private DataObservationSupport createSupport(boolean queryParameterValuesEnabled) {
        def properties = TestCoreProperties.builder()
                .setDataObservationEnabled(true)
                .setDataObservationQueryParameterValuesEnabled(queryParameterValuesEnabled)
                .build()
        def support = new DataObservationSupport(properties)
        support.observationRegistry = registry
        return support
    }

    private static void stop(Observation observation) {
        observation.start().stop()
    }
}
