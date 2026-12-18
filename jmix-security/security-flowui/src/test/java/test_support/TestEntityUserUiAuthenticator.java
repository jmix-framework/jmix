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

import io.jmix.core.Metadata;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import test_support.entity.TestUser;

import java.util.List;

/**
 * Authenticates UI tests as an English user with full access whose user object is a {@link TestUser} entity, as in
 * an application that keeps its users in the database.
 */
public class TestEntityUserUiAuthenticator extends TestUiAuthenticator {

    @Override
    protected UserDetails createUser(ApplicationContext context, String username,
                                     List<GrantedAuthority> authorities) {
        TestUser user = context.getBean(Metadata.class).create(TestUser.class);
        user.setUsername(username);
        return user;
    }
}
