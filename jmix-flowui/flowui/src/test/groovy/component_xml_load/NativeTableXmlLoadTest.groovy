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

package component_xml_load

import com.vaadin.flow.component.HasText
import com.vaadin.flow.component.html.TableCaption
import com.vaadin.flow.component.html.TableHeaderCell
import component_xml_load.screen.*
import io.jmix.core.DataManager
import io.jmix.flowui.exception.GuiDevelopmentException
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import test_support.entity.Foo
import test_support.spec.FlowuiTestSpecification

@SpringBootTest
class NativeTableXmlLoadTest extends FlowuiTestSpecification {

    @Autowired
    DataManager dataManager

    @Autowired
    JdbcTemplate jdbcTemplate

    @Override
    void setup() {
        registerViewBasePackages("component_xml_load.screen")

        def foo = dataManager.create(Foo)
        foo.name = "Foo"
        dataManager.save(foo)
    }

    @Override
    void cleanup() {
        jdbcTemplate.execute("delete from TEST_FOO")
    }

    def "Load nativeTable and its parts from XML"() {
        when:
        def view = navigateToView(NativeTableView)

        then:
        verifyAll(view.table) {
            enabled
            ariaLabel.get() == "ariaLabelString"
            ariaLabelledBy.get() == "labelId"
            classNames.containsAll(["cssClassName1", "cssClassName2"])
            style.get("color") == "red"
            width == "100px"
            title.get() == "tableTitle"
            ownComponents as List == [view.caption, view.groupWithColumns, view.groupWithSpan, view.head, view.body, foot]
            findOwnComponent("head").get().is(view.head)
            footerRows[0].dataCells[0].text == "Total"
        }
        !view.disabledTable.enabled

        and: "Parts"
        view.caption.text == "Caption"
        view.groupWithColumns.columns*.span == [2, 1]
        view.groupWithColumns.columns[0].hasClassName("names")
        view.groupWithSpan.span == 3
        !view.groupWithSpan.enabled
        !view.head.enabled
        view.head.hasClassName("headClass")
        view.body.enabled
        !view.bodyRow.enabled
        view.bodyRow.hasClassName("rowClass")
        view.bodyRow.cells == [view.dataCell, view.boundCell]

        and: "Cells"
        verifyAll(view.headerCell) {
            text == "Name"
            scope.get() == TableHeaderCell.Scope.COL
            colspan == 2
            whiteSpace == HasText.WhiteSpace.PRE
        }
        verifyAll(view.dataCell) {
            rowspan == 0
            headerIds == ["headerCell", "otherCell"]
            hasClassName("cellClass")
            element.themeList.contains("badge")
        }
        view.boundCell.text == "Foo"

        and: "Empty parts"
        view.partlyEmptyTable.bodyRows[0].cells.isEmpty()
    }

    def "Components in a cell are injected and subscribed to"() {
        when:
        def view = navigateToView(NativeTableView)
        view.cellButton.click()

        then:
        view.cellField != null
        view.cellButtonClicked
    }

    def "Parts added by an extending view get to their places"() {
        when:
        def table = navigateToView(NativeTableExtView).extensibleTable

        then:
        table.captionText == "Added"
        table.ownComponents.first() instanceof TableCaption
        table.bodyRows*.id*.get() == ["extRow", "addedRow"]
    }

    def "Components of a table inside a fragment are found by their fragment ids"() {
        when:
        def fragment = navigateToView(NativeTableFragmentView).nativeTableFragment

        then:
        fragment.fragmentTableField != null
        fragment.fragmentTable.findOwnComponent("fragmentTableBody").get().is(fragment.fragmentTableBody)
    }

    def "A broken table fails to load: #viewClass.simpleName"() {
        when:
        navigateToView(viewClass)

        then:
        def e = thrown(GuiDevelopmentException)
        e.message == message

        where:
        viewClass                  | message
        NativeTableWrongPartView   | "'nativeTable' cannot contain 'div'"
        NativeTableWrongCellView   | "'tableRow' cannot contain 'div'"
        NativeTableTwoCaptionsView | "'nativeTable' must have no more than one 'tableCaption'"
        NativeTableTwoHeadsView    | "'nativeTable' must have no more than one 'tableHead'"
        NativeTableTwoFeetView     | "'nativeTable' must have no more than one 'tableFoot'"
    }
}
