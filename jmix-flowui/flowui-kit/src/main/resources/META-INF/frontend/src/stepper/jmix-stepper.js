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
import {announce} from '@vaadin/a11y-base/src/announce.js';
import {defineCustomElement} from '@vaadin/component-base/src/define.js';
import {ElementMixin} from '@vaadin/component-base/src/element-mixin.js';
import {PolylitMixin} from '@vaadin/component-base/src/polylit-mixin.js';
import {LumoInjectionMixin} from '@vaadin/vaadin-themable-mixin/lumo-injection-mixin.js';
import {ThemableMixin} from '@vaadin/vaadin-themable-mixin/vaadin-themable-mixin.js';
import {stepperStyles} from './styles/jmix-stepper-base-styles.js';
import './jmix-step.js';

/**
 * `<jmix-stepper>` shows the headers of its steps and the content of the current step.
 *
 * Slots:
 * - `steps` — the `<jmix-step>` header items.
 * - default — the content of the current step. The server moves the content of the other steps to the
 *   `inactive` slot, which is not rendered.
 *
 * The component never changes the current step. A click, Enter or Space on a completed or visited step dispatches
 * `jmix-stepper-step-click` with `detail.index` — the index of the step among all `<jmix-step>` children — and
 * the server decides. Arrow keys move the focus between the steps that are not unavailable; the header is a single
 * tab stop, which follows the focused step and returns to the current step when the focus leaves the header.
 *
 * With `headerNavigationEnabled` off, the server's choice, the steps only show their states: they are read-only, not
 * buttons and not tab stops, and the header ignores clicks and keys on them. The header itself is a tab stop while
 * it scrolls, so that keyboard users can scroll it with the arrow keys.
 *
 * In horizontal orientation the labels of the steps other than the current one collapse when the row of steps does
 * not fit. The current step keeps its label, which ends with an ellipsis only when the stepper is narrower than the
 * step between the scroll buttons, and the collapsed row keeps the height of the expanded one, so that the header does
 * not get lower on a step without a description.
 *
 * When even the collapsed row does not fit, the header scrolls like `vaadin-tabs`: it hides its scrollbar and shows a
 * scroll button on each side with steps out of view, except on touch screens. A press scrolls by about half of the
 * width, to where a whole step follows the back button. The current step and a focused one stay clear of the buttons,
 * as far as the `scroll-padding` of the header, which the theme sets; when they come into view at the end, the row
 * goes on to where a whole step follows the back button too.
 *
 * In vertical orientation the column of steps takes at most half of the width and wraps long labels, and it scrolls
 * the current step into view when the stepper is lower than its steps.
 *
 * The `overflow` attribute holds the sides of the header with steps out of view: `start`, `end`, or both.
 *
 * When another step becomes current, a screen reader learns it: a focused step header is read as it is; when the
 * change hides the focused element — the Next button hides on the last step — the current step gets the focus;
 * otherwise the component announces `announcementTemplate`, set by the server, with `{number}`, `{count}` and
 * `{label}` filled in, or `unlabeledAnnouncementTemplate` for a step without a label and a description. A change
 * made while nothing has the focus leaves the focus where it is.
 *
 * The steps of a disabled stepper, which Flow marks with the `disabled` attribute, ignore clicks and keys.
 *
 * `accessibleName` names the list of steps; `accessibleNameRef` is the id of an element whose text names it.
 *
 * The content area is a tab stop while it scrolls, so that keyboard users can scroll a step without fields.
 *
 * Parts: `header`, `back-button`, `forward-button`, `content`.
 *
 * @fires {CustomEvent} jmix-stepper-step-click - Fired when the user selects a completed or visited step.
 */
class JmixStepper extends ElementMixin(ThemableMixin(PolylitMixin(LumoInjectionMixin(LitElement)))) {

    /**
     * Fired when the user clicks a completed or visited step, or presses Enter or Space on it.
     * `detail.index` is the index of the step among all `<jmix-step>` children.
     * @event jmix-stepper-step-click
     */

    static get is() {
        return 'jmix-stepper';
    }

