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

import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.GridSortOrder;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.provider.SortDirection;
import com.vaadin.flow.data.renderer.Renderer;
import com.vaadin.flow.data.renderer.TextRenderer;
import io.jmix.core.Messages;
import io.jmix.core.Metadata;
import io.jmix.core.Sort;
import io.jmix.core.annotation.Internal;
import io.jmix.flowui.DialogWindows;
import io.jmix.flowui.action.ObservableBaseAction;
import io.jmix.flowui.component.UiComponentUtils;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.component.grid.renderer.PopoverRenderer;
import io.jmix.flowui.fragment.Fragment;
import io.jmix.flowui.fragment.FragmentDescriptor;
import io.jmix.flowui.kit.action.Action;
import io.jmix.flowui.kit.action.ActionPerformedEvent;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.kit.component.dropdownbutton.DropdownButton;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.model.DataContext;
import io.jmix.flowui.util.RemoveOperation;
import io.jmix.flowui.view.DialogWindow;
import io.jmix.flowui.view.Install;
import io.jmix.flowui.view.StandardDetailView;
import io.jmix.flowui.view.StandardOutcome;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.Supply;
import io.jmix.flowui.view.View;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.security.model.ResourcePolicy;
import io.jmix.security.model.ResourcePolicyEffect;
import io.jmix.security.model.ResourcePolicyModel;
import io.jmix.security.model.ResourcePolicyType;
import io.jmix.securityflowui.model.DefaultResourcePolicyGroupResolver;
import io.jmix.securityflowui.view.resourcepolicy.MultipleResourcePolicyModelCreateView;
import io.jmix.securityflowui.view.resourcepolicy.ResourcePolicyModelDetailView;
import io.jmix.securityflowui.view.resourcerole.ResourcePolicyTypeProvider;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The Other tab of the resource role editor: the policies of the role that no other tab shows as a cell, with a
 * description of the reason for each. Policies of types that have no tab of their own are created and edited here.
 */
@Internal
@FragmentDescriptor("other-policies-fragment.xml")
public class OtherPoliciesFragment extends Fragment<VerticalLayout> implements PermissionFragment {

    protected static final String GENERIC_POLICY_ITEM_ID = "genericPolicy";
    protected static final String PROVIDER_ITEM_ID_PREFIX = "createPolicy_";
    protected static final String POPOVER_CELL_CLASS_NAME = "jmix-popover-renderer-button";

    @ViewComponent
    protected JmixButton createButton;
    @ViewComponent
    protected DropdownButton createMenuButton;
    @ViewComponent
    protected DataGrid<ResourcePolicyModel> otherPoliciesGrid;
    @ViewComponent("otherPoliciesGrid.edit")
    protected Action editAction;
    @ViewComponent("otherPoliciesGrid.remove")
    protected Action removeAction;

    @ViewComponent
    protected CollectionContainer<ResourcePolicyModel> otherPoliciesDc;

    @Autowired
    protected Messages messages;
    @Autowired
    protected Metadata metadata;
    @Autowired
    protected DialogWindows dialogWindows;
    @Autowired
    protected DefaultResourcePolicyGroupResolver groupResolver;
    @Autowired
    protected RemoveOperation removeOperation;
    @Autowired(required = false)
    protected List<ResourcePolicyTypeProvider> resourcePolicyTypeProviders;

    @Nullable
    protected PermissionContext context;
    @Nullable
    protected OtherPolicyClassifier classifier;
    @Nullable
    protected List<OtherPolicy> listedPolicies;

    /**
     * A policy of the grid with all that its row shows, which an edit of the policy in place changes.
     */
    protected record OtherPolicy(ResourcePolicyModel policy, @Nullable String type, @Nullable String resource,
                                 @Nullable String action, @Nullable String effect, OtherPolicyReason reason) {
    }

    @Subscribe
    public void onReady(ReadyEvent event) {
        initCreateMenu();
    }

    @Subscribe(id = "createButton", subject = "clickListener")
    public void onCreateButtonClick(ClickEvent<JmixButton> event) {
        createGenericPolicy();
    }

    @Subscribe("otherPoliciesGrid.edit")
    public void onOtherPoliciesGridEdit(ActionPerformedEvent event) {
        Set<ResourcePolicyModel> selected = otherPoliciesGrid.getSelectedItems();
        if (selected.size() == 1) {
            edit(selected.iterator().next());
        }
    }

