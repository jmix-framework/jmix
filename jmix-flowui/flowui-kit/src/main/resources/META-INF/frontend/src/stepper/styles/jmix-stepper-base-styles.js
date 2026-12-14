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

export const stepperStyles = css`
    :host {
        display: flex;
        flex-direction: column;
        box-sizing: border-box;
        min-width: 0;
        min-height: 0;
    }

    :host([hidden]) {
        display: none !important;
    }

    :host([orientation='vertical']) {
        flex-direction: row;
    }

    /* The content before the steps: above them, or at the inline start in the vertical orientation */
    :host([theme~='content-before-steps']) {
        flex-direction: column-reverse;
    }

    :host([orientation='vertical'][theme~='content-before-steps']) {
        flex-direction: row-reverse;
    }

    /* The header, with the scroll buttons over its ends, on the middle line of the indicators */
    .header-container {
        --_jmix-stepper-indicator-center: calc(var(--vaadin-padding-xs, 0.25rem)
                + var(--jmix-stepper-indicator-size, 1.75rem) / 2);
        position: relative;
        display: flex;
        flex: none;
        min-width: 0;
    }

    :host([theme~='small']) .header-container {
        --_jmix-stepper-indicator-center: calc(var(--vaadin-padding-xs, 0.25rem)
                + var(--jmix-stepper-indicator-size, 1.375rem) / 2);
    }

    /* At most half of the width */
    :host([orientation='vertical']) .header-container {
        flex: 0 1 auto;
        max-width: 50%;
        min-height: 0;
    }

    /*
     * Scrolls when even the collapsed row of steps does not fit, with the scroll buttons instead of a scrollbar. The
     * clearance, as the scroll padding, keeps the current and the focused step clear of the buttons, and the current
     * step of a collapsed row gets no wider than the space between them.
     */
    [part='header'] {
        --_jmix-stepper-scroll-clearance: calc(var(--vaadin-icon-size, 1lh) + var(--vaadin-padding-xs, 0.25rem) * 2);
        display: flex;
        flex: 1 1 auto;
        align-items: flex-start;
        min-width: 0;
        overflow-x: auto;
        overflow-y: hidden;
        scrollbar-width: none;
        scroll-padding-inline: var(--_jmix-stepper-scroll-clearance);
        animation: jmix-stepper-smooth-scroll-after-first-render 1s both;
    }

    /* scrollbar-width needs Safari 18.2 */
    :host(:not([orientation='vertical'])) [part='header']::-webkit-scrollbar {
        display: none;
    }

    /*
     * The header takes the focus while it scrolls with header navigation off. The focus ring goes around it, where
     * the fade of its ends does not hide it.
     */
    [part='header']:focus-visible {
        outline: none;
    }

    .header-container:has(> [part='header']:focus-visible) {
        outline: var(--vaadin-focus-ring-width, 2px) solid var(--vaadin-focus-ring-color, currentColor);
        outline-offset: calc(var(--vaadin-focus-ring-width, 2px) * -1);
    }

    /* The room after the last step that lets the row scrolled to its end have a whole step after the back button */
    [part='header']::after {
        content: '';
        flex: none;
        width: var(--_jmix-stepper-end-space, 0px);
    }

    /* The first scroll to the current step is instant, the later ones are smooth */
    @keyframes jmix-stepper-smooth-scroll-after-first-render {
        100% {
            scroll-behavior: smooth;
        }
    }

    /* Scrolls with its scrollbar when the stepper is lower than its steps */
    :host([orientation='vertical']) [part='header'] {
        flex-direction: column;
        align-items: stretch;
        overflow-x: hidden;
        overflow-y: auto;
        scrollbar-width: thin;
    }

    /* Over the ends of the row, shown on the sides with steps out of view */
    [part='back-button'],
    [part='forward-button'] {
        position: absolute;
        z-index: 1;
        display: flex;
        align-items: flex-start;
        justify-content: center;
        box-sizing: border-box;
        height: 100%;
        padding-inline: var(--vaadin-padding-xs, 0.25rem);
        padding-top: calc(var(--_jmix-stepper-indicator-center) - var(--vaadin-icon-size, 1lh) / 2);
        background: var(--vaadin-background-color);
        cursor: var(--vaadin-clickable-cursor, pointer);
        opacity: 0;
        pointer-events: none;
        -webkit-tap-highlight-color: transparent;
        user-select: none;
        touch-action: manipulation;
    }

    [part='back-button'] {
        inset-inline-start: 0;
    }

    [part='forward-button'] {
        inset-inline-end: 0;
    }

    :host([overflow~='start']) [part='back-button'],
    :host([overflow~='end']) [part='forward-button'] {
        opacity: 1;
        pointer-events: auto;
    }

    [part='back-button']::before,
    [part='forward-button']::before {
        content: '';
        display: block;
        width: var(--vaadin-icon-size, 1lh);
        height: var(--vaadin-icon-size, 1lh);
        background: currentColor;
        mask: var(--_vaadin-icon-chevron-down) 50% / var(--vaadin-icon-visual-size, 100%) no-repeat;
        rotate: 90deg;
    }

    [part='forward-button']::before {
        rotate: -90deg;
    }

    :host([dir='rtl']) [part='back-button']::before,
    :host([dir='rtl']) [part='forward-button']::before {
        scale: 1 -1;
    }

    /* A column scrolls with its scrollbar, and a touch screen scrolls the row with a swipe */
    :host([orientation='vertical']) [part='back-button'],
    :host([orientation='vertical']) [part='forward-button'] {
        display: none;
    }

    @media (pointer: coarse) {
        [part='header'] {
            --_jmix-stepper-scroll-clearance: 0px;
        }

        [part='back-button'],
        [part='forward-button'] {
            display: none;
        }
    }

    /* The arrows are masks over a background, which forced colors would turn into Canvas */
    @media (forced-colors: active) {
        [part='back-button']::before,
        [part='forward-button']::before {
            background: CanvasText;
        }
    }

    /* The header scrolls to a step at once */
    @media (prefers-reduced-motion: reduce) {
        [part='header'] {
            animation: none;
        }
    }

    [part='content'] {
        display: flex;
        flex-direction: column;
        flex: 1 1 auto;
        min-width: 0;
        min-height: 0;
        overflow: auto;
        box-sizing: border-box;
        padding: var(--jmix-stepper-content-padding, var(--vaadin-padding-m, 1rem));
    }

    /* The content area takes the focus while it scrolls */
    [part='content']:focus-visible {
        outline: var(--vaadin-focus-ring-width, 2px) solid var(--vaadin-focus-ring-color, currentColor);
        outline-offset: calc(var(--vaadin-focus-ring-width, 2px) * -1);
    }

    /* The rest of the width, whichever step is current */
    :host([orientation='vertical']) [part='content'] {
        flex-basis: 0;
    }

    :host([theme~='no-padding']) [part='content'] {
        padding: 0;
    }
`;