    static get styles() {
        return [stepperStyles];
    }

    static get properties() {
        return {
            orientation: {
                type: String,
                value: 'horizontal',
                reflectToAttribute: true
            },
            _collapsed: {
                type: Boolean,
                value: false
            },
            announcementTemplate: {
                type: String
            },
            unlabeledAnnouncementTemplate: {
                type: String
            },
            accessibleName: {
                type: String
            },
            accessibleNameRef: {
                type: String
            },
            headerNavigationEnabled: {
                type: Boolean,
                value: true
            }
        };
    }

    static get observers() {
        return [
            '__updateSteps(orientation, _collapsed, headerNavigationEnabled)',
            '__updateLabelledBy(accessibleNameRef)',
            '__onHeaderNavigationChange(headerNavigationEnabled)'
        ];
    }

    constructor() {
        super();

        this.__stepObserver = new MutationObserver((records) => this.__onStepMutations(records));
        this.__contentObserver = new ResizeObserver(() => this.__updateContentTabStop());
        this.__onDocumentFocusOut = this.__onDocumentFocusOut.bind(this);
        this.__onDocumentFocusIn = this.__onDocumentFocusIn.bind(this);
        this.addEventListener('jmix-step-text-changed', (event) => {
            // A step of a nested stepper is not one of this header's steps
            if (event.target.parentElement === this) {
                this.__requestCollapseCheck();
            }
        });
    }

    render() {
        return html`
            <div class="header-container">
                ${this.__renderScrollButton('back-button')}
                <div part="header" role="list" aria-label="${this.accessibleName || nothing}"
                     @click="${this.__onClick}" @keydown="${this.__onKeyDown}" @focusin="${this.__onFocusIn}"
                     @focusout="${this.__onFocusOut}" @scroll="${this.__updateOverflow}">
                    <slot name="steps" @slotchange="${this.__onStepsChange}"></slot>
                </div>
                ${this.__renderScrollButton('forward-button')}
            </div>
            <div part="content">
                <slot @slotchange="${this.__onContentChange}"></slot>
            </div>
        `;
    }

    /**
     * A scroll button is not a tab stop, like the ones of `vaadin-tabs`: the arrow keys move the focus to the steps
     * out of view.
     * @private
     */
    __renderScrollButton(part) {
        return html`
            <div part="${part}" aria-hidden="true"
                 @pointerdown="${this.__onScrollButtonPointerDown}" @pointerup="${this.__stopScrollRepeat}"
                 @pointerleave="${this.__stopScrollRepeat}" @pointercancel="${this.__stopScrollRepeat}"
                 @click="${this.__onScrollButtonClick}"></div>
        `;
    }

    firstUpdated() {
        super.firstUpdated();

        this.__resizeObserver = new ResizeObserver(() => {
            this.__updateCollapsed();
            this.__requestScrollUpdate();
        });
        this.__resizeObserver.observe(this.__getHeader());

        this.__themeObserver = new MutationObserver(() => {
            this.__updateSteps();
            // A theme variant can change the size of the steps, and so the width and the height of the expanded row
            this.__requestCollapseCheck();
        });
        this.__themeObserver.observe(this, {attributes: true, attributeFilter: ['theme']});

        this.__updateLabelledBy(this.accessibleNameRef);
        this.__observeContent();
    }

    disconnectedCallback() {
        super.disconnectedCallback();

        if (this.__resizeObserver) {
            this.__resizeObserver.disconnect();
        }
        if (this.__themeObserver) {
            this.__themeObserver.disconnect();
        }
        this.__stepObserver.disconnect();
        this.__contentObserver.disconnect();
        this.__stopScrollRepeat();
        document.removeEventListener('focusout', this.__onDocumentFocusOut, true);
        document.removeEventListener('focusin', this.__onDocumentFocusIn, true);
        this.__lastFocus = undefined;
        this.__focusLoss = undefined;
    }

