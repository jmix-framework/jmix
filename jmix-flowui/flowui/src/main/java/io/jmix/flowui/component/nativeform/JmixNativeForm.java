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

package io.jmix.flowui.component.nativeform;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.html.NativeForm;
import org.jspecify.annotations.NullMarked;

/**
 * An HTML {@code <form>} that is submitted by the browser itself. Use it to post values to an endpoint outside of
 * the views, not to edit data.
 * <p>
 * When the form is submitted with POST to a URL of the same origin, the CSRF token of Spring Security is added to
 * the submitted values, so that the application does not reject the request. Spring does the same for HTML forms:
 * its form tag library and Thymeleaf include the token in every form with an unsafe HTTP method. The token is not
 * added when the form is submitted to another origin or with GET, where it would become a part of the URL.
 *
 * @see <a href="https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html">Spring Security: CSRF</a>
 */
@NullMarked
public class JmixNativeForm extends NativeForm {

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);

        // Not a hidden input: removeAll() and setText() would delete it together with the content.
        getElement().executeJs("""
                if (this.$jmixCsrf) {
                    return;
                }
                this.$jmixCsrf = true;
                let submitEvent;
                this.addEventListener('submit', event => {
                    submitEvent = event;
                    // Not a microtask: after a real click it runs before "formdata"
                    setTimeout(() => submitEvent = null);
                });
                this.addEventListener('formdata', event => {
                    if (event.target !== this) {
                        // A form nested in this one, its event bubbles up
                        return;
                    }
                    const button = submitEvent && !submitEvent.defaultPrevented ? submitEvent.submitter : null;
                    // Attributes, because a field named "action" or "method" hides the property of the form
                    const attribute = name => button?.getAttribute('form' + name) ?? this.getAttribute(name);
                    const meta = name => document.querySelector(`meta[name="${name}"]`)?.getAttribute('content');
                    const parameter = meta('_csrf_parameter');
                    const token = meta('_csrf');
                    if (!parameter || !token || event.formData.has(parameter)
                            || attribute('method')?.toLowerCase() !== 'post') {
                        return;
                    }
                    const url = new URL(attribute('action') || document.location.href, document.baseURI);
                    if (url.origin === window.location.origin) {
                        event.formData.append(parameter, token);
                    }
                });
                """);
    }
}