    @Install(to = "otherPoliciesGrid.edit", subject = "enabledRule")
    public boolean otherPoliciesGridEditEnabledRule() {
        return otherPoliciesGrid.getSelectedItems().size() == 1;
    }

    @Subscribe("otherPoliciesGrid.remove")
    public void onOtherPoliciesGridRemove(ActionPerformedEvent event) {
        removeSelected();
    }

    @Supply(to = "otherPoliciesGrid.effect", subject = "renderer")
    public Renderer<ResourcePolicyModel> otherPoliciesGridEffectRenderer() {
        return new TextRenderer<>(this::getEffectText);
    }

    @Supply(to = "otherPoliciesGrid.description", subject = "renderer")
    public Renderer<ResourcePolicyModel> otherPoliciesGridDescriptionRenderer() {
        // The cell cuts a long description, and a click on it opens the whole description in a popover.
        return new PopoverRenderer<>(this::getDescriptionMarkdown, this::createDescriptionCell)
                .withMarkdown(true);
    }

    @NullMarked
    @Override
    public void setPermissionContext(PermissionContext context) {
        this.context = context;
        classifier = new OtherPolicyClassifier(context.targets(), messages, context.policyTypeTabs());

        // What the user may not do is disabled, not hidden, so that the layout does not depend on the rights.
        PolicyAccess policyAccess = context.policyAccess();
        createButton.setEnabled(policyAccess.create());
        createMenuButton.setEnabled(policyAccess.create());
        editAction.setEnabled(policyAccess.update());
        removeAction.setEnabled(policyAccess.delete());
        listedPolicies = null;
        refresh();
    }

    /**
     * Lists the policies again, so that a policy a permission tab shows after a change leaves the tab at once. The grid
     * is left alone when its rows stay the same.
     */
    @Override
    public void refresh() {
        if (context == null) {
            return;
        }

        List<OtherPolicy> otherPolicies = new ArrayList<>();
        for (ResourcePolicyModel policy : getContainer().getItems()) {
            OtherPolicyReason reason = getReason(policy);
            if (reason != null) {
                otherPolicies.add(new OtherPolicy(policy, policy.getType(), policy.getResource(), policy.getAction(),
                        policy.getEffect(), reason));
            }
        }
        // Most changes are made on the other tabs and concern no policy listed here. Setting the same items would
        // create all the cells of the grid anew.
        if (otherPolicies.equals(listedPolicies)) {
            return;
        }
        listedPolicies = otherPolicies;
        otherPoliciesDc.setItems(otherPolicies.stream().map(OtherPolicy::policy).toList());
        restoreSortOrder();
    }

    /**
     * Sorts the listed policies as the user has sorted the grid. The policies come in the order of the role, and the
     * grid does not sort them again by itself, since its sort order has not changed.
     */
    protected void restoreSortOrder() {
        List<Sort.Order> orders = new ArrayList<>();
        for (GridSortOrder<ResourcePolicyModel> sortOrder : otherPoliciesGrid.getSortOrder()) {
            // The sortable columns show the attributes of a policy, and their keys are the names of the attributes.
            String property = sortOrder.getSorted().getKey();
            orders.add(sortOrder.getDirection() == SortDirection.ASCENDING
                    ? Sort.Order.asc(property)
                    : Sort.Order.desc(property));
        }
        if (!orders.isEmpty()) {
            otherPoliciesDc.getSorter().sort(Sort.by(orders));
        }
    }

    @Override
    public int getOwnTargetCount() {
        return otherPoliciesDc.getItems().size();
    }

    /**
     * Fills the Create menu with the policies of the providers that have no tab of their own, followed by the generic
     * policy. When no provider offers its policies, the menu stays empty and the plain Create button, which creates a
     * generic policy, is shown instead.
     */
    protected void initCreateMenu() {
        if (resourcePolicyTypeProviders != null) {
            for (ResourcePolicyTypeProvider provider : resourcePolicyTypeProviders) {
                // A provider with a tab of its own creates its policies on that tab.
                if (provider.getPermissionTabFragmentClass() != null) {
                    continue;
                }
                String id = PROVIDER_ITEM_ID_PREFIX + provider.getCreatePolicyViewClass().getSimpleName();
                createMenuButton.addItem(id, createAction(id, provider.getLocalizedPolicyName(),
                        () -> createPolicies(provider)));
            }
        }
        if (isCreateMenuUsed()) {
            createMenuButton.addItem(GENERIC_POLICY_ITEM_ID, createAction(GENERIC_POLICY_ITEM_ID,
                    getMessage("createButton.genericPolicy.text"), this::createGenericPolicy));
        }
        createButton.setVisible(!isCreateMenuUsed());
        createMenuButton.setVisible(isCreateMenuUsed());
    }