    connectedCallback() {
        super.connectedCallback();

        if (this.__resizeObserver) {
            this.__resizeObserver.observe(this.__getHeader());
        }
        if (this.__themeObserver) {
            this.__themeObserver.observe(this, {attributes: true, attributeFilter: ['theme']});
        }
        this.__observeSteps();
        this.__observeContent();
        document.addEventListener('focusout', this.__onDocumentFocusOut, true);
        document.addEventListener('focusin', this.__onDocumentFocusIn, true);
    }

    /** @private */
    __onContentChange() {
        this.__observeContent();
    }

    /**
     * Watches the size of the content area and of the content of the current step: either can make the area scroll.
     * @private
     */
    __observeContent() {
        const content = this.__getContent();
        if (!content) {
            return;
        }

        this.__contentObserver.disconnect();
        this.__contentObserver.observe(content);
        content.querySelector('slot').assignedElements().forEach((element) => this.__contentObserver.observe(element));
    }

    /**
     * Keyboard users scroll an area that has the focus, so the content area is a tab stop while it scrolls.
     * @private
     */
    __updateContentTabStop() {
        const content = this.__getContent();
        if (!content) {
            return;
        }

        const scrolls = content.scrollHeight > content.clientHeight || content.scrollWidth > content.clientWidth;
        if (scrolls) {
            content.setAttribute('tabindex', '0');
        } else {
            content.removeAttribute('tabindex');
        }
    }

    /** @private */
    __getContent() {
        return this.shadowRoot && this.shadowRoot.querySelector('[part="content"]');
    }

    /**
     * The list of steps is in the shadow root: an id reference cannot cross it, an element reference can.
     * @private
     */
    __updateLabelledBy(accessibleNameRef) {
        const header = this.__getHeader();
        if (!header) {
            return;
        }

        const root = this.getRootNode();
        const label = accessibleNameRef && root.getElementById ? root.getElementById(accessibleNameRef) : null;
        header.ariaLabelledByElements = label ? [label] : null;
    }

    /** @private */
    __getHeader() {
        return this.shadowRoot.querySelector('[part="header"]');
    }

    /** @private */
    __getSteps() {
        return [...this.querySelectorAll(':scope > jmix-step')];
    }

    /** @private */
    __findStep(event) {
        return event.composedPath().find((node) => node.localName === 'jmix-step' && node.parentElement === this);
    }

    /**
     * Returns the step whose button is in the event path: a click on the connector is not a click on the step.
     * @private
     */
    __findStepButtonTarget(event) {
        const step = this.__findStep(event);
        const button = event.composedPath().find((node) => node.getAttribute && node.getAttribute('part') === 'button');
        return step && button && button.getRootNode().host === step ? step : undefined;
    }

    /** @private */
    __onStepsChange() {
        if (!this.__currentStep) {
            // The initial current step, from the property: its attribute may be reflected before the observer starts
            this.__currentStep = this.__getSteps().find((step) => !step.hidden && step.state === 'current');
        }

        this.__observeSteps();
        this.__updateSteps();
        this.__updateTabStops();
        this.__requestCollapseCheck();
    }

    /** @private */
    __observeSteps() {
        this.__stepObserver.disconnect();
        this.__getSteps().forEach((step) => this.__stepObserver.observe(step, {
            attributes: true,
            attributeFilter: ['hidden', 'state']
        }));
    }

    /** @private */
    __onStepMutations(records) {
        if (records.some((record) => record.attributeName === 'hidden')) {
            this.__requestCollapseCheck();
        }

        if (records.some((record) => record.attributeName === 'state')) {
            this.__updateTabStops();
            // Taken right after the update that changed the step, which may have hidden the focused element: not every
            // browser fires focusout then
            const focusStranded = this.__isFocusStranded();
            requestAnimationFrame(() => {
                // The current step keeps its label in a collapsed row, so the row may get longer or shorter
                this.__updateEndSpace();
                this.__scrollCurrentStepIntoView();
                this.__updateOverflow();
                this.__onCurrentStepChange(focusStranded);
            });
        }
    }

