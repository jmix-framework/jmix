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

package io.jmix.flowui.theme;

/**
 * Contains the definition for all CSS utility classes suitable for any theme.
 */
@ThemeUtilityClasses(name = "Jmix Utility")
public final class StyleUtility {

    private StyleUtility() {
    }

    public static final class Button {

        public static final String DIALOG_CLOSE_BUTTON = "dialog-close-button";
        public static final String DIALOG_HEADER_BUTTON = "dialog-header-button";
        public static final String LINK_BUTTON = "link-button";

        private Button() {
        }
    }

    /**
     * Containers related classes.
     */
    public static final class Container {

        public static final String BORDERED_PANEL = "bordered-panel";
        public static final String FOOTER_PANEL = "footer-panel";

        private Container() {
        }
    }

    /**
     * Classes that draw a {@code radioButtonGroup} as a segmented control.
     */
    public static final class RadioButtonGroup {

        /**
         * Draws the group as a segmented control: the items sit side by side in a track, and the chosen one is a
         * raised segment with its label in the theme's accent text color. Set it on the group.
         */
        public static final String SEGMENT_GROUP = "segment-group";

        /**
         * Fills the chosen segment with the theme's accent color. Set it on the group for every segment, or on a
         * single item for that segment only. Acts only together with {@link #SEGMENT_GROUP} on the group.
         */
        public static final String SEGMENT_GROUP_FILLED = "segment-group-filled";

        /**
         * Makes the segments smaller, with less padding and smaller icons. Set it on the group. Acts only together
         * with {@link #SEGMENT_GROUP}.
         */
        public static final String SEGMENT_GROUP_COMPACT = "segment-group-compact";

        private RadioButtonGroup() {
        }
    }
}
