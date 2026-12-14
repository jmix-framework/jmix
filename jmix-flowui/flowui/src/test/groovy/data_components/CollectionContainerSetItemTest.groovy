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

package data_components

import io.jmix.core.Metadata
import io.jmix.core.MetadataTools
import io.jmix.flowui.model.CollectionChangeType
import io.jmix.flowui.model.CollectionContainer
import io.jmix.flowui.model.DataComponents
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import test_support.entity.sales.Order
import test_support.spec.FlowuiTestSpecification

/**
 * Setting an element of {@code getMutableItems()} reports whether the element is the entity it takes the place of:
 * another instance of the same entity replaces the item, another entity refreshes the items. A swap is reported once,
 * when both of its sets are done.
 */
@SpringBootTest
class CollectionContainerSetItemTest extends FlowuiTestSpecification {

    @Autowired
    DataComponents dataComponents
    @Autowired
    Metadata metadata
    @Autowired
    MetadataTools metadataTools

    def "items swapped in the mutable list are reported as one refresh with the items in the new order"() {
        given: "a container with two orders, the second one being the current item"
        CollectionContainer<Order> container = dataComponents.createCollectionContainer(Order)
        Order order1 = order("1")
        Order order2 = order("2")
        container.items = [order1, order2]
        container.item = order2

        and: "a listener recording the items and the current item at each change"
        List<CollectionChangeType> changeTypes = []
        List<List<Order>> itemsAtChange = []
        List<Order> currentItemsAtChange = []
        container.addCollectionChangeListener {
            changeTypes << it.changeType
            itemsAtChange << List.copyOf(container.items)
            currentItemsAtChange << container.itemOrNull
        }

        when: "the orders swap places, the first set leaving the second order out of the list"
        Collections.swap(container.mutableItems, 0, 1)

        then: "one refresh is reported, with both orders in the new order and the current item kept"
        changeTypes == [CollectionChangeType.REFRESH]
        itemsAtChange == [[order2, order1]]
        currentItemsAtChange == [order2]
        container.itemOrNull.is(order2)
    }

    def "another instance of the same entity set in the mutable list is reported as a replaced item"() {
        given: "a container with two orders"
        CollectionContainer<Order> container = dataComponents.createCollectionContainer(Order)
        Order order1 = order("1")
        container.items = [order1, order("2")]
        List<CollectionContainer.CollectionChangeEvent<Order>> events = []
        container.addCollectionChangeListener { events << it }

        when: "a copy of the first order with the same id takes its place"
        Order reloaded = metadataTools.copy(order1)
        container.mutableItems.set(0, reloaded)

        then: "the replaced item is reported with the new instance"
        container.items[0].is(reloaded)
        events*.changeType == [CollectionChangeType.SET_ITEM]
        events[0].changes as List == [reloaded]
    }

    Order order(String number) {
        Order order = metadata.create(Order)
        order.number = number
        return order
    }
}
