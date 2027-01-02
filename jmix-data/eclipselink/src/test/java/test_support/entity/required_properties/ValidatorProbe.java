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

package test_support.entity.required_properties;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Lets a test inspect the objects that the validators of this package receive.
 */
public class ValidatorProbe {

    private static final List<Object> validated = new ArrayList<>();

    private static Predicate<Object> predicate = o -> true;

    public static void reset() {
        validated.clear();
        predicate = o -> true;
    }

    public static void setPredicate(Predicate<Object> predicate) {
        ValidatorProbe.predicate = predicate;
    }

    public static <T> List<T> getValidated(Class<T> type) {
        return validated.stream().filter(type::isInstance).map(type::cast).toList();
    }

    static boolean check(@Nullable Object value) {
        if (value == null) {
            return true;
        }
        validated.add(value);
        return predicate.test(value);
    }
}