    /**
     * Tells a screen reader that another step became current. The first current step is the initial state, not a
     * change.
     * @private
     */
    __onCurrentStepChange(focusStranded) {
        const focusLost = !!this.__focusLoss || focusStranded;
        this.__focusLoss = undefined;

        const current = this.__getSteps().find((step) => !step.hidden && step.state === 'current');
        const previous = this.__currentStep;
        this.__currentStep = current;
        if (!current || !previous || current === previous) {
            return;
        }

        if (this.__getSteps().some((step) => !step.hidden && step.matches(':focus-within'))) {
            // The screen reader reads the focused step header itself
            return;
        }

        if (focusLost) {
            // The update that changed the step hid the focused element, e.g. Next on the last step
            current.focus();
            return;
        }

        this.__announce(current);
    }

    /**
     * Remembers that an element lost the focus to nothing because the page hid, disabled or removed it, for the step
     * change that the same update brings. The memory ends with the next frame; a focus that the user moves away, and
     * a change made while nothing has the focus, leave the focus where it is.
     * @private
     */
    __onDocumentFocusOut(event) {
        if (!event.relatedTarget && this.__canHoldFocus(event.target)) {
            // The user moved the focus to nothing: a later step change leaves it there
            this.__lastFocus = undefined;
        }

        if (event.relatedTarget || this.__canHoldFocus(event.target)) {
            return;
        }

        const loss = {};
        this.__focusLoss = loss;
        requestAnimationFrame(() => requestAnimationFrame(() => {
            if (this.__focusLoss === loss) {
                this.__focusLoss = undefined;
            }
        }));
    }

    /**
     * Remembers the element that took the focus, for a browser that later moves the focus from it to the body
     * without a focusout event, when the page hides it.
     * @private
     */
    __onDocumentFocusIn(event) {
        this.__lastFocus = new WeakRef(event.composedPath()[0] || event.target);
    }

    /**
     * Whether the focused element can no longer hold the focus, because the page hid, disabled or removed it: the
     * focused element itself, or the one that had the focus before the browser moved it to the body.
     * @private
     */
    __isFocusStranded() {
        let active = document.activeElement;
        while (active && active.shadowRoot && active.shadowRoot.activeElement) {
            active = active.shadowRoot.activeElement;
        }
        if (active && active !== document.body) {
            return !this.__canHoldFocus(active);
        }

        const last = this.__lastFocus && this.__lastFocus.deref();
        return !!last && !this.__canHoldFocus(last);
    }

    /** @private */
    __canHoldFocus(element) {
        return element.isConnected && !element.hasAttribute('disabled') && element.getClientRects().length > 0;
    }

    /** @private */
    __announce(step) {
        if (!this.announcementTemplate) {
            return;
        }

        const label = step.label || step.description || '';
        const values = {number: step.number, count: this.__getSteps().filter((s) => !s.hidden).length, label};
        // A template of its own for a step without a label: cutting {label} out of a sentence depends on the language
        const template = !label && this.unlabeledAnnouncementTemplate
            ? this.unlabeledAnnouncementTemplate
            : this.announcementTemplate;
        // One pass with a function: the label goes in as it is, its $ patterns and braces are not replaced
        announce(template.replace(/\{(number|count|label)\}/g, (placeholder, name) => values[name]));
    }

    /**
     * Makes the focused step the tab stop of the header, or the current step when the focus is elsewhere. Without
     * header navigation no step is a tab stop.
     * @private
     */
    __updateTabStops() {
        const steps = this.__getSteps().filter((step) => !step.hidden);
        const target = this.headerNavigationEnabled
            ? steps.find((step) => step.matches(':focus-within')) || steps.find((step) => step.state === 'current')
            : undefined;
        this.__getSteps().forEach((step) => {
            step.tabbable = step === target;
        });
    }

    /**
     * Scrolls a focused step clear of the scroll buttons: the browser scrolls to the focus without regard to them.
     * @private
     */
    __onFocusIn(event) {
        const step = this.__findStep(event);
        if (step) {
            // A step the user clicked becomes the tab stop, as one the arrow keys moved the focus to
            this.__updateTabStops();
            // After the browser's own scrolling to the focus
            requestAnimationFrame(() => this.__scrollStepIntoView(step));
        }
    }