    /**
     * Returns whether Create is a menu, because policy type providers offer their policies in it.
     */
    protected boolean isCreateMenuUsed() {
        return !createMenuButton.getItems().isEmpty();
    }

    protected Action createAction(String id, String text, Runnable handler) {
        ObservableBaseAction<?> action = new ObservableBaseAction<>(id);
        action.setText(text);
        action.addActionPerformedListener(event -> handler.run());
        return action;
    }

    protected Component createDescriptionCell(ResourcePolicyModel policy) {
        OtherPolicyReason reason = getReason(policy);
        Div cell = uiComponents.create(Div.class);
        cell.setText(reason != null ? reason.text() : "");
        // The style of the cells of PopoverRenderer: the text cut with an ellipsis, in the color of a link.
        cell.addClassName(POPOVER_CELL_CLASS_NAME);
        return cell;
    }

    protected String getDescriptionMarkdown(ResourcePolicyModel policy) {
        OtherPolicyReason reason = getReason(policy);
        return reason != null ? reason.markdown() : "";
    }

    @Nullable
    protected OtherPolicyReason getReason(ResourcePolicyModel policy) {
        return classifier != null ? classifier.classify(policy) : null;
    }

    protected String getEffectText(ResourcePolicyModel policy) {
        String effect = policy.getEffect();
        if (ResourcePolicyEffect.ALLOW.equals(effect)) {
            return getMessage("otherPoliciesGrid.effect.allow");
        }
        if (ResourcePolicyEffect.DENY.equals(effect)) {
            return getMessage("otherPoliciesGrid.effect.deny");
        }
        return Objects.toString(effect, "");
    }

    protected void createGenericPolicy() {
        if (!getContext().policyAccess().create()) {
            return;
        }
        dialogWindows.detail(getView(), ResourcePolicyModel.class)
                .withViewClass(ResourcePolicyModelDetailView.class)
                .newEntity()
                .withInitializer(policy -> {
                    policy.setAction(ResourcePolicy.DEFAULT_ACTION);
                    policy.setEffect(ResourcePolicyEffect.ALLOW);
                })
                .withParentDataContext(getDataContext())
                .withAfterCloseListener(event -> {
                    if (event.closedWith(StandardOutcome.SAVE)) {
                        addPolicies(List.of(event.getView().getEditedEntity()));
                    }
                })
                .open();
    }

    protected void createPolicies(ResourcePolicyTypeProvider provider) {
        if (!getContext().policyAccess().create()) {
            return;
        }
        dialogWindows.view(getView(), provider.getCreatePolicyViewClass())
                .withAfterCloseListener(this::addPoliciesFromMultiplePoliciesView)
                .open();
    }

    protected void addPoliciesFromMultiplePoliciesView(
            DialogWindow.AfterCloseEvent<? extends MultipleResourcePolicyModelCreateView> closeEvent) {
        if (closeEvent.closedWith(StandardOutcome.SAVE)) {
            addPolicies(closeEvent.getSource().getView().getResourcePolicies());
        }
    }

    /**
     * Adds the policies to the role, except those the role already has a policy with the same type, resource, action
     * and effect for. A policy without a group gets the default group of its target.
     */
    protected void addPolicies(Collection<ResourcePolicyModel> policies) {
        for (ResourcePolicyModel policy : policies) {
            if (hasSamePolicy(policy)) {
                // The detail view of a generic policy has already merged the policy into the data context.
                ResourcePolicyModel merged = getDataContext().find(policy);
                if (merged != null) {
                    getDataContext().evict(merged);
                }
            } else {
                ResourcePolicyModel merged = getDataContext().merge(policy);
                fillPolicyGroup(merged);
                getContainer().getMutableItems().add(merged);
            }
        }
    }

