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

package jasper

import io.jmix.reports.ReportsTestConfiguration
import io.jmix.reports.entity.ReportTemplate
import io.jmix.reports.entity.ReportValueFormat
import io.jmix.reports.libintegration.JmixFormatterFactory
import io.jmix.reports.yarg.formatters.factory.FormatterFactoryInput
import io.jmix.reports.yarg.structure.BandData
import io.jmix.reports.yarg.structure.ReportOutputType
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.context.ContextConfiguration
import spock.lang.Specification

import java.nio.charset.StandardCharsets
import java.time.OffsetDateTime
import java.time.ZoneOffset

/**
 * Value formats of a report applied to the fields of a JRXML template: a field declared as {@code Object} or
 * {@code String} gets the formatted value, any other field gets the raw one. The formatter is created by the
 * formatter factory of the application.
 */
@ContextConfiguration(classes = [ReportsTestConfiguration])
class JasperValueFormatTest extends Specification {

    @Autowired
    JmixFormatterFactory formatterFactory

    def "formats the value of a field declared as Object or String"() {
        when:
        def cells = renderUserRow()

        then: "a field without a class attribute is a String field"
        cells[0] == '08/12/2026 12:25'
        cells[1] == 'ADMIN'
    }

    def "keeps the raw value of a field of another type or without a value format"() {
        when:
        def cells = renderUserRow()

        then: "the typed field is formatted by the pattern of its text field, not by the value format"
        cells[2] == '08.12.2026'
        cells[3] == 'Integer'
    }

    def "formats a null value like the other formatters do"() {
        when:
        def cells = renderUserRow()

        then:
        cells[4] == '[]'
    }

    def "keeps the raw value of a field whose value format inlines content"() {
        when:
        def cells = renderUserRow()

        then: "the template can still pass the image bytes to REPORTING.bitmap()"
        cells[5] == 'byte[]'
    }

    def "formats a field with a Groovy value format"() {
        when:
        def cells = renderUserRow()

        then:
        cells[6] == 'Manager'
    }

    def "formats the fields of a dataset taken from the REPORTING parameter"() {
        given:
        def order = new BandData('Order')
        order.addData('date', OffsetDateTime.of(2026, 12, 8, 12, 25, 0, 0, ZoneOffset.ofHours(4)))

        when:
        def csv = render('value-formats-dataset.jrxml', [order], [format('Order.date', 'dd/MM/yyyy')])

        then:
        csv.readLines().first() == '08/12/2026'
    }

    private List<String> renderUserRow() {
        def user = new BandData('User')
        user.addData('createdDate', OffsetDateTime.of(2026, 12, 8, 12, 25, 0, 0, ZoneOffset.ofHours(4)))
        user.addData('login', 'admin')
        user.addData('birthDate', new GregorianCalendar(2026, Calendar.DECEMBER, 8).time)
        user.addData('amount', 42)
        user.addData('deletedDate', null)
        user.addData('photo', [1, 2, 3] as byte[])
        user.addData('position', 'manager')

        def formats = [
                format('User.createdDate', 'dd/MM/yyyy HH:mm'),
                format('User.login', '%S'),
                format('User.birthDate', 'yyyy'),
                format('User.deletedDate', 'dd/MM/yyyy'),
                format('User.photo', '${bitmap:100x100}'),
                format('User.position', 'return value.capitalize()', true)
        ]
        def csv = render('value-formats.jrxml', [user], formats)
        return csv.readLines().first().split(';', -1) as List<String>
    }

    private static ReportValueFormat format(String valueName, String formatString, boolean groovyScript = false) {
        def format = new ReportValueFormat()
        format.setValueName(valueName)
        format.setFormatString(formatString)
        format.setGroovyScript(groovyScript)
        return format
    }

    private String render(String templateName, List<BandData> bands, List<ReportValueFormat> formats) {
        def template = new ReportTemplate()
        template.setName(templateName)
        template.setContent(JasperValueFormatTest.getResourceAsStream(templateName).bytes)

        def rootBand = new BandData(BandData.ROOT_BAND_NAME)
        bands.each {
            it.setParentBand(rootBand)
            rootBand.addChild(it)
        }
        rootBand.addReportFieldFormats(formats)

        def output = new ByteArrayOutputStream()
        def input = new FormatterFactoryInput("jrxml", rootBand, template, ReportOutputType.csv, output)
        formatterFactory.createFormatter(input).renderDocument()
        return output.toString(StandardCharsets.UTF_8)
    }
}
