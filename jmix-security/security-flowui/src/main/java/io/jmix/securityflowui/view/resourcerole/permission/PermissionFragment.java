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

package io.jmix.securityflowui.view.resourcerole.permission;

import io.jmix.core.annotation.Internal;
import org.jspecify.annotations.NullMarked;

/**
 * A tab of the resource role editor that shows the permissions of the role to one kind of target.
 */
@Internal
@NullMarked
public interface PermissionFragment {

    /**
     * Sets what the tab works with and shows the permissions of the edited role.
     */
    void setPermissionContext(PermissionContext context);

    /**
     * Shows the permissions again after the policies of the role or of its base roles have changed.
     */
    void refresh();

    /**
     * Returns the number that the counter of the tab shows. For the Views and menu tab it is the menu items and views
     * that the role allows by its own policies, each counted once, wildcards included. For the other tabs it is the
     * number of targets that the role grants by its own policies, wildcard rows included.
     */
    int getOwnTargetCount();
}
