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

import '@vaadin/component-base/src/styles/style-props.js';
import {css} from 'lit';
import {jmixValuePickerActionsShared} from "../../styles/value-picker-actions-shared-styles";

const jmixMultiSelectComboBoxPicker = css`
    [part="input-field"] {
        padding-inline-end: 0;
    }

    :host([has-actions]) [part="input-field"] {
        padding-inline-end: var(--vaadin-padding-xs);
    }

    /*
     * The block padding is moved from the field to the input, also to a read-only or disabled one, where Vaadin
     * removes it. A vertically expanded field keeps the padding, because it has to surround all rows of chips.
     */
    :host(:not([auto-expand-vertically])) [part="input-field"] {
        padding-block: 0;
    }

    :host(:not([auto-expand-vertically])) [part='input-field'] ::slotted(:is(input, textarea)) {
        padding: var(--vaadin-input-field-padding, var(--vaadin-padding-block-container) var(--vaadin-padding-inline-container));
        padding-inline: 0;
    }

    /* With labels aside, the label is aligned to this text, so it needs the same padding as the input. */
    :host(:not([auto-expand-vertically]):is([theme~='label-aside'], [data-form-layout-has-labels-aside])) [part='input-field']::before {
        padding: var(--vaadin-input-field-padding, var(--vaadin-padding-block-container) var(--vaadin-padding-inline-container));
        padding-inline: 0;
    }

    /* The buttons are taller than a row of chips, so let them overlap the padding instead of making the field taller. */
    :host([auto-expand-vertically]) [part="action-part"] {
        margin-block: calc(var(--vaadin-padding-block-container) * -1);
    }

    /* The input is taller than the chips, so center the overflow chip next to it. */
    ::slotted([slot='overflow']) {
        align-self: center;
    }
`;

export const jmixMultiSelectComboBoxPickerStyles = [jmixValuePickerActionsShared, jmixMultiSelectComboBoxPicker];