    protected void fillPolicyGroup(ResourcePolicyModel policy) {
        String type = policy.getType();
        String resource = policy.getResource();
        // The group of an attribute is that of its entity, which a resource without a dot does not name.
        if (policy.getPolicyGroup() != null || type == null || resource == null
                || ResourcePolicyType.ENTITY_ATTRIBUTE.equals(type) && resource.indexOf('.') < 0) {
            return;
        }
        policy.setPolicyGroup(groupResolver.resolvePolicyGroup(type, resource));
    }

    protected boolean hasSamePolicy(ResourcePolicyModel policy) {
        for (ResourcePolicyModel existing : getContainer().getItems()) {
            if (Objects.equals(existing.getType(), policy.getType())
                    && Objects.equals(existing.getResource(), policy.getResource())
                    && Objects.equals(existing.getAction(), policy.getAction())
                    && Objects.equals(existing.getEffect(), policy.getEffect())) {
                return true;
            }
        }
        return false;
    }

    protected void edit(ResourcePolicyModel policy) {
        if (!getContext().policyAccess().update()) {
            return;
        }
        String type = policy.getType();
        dialogWindows.detail(getView(), ResourcePolicyModel.class)
                .withViewClass(getEditViewClass(policy))
                .editEntity(policy)
                .withParentDataContext(getDataContext())
                .withAfterCloseListener(event -> {
                    if (event.closedWith(StandardOutcome.SAVE)) {
                        onEdited(policy, type);
                    }
                })
                .open();
    }

    protected Class<? extends StandardDetailView<ResourcePolicyModel>> getEditViewClass(ResourcePolicyModel policy) {
        if (resourcePolicyTypeProviders != null && policy.getType() != null) {
            for (ResourcePolicyTypeProvider provider : resourcePolicyTypeProviders) {
                if (provider.supports(policy.getType())) {
                    return provider.getEditPolicyViewClass();
                }
            }
        }
        return ResourcePolicyModelDetailView.class;
    }

    /**
     * Shows the edited policy on the tab that shows its kind of target. A role stored in the database does not save a
     * change of the type of a stored policy, so a policy whose type has changed is replaced with a new one.
     *
     * @param policy       the edited policy, which holds the saved values
     * @param previousType the type of the policy before the edit
     */
    protected void onEdited(ResourcePolicyModel policy, @Nullable String previousType) {
        if (!Objects.equals(previousType, policy.getType())) {
            ResourcePolicyModel copy = metadata.create(ResourcePolicyModel.class);
            copy.setType(policy.getType());
            copy.setResource(policy.getResource());
            copy.setAction(policy.getAction());
            copy.setEffect(policy.getEffect());
            copy.setScope(policy.getScope());
            copy.setPolicyGroup(policy.getPolicyGroup());
            if (policy.getCustomProperties() != null) {
                copy.setCustomProperties(new HashMap<>(policy.getCustomProperties()));
            }

            removePolicy(policy);
            getContainer().getMutableItems().add(getDataContext().merge(copy));
        } else {
            // The container reports no change for an edit in place, so the tabs are refreshed here.
            getContext().onChange().run();
        }
    }

    /**
     * Removes the selected policies after the framework's remove confirmation.
     */
    protected void removeSelected() {
        if (!getContext().policyAccess().delete() || otherPoliciesGrid.getSelectedItems().isEmpty()) {
            return;
        }
        // The policies belong to the role (a composition), so they are removed from the role's container and the data
        // context and stored only when the role is saved.
        removeOperation.builder(ResourcePolicyModel.class, getView())
                .withListDataComponent(otherPoliciesGrid)
                .withContainer(getContainer())
                .withConfirmation(true)
                .remove();
    }

    protected void removePolicy(ResourcePolicyModel policy) {
        getContainer().getMutableItems().remove(policy);
        getDataContext().remove(policy);
    }

    protected CollectionContainer<ResourcePolicyModel> getContainer() {
        return getContext().editor().getContainer();
    }

    protected DataContext getDataContext() {
        return getContext().editor().getDataContext();
    }

    protected View<?> getView() {
        return UiComponentUtils.getView(this);
    }

    protected String getMessage(String key) {
        return messages.getMessage(OtherPoliciesFragment.class, key);
    }

    protected PermissionContext getContext() {
        if (context == null) {
            throw new IllegalStateException(PermissionContext.class.getSimpleName() + " is not set");
        }
        return context;
    }
}
