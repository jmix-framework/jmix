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

package jpql_sort

import data_manager.conditions.BaseConditionJoinTest
import io.jmix.core.Sort
import test_support.entity.conditions.ModuleB

/**
 * A property path crossing a to-many association gives no single sort key for the root entity, so sorting
 * by it is skipped. Joining the collection instead would return the root entity once per collection element.
 *
 * Test data (see {@link BaseConditionJoinTest}):
 * C: c1(maxSpeed=10), c2(20), c3(30);
 * B: b1(maxCount=1, recommendedCs=[c1,c2]), b2(2, [c2,c3]), b3(3, [c3]).
 */
class CollectionPathSortTest extends BaseConditionJoinTest {

    def "sorting by a nested attribute of a m2m collection returns each entity once"() {
        when:
        def list = dataManager.load(ModuleB)
                .all()
                .sort(Sort.by('recommendedCs.maxSpeed'))
                .list()

        then:
        list.size() == 3
        list*.name.toSet() == ['B1', 'B2', 'B3'] as Set
    }

    def "a page sorted by a nested attribute of a m2m collection contains distinct entities"() {
        when:
        def page = dataManager.load(ModuleB)
                .all()
                .sort(Sort.by('recommendedCs.maxSpeed'))
                .firstResult(0)
                .maxResults(2)
                .list()

        then:
        page.size() == 2
        page.toSet().size() == 2
    }

    def "other sort orders apply together with a nested attribute of a m2m collection"() {
        when:
        def list = dataManager.load(ModuleB)
                .all()
                .sort(Sort.by(Sort.Order.desc('maxCount'), Sort.Order.asc('recommendedCs.maxSpeed')))
                .list()

        then:
        list*.name == ['B3', 'B2', 'B1']
    }

    def "an aggregate subquery sorts by a nested attribute of a m2m collection"() {
        when: "ascending by the smallest element"
        def ascList = dataManager.load(ModuleB)
                .all()
                .sort(Sort.by(Sort.ExpressionOrder.asc(
                        '(select min(c.maxSpeed) from test_ModuleB b join b.recommendedCs c where b.id = {E}.id)')))
                .list()

        then:
        ascList*.name == ['B1', 'B2', 'B3']

        when: "descending by the largest element, a page of two"
        def descPage = dataManager.load(ModuleB)
                .all()
                .sort(Sort.by(Sort.ExpressionOrder.desc(
                        '(select max(c.maxSpeed) from test_ModuleB b join b.recommendedCs c where b.id = {E}.id)')))
                .firstResult(0)
                .maxResults(2)
                .list()

        then: "B2 and B3 both contain the fastest element and are ordered by id"
        descPage*.name == ['B2', 'B3']
    }
}
