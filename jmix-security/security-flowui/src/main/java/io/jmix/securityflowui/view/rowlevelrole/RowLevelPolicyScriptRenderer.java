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

package io.jmix.securityflowui.view.rowlevelrole;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import io.jmix.core.annotation.Internal;
import io.jmix.flowui.component.grid.renderer.PopoverRenderer;
import io.jmix.security.model.RowLevelPolicyModel;
import io.jmix.security.model.RowLevelPolicyType;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Renders the script of a row-level policy as a fixed label, which opens the whole script in a popover as a Markdown
 * code block. A policy without a script gets no cell, or, if it is a predicate policy and a text for it is given,
 * that text.
 */
@Internal
@NullMarked
public class RowLevelPolicyScriptRenderer extends PopoverRenderer<RowLevelPolicyModel> {

    protected static final String CLASS_NAME = "row-level-policy-script";
    protected static final String HINT_CLASS_NAME = "row-level-policy-script-hint";

    private static final Pattern LEADING_BLANK_LINES = Pattern.compile("^(?:[ \\t]*\\R)+");

    protected final Supplier<@Nullable String> noScriptTextProvider;

    /**
     * @param label                the text of the cell of a policy with a script
     * @param noScriptTextProvider gives the text of the cell of a predicate policy without a script, or {@code null}
     *                             to leave it empty; called when the cell is rendered
     */
    public RowLevelPolicyScriptRenderer(String label, Supplier<@Nullable String> noScriptTextProvider) {
        super(policy -> getScriptMarkdown(policy.getScript()), policy -> createLabel(label));

        this.noScriptTextProvider = noScriptTextProvider;

        withMarkdown(true);
        withClassNames(CLASS_NAME);
    }

    @Nullable
    @Override
    public Component createComponent(RowLevelPolicyModel policy) {
        if (RowLevelPolicyType.PREDICATE == policy.getType() && isBlank(policy.getScript())) {
            String noScriptText = noScriptTextProvider.get();
            return noScriptText == null ? null : createHint(noScriptText);
        }
        return super.createComponent(policy);
    }

    protected Component createHint(String text) {
        Span hint = new Span(text);
        hint.setClassName(HINT_CLASS_NAME);
        return hint;
    }

    private static Component createLabel(String label) {
        Div button = new Div(label);
        button.setClassName("jmix-popover-renderer-button");
        return button;
    }

    /**
     * Returns the script as a fenced code block, or an empty string for a blank script. The fence is longer than any
     * run of backticks in the script, so the script cannot close the block.
     */
    private static String getScriptMarkdown(@Nullable String script) {
        if (isBlank(script)) {
            return "";
        }
        String code = LEADING_BLANK_LINES.matcher(script).replaceFirst("").stripTrailing();
        String fence = "`".repeat(Math.max(3, getLongestBacktickRun(code) + 1));
        return fence + "groovy\n" + code + "\n" + fence;
    }

    private static int getLongestBacktickRun(String text) {
        int longest = 0;
        int run = 0;
        for (int i = 0; i < text.length(); i++) {
            run = text.charAt(i) == '`' ? run + 1 : 0;
            longest = Math.max(longest, run);
        }
        return longest;
    }

    private static boolean isBlank(@Nullable String text) {
        return text == null || text.isBlank();
    }
}
