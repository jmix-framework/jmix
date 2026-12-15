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

package io.jmix.security.impl.role.builder.extractor;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.io.Serializable;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;

/**
 * Handler of the proxy that stands for a role interface when its {@code @PredicateRowLevelPolicy} methods are called.
 * Calls the default methods of the interface and returns {@code null} from the others.
 * <p>
 * A predicate returned by a default method may capture the proxy, for example to call another default method of the
 * role. The handler is serializable, so that such a predicate, and the role holding it, can be stored in a cache that
 * serializes its values.
 */
@NullMarked
public class RoleProxyInvocationHandler implements InvocationHandler, Serializable {

    private static final long serialVersionUID = -6057853140237712958L;

    private final Class<?> ownerClass;

    public RoleProxyInvocationHandler(Class<?> ownerClass) {
        this.ownerClass = ownerClass;
    }

    @Override
    @Nullable
    public Object invoke(Object proxy, Method method, Object @Nullable [] args) throws Throwable {
        if (!method.isDefault()) {
            return null;
        }
        try {
            return MethodHandles.lookup()
                    .findSpecial(ownerClass, method.getName(),
                            MethodType.methodType(method.getReturnType(), method.getParameterTypes()), ownerClass)
                    .bindTo(proxy)
                    .invokeWithArguments(args);
        } catch (Throwable throwable) {
            throw new RuntimeException("Error invoking default method of Role interface", throwable);
        }
    }
}