    /** @private */
    __onFocusOut() {
        // The focus has already left the step here, so the current step becomes the tab stop again,
        // unless an arrow key moves the focus to another step right after
        this.__updateTabStops();
    }

    /**
     * Checks again whether the labels fit, after a step was added, hidden, shown or relabeled: the header's own
     * size does not change then.
     * @private
     */
    __requestCollapseCheck() {
        if (this.__collapseCheckRequested) {
            return;
        }

        this.__collapseCheckRequested = true;
        Promise.resolve().then(() => {
            this.__collapseCheckRequested = false;
            return this.__checkCollapsed();
        });
    }

    /**
     * A column of steps does not collapse, but whether it scrolls changes with its steps too: the header of a stepper
     * with a fixed height keeps its size then, so no resize brings the scroll state up to date.
     * @private
     */
    async __checkCollapsed() {
        if (this.orientation === 'horizontal' && this._collapsed) {
            // Expand to measure the row the steps need now; the result is applied before the next paint
            this._collapsed = false;
            await this.updateComplete;
            await Promise.all(this.__getSteps().map((step) => step.updateComplete));
        }

        this.__updateCollapsed();
        this.__requestScrollUpdate();
    }

    /**
     * Brings the current step into view and marks the sides with steps out of view once the layout is done.
     * @private
     */
    __requestScrollUpdate() {
        requestAnimationFrame(() => {
            this.__updateEndSpace();
            this.__scrollCurrentStepIntoView();
            this.__updateOverflow();
        });
    }

    /**
     * Leaves room after the last step, less than a step, so that the row scrolled to its end has a whole step after
     * the back button, as everywhere else the buttons scroll it to.
     * @private
     */
    __updateEndSpace() {
        const header = this.__getHeader();
        if (!header) {
            return;
        }

        let space = 0;
        const steps = this.__getSteps().filter((step) => !step.hidden);
        if (this.orientation === 'horizontal' && steps.length) {
            const row = this.__measureRow();
            const position = Math.abs(header.scrollLeft);
            const rowEnd = Math.max(...steps.map((step) => row.inline(step.getBoundingClientRect()).end)) + position;
            const range = rowEnd - row.width;
            const ends = row.stops.map((stop) => stop + position).filter((stop) => stop >= range - 0.5);
            if (range > 1 && ends.length) {
                space = Math.max(0, Math.min(...ends) - range);
            }
        }

        if (Math.abs(space - (this.__endSpace || 0)) > 0.5) {
            this.__endSpace = space;
            header.style.setProperty('--_jmix-stepper-end-space', `${space}px`);
        }
    }

    /** @private */
    __scrollCurrentStepIntoView() {
        const current = this.__getSteps().find((step) => !step.hidden && step.state === 'current');
        if (current) {
            this.__scrollStepIntoView(current);
        }
    }

    /** @private */
    __scrollStepIntoView(step) {
        const header = this.__getHeader();
        if (!header || step.hidden || step.parentElement !== this) {
            return;
        }

        const headerRect = header.getBoundingClientRect();
        const stepRect = step.getBoundingClientRect();
        if (this.orientation === 'vertical') {
            if (stepRect.top < headerRect.top) {
                header.scrollBy({top: stepRect.top - headerRect.top});
            } else if (stepRect.bottom > headerRect.bottom) {
                header.scrollBy({top: stepRect.bottom - headerRect.bottom});
            }
            return;
        }

        const row = this.__measureRow();
        const target = row.inline(stepRect);
        if (target.end - target.start > row.clearEnd - row.clearStart) {
            // Only a very narrow stepper has no room for the step between the buttons: centered, it stays between them
            this.__scrollRowBy(row, (target.start + target.end - row.width) / 2);
        } else if (target.start < row.clearStart) {
            this.__scrollRowBy(row, target.start - row.clearStart);
        } else if (target.end > row.clearEnd) {
            // On to where a whole step follows the back button, as long as this step stays between the buttons
            const needed = target.end - row.clearEnd;
            const furthest = target.start - row.clearStart;
            const stops = row.stops.filter((stop) => stop >= needed - 0.5 && stop <= furthest + 0.5);
            this.__scrollRowBy(row, stops.length ? Math.min(...stops) : needed);
        }
    }

