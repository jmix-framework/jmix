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

package role_permissions;

import org.junit.jupiter.api.Test;

import static io.jmix.securityflowui.view.resourcerole.permission.PermissionMarkdownUtils.bold;
import static io.jmix.securityflowui.view.resourcerole.permission.PermissionMarkdownUtils.code;
import static io.jmix.securityflowui.view.resourcerole.permission.PermissionMarkdownUtils.toMarkdown;
import static io.jmix.securityflowui.view.resourcerole.permission.PermissionMarkdownUtils.toText;
import static org.assertj.core.api.Assertions.assertThat;

class PermissionMarkdownUtilsTest {

    @Test
    void toMarkdown_text_escapesEveryAsciiPunctuation() {
        assertThat(toMarkdown("1. *a_b* [c](d) <e> #f `g` ~h|i \\j → k"))
                .isEqualTo("1\\. \\*a\\_b\\* \\[c\\]\\(d\\) \\<e\\> \\#f \\`g\\` \\~h\\|i \\\\j → k");
    }

    @Test
    void toMarkdown_lineBreak_becomesHardBreak() {
        assertThat(toMarkdown("Orders\nsales_Order.list")).isEqualTo("Orders\\\nsales\\_Order\\.list");
    }

    @Test
    void bold_blankValue_noMarkup() {
        assertThat(toMarkdown("a" + bold("  ") + "b" + bold(null) + "c")).isEqualTo("abc");
    }

    @Test
    void code_value_notEscapedAndFencedLongerThanItsBackticks() {
        assertThat(toMarkdown("(" + code("@PermitAll") + ")")).isEqualTo("\\(`@PermitAll`\\)");
        assertThat(toMarkdown(code("sales_Order.*"))).isEqualTo("`sales_Order.*`");
        assertThat(toMarkdown(code("a`b"))).isEqualTo("``a`b``");
        // A value that starts or ends with a backtick is padded, as CommonMark strips one space on each side.
        assertThat(toMarkdown(code("`a"))).isEqualTo("`` `a ``");
    }

    @Test
    void code_valueWithLineBreak_keptOnOneLine() {
        assertThat(toMarkdown(code("a\nb"))).isEqualTo("`a b`");
    }

    @Test
    void toText_markedValues_shownPlain() {
        assertThat(toText("Hidden by base role " + bold(" Sales_manager* ") + " (" + code("@PermitAll") + ")"))
                .isEqualTo("Hidden by base role Sales_manager* (@PermitAll)");
    }

    @Test
    void markers_inValue_dropped() {
        assertThat(toMarkdown(bold("a" + code("b")))).isEqualTo("**ab**");
    }
}
