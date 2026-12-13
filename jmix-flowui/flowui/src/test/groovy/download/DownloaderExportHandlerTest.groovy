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

package download

import com.vaadin.flow.component.html.Anchor
import com.vaadin.flow.server.VaadinRequest
import com.vaadin.flow.server.VaadinResponse
import com.vaadin.flow.server.streams.DownloadEvent
import io.jmix.flowui.download.DownloadContext
import io.jmix.flowui.download.DownloadDataProvider
import io.jmix.flowui.download.DownloaderExportHandler
import org.springframework.boot.test.context.SpringBootTest
import test_support.spec.FlowuiTestSpecification

@SpringBootTest
class DownloaderExportHandlerTest extends FlowuiTestSpecification {

    static final String CONTENT_TYPE = "application/pdf;charset=UTF-8"

    VaadinResponse response = Mock()

    def "#disposition response carries the content type of the download context"() {
        def headers = [:]
        String contentType = null
        response.getOutputStream() >> new ByteArrayOutputStream()
        response.setHeader(_ as String, _ as String) >> { String name, String value -> headers[name] = value }
        response.setContentType(_ as String) >> { String type -> contentType = type }

        def anchor = new Anchor()
        ui.add(anchor)

        def handler = new DownloaderExportHandler(new DownloadContext(
                { new ByteArrayInputStream("%PDF-1.4".bytes) } as DownloadDataProvider,
                "report.pdf", CONTENT_TYPE, 3600, download))
        def event = new DownloadEvent(Mock(VaadinRequest), response, vaadinSession, anchor.getElement())

        when:
        handler.handleDownloadRequest(event)

        then:
        contentType == CONTENT_TYPE
        (headers["Content-Disposition"] as String).startsWith("$disposition; filename=")

        where:
        download | disposition
        true     | "attachment"
        false    | "inline"
    }
}
