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

import {html, LitElement, nothing} from 'lit';
import {defineCustomElement} from '@vaadin/component-base/src/define.js';
import {DirMixin} from '@vaadin/component-base/src/dir-mixin.js';
import {PolylitMixin} from '@vaadin/component-base/src/polylit-mixin.js';
import {LumoInjectionMixin} from '@vaadin/vaadin-themable-mixin/lumo-injection-mixin.js';
import {ThemableMixin} from '@vaadin/vaadin-themable-mixin/vaadin-themable-mixin.js';
import {stepStyles} from './styles/jmix-step-base-styles.js';

/**
 * `<jmix-step>` is the header item of a step in `<jmix-stepper>`.
 *
 * The server sets `label`, `description`, `number`, `state`, `stateText` and `last`; `<jmix-stepper>` sets
 * `orientation`, `collapsed`, `tabbable`, `readonly` and the `theme` attribute. The step never changes its state by
 * itself. `stateText` is read by assistive technologies only, for example that the step is completed. A step with a
 * label is named by its label and `stateText`, and its description is its accessible description. A collapsed step
 * shows its label and description in a tooltip.
 *
 * A read-only step, in a stepper with header navigation off, only shows its state: it is not a button and not a tab
 * stop, and its text, the hidden state text included, is read as it is. Only the current one takes the focus, from
 * the stepper, when the update that changed the step took the focus away.
 *
 * Slots:
 * - `icon` — an icon shown in the indicator instead of the number and the check mark.
 *
 * Parts: `button`, `indicator`, `number`, `checkmark`, `text`, `label`, `description`, `state-text`, `connector`.
 *
 * State attributes: `state` (`current`, `completed`, `visited`, `unavailable`), `last`, `orientation`,
 * `collapsed`, `readonly`, `has-icon`, and `disabled`, which Flow sets when the stepper or a container of it is
 * disabled.
 */
class JmixStep extends ThemableMixin(DirMixin(PolylitMixin(LumoInjectionMixin(LitElement)))) {

    static get is() {
        return 'jmix-step';
    }

    static get styles() {
        return [stepStyles];
    }

    static get properties() {
        return {
            label: {
                type: String
            },
            description: {
                type: String
            },
            number: {
                type: Number
            },
            state: {
                type: String,
                value: 'unavailable',
                reflectToAttribute: true
            },
            stateText: {
                type: String
            },
            tabbable: {
                type: Boolean,
                value: false
            },
            last: {
                type: Boolean,
                value: false,
                reflectToAttribute: true
            },
            orientation: {
                type: String,
                value: 'horizontal',
                reflectToAttribute: true
            },
            collapsed: {
                type: Boolean,
                value: false,
                reflectToAttribute: true
            },
            readonly: {
                type: Boolean,
                value: false,
                reflectToAttribute: true
            },
            disabled: {
                type: Boolean,
                value: false
            },
            _hasIcon: {
                type: Boolean,
                value: false
            }
        };
    }

    firstUpdated() {
        super.firstUpdated();

        if (!this.hasAttribute('role')) {
            this.setAttribute('role', 'listitem');
        }
    }

    updated(changedProperties) {
        super.updated(changedProperties);

        if (changedProperties.has('label') || changedProperties.has('description')) {
            // The stepper checks again whether the labels fit in the header
            this.dispatchEvent(new CustomEvent('jmix-step-text-changed', {bubbles: true}));
        }
    }

    render() {
        const current = this.state === 'current';
        // A collapsed step shows the tooltip on its indicator, which screen readers skip, so the accessible name is
        // not read twice. The current step shows it on its text, whose label may be cut.
        const tooltip = this.collapsed ? [this.label, this.description].filter((text) => text).join('\n') : '';
        // A labeled step is named by its label and state only, and its description is read as a description, so
        // that moving between the steps reads short names
        const described = this.label && this.description;
        const labelledBy = ['label', this.stateText ? 'state-text' : ''].filter((id) => id).join(' ');
        const named = this.label || this.description;
        // A read-only step is no button and is read by its text, so the hidden text carries the number of a step
        // without a label and a description
        const hiddenText = this.readonly && !named ? this.__getFallbackLabel() : this.stateText;
        return html`
            <div part="button" role="${this.readonly ? nothing : 'button'}"
                 tabindex="${this.__getTabIndex(current)}"
                 aria-current="${current ? 'step' : 'false'}"
                 aria-disabled="${this.readonly ? nothing : String(this.disabled || this.state === 'unavailable')}"
                 aria-label="${this.readonly || named ? nothing : this.__getFallbackLabel()}"
                 aria-labelledby="${!this.readonly && described ? labelledBy : nothing}"
                 aria-describedby="${!this.readonly && described ? 'description' : nothing}">
                <span part="indicator" aria-hidden="true" title="${!current && tooltip ? tooltip : nothing}">
                    <slot name="icon" @slotchange="${this.__onIconSlotChange}"></slot>
                    ${this.__renderIndicatorContent()}
                </span>
                <span part="text" title="${current && tooltip ? tooltip : nothing}">
                    <span part="label" id="label">${this.label}</span>
                    ${this.description
                        ? html`<span part="description" id="description">${this.description}</span>`
                        : nothing}
                    ${hiddenText ? html`<span part="state-text" id="state-text">${hiddenText}</span>` : nothing}
                </span>
            </div>
            <span part="connector" aria-hidden="true"></span>
        `;
    }

    /**
     * Moves the focus to the step's button.
     */
    focus(options) {
        const button = this.shadowRoot && this.shadowRoot.querySelector('[part="button"]');
        if (button) {
            button.focus(options);
        }
    }

    /**
     * A read-only step takes the focus only from the stepper, and only the current one; otherwise the tab stop of the
     * header follows `tabbable`. An unavailable step takes no focus, not even from a click.
     * @private
     */
    __getTabIndex(current) {
        if (this.readonly) {
            return current ? -1 : nothing;
        }

        if (this.tabbable && !this.disabled) {
            return 0;
        }

        return this.state === 'unavailable' ? nothing : -1;
    }

    /**
     * A step without a label and description is named by its number, so that it is not an unnamed button.
     * @private
     */
    __getFallbackLabel() {
        return [this.number, this.stateText].filter((part) => part).join(', ');
    }

    /** @private */
    __renderIndicatorContent() {
        if (this._hasIcon) {
            return nothing;
        }
        if (this.state === 'completed') {
            // The glyph comes from the theme CSS, as the done icon of vaadin-upload-file does
            return html`<span part="checkmark"></span>`;
        }
        return html`<span part="number">${this.number}</span>`;
    }

    /** @private */
    __onIconSlotChange(event) {
        this._hasIcon = event.target.assignedNodes({flatten: true}).length > 0;
        this.toggleAttribute('has-icon', this._hasIcon);
    }
}

defineCustomElement(JmixStep);
