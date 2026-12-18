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

package test_support;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.internal.PendingJavaScriptInvocation;
import com.vaadin.flow.component.internal.UIInternals;
import com.vaadin.flow.component.internal.UIInternals.JavaScriptInvocation;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.markdown.Markdown;
import com.vaadin.flow.component.popover.Popover;
import com.vaadin.flow.component.shared.Tooltip;
import com.vaadin.flow.component.treegrid.TreeGrid;
import com.vaadin.flow.data.provider.hierarchy.HierarchicalDataProvider;
import com.vaadin.flow.data.provider.hierarchy.HierarchicalQuery;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.dom.Element;
import com.vaadin.flow.function.SerializablePredicate;
import com.vaadin.flow.internal.nodefeature.VirtualChildrenList;
import io.jmix.flowui.component.UiComponentUtils;
import io.jmix.flowui.fragment.Fragment;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.view.View;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class TestPermissionGrids {

    private static final String TOOLTIP_DATA_KEY = "tooltip";

    private TestPermissionGrids() {
    }

    /**
     * Returns the checkbox that the column renders for the item. The checkbox is created anew, as the grid creates it
     * when it shows the row, so it reflects the state of the permission at the time of the call.
     */
    public static Checkbox checkbox(Grid<?> grid, String columnKey, Object item) {
        return (Checkbox) cell(grid, columnKey, item);
    }

    /**
     * Returns the component that the column renders for the item. The component is created anew, as the grid creates
     * it when it shows the row.
     */
    public static Component cell(Grid<?> grid, String columnKey, Object item) {
        return getRenderer(grid, columnKey).createComponent(item);
    }

    /**
     * Returns the text of the tooltip of the component that the column renders for the item, such as a checkbox, or
     * {@code null} if it has none. A Markdown tooltip is returned as the text it shows, see
     * {@link #toShownText(String)}. Tooltips of the components inside it, such as badges, are not included, see
     * {@link #tooltips(Component)}.
     */
    public static String tooltip(Grid<?> grid, String columnKey, Object item) {
        return tooltip(cell(grid, columnKey, item));
    }

    /**
     * Returns the text the tooltip of the component shows, or {@code null} if it has none.
     */
    @Nullable
    public static String tooltip(Component component) {
        return getTooltip(component) instanceof Tooltip tooltip ? getShownText(tooltip) : null;
    }

    /**
     * Returns the Markdown of the tooltip of the component that the column renders for the item, or {@code null} if
     * it has none.
     *
     * @throws AssertionError if the tooltip is plain text
     */
    public static String tooltipMarkdown(Grid<?> grid, String columnKey, Object item) {
        return getTooltip(cell(grid, columnKey, item)) instanceof Tooltip tooltip ? getMarkdown(tooltip) : null;
    }

    /**
     * Returns the Markdown of the tooltips of the component and of its descendants, in document order.
     *
     * @throws AssertionError if any of the tooltips is plain text
     */
    public static List<String> markdownTooltips(Component component) {
        List<Tooltip> tooltips = new ArrayList<>();
        collectTooltips(component, tooltips);
        return tooltips.stream().map(TestPermissionGrids::getMarkdown).toList();
    }

    /**
     * Returns the popover that a cell opens, or {@code null} if it opens none.
     */
    @Nullable
    public static Popover popover(Component cell) {
        return ComponentUtil.getData(cell, Popover.class);
    }

    /**
     * Returns the Markdown of the popover that a {@code PopoverRenderer} adds to a cell it renders, or {@code null} if
     * it adds none. The renderer's popover joins the UI only when its cell is attached, so the cell is attached for the
     * time of the call.
     *
     * @throws AssertionError if the popover is plain text
     */
    @Nullable
    public static String rendererPopoverMarkdown(Component cell) {
        UI ui = UI.getCurrent();
        ui.add(cell);
        Popover popover = ui.getChildren()
                .filter(child -> child instanceof Popover candidate && candidate.getTarget() == cell)
                .map(Popover.class::cast)
                .findFirst()
                .orElse(null);
        try {
            if (popover == null) {
                return null;
            }
            Component content = popover.getChildren().findFirst().orElseThrow();
            if (!(content instanceof Markdown markdown)) {
                throw new AssertionError("Popover is plain text: " + content.getElement().getText());
            }
            return markdown.getContent();
        } finally {
            ui.remove(cell);
            if (popover != null) {
                popover.getElement().removeFromParent();
            }
        }
    }

    /**
     * Returns the text that a Markdown text of the permission tabs shows: without the markup of bold text, code and
     * line breaks, and without the backslashes that escape punctuation.
     */
    public static String toShownText(String markdown) {
        StringBuilder text = new StringBuilder();
        int i = 0;
        while (i < markdown.length()) {
            char c = markdown.charAt(i);
            if (c == '\\' && i + 1 < markdown.length()) {
                text.append(markdown.charAt(i + 1));
                i += 2;
            } else if (markdown.startsWith("**", i)) {
                i += 2;
            } else if (c == '`') {
                int fenceEnd = i;
                while (fenceEnd < markdown.length() && markdown.charAt(fenceEnd) == '`') {
                    fenceEnd++;
                }
                String fence = markdown.substring(i, fenceEnd);
                int close = markdown.indexOf(fence, fenceEnd);
                String code = markdown.substring(fenceEnd, close);
                if (code.length() > 2 && code.startsWith(" ") && code.endsWith(" ")) {
                    code = code.substring(1, code.length() - 1);
                }
                text.append(code);
                i = close + fence.length();
            } else {
                text.append(c);
                i++;
            }
        }
        return text.toString();
    }

    /**
     * Returns the component that the column shows for the item after the grid refreshes the item, as it does when
     * the row is selected: the current component if the renderer keeps it, otherwise a new one.
     */
    public static Component updateCell(Grid<?> grid, String columnKey, Component current, Object item) {
        return getRenderer(grid, columnKey).updateComponent(current, item);
    }

    /**
     * Returns the checkbox that the grid shows for the item now, unlike {@link #checkbox(Grid, String, Object)}, which
     * creates a new one. The grid is rendered first, as it is when the server responds to the browser. The grid must be
     * on the open tab and have the row in its first page.
     */
    public static Checkbox shownCheckbox(Grid<?> grid, String columnKey, Object item) {
        // The label names the column and the row, so it tells the checkboxes of a column apart.
        String label = checkbox(grid, columnKey, item).getAriaLabel().orElseThrow();
        List<Checkbox> checkboxes = shownCells(grid, columnKey).stream()
                .filter(Checkbox.class::isInstance)
                .map(Checkbox.class::cast)
                .filter(checkbox -> label.equals(checkbox.getAriaLabel().orElse(null)))
                .toList();
        if (checkboxes.size() != 1) {
            throw new AssertionError("Shown checkboxes labelled '" + label + "': " + checkboxes.size());
        }
        return checkboxes.get(0);
    }

    /**
     * Returns the components that the column of the grid shows now, in no particular order. The grid is rendered first,
     * see {@link #shownCheckbox(Grid, String, Object)}.
     */
    public static List<Component> shownCells(Grid<?> grid, String columnKey) {
        sendToBrowser(grid);

        // A component renderer keeps the components of the shown rows in a virtual child of the column.
        List<Component> cells = new ArrayList<>();
        Element column = Objects.requireNonNull(grid.getColumnByKey(columnKey)).getElement();
        column.getNode().getFeature(VirtualChildrenList.class).forEachChild(container ->
                Element.get(container).getChildren()
                        .forEach(cell -> cell.getComponent().ifPresent(cells::add)));
        return cells;
    }

    /**
     * Returns whether the grid has a cell tooltip, which a tooltip generator of the grid or of a column adds.
     */
    public static boolean hasCellTooltip(Grid<?> grid) {
        return grid.getElement().getChildren().anyMatch(child -> "tooltip".equals(child.getAttribute("slot")));
    }

    /**
     * Returns the texts of the tooltips of the component and of its descendants, in document order, a Markdown
     * tooltip as the text it shows. The tooltip handle that {@code Tooltip.forComponent} returns is read from the
     * component without creating one, so a component without a tooltip adds nothing.
     */
    public static List<String> tooltips(Component component) {
        List<Tooltip> tooltips = new ArrayList<>();
        collectTooltips(component, tooltips);
        return tooltips.stream().map(TestPermissionGrids::getShownText).toList();
    }

    /**
     * Returns the items that the grid shows, in the order it shows them.
     */
    public static <T> List<T> shownItems(Grid<T> grid) {
        return grid.getGenericDataView().getItems().toList();
    }

    /**
     * Returns the items that the tree grid shows when all of them are expanded, depth first: the items that pass its
     * filter and their ancestors.
     */
    public static <T> List<T> shownTreeItems(TreeGrid<T> grid) {
        List<T> items = new ArrayList<>();
        addShownChildren(grid.getDataProvider(), null, items);
        return items;
    }

    /**
     * Returns a component of a fragment declared in the view.
     */
    @SuppressWarnings("unchecked")
    public static <T extends Component> T fragmentComponent(View<?> view, String fragmentId, String componentId) {
        Fragment<?> fragment = UiTestUtils.getComponent(view, fragmentId);
        return (T) UiComponentUtils.getComponent(fragment, componentId);
    }

    /**
     * Does with the grid what a response of the server and the next request of the browser do.
     */
    private static void sendToBrowser(Grid<?> grid) {
        UIInternals internals = UI.getCurrentOrThrow().getInternals();
        internals.getStateTree().runExecutionsBeforeClientResponse();
        // Marks the grid as sent to the browser: until then, every rendering would create the cells anew.
        internals.getStateTree().collectChanges(change -> {
        });
        // The browser confirms each update of the rows. Until then, the grid remembers the rows it has removed.
        for (PendingJavaScriptInvocation pending : internals.dumpPendingJavaScriptInvocations()) {
            JavaScriptInvocation invocation = pending.getInvocation();
            if (pending.getOwner() == grid.getElement().getNode()
                    && invocation.getExpression().contains("$connector.confirm")) {
                invocation.getParameters().stream()
                        .filter(Integer.class::isInstance)
                        .forEach(updateId -> grid.getDataCommunicator().confirmUpdate((Integer) updateId));
            }
        }
    }

    private static void collectTooltips(Component component, List<Tooltip> tooltips) {
        // Tooltip.forComponent attaches the tooltip element to the UI only when the component is attached, which
        // cells that a test builds are not, so the handle is read from the component.
        if (getTooltip(component) instanceof Tooltip tooltip) {
            tooltips.add(tooltip);
        }
        component.getChildren().forEach(child -> collectTooltips(child, tooltips));
    }

    private static String getShownText(Tooltip tooltip) {
        String text = tooltip.getText();
        return text != null && isMarkdown(tooltip) ? toShownText(text) : text;
    }

    private static String getMarkdown(Tooltip tooltip) {
        if (!isMarkdown(tooltip)) {
            throw new AssertionError("Tooltip is plain text: " + tooltip.getText());
        }
        return tooltip.getText();
    }

    private static boolean isMarkdown(Tooltip tooltip) {
        // The tooltip has no getter for the flag that setMarkdown sets on its element.
        try {
            Field field = Tooltip.class.getDeclaredField("tooltipElement");
            field.setAccessible(true);
            return ((Element) field.get(tooltip)).getProperty("markdown", false);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot read the Markdown flag of a tooltip", e);
        }
    }

    private static Object getTooltip(Component component) {
        // Tooltip.forComponent and HasTooltip keep the tooltip handle as component data under this key.
        return ComponentUtil.getData(component, TOOLTIP_DATA_KEY);
    }

    private static <T> void addShownChildren(HierarchicalDataProvider<T, SerializablePredicate<T>> dataProvider,
                                             T parent, List<T> items) {
        for (T child : dataProvider.fetchChildren(new HierarchicalQuery<>(null, parent)).toList()) {
            items.add(child);
            addShownChildren(dataProvider, child, items);
        }
    }

    @SuppressWarnings("unchecked")
    private static ComponentRenderer<?, Object> getRenderer(Grid<?> grid, String columnKey) {
        Grid.Column<?> column = Objects.requireNonNull(grid.getColumnByKey(columnKey));
        return (ComponentRenderer<?, Object>) column.getRenderer();
    }
}
