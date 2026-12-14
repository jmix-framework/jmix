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

import io.jmix.core.observation.JmixUserContextObservationFilter
import io.jmix.core.security.CurrentAuthentication
import io.micrometer.observation.Observation
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.userdetails.User
import spock.lang.Specification

class JmixUserContextObservationFilterTest extends Specification {

    def "username is added as a high cardinality value"() {
        given:
        def user = User.withUsername('admin').password('').build()
        def filter = createFilter(true, user)

        when:
        def context = filter.map(new Observation.Context())

        then:
        context.getHighCardinalityKeyValue('jmix.user.username').value == 'admin'
        context.getLowCardinalityKeyValue('jmix.user.username') == null
    }

    def "nothing is added without a user"() {
        given:
        def filter = createFilter(authenticated, principal)

        when:
        def context = filter.map(new Observation.Context())

        then:
        context.getHighCardinalityKeyValue('jmix.user.username') == null

        where:
        authenticated | principal
        false         | null
        true          | 'system'
    }

    private JmixUserContextObservationFilter createFilter(boolean authenticated, Object principal) {
        def currentAuthentication = Stub(CurrentAuthentication) {
            isSet() >> authenticated
            getAuthentication() >> new UsernamePasswordAuthenticationToken(principal, null)
            getUser() >> principal
        }
        def filter = new JmixUserContextObservationFilter()
        filter.currentAuthentication = currentAuthentication
        return filter
    }
}