    /**
     * Measures the row from the inline start of the header. The scroll buttons and the faded ends cover the ends of
     * the row; the theme sets how much with the scroll padding of the header, and the steps come to rest between
     * `clearStart` and `clearEnd`. `stops` are the distances to scroll by, toward the inline end, that bring the start
     * of a step to `clearStart`.
     * @private
     */
    __measureRow() {
        const header = this.__getHeader();
        const rtl = this.getAttribute('dir') === 'rtl';
        const headerRect = header.getBoundingClientRect();
        const style = getComputedStyle(header);
        const paddingLeft = parseFloat(style.scrollPaddingLeft) || 0;
        const paddingRight = parseFloat(style.scrollPaddingRight) || 0;
        const inline = (rect) => rtl
            ? {start: headerRect.right - rect.right, end: headerRect.right - rect.left}
            : {start: rect.left - headerRect.left, end: rect.right - headerRect.left};
        const clearStart = rtl ? paddingRight : paddingLeft;
        const stops = this.__getSteps()
            .filter((step) => !step.hidden)
            .map((step) => inline(step.getBoundingClientRect()).start - clearStart);

        return {
            header,
            rtl,
            inline,
            stops,
            width: headerRect.width,
            clearStart,
            clearEnd: headerRect.width - (rtl ? paddingLeft : paddingRight)
        };
    }

    /**
     * Scrolls the row by an inline distance: a positive one moves the steps toward the inline start.
     * @private
     */
    __scrollRowBy(row, distance) {
        row.header.scrollBy({left: row.rtl ? -distance : distance});
    }

    /**
     * Sets the `overflow` attribute to the sides of the header with steps out of view, like the one of `vaadin-tabs`.
     * @private
     */
    __updateOverflow() {
        const header = this.__getHeader();
        if (!header) {
            return;
        }

        const vertical = this.orientation === 'vertical';
        // The distance from the start of the steps: scrollLeft runs from 0 to negative values in RTL
        const position = Math.abs(vertical ? header.scrollTop : header.scrollLeft);
        const range = vertical
            ? header.scrollHeight - header.clientHeight
            : header.scrollWidth - header.clientWidth;

        // A pixel of tolerance: a scroll position can be fractional, and Chromium reports it off by one in RTL
        const sides = [];
        if (position > 1) {
            sides.push('start');
        }
        if (position < range - 1) {
            sides.push('end');
        }

        if (sides.length) {
            this.setAttribute('overflow', sides.join(' '));
        } else {
            this.removeAttribute('overflow');
        }

        // Without header navigation no step takes the focus, so the header does while it scrolls, for the arrow keys
        const tabStop = !this.headerNavigationEnabled && range > 1;
        if (tabStop && !header.hasAttribute('tabindex')) {
            header.setAttribute('tabindex', '0');
        } else if (!tabStop && header.hasAttribute('tabindex')) {
            header.removeAttribute('tabindex');
        }
    }

    /**
     * A press scrolls the row by half of its width and keeps scrolling while the button is held, like the scroll
     * buttons of `vaadin-tabs`.
     * @private
     */
    __onScrollButtonPointerDown(event) {
        if (event.button !== 0) {
            return;
        }

        const forward = event.currentTarget.getAttribute('part') === 'forward-button';
        this.__stopScrollRepeat();
        this.__scrollRow(forward);
        this.__scrollRepeat = setInterval(() => this.__scrollRow(forward), 300);
    }

    /**
     * A click without a press, such as `click()` from a script, scrolls once: a press has scrolled already.
     * @private
     */
    __onScrollButtonClick(event) {
        if (event.detail === 0) {
            this.__scrollRow(event.currentTarget.getAttribute('part') === 'forward-button');
        }
    }

    /** @private */
    __stopScrollRepeat() {
        clearInterval(this.__scrollRepeat);
        this.__scrollRepeat = undefined;
    }

