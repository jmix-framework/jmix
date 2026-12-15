/*
 * Copyright 2022 Haulmont.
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

import io.jmix.core.DataManager
import io.jmix.core.EntityStates
import io.jmix.core.Id
import io.jmix.eclipselink.impl.lazyloading.IndirectListWrapper
import io.jmix.eclipselink.impl.lazyloading.ValueHoldersSupport
import io.jmix.flowui.model.DataComponents
import io.jmix.flowui.model.DataContext
import org.springframework.beans.factory.annotation.Autowired
import spock.lang.IgnoreIf
import spock.lang.Unroll
import test_support.entity.company.Department
import test_support.entity.company.Employee
import test_support.entity.petclinic.Address
import test_support.entity.petclinic.Owner
import test_support.entity.sales.Order
import test_support.entity.sales.OrderLine
import test_support.entity.sales.OrderLineParam
import test_support.entity.sec.Role
import test_support.entity.sec.User
import test_support.entity.sec.UserRole
import test_support.spec.DataContextSpec

@SuppressWarnings("GroovyAssignabilityCheck")
class DataContextParentTest extends DataContextSpec {

    @Autowired
    DataComponents factory
    @Autowired
    EntityStates entityStates
    @Autowired
    DataManager dataManager

    def "child context creation and merging instance from parent"() throws Exception {

        DataContext context = factory.createDataContext()

        when: "merge instance into parent context"

        User user1 = makeSaved(new User(login: 'u1', name: 'User 1', userRoles: []))
        Role role1 = makeSaved(new Role(name: 'Role 1'))
        UserRole user1Role1 = makeSaved(new UserRole(user: user1, role: role1))
        user1.userRoles.add(user1Role1)

        def parentUser = context.merge(user1)
        def parentRole = context.find(Role, role1.id)
        def parentUserRole = context.find(UserRole, user1Role1.id)

        then:

        !context.hasChanges()

        when: "create child context"

        DataContext childContext = factory.createDataContext()
        childContext.setParent(context)

        then: "child context is clean and empty"

        !context.hasChanges()
        !childContext.hasChanges()
        childContext.getAll().isEmpty()

        when: "merge instance from parent to child context"

        childContext.merge(parentUser)

        def childUser = childContext.find(User, user1.id)
        def childRole = childContext.find(Role, role1.id)
        def childUserRole = childContext.find(UserRole, user1Role1.id)

        then: "child context has correct graph of different instances"

        childUser == parentUser
        !childUser.is(parentUser)
        childUser.userRoles[0] == childUserRole

        childRole == parentRole
        !childRole.is(parentRole)

        childUserRole == parentUserRole
        !childUserRole.is(parentUserRole)

        childUserRole.user?.is(childUser)
        childUserRole.role?.is(childRole)
    }

    def "modification of collection in child context"() throws Exception {

        DataContext ctx1 = factory.createDataContext()

        when: "merge instance into parent and child contexts"

        User user1_ctx1 = ctx1.merge(new User(login: 'u1', name: 'User1'))

        DataContext ctx2 = factory.createDataContext()

        ctx2.setParent(ctx1)

        ctx2.merge(user1_ctx1)

        then: "it exists in child context too, but as a different instance"

        User user1_ctx2 = ctx2.find(User, user1_ctx1.id)
        user1_ctx2 != null
        !user1_ctx2.is(user1_ctx1)

        when: "add detail instance to collection of the master object in child context and save it"

        UserRole ur1_ctx2 = ctx2.merge(new UserRole(user: user1_ctx2))

        user1_ctx2.userRoles = []
        user1_ctx2.userRoles.add(ur1_ctx2)

        def modified = []
        ctx2.addPreSaveListener({ e ->
            modified.addAll(e.modifiedInstances)
        })

        ctx2.save()

        then: "child context saves both detail and master instances to parent context"

        modified.size() == 2
        modified.contains(user1_ctx2)
        modified.contains(ur1_ctx2)

        user1_ctx1.userRoles != null
        user1_ctx1.userRoles.size() == 1

        UserRole ur1_ctx1 = ctx1.find(UserRole, ur1_ctx2.id)
        user1_ctx1.userRoles[0].is(ur1_ctx1)

        when: "saving parent context"

        modified.clear()

        ctx1.addPreSaveListener({ e ->
            modified.addAll(e.modifiedInstances)
        })

        ctx1.save()

        then: "parent context saves both detail and master instances"

        modified.size() == 2
        modified.contains(user1_ctx1)
        modified.contains(ur1_ctx1)
    }

    def "creating new instances in child context"() throws Exception {

        DataContext ctx1 = factory.createDataContext()

        when: "merge instance into parent context"

        User user1_ctx1 = ctx1.merge(new User(login: 'u1', name: 'User 1'))

        DataContext ctx2 = factory.createDataContext()
        ctx2.setParent(ctx1)

        ctx2.merge(user1_ctx1)

        then:

        User user1_ctx2 = ctx2.find(User, user1_ctx1.id)
        user1_ctx2 != null
        !user1_ctx2.is(user1_ctx1)
        isNew(user1_ctx2)
        ctx2.hasChanges()

        when: "create new instances in child context and save"

        UserRole ur1_ctx2 = ctx2.merge(new UserRole(user: user1_ctx2))

        Role r1_ctx2 = ctx2.merge(new Role(name: 'r1'))
        ur1_ctx2.role = r1_ctx2

        user1_ctx2.userRoles = [ur1_ctx2]

        ctx2.save()

        then: "new instances are in parent context"

        User user1 = ctx1.find(User, user1_ctx1.id)
        user1.is(user1_ctx1)

        UserRole ur1 = ctx1.find(UserRole, ur1_ctx2.id)
        ur1.user.is(user1_ctx1)

        Role r1 = ctx1.find(Role, r1_ctx2.id)
        ur1.role.is(r1)

        user1.userRoles[0].is(ur1)

        ctx1.hasChanges()
    }

    @Unroll
    def "save to parent"(boolean detached) {

        DataContext ctx1 = factory.createDataContext()

        def order = new Order(number: 1, orderLines: [], version: 1)
        makeDetached(order, ['number', 'orderLines'])

        def line = new OrderLine(quantity: 1, order: order)
        if (detached) {
            makeDetached(line, ['quantity', 'order'])
        }
        order.orderLines.add(line)

        when:

        def order1 = ctx1.merge(order)

        DataContext ctx2 = factory.createDataContext()
        ctx2.setParent(ctx1)

        def line1 = ctx1.find(OrderLine, line.id)

        ctx2.merge(line1)

        then:

        def order2 = ctx2.find(Order, order.id)
        def line2 = ctx2.find(OrderLine, line.id)
        order2.orderLines[0].is(line2)
        line2.order.is(order2)

        when:

        line2.quantity = 2
        ctx2.save()

        then:

        order1.is(ctx1.find(Order, order.id))
        line1.is(ctx1.find(OrderLine, line.id))
        line1.quantity == 2
        order1.orderLines[0].is(line1)

        and:

        order2.is(ctx2.find(Order, order.id))
        line2.is(ctx2.find(OrderLine, line.id))
        order2.orderLines[0].is(line2)
        line2.order.is(order2)

        and:

        ctx1.hasChanges()
        !ctx2.hasChanges()

        where:

        detached << [false, true]
    }

    def "removing just created composition item"() {
        DataContext ctx1 = factory.createDataContext()
        DataContext ctx2 = factory.createDataContext()
        ctx2.setParent(ctx1)

        def order = new Order(number: 1, orderLines: [])
        makeDetached(order, ['number', 'orderLines'])

        def order1 = ctx1.merge(order)

        def line = new OrderLine(order: order1, quantity: 1)
        order1.orderLines.add(line)

        ctx2.merge(line)

        when:

        ctx2.save()

        then:

        ctx1.getModified().contains(line)

        when:

        ctx2.merge(ctx1.find(line))
        ctx2.remove(line)
        ctx2.save()

        then:

        !ctx1.getModified().contains(line)
    }

    def "removing just created composition item having new child"() {
        DataContext ctx1 = factory.createDataContext()
        DataContext ctx2 = factory.createDataContext()
        DataContext ctx3 = factory.createDataContext()

        ctx2.setParent(ctx1)
        ctx3.setParent(ctx2)

        def order = new Order(number: 1, orderLines: [])
        makeDetached(order, ['number', 'orderLines'])

        def order1 = ctx1.merge(order)

        def line = new OrderLine(order: order1, quantity: 1, params: [])
        order1.orderLines.add(line)

        def line1 = ctx2.merge(line)

        def param = new OrderLineParam(orderLine: line1, name: 'p1')
        line1.params.add(param)

        ctx3.merge(param)

        when:

        ctx3.save()
        ctx2.save()

        then:

        ctx1.getModified().containsAll(line, param)

        when:

        ctx2.merge(ctx1.find(line))
        ctx2.remove(line)
        ctx2.save()

        then:

        !ctx1.getModified().contains(line)
        !ctx1.getModified().contains(param)
    }

    def "removing in root context just created composition item having new child"() {
        DataContext ctx1 = factory.createDataContext()
        DataContext ctx2 = factory.createDataContext()
        DataContext ctx3 = factory.createDataContext()

        ctx2.setParent(ctx1)
        ctx3.setParent(ctx2)

        def order = new Order(number: 1, orderLines: [])
        makeDetached(order, ['number', 'orderLines'])

        def order1 = ctx1.merge(order)

        def line = new OrderLine(order: order1, quantity: 1, params: [])
        order1.orderLines.add(line)

        def line1 = ctx2.merge(line)

        def param = new OrderLineParam(orderLine: line1, name: 'p1')
        line1.params.add(param)

        ctx3.merge(param)

        when:

        ctx3.save()
        ctx2.save()

        then:

        ctx1.getModified().containsAll(line, param)

        when:

        ctx2.merge(ctx1.find(line))
        ctx2.save() // save to root context
        ctx1.remove(line) // then remove

        then:

        !ctx1.getModified().contains(line)
        !ctx1.getModified().contains(param)
    }

    @IgnoreIf({Boolean.valueOf(System.getenv("JMIX_ECLIPSELINK_DISABLELAZYLOADING"))})
    def "lazy loading state merged correctly into child context"() {

        setup:
        DataContext parentContext = factory.createDataContext()
        User user1 = new User(login: 'u1', name: 'User 1', userRoles: [])
        Role role1 = new Role(name: 'Role 1')
        UserRole user1Role1 = new UserRole(user: user1, role: role1)
        user1.userRoles.add(user1Role1)

        dataManager.save(role1, user1, user1Role1)
        User reloadedUser = dataManager.load(Id.of(user1)).one()

        when: "merge instance into parent context"
        def parentUser = parentContext.merge(reloadedUser)

        then: "lazy collection is wrapped correctly"
        //do not forget to mute renderers for debug in IDEA!
        Object parentUserRolesCollection = ValueHoldersSupport.getCollectionProperty(parentUser, "userRoles")
        parentUserRolesCollection.getClass() == IndirectListWrapper.class

        when: "create child context and merge user into it"
        DataContext childContext = factory.createDataContext()
        childContext.setParent(parentContext)

        def childUser = childContext.merge(parentUser)

        then: "user in child context has correct lazy collection wrapper instead of empty IndirectList"
        Object childUserRolesCollection = ValueHoldersSupport.getCollectionProperty(childUser, "userRoles")
        childUserRolesCollection != null //may happen if lazy loading state is not merged correctly
        childUserRolesCollection.getClass() == IndirectListWrapper.class

        when: "lazy collection loaded and modified"
        childUser.getUserRoles().remove(0)

        then: "correct context notified with correct user object"
        childContext.getModified().size() == 1
        childContext.getModified()[0].is(childUser)
        parentContext.getModified().size() == 0
    }


    def "child saves a scalar change into parent when read-only getters depend on the attribute (#5914, #6018)"() {
        DataContext parentContext = factory.createDataContext()
        Department parentDepartment = parentContext.merge(makeSaved(newDepartment('d1')))

        DataContext childContext = factory.createDataContext()
        childContext.setParent(parentContext)
        Department childDepartment = childContext.merge(parentDepartment)

        when: "an attribute that read-only getters depend on is changed through its setter"
        childDepartment.setName('d2')

        then: "the names of the getters are not modified attributes"
        childContext.getModifiedAttributes(childDepartment) == ['name'] as Set

        when: "the child context is saved into the parent one"
        childContext.save()

        then: "the parent context has the change"
        parentDepartment.name == 'd2'
        parentContext.getModifiedAttributes(parentDepartment) == ['name'] as Set
    }

    def "child saves a collection set into parent when a non-meta getter depends on the collection"() {
        DataContext parentContext = factory.createDataContext()
        Department parentDepartment = parentContext.merge(makeSaved(newDepartment('d1')))

        DataContext childContext = factory.createDataContext()
        childContext.setParent(parentContext)
        Department childDepartment = childContext.merge(parentDepartment)

        when: "the collection that a non-meta getter depends on is replaced through its setter"
        Employee employee = childContext.create(Employee)
        employee.name = 'e1'
        employee.department = childDepartment
        childDepartment.setEmployees([employee])

        then: "the name of the getter is not a modified attribute"
        !childContext.getModifiedAttributes(childDepartment).contains('employeesSafely')

        when: "the child context is saved into the parent one"
        childContext.save()

        then: "the parent context has the new collection"
        parentDepartment.employees*.name == ['e1']
        parentContext.isModified(parentDepartment)
        !parentContext.getModifiedAttributes(parentDepartment).contains('employeesSafely')
    }


    def "child saves an embedded change into parent when read-only getters depend on the attribute (#5914, #6018)"() {
        Owner owner = dataManager.create(Owner)
        owner.address = dataManager.create(Address)
        owner.address.line1 = 'l1'

        DataContext parentContext = factory.createDataContext()
        Owner parentOwner = parentContext.merge(makeSaved(owner))

        DataContext childContext = factory.createDataContext()
        childContext.setParent(parentContext)
        Owner childOwner = childContext.merge(parentOwner)

        when: "an embedded attribute that read-only getters depend on is changed through its setter"
        childOwner.address.setLine1('l2')

        then: "the names of the getters are not modified attributes"
        childContext.getModifiedAttributes(childOwner) == ['address.line1'] as Set

        when: "the child context is saved into the parent one"
        childContext.save()

        then: "the parent context has the change"
        parentOwner.address.line1 == 'l2'
        parentContext.getModifiedAttributes(parentOwner) == ['address.line1'] as Set
    }

    def "child saves nothing into parent after a reverted change when read-only getters depend on the attribute (#5914, #6018)"() {
        DataContext parentContext = factory.createDataContext()
        Department parentDepartment = parentContext.merge(makeSaved(newDepartment('d1')))

        DataContext childContext = factory.createDataContext()
        childContext.setParent(parentContext)
        Department childDepartment = childContext.merge(parentDepartment)

        when: "an attribute that read-only getters depend on is changed and set back to its original value"
        childDepartment.setName('d2')
        childDepartment.setName('d1')

        then: "the child context has no changes"
        !childContext.hasChanges()

        when: "the child context is saved into the parent one"
        childContext.save()

        then: "the parent context has no changes"
        parentDepartment.name == 'd1'
        !parentContext.isModified(parentDepartment)
        !parentContext.hasChanges()
    }

    Department newDepartment(String name) {
        Department department = dataManager.create(Department)
        department.name = name
        department.employees = []
        department
    }

    boolean isNew(def entity) {
        entity.__getEntityEntry().isNew()
    }
}
