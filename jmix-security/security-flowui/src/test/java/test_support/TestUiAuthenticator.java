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

package test_support;

import io.jmix.core.security.ClientDetails;
import io.jmix.core.security.SecurityContextHelper;
import io.jmix.flowui.testassist.UiTestAuthenticator;
import io.jmix.security.role.RoleGrantedAuthorityUtils;
import org.springframework.context.ApplicationContext;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import test_support.role.TestFullAccessRole;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Authenticates UI tests as an English user with full access. German is the default locale of the tests, so the
 * texts the user sees are told apart from the texts the roles keep.
 */
public class TestUiAuthenticator implements UiTestAuthenticator {

    private static final String USERNAME = "admin";

    @Override
    public void setupAuthentication(ApplicationContext context) {
        RoleGrantedAuthorityUtils roleGrantedAuthorityUtils = context.getBean(RoleGrantedAuthorityUtils.class);
        List<GrantedAuthority> authorities = Stream.concat(
                        getRoleCodes().stream()
                                .map(roleGrantedAuthorityUtils::createResourceRoleGrantedAuthority),
                        getRowLevelRoleCodes().stream()
                                .map(roleGrantedAuthorityUtils::createRowLevelRoleGrantedAuthority))
                .toList();
        UserDetails user = createUser(context, USERNAME, authorities);

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(user, user.getPassword(), authorities);
        authentication.setDetails(ClientDetails.builder().locale(Locale.ENGLISH).build());
        SecurityContextHelper.setAuthentication(authentication);
    }

    /**
     * Creates the user object of the authentication.
     */
    protected UserDetails createUser(ApplicationContext context, String username,
                                     List<GrantedAuthority> authorities) {
        return User.builder()
                .username(username)
                .password("{noop}")
                .authorities(authorities)
                .build();
    }

    @Override
    public void removeAuthentication(ApplicationContext context) {
        SecurityContextHelper.setAuthentication(null);
    }

    /**
     * Returns the code of the resource role granted to the user.
     */
    protected String getRoleCode() {
        return TestFullAccessRole.CODE;
    }

    /**
     * Returns the codes of the resource roles granted to the user.
     */
    protected List<String> getRoleCodes() {
        return List.of(getRoleCode());
    }

    /**
     * Returns the codes of the row-level roles granted to the user.
     */
    protected List<String> getRowLevelRoleCodes() {
        return List.of();
    }
}
