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

export const stepStyles = css`
    :host {
        --_indicator-size: var(--jmix-stepper-indicator-size, 1.75rem);
        --_accent-color: var(--jmix-stepper-accent-color,
                var(--_jmix-stepper-accent-color-default, var(--vaadin-text-color)));
        --_accent-contrast-color: var(--jmix-stepper-accent-contrast-color,
                var(--_jmix-stepper-accent-contrast-color-default, var(--vaadin-background-color)));
        --_completed-success-color: var(--jmix-stepper-completed-success-color,
                var(--_jmix-stepper-completed-success-color-default, light-dark(#2e7d32, #66bb6a)));
        --_connector-color: var(--jmix-stepper-connector-color, var(--vaadin-border-color-secondary));

        display: flex;
        align-items: flex-start;
        flex: 1 0 auto;
        min-width: 0;
        box-sizing: border-box;
    }

    :host([hidden]) {
        display: none !important;
    }

    :host([last]) {
        flex-grow: 0;
    }

    :host([orientation='vertical']) {
        position: relative;
        flex-direction: column;
        align-items: stretch;
        flex: none;
    }

    /* The space to the next step, which the connector crosses: at least 1rem of it is left between its gaps */
    :host([orientation='vertical']:not([last])) {
        padding-bottom: calc(1rem + var(--vaadin-gap-s, 0.5rem) * 2);
    }

    [part='button'] {
        position: relative;
        display: flex;
        align-items: flex-start;
        gap: var(--vaadin-gap-s, 0.5rem);
        min-width: 0;
        padding: var(--vaadin-padding-xs, 0.25rem);
        border-radius: var(--vaadin-radius-m, 0.5rem);
        color: var(--vaadin-text-color);
        cursor: default;
        outline: none;
    }

    :host([state='completed']:not([readonly])) [part='button'],
    :host([state='visited']:not([readonly])) [part='button'] {
        cursor: var(--vaadin-clickable-cursor, pointer);
    }

    :host([state='unavailable']) [part='button'] {
        color: var(--vaadin-text-color-disabled);
    }

    /* A disabled step keeps its state, drawn in the disabled color */
    :host([disabled]) {
        --_accent-color: var(--vaadin-text-color-disabled);
        --_completed-success-color: var(--vaadin-text-color-disabled);
    }

    :host([disabled]) [part='button'] {
        color: var(--vaadin-text-color-disabled);
        pointer-events: none;
    }

    /* Inside the button: the horizontal header clips what sticks out of it */
    [part='button']:focus-visible {
        outline: var(--vaadin-focus-ring-width, 2px) solid var(--vaadin-focus-ring-color, currentColor);
        outline-offset: calc(var(--vaadin-focus-ring-width, 2px) * -1);
    }

    [part='indicator'] {
        display: inline-flex;
        align-items: center;
        justify-content: center;
        flex: none;
        box-sizing: border-box;
        width: var(--_indicator-size);
        height: var(--_indicator-size);
        border: 1px solid currentColor;
        border-radius: 50%;
        font-size: 0.875em;
        line-height: 1;
    }

    :host([state='current']) [part='indicator'],
    :host([state='completed']) [part='indicator'] {
        border-color: transparent;
        background: var(--_accent-color);
        color: var(--_accent-contrast-color);
    }

    :host([theme~='completed-success'][state='completed']) [part='indicator'] {
        background: var(--_completed-success-color);
    }

    [part='checkmark']::before {
        content: '';
        display: block;
        width: 1em;
        height: 1em;
        background: currentColor;
        mask: var(--_vaadin-icon-checkmark) 50% / 100% no-repeat;
    }

    ::slotted([slot='icon']) {
        --vaadin-icon-size: 1em;
        width: 1em;
        height: 1em;
    }

    /*
     * A completed step keeps its icon, with a small check mark in the success color in the corner, so it does not
     * look current
     */
    :host([has-icon][state='completed']) [part='indicator'] {
        position: relative;
    }

    :host([has-icon][state='completed']) [part='indicator']::before {
        content: '';
        position: absolute;
        inset-inline-end: -0.35em;
        bottom: -0.35em;
        box-sizing: border-box;
        width: 1.15em;
        height: 1.15em;
        border: 2px solid var(--vaadin-background-color);
        border-radius: 50%;
        background: var(--_completed-success-color);
    }

    :host([has-icon][state='completed']) [part='indicator']::after {
        content: '';
        position: absolute;
        inset-inline-end: -0.13em;
        bottom: -0.13em;
        width: 0.7em;
        height: 0.7em;
        background: var(--_accent-contrast-color);
        mask: var(--_vaadin-icon-checkmark) 50% / 100% no-repeat;
    }

    /* The first line of the text is centered on the indicator */
    [part='text'] {
        display: flex;
        flex-direction: column;
        min-width: 0;
        padding-top: max(0px, calc((var(--_indicator-size) - 1lh) / 2));
    }

    [part='label'],
    [part='description'] {
        white-space: nowrap;
    }

    /* A column wraps them instead of growing wider */
    :host([orientation='vertical']) [part='label'],
    :host([orientation='vertical']) [part='description'] {
        white-space: normal;
        overflow-wrap: break-word;
    }

    :host([state='current']) [part='label'] {
        font-weight: 600;
    }

    [part='description'] {
        font-size: 0.875em;
        color: var(--vaadin-text-color-secondary);
    }

    :host([state='unavailable']) [part='description'],
    :host([disabled]) [part='description'] {
        color: inherit;
    }

    /* Hidden on screen, still in the accessible name of the step */
    [part='state-text'],
    :host([collapsed]:not([state='current'])) [part='text'] {
        position: absolute;
        width: 1px;
        height: 1px;
        padding: 0;
        overflow: hidden;
        clip-path: inset(50%);
        white-space: nowrap;
    }

    /*
     * Keeps its label in a collapsed row, which scrolls instead. The label ends with an ellipsis only when the stepper
     * is narrower than the step between the scroll buttons of the header, and the padded indicator and the connector
     * with its margins stay.
     */
    :host([collapsed][state='current']) {
        max-width: calc(100% - var(--_jmix-stepper-scroll-clearance, 0px) * 2);
        min-width: calc(var(--_indicator-size) + var(--vaadin-padding-xs, 0.25rem) * 2
                + 1rem + var(--vaadin-gap-s, 0.5rem) * 2);
    }

    :host([collapsed][state='current'][last]) {
        min-width: calc(var(--_indicator-size) + var(--vaadin-padding-xs, 0.25rem) * 2);
    }

    :host([collapsed][state='current']) [part='label'],
    :host([collapsed][state='current']) [part='description'] {
        overflow: hidden;
        text-overflow: ellipsis;
    }

    /* On the middle line of the indicator */
    [part='connector'] {
        flex: 1 1 auto;
        min-width: 1rem;
        height: 1px;
        margin-top: calc(var(--vaadin-padding-xs, 0.25rem) + var(--_indicator-size) / 2 - 0.5px);
        margin-inline: var(--vaadin-gap-s, 0.5rem);
        background: var(--_connector-color);
    }

    :host([state='completed']) [part='connector'] {
        background: var(--_accent-color);
    }

    :host([theme~='completed-success'][state='completed']) [part='connector'] {
        background: var(--_completed-success-color);
    }

    :host([last]) [part='connector'] {
        display: none;
    }

    /*
     * From under the indicator to over the next one, whatever the height of the text, as far from them as the
     * connector of a horizontal row is from the next indicator
     */
    :host([orientation='vertical']) [part='connector'] {
        position: absolute;
        top: calc(var(--vaadin-padding-xs, 0.25rem) * 2 + var(--_indicator-size) + var(--vaadin-gap-s, 0.5rem));
        bottom: var(--vaadin-gap-s, 0.5rem);
        inset-inline-start: calc(var(--vaadin-padding-xs, 0.25rem) + var(--_indicator-size) / 2 - 0.5px);
        width: 1px;
        min-width: 0;
        height: auto;
        margin: 0;
    }

    :host([theme~='small']) {
        --_indicator-size: var(--jmix-stepper-indicator-size, 1.375rem);
        font-size: 0.875em;
    }

    @media (forced-colors: active) {
        [part='indicator'] {
            /* The icon takes the colour of the indicator, not the CanvasText Vaadin gives icons */
            --vaadin-icon-color: currentColor;
            border-color: CanvasText;
        }

        :host([state='current']) [part='indicator'],
        :host([state='completed']) [part='indicator'],
        :host([theme~='completed-success'][state='completed']) [part='indicator'] {
            /* Otherwise a Canvas backplate behind the number hides it */
            forced-color-adjust: none;
            background: Highlight;
            color: HighlightText;
        }

        :host([has-icon][state='completed']) [part='indicator']::before {
            border-color: Canvas;
            background: Highlight;
        }

        :host([has-icon][state='completed']) [part='indicator']::after {
            background: HighlightText;
        }

        :host([state='unavailable']) [part='button'],
        :host([disabled]) [part='button'] {
            color: GrayText;
        }

        :host([state='unavailable']) [part='indicator'],
        :host([disabled]) [part='indicator'] {
            border-color: GrayText;
        }

        :host([disabled][state='current']) [part='indicator'],
        :host([disabled][state='completed']) [part='indicator'] {
            background: GrayText;
            color: Canvas;
        }

        :host([disabled][has-icon][state='completed']) [part='indicator']::before {
            background: GrayText;
        }

        :host([disabled][has-icon][state='completed']) [part='indicator']::after {
            background: Canvas;
        }

        [part='connector'],
        :host([state='completed']) [part='connector'],
        :host([theme~='completed-success'][state='completed']) [part='connector'] {
            background: CanvasText;
        }
    }
`;
