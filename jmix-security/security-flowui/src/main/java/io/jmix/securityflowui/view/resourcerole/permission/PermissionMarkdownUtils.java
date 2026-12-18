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
import org.jspecify.annotations.Nullable;

/**
 * Builds the Markdown texts of the tooltips and popovers of the permission tabs, in which only the values inserted
 * into a message are marked up, and everything else shows as typed.
 * <p>
 * A value is wrapped with {@link #bold(String)} or {@link #code(String)} before it is inserted into a message, and the
 * formatted message is then passed to {@link #toMarkdown(String)}, which escapes the text, the message and the bold
 * values alike, so that a {@code *} or {@code _} in a role name or a translation cannot change the formatting. The
 * same text without the marks, see {@link #toText(String)}, can be shown as plain text.
 */
@Internal
@NullMarked
public final class PermissionMarkdownUtils {

    // Private-use characters that mark the values until the whole text is turned into Markdown.
    private static final char BOLD_START = '\uE000';
    private static final char BOLD_END = '\uE001';
    private static final char CODE_START = '\uE002';
    private static final char CODE_END = '\uE003';

    private PermissionMarkdownUtils() {
    }

    /**
     * Marks a value to be shown in bold by {@link #toMarkdown(String)}.
     *
     * @param value the value; it is trimmed, and a blank or {@code null} value gets no markup
     * @return the marked value, to be inserted into a message
     */
    public static String bold(@Nullable String value) {
        String text = clean(value);
        return text.isEmpty() ? "" : BOLD_START + text + BOLD_END;
    }

    /**
     * Marks a value to be shown as code by {@link #toMarkdown(String)}. A code value is shown on one line.
     *
     * @param value the value; it is trimmed, and a blank or {@code null} value gets no markup
     * @return the marked value, to be inserted into a message
     */
    public static String code(@Nullable String value) {
        String text = clean(value).replaceAll("\\R", " ");
        return text.isEmpty() ? "" : CODE_START + text + CODE_END;
    }

    /**
     * Turns a text with values marked by {@link #bold(String)} and {@link #code(String)} into Markdown. Every ASCII
     * punctuation character outside the code values is escaped, so it shows as typed, and a line break is kept.
     *
     * @param text the text
     * @return the Markdown
     */
    public static String toMarkdown(String text) {
        StringBuilder markdown = new StringBuilder(text.length() + 16);
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == CODE_START) {
                int end = text.indexOf(CODE_END, i + 1);
                if (end < 0) {
                    end = text.length();
                }
                appendCode(markdown, text.substring(i + 1, end));
                i = end + 1;
                continue;
            }
            if (c == BOLD_START || c == BOLD_END) {
                markdown.append("**");
            } else if (c == '\n') {
                // A backslash at the end of a line is a hard line break.
                markdown.append("\\\n");
            } else if (c != '\r' && c != CODE_END) {
                if (isAsciiPunctuation(c)) {
                    markdown.append('\\');
                }
                markdown.append(c);
            }
            i++;
        }
        return markdown.toString();
    }

    /**
     * Removes the marks of {@link #bold(String)} and {@link #code(String)} from a text, so it can be shown as plain
     * text.
     *
     * @param text the text
     * @return the text without the marks
     */
    public static String toText(String text) {
        StringBuilder plain = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c < BOLD_START || c > CODE_END) {
                plain.append(c);
            }
        }
        return plain.toString();
    }

    private static String clean(@Nullable String value) {
        return value == null ? "" : toText(value).strip();
    }

    private static void appendCode(StringBuilder markdown, String value) {
        // A code span ignores backslash escapes, so it is fenced with more backticks than any run inside it, and
        // padded with spaces, which are not shown, when it starts or ends with a backtick.
        int longestRun = 0;
        int run = 0;
        for (int i = 0; i < value.length(); i++) {
            run = value.charAt(i) == '`' ? run + 1 : 0;
            longestRun = Math.max(longestRun, run);
        }
        String fence = "`".repeat(longestRun + 1);
        String padding = value.startsWith("`") || value.endsWith("`") ? " " : "";
        markdown.append(fence).append(padding).append(value).append(padding).append(fence);
    }

    private static boolean isAsciiPunctuation(char c) {
        return (c >= '!' && c <= '/') || (c >= ':' && c <= '@') || (c >= '[' && c <= '`') || (c >= '{' && c <= '~');
    }
}