    /**
     * Scrolls the row by about half of its width, to where a whole step follows the back button.
     * @private
     */
    __scrollRow(forward) {
        const row = this.__measureRow();
        const wanted = (forward ? 1 : -1) * row.width / 2;
        const stops = row.stops.filter((stop) => forward ? stop > 1 : stop < -1);
        const distance = stops.length
            ? stops.reduce((best, stop) => Math.abs(stop - wanted) < Math.abs(best - wanted) ? stop : best)
            : wanted;
        this.__scrollRowBy(row, distance);
    }

    /** @private */
    __updateSteps() {
        const theme = this.getAttribute('theme');
        this.__getSteps().forEach((step) => {
            step.orientation = this.orientation;
            step.collapsed = this._collapsed;
            step.readonly = !this.headerNavigationEnabled;
            if (theme) {
                step.setAttribute('theme', theme);
            } else {
                step.removeAttribute('theme');
            }
        });
    }

    /** @private */
    __updateCollapsed() {
        const header = this.__getHeader();
        if (!header || this.orientation !== 'horizontal') {
            this._collapsed = false;
            if (header) {
                header.style.minHeight = '';
            }
            return;
        }

        if (this._collapsed) {
            // Expand again once the header is as wide as the expanded row needed.
            if (header.clientWidth >= this.__expandedWidth) {
                this._collapsed = false;
                header.style.minHeight = '';
            }
            return;
        }

        // The room after the last step does not count
        const rowWidth = header.scrollWidth - (this.__endSpace || 0);
        header.style.minHeight = '';
        if (rowWidth > header.clientWidth) {
            this.__expandedWidth = rowWidth;
            // A collapsed row shows the text of the current step only. It keeps the height of the expanded row, so
            // that the header does not get lower on a step without a description.
            header.style.minHeight = `${header.getBoundingClientRect().height}px`;
            this._collapsed = true;
        }
    }

    /** @private */
    __onClick(event) {
        const step = this.__findStepButtonTarget(event);
        if (step) {
            this.__requestStep(step);
        }
    }

    /** @private */
    __onHeaderNavigationChange() {
        this.__updateTabStops();
        this.__updateOverflow();
    }

    /** @private */
    __onKeyDown(event) {
        const step = this.__findStep(event);
        // Without header navigation the arrow keys scroll the header, as the browser does
        if (!this.headerNavigationEnabled || !step || event.altKey || event.shiftKey || event.ctrlKey
            || event.metaKey) {
            return;
        }

        if (event.key === 'Enter' || event.key === ' ') {
            event.preventDefault();
            this.__requestStep(step);
            return;
        }

        const delta = this.__getFocusDelta(event.key);
        if (delta === 0) {
            return;
        }

        event.preventDefault();
        const focusable = this.__getSteps().filter((s) => !s.hidden && !s.disabled && s.state !== 'unavailable');
        const index = focusable.indexOf(step);
        if (index >= 0) {
            // The header scrolls the step into view itself, in one smooth move
            focusable[(index + delta + focusable.length) % focusable.length].focus({preventScroll: true});
            this.__updateTabStops();
        }
    }

    /** @private */
    __getFocusDelta(key) {
        if (this.orientation === 'vertical') {
            return key === 'ArrowDown' ? 1 : key === 'ArrowUp' ? -1 : 0;
        }
        const rtl = this.getAttribute('dir') === 'rtl';
        if (key === (rtl ? 'ArrowLeft' : 'ArrowRight')) {
            return 1;
        }
        return key === (rtl ? 'ArrowRight' : 'ArrowLeft') ? -1 : 0;
    }

    /** @private */
    __requestStep(step) {
        if (!this.headerNavigationEnabled || step.hidden || step.disabled
            || (step.state !== 'completed' && step.state !== 'visited')) {
            return;
        }
        this.dispatchEvent(new CustomEvent('jmix-stepper-step-click', {
            detail: {index: this.__getSteps().indexOf(step)}
        }));
    }
}

defineCustomElement(JmixStepper);
