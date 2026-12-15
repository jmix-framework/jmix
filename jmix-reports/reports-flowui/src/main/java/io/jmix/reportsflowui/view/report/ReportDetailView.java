/*
 * Copyright 2022 Haulmont.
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

package io.jmix.reportsflowui.view.report;

import com.google.common.base.Strings;
import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.Multimap;
import com.vaadin.flow.component.AbstractField.ComponentValueChangeEvent;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasValue.ValueChangeListener;
import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.NativeLabel;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.FontIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.data.provider.ListDataProvider;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.data.renderer.Renderer;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import com.vaadin.flow.shared.Registration;
import io.jmix.core.*;
import io.jmix.core.entity.EntityValues;
import io.jmix.core.metamodel.model.MetaClass;
import io.jmix.core.metamodel.model.MetaProperty;
import io.jmix.core.security.AccessDeniedException;
import io.jmix.flowui.*;
import io.jmix.flowui.backgroundtask.BackgroundTask;
import io.jmix.flowui.backgroundtask.TaskLifeCycle;
import io.jmix.flowui.component.UiComponentUtils;
import io.jmix.flowui.component.checkbox.JmixCheckbox;
import io.jmix.flowui.component.codeeditor.CodeEditor;
import io.jmix.flowui.component.combobox.EntityComboBox;
import io.jmix.flowui.component.combobox.JmixComboBox;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.component.grid.TreeDataGrid;
import io.jmix.flowui.component.select.JmixSelect;
import io.jmix.flowui.component.tabsheet.JmixTabSheet;
import io.jmix.flowui.component.textarea.JmixTextArea;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.component.validation.ValidationErrors;
import io.jmix.flowui.icon.Icons;
import io.jmix.flowui.kit.action.Action;
import io.jmix.flowui.kit.action.ActionPerformedEvent;
import io.jmix.flowui.kit.component.ComponentUtils;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.kit.component.codeeditor.CodeEditorMode;
import io.jmix.flowui.kit.icon.JmixFontIcon;
import io.jmix.flowui.model.*;
import io.jmix.flowui.util.RemoveOperation;
import io.jmix.flowui.view.*;
import io.jmix.reports.*;
import io.jmix.reports.app.EntityTree;
import io.jmix.reports.entity.*;
import io.jmix.reports.entity.wizard.ReportData;
import io.jmix.reports.entity.wizard.ReportRegion;
import io.jmix.reports.impl.StreamingReportValidationSupport;
import io.jmix.reports.llm.LlmDataQuery;
import io.jmix.reports.llm.LlmDataQueryException;
import io.jmix.reports.llm.LlmQueryGenerationRequest;
import io.jmix.reports.util.DataSetFactory;
import io.jmix.reports.yarg.reporting.StreamingReportValidator;
import io.jmix.reports.yarg.structure.BandOrientation;
import io.jmix.reportsflowui.ReportsClientProperties;
import io.jmix.reportsflowui.constant.ReportStyleConstants;
import io.jmix.reportsflowui.helper.OutputTypeHelper;
import io.jmix.reportsflowui.helper.ReportScriptEditor;
import io.jmix.reportsflowui.support.CrossTabDataGridSupport;
import io.jmix.reportsflowui.support.LlmDataSetGenerationSupport;
import io.jmix.reportsflowui.view.region.ReportRegionWizardDetailView;
import io.jmix.reportsflowui.view.report.model.LlmQueryColumn;
import io.jmix.reportsflowui.view.reportwizard.ReportWizard;
import io.jmix.reportsflowui.view.run.InputParametersDialog;
import io.jmix.reportsflowui.view.template.ReportTemplateDetailView;
import io.jmix.security.constraint.PolicyStore;
import io.jmix.security.constraint.SecureOperations;
import io.jmix.security.model.BaseRole;
import io.jmix.security.role.ResourceRoleRepository;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.collections4.IterableUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@RouteAlias(value = "reports/:id", layout = DefaultMainViewParent.class)
@Route(value = "report/reports/:id", layout = DefaultMainViewParent.class)
@ViewController("report_Report.detail")
@ViewDescriptor("report-detail-view.xml")
@EditedEntityContainer("reportDc")
public class ReportDetailView extends StandardDetailView<Report> {

    private static final Logger log = LoggerFactory.getLogger(ReportDetailView.class);

    public static final String ROOT_BAND = "Root";

    /**
     * Key of the only column of the LLM query column list, as {@code report-detail-view.xml} declares it.
     */
    protected static final String LLM_COLUMN_NAME_KEY = "name";

    /**
     * How much of a generation failure is shown. A model's answer quoted back by a parsing failure is
     * unbounded, and a notification is not a log.
     */
    protected static final int LLM_FAILURE_MESSAGE_LIMIT = 400;

    @ViewComponent
    protected DataContext dataContext;
    @ViewComponent
    protected InstanceContainer<Report> reportDc;
    @ViewComponent
    protected CollectionContainer<BandDefinition> availableParentBandsDc;
    @ViewComponent
    protected CollectionPropertyContainer<BandDefinition> bandsDc;
    @ViewComponent
    protected CollectionPropertyContainer<ReportTemplate> templatesDc;
    @ViewComponent
    protected CollectionPropertyContainer<DataSet> dataSetsDc;
    @ViewComponent
    protected CollectionPropertyContainer<ReportInputParameter> parametersDc;
    @ViewComponent
    protected CollectionContainer<LlmQueryColumn> llmQueryColumnsDc;

    @ViewComponent
    protected TreeDataGrid<BandDefinition> bandsTreeDataGrid;
    @ViewComponent
    protected TypedTextField<String> bandNameField;
    @ViewComponent
    private TypedTextField<String> codeField;
    @ViewComponent
    protected JmixSelect<Orientation> orientationField;
    @ViewComponent
    protected EntityComboBox<BandDefinition> parentBandField;
    @ViewComponent
    protected JmixCheckbox multiDataSetField;
    @ViewComponent
    protected JmixCheckbox streamingField;
    @ViewComponent
    protected FlexLayout multiDataSetLayout;
    @ViewComponent
    protected FlexLayout singleDataSetLayout;
    @ViewComponent
    protected Div dataSetDetailsLayout;
    @ViewComponent
    protected Div dataSetTypeLayout;
    @ViewComponent
    protected VerticalLayout dataSetsDataGridLayout;
    @ViewComponent
    protected DataGrid<DataSet> dataSetsDataGrid;
    @ViewComponent
    protected JmixSelect<DataSetType> singleDataSetTypeField;
    @ViewComponent
    protected CodeEditor dataSetScriptCodeEditor;
    @ViewComponent
    protected JmixButton dataSetScriptCodeEditorHelpBtn;
    @ViewComponent
    protected JmixButton dataSetScriptFullScreenBtn;
    @ViewComponent
    protected JmixSelect<String> dataStoreField;
    @ViewComponent
    protected JmixCheckbox isProcessTemplateField;
    @ViewComponent
    protected JmixCheckbox useDataManagerField;
    @ViewComponent
    protected VerticalLayout commonEntityGrid;
    @ViewComponent
    protected VerticalLayout jsonDataSetTypeVBox;
    @ViewComponent
    protected VerticalLayout llmDataSetTypeBox;
    @ViewComponent
    protected JmixTextArea llmPromptField;
    @ViewComponent
    protected JmixButton llmGenerateBtn;
    @ViewComponent
    protected JmixButton llmEditQueryBtn;
    @ViewComponent
    protected CodeEditor llmGeneratedQueryCodeEditor;
    @ViewComponent
    protected Badge llmStaleQueryNotice;
    @ViewComponent
    protected Badge llmColumnsChangedNotice;
    @ViewComponent
    protected DataGrid<LlmQueryColumn> llmGeneratedColumnsDataGrid;
    @ViewComponent
    protected HorizontalLayout llmColumnsButtonsLayout;
    @ViewComponent
    protected JmixButton llmAddColumnBtn;
    @ViewComponent
    protected JmixButton llmRemoveColumnBtn;
    @ViewComponent
    protected VerticalLayout llmGeneratedQueryNotesBox;
    @ViewComponent
    protected Span llmGeneratedExplanationSpan;
    @ViewComponent
    protected Badge llmGeneratedWarningsBadge;
    @ViewComponent
    protected VerticalLayout dataSetScriptBox;
    @ViewComponent
    protected JmixComboBox<String> entitiesParamField;
    @ViewComponent
    protected HorizontalLayout entitiesParamLayout;
    @ViewComponent
    protected JmixComboBox<String> entityParamField;
    @ViewComponent
    protected HorizontalLayout entityParamLayout;
    @ViewComponent
    protected JmixComboBox<String> fetchPlanNameField;
    @ViewComponent
    protected JmixButton fetchPlanEditButton;
    @ViewComponent
    protected Div jsonGroovyCodeEditorBox;
    @ViewComponent
    protected JmixCheckbox isUseExistingFetchPlanField;
    @ViewComponent
    protected JmixComboBox<JsonSourceType> jsonSourceTypeField;
    @ViewComponent
    protected JmixTextArea jsonPathQueryTextAreaField;
    @ViewComponent
    protected JmixTextArea jsonSourceURLTextArea;
    @ViewComponent
    protected EntityComboBox<ReportInputParameter> jsonQueryParameterField;
    @ViewComponent
    protected CodeEditor jsonGroovyCodeEditor;
    @ViewComponent
    protected JmixButton jsonGroovyCodeEditorFullScreenBtn;
    @ViewComponent
    protected DataGrid<ReportTemplate> templatesDataGrid;
    @ViewComponent
    protected JmixTextArea localeTextField;
    @ViewComponent
    protected JmixComboBox<String> screenIdField;
    @ViewComponent
    protected CollectionPropertyContainer<ReportScreen> reportScreensDc;
    @ViewComponent
    protected JmixComboBox<BaseRole> rolesField;
    @ViewComponent
    protected CollectionPropertyContainer<ReportRole> reportRolesDc;
    @ViewComponent
    protected DataGrid<ReportInputParameter> inputParametersDataGrid;
    @ViewComponent
    protected JmixTabSheet mainTabSheet;
    @ViewComponent("mainTabSheet.detailsTab")
    protected Tab mainTabSheetDetailsTab;
    @ViewComponent
    protected MessageBundle messageBundle;
    @ViewComponent
    protected NativeLabel codeEditorLabel;
    @ViewComponent
    protected CodeEditor validationScriptCodeEditor;
    @ViewComponent
    protected JmixButton validationScriptFullScreenBtn;

    @Autowired
    protected ReportsPersistence reportsPersistence;
    @Autowired
    protected Notifications notifications;
    @Autowired
    protected ViewValidation viewValidation;
    @Autowired
    protected ReportsSerialization reportsSerialization;
    @Autowired
    protected UiComponents uiComponents;
    @Autowired
    protected Metadata metadata;
    @Autowired
    protected DialogWindows dialogWindows;
    @Autowired
    protected SecureOperations secureOperations;
    @Autowired
    protected PolicyStore policyStore;
    @Autowired
    protected UiProperties uiProperties;
    @Autowired
    protected CoreProperties coreProperties;
    @Autowired
    protected ReportsProperties reportsProperties;
    @Autowired
    protected EntityStates entityStates;
    @Autowired
    protected DataSetFactory dataSetFactory;
    @Autowired
    protected FetchPlanRepository fetchPlanRepository;
    @Autowired
    protected Stores stores;
    @Autowired
    protected ReportScriptEditor reportScriptEditor;
    @Autowired
    protected CrossTabDataGridSupport dataGridDecorator;
    @Autowired
    protected ReportsClientProperties reportsClientProperties;
    @Autowired
    protected MetadataTools metadataTools;
    @Autowired
    protected Dialogs dialogs;
    @Autowired
    protected ResourceRoleRepository resourceRoleRepository;
    @Autowired
    protected ViewRegistry viewRegistry;
    @Autowired
    protected ReportWizard reportWizard;
    @Autowired
    protected FetchPlans fetchPlans;
    @Autowired
    protected DataManager dataManager;
    @Autowired
    private EntityUuidGenerator entityUuidGenerator;
    @Autowired
    protected ReportGroupRepository reportGroupRepository;
    @Autowired
    protected ReportRepository reportRepository;
    @Autowired
    protected OutputTypeHelper outputTypeHelper;
    @Autowired
    protected StreamingReportValidationSupport streamingReportValidationSupport;
    @Autowired
    protected LlmDataSetGenerationSupport llmDataSetGenerationSupport;
    @Autowired
    protected Icons icons;

    protected JmixComboBoxBinder<String> entityParamFieldBinder;
    protected JmixComboBoxBinder<String> entitiesParamFieldBinder;
    protected JmixComboBoxBinder<String> fetchPlanNameFieldBinder;

    protected boolean llmQueryEditing;
    @Nullable
    protected Renderer<LlmQueryColumn> llmColumnNameRenderer;
    protected DataSet llmEditedDataSet;
    protected long llmGenerationSequence;

    /**
     * The last generation token issued for a data set. It outlives the attempt that carried it, so a response
     * arriving after a newer generation already finished is still recognized as the older one.
     */
    protected final Map<DataSet, Long> latestLlmGeneration = new IdentityHashMap<>();
    protected final Map<DataSet, Long> llmQueryDraftRevisions = new IdentityHashMap<>();

    /**
     * The data set types the designer offers, computed once: they do not change while the view is open, and
     * the inline selector of a multi-data-set band would otherwise rebuild them for every rendered row.
     */
    protected List<DataSetType> dataSetTypeOptions;

    @Subscribe
    public void onInit(InitEvent event) {
        dataSetsDataGridLayout.setWidth(null);

        hideAllDataSetEditComponents();

        initBandsTreeDataGrid();
        initDataSetsDataGrid();

        initDataStoreField();
        initJsonPathQueryTextAreaField();
        initLlmDataSetComponents();

        initEntitiesParamField();
        initEntityParamField();
        initFetchPlanNameField();

        refreshBandActionStates();
        refreshDataSetsActionStates();
        initLocaleDetailReportTextField();
        initRoleField();
        initScreenIdField();
        initSingleDataSetTypeField();
        initJsonSourceTypeField();
        initTemplatesOutputTypeColumn();
    }

    protected void initTemplatesOutputTypeColumn() {
        templatesDataGrid.getColumnByKey("reportOutputType")
                .setRenderer(new ComponentRenderer<>(this::createTemplateOutputTypeBadge));
    }

    protected HorizontalLayout createTemplateOutputTypeBadge(ReportTemplate template) {
        return outputTypeHelper.createOutputTypeBadge(template.getReportOutputType());
    }

    @Supply(to = "templatesDataGrid.alterable", subject = "renderer")
    protected Renderer<ReportTemplate> templatesDataGridAlterableRenderer() {
        return new ComponentRenderer<>(template -> createCheckbox(template.getAlterable()));
    }

    @Supply(to = "templatesDataGrid.default", subject = "renderer")
    protected Renderer<ReportTemplate> templatesDataGridDefaultRenderer() {
        return new ComponentRenderer<>(template ->
                createCheckbox(template.equals(reportDc.getItem().getDefaultTemplate())));
    }

    @Supply(to = "inputParametersDataGrid.required", subject = "renderer")
    protected Renderer<ReportInputParameter> inputParametersDataGridRequiredRenderer() {
        return new ComponentRenderer<>(parameter -> createCheckbox(parameter.getRequired()));
    }

    @Supply(to = "inputParametersDataGrid.validationOn", subject = "renderer")
    protected Renderer<ReportInputParameter> inputParametersDataGridValidationOnRenderer() {
        return new ComponentRenderer<>(parameter -> createCheckbox(parameter.getValidationOn()));
    }

    @Install(to = "groupsDl", target = Target.DATA_LOADER)
    private List<ReportGroup> groupsDlLoadDelegate(final LoadContext<ReportGroup> ignored) {
        return reportGroupRepository.loadAll().stream()
                // for now, we support only db-based groups in this view
                .filter(group -> group.getSource() == ReportSource.DATABASE)
                .toList();
    }

    protected Checkbox createCheckbox(Boolean value) {
        JmixCheckbox checkbox = uiComponents.create(JmixCheckbox.class);
        checkbox.setEnabled(false);
        UiComponentUtils.setValue(checkbox, value);

        return checkbox;
    }

    @Subscribe
    protected void onInitEntity(InitEntityEvent<Report> event) {
        Report report = event.getEntity();

        if (report.getBands().isEmpty()) {
            BandDefinition rootDefinition = createRootBandDefinition(report);

            report.getBands().add(rootDefinition);
        }
    }

    @Subscribe
    protected void onReady(ReadyEvent event) {
        bandsTreeDataGrid.expand(bandsDc.getItems());
        bandsTreeDataGrid.select(getEditedEntity().getRootBandDefinition());

        sortBandDefinitionsByPosition();
        updateGroovyEditorsState(dataSetsDc.getItemOrNull());
    }

    @Subscribe("bandsTreeDataGrid.create")
    protected void onBandsTreeDataGridCreate(ActionPerformedEvent event) {
        BandDefinition parentDefinition = bandsDc.getItemOrNull();
        Report report = reportDc.getItem();
        // Use root band as parent if no items selected
        if (parentDefinition == null) {
            parentDefinition = report.getRootBandDefinition();
        }
        if (parentDefinition.getChildrenBandDefinitions() == null) {
            parentDefinition.setChildrenBandDefinitions(new ArrayList<>());
        }

        orderBandDefinitions(parentDefinition);

        BandDefinition newBandDefinition = dataContext.create(BandDefinition.class);
        newBandDefinition.setName("newBand" + (parentDefinition.getChildrenBandDefinitions().size() + 1));
        newBandDefinition.setOrientation(Orientation.HORIZONTAL);
        newBandDefinition.setParentBandDefinition(parentDefinition);
        if (parentDefinition.getChildrenBandDefinitions() != null) {
            newBandDefinition.setPosition(parentDefinition.getChildrenBandDefinitions().size());
        } else {
            newBandDefinition.setPosition(0);
        }
        newBandDefinition.setReport(report);
        parentDefinition.getChildrenBandDefinitions().add(newBandDefinition);

        bandsDc.getMutableItems().add(newBandDefinition);
        bandsDc.setItem(newBandDefinition);

        // Create default DataSet for band
        DataSet dataset = dataSetFactory.createEmptyDataSet(newBandDefinition);
        dataset.setName("dataSet1");
        newBandDefinition.getDataSets().add(dataset);
        dataSetsDc.getMutableItems().add(dataset);
        dataSetsDc.setItem(dataset);
        dataSetsDataGrid.select(dataset);

        bandsTreeDataGrid.expand(parentDefinition);
        bandsTreeDataGrid.select(newBandDefinition);
        bandsTreeDataGrid.focus();
    }

    @Install(to = "bandsTreeDataGrid.create", subject = "enabledRule")
    protected boolean bandsTreeDataGridCreateEnabledRule() {
        return isUpdatePermitted();
    }

    @Subscribe("bandsTreeDataGrid.remove")
    protected void onBandsTreeDataGridRemove(ActionPerformedEvent event) {
        Set<BandDefinition> selected = bandsTreeDataGrid.getSelectedItems();
        removeChildrenCascade(selected);
        for (Object object : selected) {
            BandDefinition definition = (BandDefinition) object;
            if (definition.getParentBandDefinition() != null) {
                orderBandDefinitions(definition.getParentBandDefinition());
            }
        }
        bandsTreeDataGrid.focus();
    }

    @Install(to = "bandsTreeDataGrid.remove", subject = "enabledRule")
    protected boolean bandsTreeDataGridRemoveEnabledRule() {
        Object selectedItem = bandsTreeDataGrid.getSingleSelectedItem();
        if (selectedItem != null) {
            return !Objects.equals(reportDc.getItem().getRootBandDefinition(), selectedItem);
        }
        return false;
    }

    @Subscribe("bandsTreeDataGrid.upBand")
    protected void onBandsTreeDataGridUpBand(ActionPerformedEvent event) {
        BandDefinition definition = bandsTreeDataGrid.getSingleSelectedItem();
        if (definition != null && definition.getParentBandDefinition() != null) {
            BandDefinition parentDefinition = definition.getParentBandDefinition();
            List<BandDefinition> definitionsList = parentDefinition.getChildrenBandDefinitions();
            int index = definitionsList.indexOf(definition);
            if (index > 0) {
                BandDefinition previousDefinition = definitionsList.get(index - 1);
                definition.setPosition(definition.getPosition() - 1);
                previousDefinition.setPosition(previousDefinition.getPosition() + 1);

                definitionsList.set(index, previousDefinition);
                definitionsList.set(index - 1, definition);

                sortBandDefinitionsByPosition();
                refreshBandActionStates();
            }
        }
    }

    @Install(to = "bandsTreeDataGrid.upBand", subject = "enabledRule")
    protected boolean bandsTreeDataGridUpBandEnabledRule() {
        return isUpBandButtonEnabled();
    }

    @Subscribe("bandsTreeDataGrid.downBand")
    protected void onBandsTreeDataGridDownBand(ActionPerformedEvent event) {
        BandDefinition definition = bandsTreeDataGrid.getSingleSelectedItem();
        if (definition != null && definition.getParentBandDefinition() != null) {
            BandDefinition parentDefinition = definition.getParentBandDefinition();
            List<BandDefinition> definitionsList = parentDefinition.getChildrenBandDefinitions();
            int index = definitionsList.indexOf(definition);
            if (index < definitionsList.size() - 1) {
                BandDefinition nextDefinition = definitionsList.get(index + 1);
                definition.setPosition(definition.getPosition() + 1);
                nextDefinition.setPosition(nextDefinition.getPosition() - 1);

                definitionsList.set(index, nextDefinition);
                definitionsList.set(index + 1, definition);

                sortBandDefinitionsByPosition();
                refreshBandActionStates();
            }
        }
    }

    @Install(to = "bandsTreeDataGrid.downBand", subject = "enabledRule")
    protected boolean bandsTreeDataGridDownBandEnabledRule() {
        return isDownBandButtonEnabled();
    }

    @Subscribe("dataSetsDataGrid.create")
    protected void onDataSetsDataGridCreate(ActionPerformedEvent event) {
        BandDefinition selectedBand = bandsDc.getItem();

        DataSet dataset = dataSetFactory.createEmptyDataSet(selectedBand);
        dataset.setName(getDefaultDataSetName(selectedBand));
        selectedBand.getDataSets().add(dataset);
        dataSetsDc.getMutableItems().add(dataset);
        dataSetsDc.setItem(dataset);
        dataSetsDataGrid.select(dataset);
    }

    @Install(to = "dataSetsDataGrid.create", subject = "enabledRule")
    protected boolean dataSetsDataGridCreateEnabledRule() {
        return isUpdatePermitted();
    }

    @Install(to = "dataSetsDataGrid.remove", subject = "enabledRule")
    protected boolean dataSetsDataGridRemoveEnabledRule() {
        return dataSetsDc.getItems().size() > 1;
    }

    @Subscribe(id = "bandsDc", target = Target.DATA_CONTAINER)
    protected void onBandsDcItemChange(InstanceContainer.ItemChangeEvent<BandDefinition> event) {
        updateBandFieldsAvailability(event.getItem());
        singleDataSetTypeField.setEnabled(event.getItem() != null);

        availableParentBandsDc.getMutableItems().clear();
        if (event.getItem() != null) {
            for (BandDefinition bandDefinition : bandsDc.getItems()) {
                if (!isChildOrEqual(event.getItem(), bandDefinition) ||
                        Objects.equals(event.getItem().getParentBandDefinition(), bandDefinition)) {
                    availableParentBandsDc.getMutableItems().add(bandDefinition);
                }
            }
        }
        BandDefinition item = event.getItem();
        boolean fieldReadOnly = item != null && item.getParent() == null && isUpdatePermitted();

        bandNameField.setReadOnly(fieldReadOnly);
        parentBandField.setReadOnly(fieldReadOnly);
        updateStreamingRelatedFields();

        updateBandFieldRequiredIndicators(item);
        selectFirstDataSet();
    }

    @Subscribe(id = "bandsDc", target = Target.DATA_CONTAINER)
    protected void onBandsDcItemPropertyChange(InstanceContainer.ItemPropertyChangeEvent<BandDefinition> event) {
        if ("parentBandDefinition".equals(event.getProperty())) {
            BandDefinition previousParent = (BandDefinition) event.getPrevValue();
            BandDefinition parent = (BandDefinition) event.getValue();

            if (event.getValue() == event.getItem()) {
                event.getItem().setParentBandDefinition(previousParent);
            } else {
                if (previousParent != null) {
                    previousParent.getChildrenBandDefinitions().remove(event.getItem());
                    bandsDc.replaceItem(previousParent);
                }
                if (parent != null) {
                    parent.getChildrenBandDefinitions().add(event.getItem());
                    bandsDc.replaceItem(parent);
                }
            }

            if (event.getPrevValue() != null) {
                orderBandDefinitions(previousParent);
            }

            if (event.getValue() != null) {
                orderBandDefinitions(parent);
            }
        }
        if ("name".equals(event.getProperty()) && StringUtils.isBlank((String) event.getValue())) {
            event.getItem().setName("*");
        }
    }

    @Subscribe(id = "bandsDc", target = Target.DATA_CONTAINER)
    protected void onBandsDcCollectionChange(CollectionContainer.CollectionChangeEvent<BandDefinition> event) {
        if (event.getChangeType() == CollectionChangeType.REFRESH) {
            bandsTreeDataGrid.expand(event.getSource().getItems());
        }

        // A band takes its data sets with it, and they never reach the data set container to be removed there.
        forgetDataSetsOutsideTheReport();
    }

    @Subscribe(id = "dataSetsDc", target = Target.DATA_CONTAINER)
    protected void onDataSetsDcItemChange(InstanceContainer.ItemChangeEvent<DataSet> event) {
        DataSet dataSet = event.getItem();

        // Leaving a data set ends the editing of its query, exactly as pressing the button would.
        finishLlmQueryEditing();
        llmStaleQueryNotice.setVisible(false);
        // A band is selected before its first data set, so the flags that depend on the data set are settled here.
        updateStreamingRelatedFields();

        if (dataSet == null) {
            hideAllDataSetEditComponents();
            return;
        }

        applyVisibilityRules(event.getItem());
        refreshLlmPanelIfShown(dataSet);

        setupEntityParamFieldValue(dataSet);
        setupEntitiesParamFieldValue(dataSet);

        String fetchPlanName = dataSetsDc.getItem().getFetchPlanName();
        if (dataSet.getType() == DataSetType.SINGLE) {
            updateFetchPlanNameFieldItems(findParameterByAlias(dataSet.getEntityParamName()));
            fetchPlanNameField.setValue(Strings.nullToEmpty(fetchPlanName));
        } else if (dataSet.getType() == DataSetType.MULTI) {
            String alias = StringUtils.substringBefore(dataSet.getListEntitiesParamName(), "#");
            updateFetchPlanNameFieldItems(findParameterByAlias(alias));
            fetchPlanNameField.setValue(Strings.nullToEmpty(fetchPlanName));
        }
    }

    @Subscribe(id = "dataSetsDc", target = Target.DATA_CONTAINER)
    protected void onDataSetsDcItemPropertyChange(InstanceContainer.ItemPropertyChangeEvent<DataSet> event) {
        if (!DataSet.LLM_GENERATED_QUERY.equals(event.getProperty())) {
            applyVisibilityRules(event.getItem());
        }

        if ("type".equals(event.getProperty())) {
            updateStreamingRelatedFields();
            clearLlmPropertiesIfNotLlm(event.getItem());
            refreshLlmPanelIfShown(event.getItem());
        }

        if (DataSet.USE_DATA_MANAGER.equals(event.getProperty())) {
            updateStreamingRelatedFields();
        }

        if ("text".equals(event.getProperty())) {
            updateLlmStaleQueryNotice(event.getItem());
        }

        if ("entityParamName".equals(event.getProperty())) {
            setupEntityParamFieldValue(event.getItem());
        }
        if ("listEntitiesParamName".equals(event.getProperty())) {
            setupEntitiesParamFieldValue(event.getItem());
        }
        if ("entityParamName".equals(event.getProperty())
                || "listEntitiesParamName".equals(event.getProperty())) {
            ReportInputParameter linkedParameter = findParameterByAlias(String.valueOf(event.getValue()));
            updateFetchPlanNameFieldItems(linkedParameter);
            dataSetsDc.getItem().setFetchPlanName(null);
        }
        if ("fetchPlanName".equals(event.getProperty())) {
            fetchPlanNameField.setValue(Strings.nullToEmpty((String) event.getValue()));
        }

        if ("processTemplate".equals(event.getProperty())) {
            applyVisibilityRulesForType(event.getItem());
        }
    }

    @Subscribe(id = "dataSetsDc", target = Target.DATA_CONTAINER)
    protected void onDataSetsDcCollectionChange(CollectionContainer.CollectionChangeEvent<DataSet> event) {
        updateStreamingRelatedFields();

        forgetDataSetsOutsideTheReport();
    }

    /**
     * Drops what is remembered about data sets the report no longer holds. Removing a data set, removing the
     * band that owned it and switching to another band all reach the view differently, so the maps are pruned
     * against the report itself rather than against one collection event.
     */
    protected void forgetDataSetsOutsideTheReport() {
        Set<DataSet> present = Collections.newSetFromMap(new IdentityHashMap<>());
        for (BandDefinition band : bandsDc.getItems()) {
            if (band.getDataSets() != null) {
                present.addAll(band.getDataSets());
            }
        }

        latestLlmGeneration.keySet().removeIf(dataSet -> !present.contains(dataSet));
        llmQueryDraftRevisions.keySet().removeIf(dataSet -> !present.contains(dataSet));
    }

    @Subscribe(id = "llmQueryColumnsDc", target = Target.DATA_CONTAINER)
    public void onLlmQueryColumnsDcItemPropertyChange(InstanceContainer.ItemPropertyChangeEvent<LlmQueryColumn> event) {
        assembleEditedQuery();
    }

    @Subscribe(id = "llmQueryColumnsDc", target = Target.DATA_CONTAINER)
    public void onLlmQueryColumnsDcCollectionChange(CollectionContainer.CollectionChangeEvent<LlmQueryColumn> event) {
        assembleEditedQuery();
    }

    @Subscribe(id = "templatesDc", target = Target.DATA_CONTAINER)
    protected void onTemplatesDcCollectionChange(CollectionContainer.CollectionChangeEvent<ReportTemplate> event) {
        if (event.getSource().getItems().isEmpty()) {
            Report currentReport = getEditedEntity();
            currentReport.setDefaultTemplate(null);
        }
    }

    @Subscribe(id = "parametersDc", target = Target.DATA_CONTAINER)
    protected void onParametersDcCollectionChange(CollectionContainer.CollectionChangeEvent<ReportInputParameter> event) {
        Map<String, String> entityParamAliases = new LinkedHashMap<>();
        Map<String, String> entitiesParamAliases = new LinkedHashMap<>();

        for (ReportInputParameter item : event.getSource().getItems()) {
            if (ParameterType.ENTITY.equals(item.getType())) {
                entityParamAliases.put(item.getAlias(), item.getName());
            } else if (ParameterType.ENTITY_LIST.equals(item.getType())) {
                entitiesParamAliases.put(item.getAlias(), item.getName());
            }
        }

        entityParamFieldBinder.setItemsSilently(entityParamAliases.keySet(), true);
        entityParamField.setItemLabelGenerator(alias -> "%s (%s)".formatted(entityParamAliases.get(alias), alias));

        entitiesParamFieldBinder.setItemsSilently(entitiesParamAliases.keySet(), true);
        entitiesParamField.setItemLabelGenerator(alias -> "%s (%s)".formatted(entitiesParamAliases.get(alias), alias));
    }

    @Subscribe
    protected void onValidation(ValidationEvent event) {
        validateBands(event.getErrors());
        validateTemplate(event.getErrors());
    }

    protected void markFieldAndPreventSave(TypedTextField<?> field, String messageBundleKey, BeforeSaveEvent event) {
        event.preventSave();
        field.setErrorMessage(messageBundle.getMessage(messageBundleKey));
        field.setInvalid(true);
    }

    protected void showNotificationIfAnotherTab(Tab tab, ValidationErrors errors, Component component, String messageBundleKey) {
        if (!tab.isSelected()) {
            errors.add(component, messageBundle.getMessage(messageBundleKey));
        }
    }

    protected void checkReportCode(BeforeSaveEvent event) {
        ValidationErrors errors = new ValidationErrors();
        String reportCode = codeField.getTypedValue();
        Report editedReport = getEditedEntity();
        Optional<UUID> reportId;

        try {
            if (reportCode == null) {
                markFieldAndPreventSave(codeField, "detailsTab.codeField.isEmpty.text", event);
                showNotificationIfAnotherTab(mainTabSheetDetailsTab, errors, codeField, "detailsTab.codeField.isEmpty.text");
                return;
            }

            if (entityStates.isNew(editedReport)) {
                if (reportRepository.existsReportByCode(reportCode)) {
                    markFieldAndPreventSave(codeField, "detailsTab.codeField.alreadyExists.text", event);
                    showNotificationIfAnotherTab(mainTabSheetDetailsTab, errors, codeField, "detailsTab.codeField.alreadyExists.text");
                    return;
                }
            }

            reportId = reportRepository.loadReportIdByCode(reportCode);

            if (reportId.isPresent()) {
                if (!editedReport.getId().equals(reportId.get())) {
                    if (reportRepository.existsReportByCode(reportCode)) {
                        markFieldAndPreventSave(codeField, "detailsTab.codeField.alreadyExists.text", event);
                        showNotificationIfAnotherTab(mainTabSheetDetailsTab, errors, codeField, "detailsTab.codeField.alreadyExists.text");
                    }
                }
            }
        } catch (AccessDeniedException ade) {
            event.preventSave();
            showNotificationIfAnotherTab(mainTabSheetDetailsTab, errors, codeField, "detailsTab.notification.notReadAccessRights.text");
        } finally {
            if (!errors.isEmpty()) {
                viewValidation.showValidationErrors(errors);
            }
        }
    }

    @Subscribe
    protected void onBeforeSave(BeforeSaveEvent event) {
        checkReportCode(event);
        if (event.isSavePrevented()) {
            return;
        }

        // Validation has succeeded, so this save is allowed to turn the draft into its stored form.
        finishLlmQueryEditing();
        warnAboutUnguardedOptionalParametersInReport();
        setupReportXml();
    }

    @Subscribe("multiDataSetField")
    protected void onMultiDataSetFieldComponentValueChange(ComponentValueChangeEvent<Checkbox, Boolean> event) {
        updateDataSetsLayout(event.getValue());
        updateStreamingRelatedFields();
    }

    @Subscribe("streamingField")
    protected void onStreamingFieldComponentValueChange(ComponentValueChangeEvent<Checkbox, Boolean> event) {
        updateStreamingRelatedFields();
    }

    /**
     * The streaming flag excludes both multiple datasets and a JPQL dataset applying user permissions, and
     * streaming applies only to first-level bands. This method owns the enablement of the three checkboxes so
     * that toggling any of them recomputes the full state. Detailed structural rules are checked on save in
     * {@code validateBand}.
     */
    protected void updateStreamingRelatedFields() {
        BandDefinition item = bandsDc.getItemOrNull();
        boolean firstLevelBandSelected = item != null && item.getParent() != null
                && item.getParent().getParent() == null;
        boolean canEnableStreaming = firstLevelBandSelected
                && !Boolean.TRUE.equals(item.getMultiDataSet())
                && isStreamingCapableDataSet();

        // Keep the checkbox enabled when the flag is already set, even on a band that no longer satisfies
        // the structural rules (e.g. an imported report): otherwise the user cannot clear an invalid flag
        // that the save-time validation rejects.
        streamingField.setEnabled(item != null && (canEnableStreaming || Boolean.TRUE.equals(item.getStreaming())));
        multiDataSetField.setEnabled(item != null
                && dataSetsDc.getItems().size() <= 1
                && !Boolean.TRUE.equals(item.getStreaming()));

        // Kept enabled when already set on a streaming band, for the same reason as the streaming checkbox.
        DataSet dataSet = dataSetsDc.getItemOrNull();
        useDataManagerField.setEnabled(item == null
                || !Boolean.TRUE.equals(item.getStreaming())
                || (dataSet != null && Boolean.TRUE.equals(dataSet.getUseDataManager())));
    }

    /**
     * Streaming reads rows from a database cursor through {@code EntityManager}, so it applies only to a single
     * SQL dataset or a JPQL one that does not apply user permissions. A band with no dataset, several datasets,
     * or a groovy/json/entity dataset cannot stream.
     */
    protected boolean isStreamingCapableDataSet() {
        if (dataSetsDc.getItems().size() != 1) {
            return false;
        }
        DataSet dataSet = dataSetsDc.getItems().get(0);
        return dataSet.getType() == DataSetType.SQL
                || (dataSet.getType() == DataSetType.JPQL && !Boolean.TRUE.equals(dataSet.getUseDataManager()));
    }

    @Subscribe("orientationField")
    protected void onOrientationFieldComponentValueChange(
            ComponentValueChangeEvent<JmixSelect<Orientation>, Orientation> event) {
        if (bandsDc.getItemOrNull() != null
                && Boolean.FALSE.equals(bandsDc.getItem().getMultiDataSet())
                && bandsDc.getItem().getBandOrientation() == BandOrientation.CROSS) {
            multiDataSetField.setValue(true);
        }
    }

    protected void onFetchPlanNameFieldComponentValueChange(ComponentValueChangeEvent<JmixComboBox<String>, String> event) {
        EntityValues.setValue(dataSetsDc.getItem(), "fetchPlanName", event.getValue());
    }

    protected void onEntityParamFieldComponentValueChange(ComponentValueChangeEvent<JmixComboBox<String>, String> event) {
        EntityValues.setValue(dataSetsDc.getItem(), "entityParamName", event.getValue());
    }

    protected void onEntitiesParamFieldComponentValueChange(ComponentValueChangeEvent<JmixComboBox<String>, String> event) {
        EntityValues.setValue(dataSetsDc.getItem(), "listEntitiesParamName", event.getValue());
    }

    @Subscribe("fetchPlanEditButton")
    protected void onFetchPlanEditButtonClick(ClickEvent<Button> event) {
        if (dataSetsDataGrid.getSingleSelectedItem() != null) {
            final DataSet dataSet = dataSetsDataGrid.getSingleSelectedItem();
            if (DataSetType.SINGLE == dataSet.getType() || DataSetType.MULTI == dataSet.getType()) {
                MetaClass forEntityTreeModelMetaClass = findMetaClassByAlias(dataSet);
                if (forEntityTreeModelMetaClass != null) {

                    final EntityTree entityTree = reportWizard.buildEntityTree(forEntityTreeModelMetaClass);
                    ReportRegion reportRegion = dataSetToReportRegion(dataSet, entityTree);

                    if (reportRegion != null) {
                        if (reportRegion.getRegionPropertiesRootNode() == null) {
                            notifications.create(messageBundle.formatMessage("bandsTab.dataSet.entityAliasInvalid.text", getNameForEntityParameter(dataSet)))
                                    .show();
                            //without that root node region editor form will not be initialized correctly and became empty. just return
                        } else {
                            //Open detail and convert saved in detail ReportRegion item to Fetch plan
                            reportRegion.setReportData(dataManager.create(ReportData.class));
                            reportRegion.setBandNameFromReport(dataSet.getName());

                            DialogWindow<ReportRegionWizardDetailView> reportRegionDetailDialog = dialogWindows
                                    .detail(this, ReportRegion.class)
                                    .editEntity(reportRegion)
                                    .withViewClass(ReportRegionWizardDetailView.class)
                                    .build();
                            reportRegionDetailDialog.addAfterCloseListener(afterCloseEvent -> {
                                if (afterCloseEvent.closedWith(StandardOutcome.SAVE)) {
                                    ReportRegionWizardDetailView editor = afterCloseEvent.getView();
                                    reportRegion.setRegionProperties(editor.getEditedEntity().getRegionProperties());
                                    dataSet.setFetchPlan(reportRegionToFetchPlan(entityTree, reportRegion));
                                }
                            });
                            ReportRegionWizardDetailView reportRegionDetailView = reportRegionDetailDialog.getView();
                            reportRegionDetailView.setParameters(reportRegion.getRegionPropertiesRootNode(),
                                    true, false, false);
                            reportRegionDetailView.setShowSaveNotification(false);

                            reportRegionDetailDialog.open();
                        }
                    }
                }
            }
        }
    }

    @Nullable
    protected MetaClass findMetaClassByAlias(DataSet dataSet) {
        String dataSetAlias = getNameForEntityParameter(dataSet);
        if (dataSetAlias == null) {
            notifications.create(messageBundle.getMessage("bandsTab.dataSet.entityAliasNull.text"))
                    .show();
            return null;
        }
        MetaClass byAliasMetaClass = findMetaClassByDataSetEntityAlias(dataSetAlias, dataSet.getType(),
                bandsDc.getItem().getReport().getInputParameters());

        if (byAliasMetaClass == null) {
            notifications.create(messageBundle.formatMessage("bandsTab.dataSet.entityAliasInvalid.text", dataSetAlias))
                    .show();
            return null;
        } else {
            MetaClass fetchPlanMetaClass = null;
            if (dataSet.getFetchPlan() != null) {
                fetchPlanMetaClass = metadata.getClass(dataSet.getFetchPlan().getEntityClass());
            }
            if (fetchPlanMetaClass != null && !byAliasMetaClass.getName().equals(fetchPlanMetaClass.getName())) {
                notifications.create(messageBundle.formatMessage("bandsTab.dataSet.entityWasChanged.text", byAliasMetaClass.getName()))
                        .show();
            }
            return byAliasMetaClass;
        }
    }

    @Nullable
    public MetaClass findMetaClassByDataSetEntityAlias(final String alias, final DataSetType dataSetType, final List<ReportInputParameter> reportInputParameters) {
        if (reportInputParameters.isEmpty() || StringUtils.isBlank(alias)) {
            return null;
        }

        String realAlias = DataSetType.MULTI == dataSetType ? StringUtils.substringBefore(alias, "#") : alias;
        boolean isCollectionAlias = !alias.equals(realAlias);

        ReportInputParameter reportInputParameter = reportInputParameters.stream()
                .filter(inputParameter -> realAlias.equals(inputParameter.getAlias()))
                .filter(inputParameter -> suitableByDataSetType(dataSetType, isCollectionAlias, inputParameter.getType()))
                .findFirst()
                .orElse(null);

        return (reportInputParameter != null && !Strings.isNullOrEmpty(reportInputParameter.getEntityMetaClass())) ?
                metadata.getClass(reportInputParameter.getEntityMetaClass()) :
                null;

    }

    protected boolean suitableByDataSetType(DataSetType dataSetType, boolean isCollectionAlias, ParameterType type) {
        if (DataSetType.MULTI == dataSetType) {
            if (isCollectionAlias) {
                return ParameterType.ENTITY == type;
            } else {
                return ParameterType.ENTITY_LIST == type;
            }
        } else if (DataSetType.SINGLE == dataSetType) {
            return ParameterType.ENTITY == type;
        }
        return false;
    }

    @Nullable
    protected ReportRegion dataSetToReportRegion(DataSet dataSet, EntityTree entityTree) {
        boolean isTabulatedRegion;
        FetchPlan fetchPlan = null;
        String collectionPropertyName;
        switch (dataSet.getType()) {
            case SINGLE:
                isTabulatedRegion = false;
                fetchPlan = dataSet.getFetchPlan();
                collectionPropertyName = null;
                break;
            case MULTI:
                isTabulatedRegion = true;
                collectionPropertyName = StringUtils.substringAfter(dataSet.getListEntitiesParamName(), "#");
                if (StringUtils.isBlank(collectionPropertyName) && dataSet.getListEntitiesParamName().contains("#")) {
                    notifications.create(messageBundle.formatMessage("bandsTab.dataSet.entityAliasInvalid.text", getNameForEntityParameter(dataSet)))
                            .show();
                    return null;
                }
                if (StringUtils.isNotBlank(collectionPropertyName)) {

                    if (dataSet.getFetchPlan() != null) {
                        fetchPlan = findSubFetchPlanByCollectionPropertyName(dataSet.getFetchPlan(), collectionPropertyName);

                    }
                    if (fetchPlan == null) {
                        //Fetch plan was never created for current dataset.
                        //We must create minimal fetch plan that contains collection property for ability of creating ReportRegion.regionPropertiesRootNode later
                        MetaClass metaClass = metadata.getClass(entityTree.getEntityTreeRootNode().getMetaClassName());
                        MetaProperty metaProperty = metaClass.getProperty(collectionPropertyName);
                        if (metaProperty.getDomain() != null && metaProperty.getRange().getCardinality().isMany()) {
                            fetchPlan = fetchPlans.builder(metaProperty.getDomain().getJavaClass()).build();
                        } else {
                            notifications.create(messageBundle.formatMessage("bandsTab.dataSet.cantFindCollectionProperty.text",
                                            collectionPropertyName, metaClass.getName()))
                                    .show();
                            return null;
                        }
                    }
                } else {
                    fetchPlan = dataSet.getFetchPlan();
                }
                break;
            default:
                return null;
        }
        return reportWizard.createReportRegionByFetchPlan(entityTree, isTabulatedRegion, fetchPlan, collectionPropertyName);
    }

    protected FetchPlan reportRegionToFetchPlan(EntityTree entityTree, ReportRegion reportRegion) {
        return reportWizard.createFetchPlanByReportRegions(entityTree.getEntityTreeRootNode(), Collections.singletonList(reportRegion));
    }

    @Nullable
    public FetchPlan findSubFetchPlanByCollectionPropertyName(@Nullable FetchPlan fetchPlan, final String propertyName) {
        if (fetchPlan == null) {
            return null;
        }
        for (FetchPlanProperty fetchPlanProperty : fetchPlan.getProperties()) {
            if (propertyName.equals(fetchPlanProperty.getName())) {
                if (fetchPlanProperty.getFetchMode() != null) {
                    return fetchPlanProperty.getFetchPlan();
                }
            }

            if (fetchPlanProperty.getFetchMode() != null) {
                FetchPlan foundFetchPlan = findSubFetchPlanByCollectionPropertyName(fetchPlanProperty.getFetchPlan(), propertyName);
                if (foundFetchPlan != null) {
                    return foundFetchPlan;
                }
            }
        }
        return null;
    }

    @Nullable
    protected String getNameForEntityParameter(DataSet dataSet) {
        String dataSetAlias = null;
        switch (dataSet.getType()) {
            case SINGLE:
                dataSetAlias = dataSet.getEntityParamName();
                break;
            case MULTI:
                dataSetAlias = dataSet.getListEntitiesParamName();
                break;
            default:
                break;
        }
        return dataSetAlias;
    }

    protected void setupReportXml() {
        String xml = reportsSerialization.convertToString(getEditedEntity());
        getEditedEntity().setXml(xml);
    }

    @Install(target = Target.DATA_CONTEXT)
    protected Set<Object> saveDelegate(SaveContext saveContext) {
        Set<Object> result = new HashSet<>();
        Report reportToStore = null;
        for (Object entity : saveContext.getEntitiesToSave()) {
            if (entity instanceof Report) {
                reportToStore = (Report) entity;
            } else if (entity instanceof ReportTemplate) {
                reportToStore = ((ReportTemplate) entity).getReport();
            }
        }

        if (reportToStore != null) {
            result.add(reportsPersistence.save(reportToStore));
        }
        return result;
    }

    @Subscribe("runAction")
    protected void onRunAction(ActionPerformedEvent event) {
        ValidationErrors errors = new ValidationErrors();
        validateBands(errors);
        validateLlmQueriesForRun(errors);
        if (errors.isEmpty()) {
            if (validateInputOutputFormats()) {
                getEditedEntity().setIsTmp(true);

                DialogWindow<InputParametersDialog> inputParametersDialogWindow = dialogWindows.view(this, InputParametersDialog.class)
                        .withAfterCloseListener(e -> bandsTreeDataGrid.focus())
                        .build();

                InputParametersDialog inputParametersDialog = inputParametersDialogWindow.getView();
                inputParametersDialog.setInBackground(reportsClientProperties.getUseBackgroundReportProcessing());
                inputParametersDialog.setReport(getEditedEntity());

                inputParametersDialogWindow.open();
            }
        } else {
            viewValidation.showValidationErrors(errors);
        }
    }

    protected void validateTemplate(ValidationErrors validationErrors) {
        if (getEditedEntity().getDefaultTemplate() == null) {
            validationErrors.add(messageBundle.getMessage("validation.error.defaultTemplateNull"));
        }
    }

    protected void validateBands(ValidationErrors validationErrors) {
        if (getEditedEntity().getRootBand() == null) {
            validationErrors.add(messageBundle.getMessage("validation.error.rootBandNull"));
        }

        BandDefinition rootBandDefinition = getEditedEntity().getRootBandDefinition();
        if (rootBandDefinition == null) {
            return;
        }

        if (CollectionUtils.isNotEmpty(rootBandDefinition.getChildrenBandDefinitions())) {
            Multimap<String, BandDefinition> names = ArrayListMultimap.create();
            names.put(rootBandDefinition.getName(), rootBandDefinition);

            for (BandDefinition band : rootBandDefinition.getChildrenBandDefinitions()) {
                validateBand(validationErrors, band, names);
            }

            checkForNameDuplication(validationErrors, names);
        }

        // Runs regardless of whether the root has children: a streaming flag on the root band (or any
        // structurally invalid streaming setup) must be rejected at save time with the exact runtime
        // rules, not only at render time. The support returns no violations when there is no streaming band.
        for (StreamingReportValidator.Violation violation
                : streamingReportValidationSupport.validate(rootBandDefinition)) {
            validationErrors.add(streamingViolationMessage(violation));
        }
    }

    protected String streamingViolationMessage(StreamingReportValidator.Violation violation) {
        String key = switch (violation.type()) {
            case MULTIPLE_STREAMING_BANDS -> "validation.error.streamingBandSingle";
            case NOT_FIRST_LEVEL -> "validation.error.streamingBandFirstLevel";
            case NOT_HORIZONTAL -> "validation.error.streamingBandHorizontal";
            case HAS_CHILDREN -> "validation.error.streamingBandChildren";
            case NOT_SINGLE_QUERY -> "validation.error.streamingBandSingleDataSet";
            case LOADER_NOT_STREAMING -> "validation.error.streamingBandLoaderType";
            case QUERY_NOT_STREAMING -> "validation.error.streamingBandUserPermissions";
            case NON_HORIZONTAL_BAND_IN_REPORT -> "validation.error.streamingReportNonHorizontalBand";
        };

        return messageBundle.formatMessage(key, violation.bandName());
    }

    protected void checkForNameDuplication(ValidationErrors errors, Multimap<String, BandDefinition> names) {
        for (String name : names.keySet()) {
            Collection<BandDefinition> bandDefinitionsWithsSameNames = names.get(name);
            if (bandDefinitionsWithsSameNames != null && bandDefinitionsWithsSameNames.size() > 1) {
                errors.add(messageBundle.formatMessage("validation.error.bandNamesDuplicated", name));
            }
        }
    }

    /**
     * Refuses an LLM data set whose query a run could not use. Neither the prompt nor the query is required, so
     * that an author whose generation failed keeps the rest of the work; running a data set without a query is
     * refused by {@link #validateLlmQueriesForRun(ValidationErrors)} instead.
     */
    protected void validateLlmDataSet(ValidationErrors errors, DataSet dataSet) {
        validateLlmStoredQuery(errors, dataSet);
    }

    /**
     * Refuses a query the data set could not run: one whose document is unreadable, and one left without
     * columns — the band rows are keyed by those, so a query that names none returns nothing a template could
     * print. A data set without a query passes.
     */
    protected void validateLlmStoredQuery(ValidationErrors errors, DataSet dataSet) {
        String query = llmQueryToValidate(dataSet);
        if (StringUtils.isBlank(query)) {
            return;
        }

        if (llmQueryEditing && dataSet == llmEditedDataSet) {
            // Rows nobody named are ignored just as they will be when the draft is normalized.
            List<String> named = editedLlmQueryColumns().stream().filter(StringUtils::isNotBlank).toList();
            if (named.isEmpty()) {
                errors.add(messageBundle.formatMessage(
                        "validation.error.llmDataSetColumnsEmpty", dataSet.getName()));
            } else if (hasDuplicates(named)) {
                errors.add(messageBundle.formatMessage(
                        "validation.error.llmDataSetColumnsDuplicate", dataSet.getName()));
            }
            return;
        }

        LlmDataQuery storedQuery;
        try {
            storedQuery = llmDataSetGenerationSupport.readStoredQueryOrFail(dataSet);
        } catch (LlmDataQueryException e) {
            errors.add(messageBundle.formatMessage(
                    "validation.error.llmDataSetStoredQueryUnreadable", dataSet.getName()));
            return;
        }

        if (storedQuery == null) {
            return;
        }

        List<String> named = storedQuery.getResultProperties().stream().filter(StringUtils::isNotBlank).toList();
        if (named.isEmpty()) {
            errors.add(messageBundle.formatMessage(
                    "validation.error.llmDataSetColumnsEmpty", dataSet.getName()));
        } else if (hasDuplicates(named)) {
            // A row of a band is keyed by these names, so a duplicate loses one of the values the query
            // selects — silently, which is why a run refuses such a query outright.
            errors.add(messageBundle.formatMessage(
                    "validation.error.llmDataSetColumnsDuplicate", dataSet.getName()));
        }
    }

    protected boolean hasDuplicates(List<String> names) {
        return new HashSet<>(names).size() != names.size();
    }

    /**
     * Refuses to run a report with an LLM data set that has no query. Saving one is allowed, but a run executes
     * the stored query and generates nothing, so it would fail only after the parameters have been filled in.
     */
    protected void validateLlmQueriesForRun(ValidationErrors errors) {
        for (BandDefinition band : getEditedEntity().getBands()) {
            if (band.getDataSets() == null) {
                continue;
            }

            for (DataSet dataSet : band.getDataSets()) {
                if (dataSet.getType() == DataSetType.LLM && StringUtils.isBlank(llmQueryToValidate(dataSet))) {
                    errors.add(messageBundle.formatMessage(
                            "validation.error.llmDataSetStoredQueryNull", dataSet.getName()));
                }
            }
        }
    }

    /**
     * Returns the query the data set is about to be saved or run with. Validation observes the draft of an
     * unfinished edit but does not finish it, so this is the text on screen while the query is being edited, and
     * the stored document otherwise.
     */
    @Nullable
    protected String llmQueryToValidate(DataSet dataSet) {
        return llmQueryEditing && dataSet == llmEditedDataSet
                ? llmGeneratedQueryCodeEditor.getValue()
                : dataSet.getLlmGeneratedQuery();
    }

    protected void validateBand(ValidationErrors errors, BandDefinition band, Multimap<String, BandDefinition> names) {
        names.put(band.getName(), band);

        if (StringUtils.isBlank(band.getName())) {
            errors.add(messageBundle.getMessage("validation.error.bandNameNull"));
        }

        if (band.getBandOrientation() == BandOrientation.UNDEFINED) {
            errors.add(messageBundle.formatMessage("validation.error.bandOrientationNull", band.getName()));
        }

        if (Boolean.TRUE.equals(band.getStreaming()) && Boolean.TRUE.equals(band.getMultiDataSet())) {
            // Multi-dataset mode is a designer-level concept the shared validator cannot see:
            // it only observes the resulting dataset list. Name the real cause (the multi-dataset flag)
            // rather than reusing the generic "must have exactly one dataset" message.
            errors.add(messageBundle.formatMessage("validation.error.streamingBandMultiDataSet", band.getName()));
        }

        if (CollectionUtils.isNotEmpty(band.getDataSets())) {
            for (DataSet dataSet : band.getDataSets()) {
                if (StringUtils.isBlank(dataSet.getName())) {
                    errors.add(messageBundle.getMessage("validation.error.dataSetNameNull"));
                }

                if (dataSet.getType() == null) {
                    errors.add(messageBundle.formatMessage("validation.error.dataSetTypeNull", dataSet.getName()));
                }

                if (dataSet.getType() == DataSetType.GROOVY
                        || dataSet.getType() == DataSetType.SQL
                        || dataSet.getType() == DataSetType.JPQL) {
                    if (StringUtils.isBlank(dataSet.getScript())) {
                        errors.add(messageBundle.formatMessage(
                                "validation.error.dataSetScriptNull", dataSet.getName()));
                    }
                } else if (dataSet.getType() == DataSetType.JSON) {
                    if (StringUtils.isBlank(dataSet.getJsonSourceText())
                            && dataSet.getJsonSourceType() != JsonSourceType.PARAMETER) {
                        errors.add(messageBundle.formatMessage(
                                "validation.error.jsonDataSetScriptNull", dataSet.getName()));
                    }
                } else if (dataSet.getType() == DataSetType.LLM) {
                    validateLlmDataSet(errors, dataSet);
                }
            }
        }

        if (CollectionUtils.isNotEmpty(band.getChildrenBandDefinitions())) {
            for (BandDefinition child : band.getChildrenBandDefinitions()) {
                validateBand(errors, child, names);
            }
        }
    }

    // todo check can we implement
    /*protected void setScreenCaption() {
        if (!StringUtils.isEmpty(getEditedEntity().getName())) {
            getWindow().setCaption(messageBundle.formatMessage("reportEditor.format", getEditedEntity().getName()));
        }
    }*/

    protected boolean validateInputOutputFormats() {
        ReportTemplate template = getEditedEntity().getDefaultTemplate();
        if (template != null && !template.isCustom()
                && template.getReportOutputType() != ReportOutputType.CHART
                && template.getReportOutputType() != ReportOutputType.TABLE
                && template.getReportOutputType() != ReportOutputType.PIVOT_TABLE) {
            String inputType = template.getExt();
            if (!ReportPrintHelper.getInputOutputTypesMapping().containsKey(inputType) ||
                    !ReportPrintHelper.getInputOutputTypesMapping().get(inputType).contains(template.getReportOutputType())) {
                notifications.create(messageBundle.getMessage("validation.error.inputOutputTypesIncompatible"))
                        .withType(Notifications.Type.ERROR)
                        .withPosition(Notification.Position.BOTTOM_END)
                        .show();
                return false;
            }
        }
        return true;
    }

    protected BandDefinition createRootBandDefinition(Report report) {
        BandDefinition rootDefinition = dataContext.create(BandDefinition.class);
        rootDefinition.setName(ROOT_BAND);
        rootDefinition.setPosition(0);
        rootDefinition.setReport(report);

        DataSet dataSet = dataSetFactory.createEmptyDataSet(rootDefinition);
        dataSet.setName(getDefaultDataSetName(rootDefinition));

        rootDefinition.getDataSets().add(dataSet);

        return rootDefinition;
    }

    protected String getDefaultDataSetName(BandDefinition band) {
        return "dataSet" + (band.getDataSets().size() + 1);
    }

    protected boolean isUpdatePermitted() {
        return secureOperations.isEntityUpdatePermitted(metadata.getClass(Report.class), policyStore);
    }

    protected void orderBandDefinitions(BandDefinition parent) {
        if (parent.getChildrenBandDefinitions() != null) {
            List<BandDefinition> childrenBandDefinitions = parent.getChildrenBandDefinitions();
            for (int i = 0, childrenBandDefinitionsSize = childrenBandDefinitions.size(); i < childrenBandDefinitionsSize; i++) {
                BandDefinition bandDefinition = childrenBandDefinitions.get(i);
                bandDefinition.setPosition(i);
            }
            sortBandDefinitionsByPosition();
        }
    }

    public void sortBandDefinitionsByPosition() {
        bandsDc.getSorter().sort(Sort.by(Sort.Direction.ASC, "position"));
    }

    private void removeChildrenCascade(Collection<?> selected) {
        for (Object o : selected) {
            BandDefinition definition = (BandDefinition) o;
            BandDefinition parentDefinition = definition.getParentBandDefinition();
            if (parentDefinition != null) {
                definition.getParentBandDefinition().getChildrenBandDefinitions().remove(definition);
            }

            if (definition.getChildrenBandDefinitions() != null) {
                removeChildrenCascade(new ArrayList<>(definition.getChildrenBandDefinitions()));
            }

            if (definition.getDataSets() != null) {
                bandsDc.setItem(definition);
                for (DataSet dataSet : new ArrayList<>(definition.getDataSets())) {
                    if (entityStates.isNew(dataSet)) {
                        dataSetsDc.getMutableItems().remove(dataSet);
                    }
                }
            }
            bandsDc.getMutableItems().remove(definition);
        }
    }

    protected boolean isUpBandButtonEnabled() {
        BandDefinition selectedItem = bandsTreeDataGrid.getSingleSelectedItem();
        return selectedItem != null && selectedItem.getPosition() > 0 && isUpdatePermitted();
    }

    protected boolean isDownBandButtonEnabled() {
        BandDefinition bandDefinition = bandsTreeDataGrid.getSingleSelectedItem();
        if (bandDefinition != null) {
            BandDefinition parent = bandDefinition.getParentBandDefinition();
            return parent != null &&
                    parent.getChildrenBandDefinitions() != null &&
                    bandDefinition.getPosition() < parent.getChildrenBandDefinitions().size() - 1
                    && isUpdatePermitted();
        }
        return false;
    }

    protected void refreshBandActionStates() {
        bandsTreeDataGrid.getActions().forEach(Action::refreshState);
    }

    protected void refreshDataSetsActionStates() {
        dataSetsDataGrid.getActions().forEach(Action::refreshState);
    }

    protected void updateBandFieldRequiredIndicators(@Nullable BandDefinition item) {
        boolean required = !(item == null || reportDc.getItem().getRootBandDefinition().equals(item));
        parentBandField.setRequired(required);
//        parentBandField.setEmptySelectionAllowed(!required);
        orientationField.setRequired(required);
        orientationField.setEmptySelectionAllowed(!required);
        bandNameField.setRequired(item != null);
    }

    protected void updateBandFieldsAvailability(@Nullable BandDefinition item) {
        boolean enabled = item != null;
        parentBandField.setEnabled(enabled);
        orientationField.setEnabled(enabled);
        bandNameField.setEnabled(enabled);
    }

    protected void selectFirstDataSet() {
        if (!dataSetsDc.getItems().isEmpty()) {
            DataSet item = dataSetsDc.getItems().iterator().next();
            dataSetsDataGrid.select(item);
        } else {
            dataSetsDataGrid.deselectAll();
        }
    }

    @SuppressWarnings("unchecked")
    protected void initDataSetsDataGrid() {
        dataGridDecorator.decorate(dataSetsDataGrid, dataSetsDc, bandsDc);
        dataSetsDataGrid
                .addComponentColumn(this::dataSetTypeColumnValueProvider)
                .setKey("typeEditor")
                .setHeader(messageBundle.getMessage("bandsTab.dataSetsDataGrid.typeColumn.header"));

        dataSetsDataGrid.getActions().forEach(action -> action.setText(""));
    }

    protected void initBandsTreeDataGrid() {
        bandsTreeDataGrid.getActions().forEach(action -> action.setText(""));
    }

    @SuppressWarnings("unchecked")
    protected Component dataSetTypeColumnValueProvider(DataSet item) {
        JmixComboBox<DataSetType> field = uiComponents.create(JmixComboBox.class);
        field.setItems(getDataSetTypeOptions());
        field.setValue(item.getType());
        field.setRequired(true);
        field.setStatusChangeHandler(typedTextFieldStatusContext -> {/*do nothing*/});
        field.setWidthFull();
        field.addValueChangeListener(event -> {
            // The type is set first, so the item-change handler that follows sees the type the row now has and
            // rebuilds the fields that depend on it. A property change of a row that is not the shown one
            // leaves the details panel alone, which is what makes this order safe.
            item.setType(event.getValue());
            // Avoiding bug with not selected edited row
            dataSetsDc.setItem(item);
            dataSetsDataGrid.select(item);
        });
        return field;
    }

    /**
     * Returns the data set types the designer offers. The list is fixed for the lifetime of the view: replacing
     * or refreshing the items of a bound {@code Select} clears its value, and that null would be written back to
     * the data set.
     */
    protected List<DataSetType> getDataSetTypeOptions() {
        if (dataSetTypeOptions == null) {
            dataSetTypeOptions = buildDataSetTypeOptions();
        }

        return dataSetTypeOptions;
    }

    protected List<DataSetType> buildDataSetTypeOptions() {
        ArrayList<DataSetType> options = new ArrayList<>(Arrays.asList(DataSetType.values()));
        options.remove(DataSetType.DELEGATE); // can't set it up in runtime editor

        if (!llmDataSetGenerationSupport.isTypeSupported()) {
            // Authoring such a data set needs the AI Tools add-on: its query is required and there would be
            // nothing here to produce one. A run is a separate matter — a report authored elsewhere runs
            // without the add-on — and so is a model, which only generating a query needs: a data set whose
            // query is already stored is edited without one, so the type stays on offer.
            options.remove(DataSetType.LLM);
        }

        return options;
    }

    protected void updateDataSetsLayout(boolean isMultiDataSet) {
        singleDataSetTypeField.setVisible(!isMultiDataSet);
        singleDataSetLayout.setVisible(!isMultiDataSet);
        multiDataSetLayout.setVisible(isMultiDataSet);

        dataSetTypeLayout.removeFromParent();
        if (isMultiDataSet) {
            // Caution! Selection helps to avoid generating rows without fields.
            Set<DataSet> selected = dataSetsDataGrid.getSelectedItems();
            dataSetsDataGrid.deselectAll();
            dataSetsDataGrid.select(selected);


            dataSetDetailsLayout.add(dataSetTypeLayout);
        } else {
            singleDataSetLayout.add(dataSetTypeLayout);
        }
    }

    protected boolean isChildOrEqual(BandDefinition definition, @Nullable BandDefinition child) {
        if (definition.equals(child)) {
            return true;
        } else if (child != null) {
            return isChildOrEqual(definition, child.getParentBandDefinition());
        } else {
            return false;
        }
    }

    protected void applyVisibilityRules(DataSet item) {
        applyVisibilityRulesForType(item);
        if (item.getType() == DataSetType.SINGLE || item.getType() == DataSetType.MULTI) {
            applyVisibilityRulesForEntityType(item);
        }
    }

    protected void applyVisibilityRulesForType(DataSet dataSet) {
        hideAllDataSetEditComponents();

        if (dataSet.getType() != null) {
            switch (dataSet.getType()) {
                case SQL:
                    codeEditorLabel.setText(messageBundle.getMessage("report.sqlScript.title"));
                    dataStoreField.setVisible(true);
                    isProcessTemplateField.setVisible(true);
                    dataSetScriptBox.setVisible(true);
                    break;
                case JPQL:
                    codeEditorLabel.setText(messageBundle.getMessage("report.jpqlScript.title"));
                    dataStoreField.setVisible(true);
                    isProcessTemplateField.setVisible(true);
                    useDataManagerField.setVisible(true);
                    dataSetScriptBox.setVisible(true);
                    break;
                case GROOVY:
                    codeEditorLabel.setText(messageBundle.getMessage("report.groovyScript.title"));
                    dataSetScriptBox.setVisible(true);
                    break;
                case SINGLE:
                    // todo rp rename
                    commonEntityGrid.setVisible(true);
                    setCommonEntityGridVisibility(true, false);
                    break;
                case MULTI:
                    commonEntityGrid.setVisible(true);
                    setCommonEntityGridVisibility(false, true);
                    break;
                case JSON:
                    initJsonDataSetOptions(dataSet);
                    jsonDataSetTypeVBox.setVisible(true);
                    break;
                case LLM:
                    llmDataSetTypeBox.setVisible(true);
                    break;
                default:
                    break;
            }

            CodeEditorMode codeEditorMode = getCodeEditorMode(dataSet);
            dataSetScriptCodeEditor.setMode(codeEditorMode);

            dataSetScriptCodeEditorHelpBtn.setVisible(CodeEditorMode.GROOVY.equals(dataSetScriptCodeEditor.getMode()));
        }

        updateGroovyEditorsState(dataSet);
    }

    protected void updateFetchPlanNameFieldItems(@Nullable ReportInputParameter reportInputParameter) {
        if (reportInputParameter == null
                || StringUtils.isBlank(reportInputParameter.getEntityMetaClass())) {
            fetchPlanNameFieldBinder.setItemsSilently(Collections.emptyList());
            return;
        }

        MetaClass parameterMetaClass = metadata.getClass(reportInputParameter.getEntityMetaClass());
        Collection<String> fetchPlanNames = new ArrayList<>(fetchPlanRepository.getFetchPlanNames(parameterMetaClass));
        fetchPlanNames.add(FetchPlan.LOCAL);
        fetchPlanNames.add(FetchPlan.INSTANCE_NAME);
        fetchPlanNames.add(FetchPlan.BASE);

        fetchPlanNameFieldBinder.setItemsSilently(fetchPlanNames);
    }

    @Nullable
    protected ReportInputParameter findParameterByAlias(String alias) {
        for (ReportInputParameter reportInputParameter : parametersDc.getItems()) {
            if (reportInputParameter.getAlias().equals(alias)) {
                return reportInputParameter;
            }
        }
        return null;
    }

    protected void hideAllDataSetEditComponents() {
        dataStoreField.setVisible(false);
        isProcessTemplateField.setVisible(false);
        useDataManagerField.setVisible(false);
        dataSetScriptBox.setVisible(false);
        commonEntityGrid.setVisible(false);
        jsonDataSetTypeVBox.setVisible(false);
        llmDataSetTypeBox.setVisible(false);
    }

    protected void initLlmDataSetComponents() {
        // A locked panel shows the columns as plain text, and the fields appear only while the query is
        // unlocked, so the declarative renderer is kept to switch back to.
        Grid.Column<LlmQueryColumn> nameColumn = llmColumnNameColumn();
        llmColumnNameRenderer = nameColumn != null ? nameColumn.getRenderer() : null;
        llmGeneratedColumnsDataGrid.addSelectionListener(event ->
                llmRemoveColumnBtn.setEnabled(isLlmQueryEditorEditable()
                        && event.getFirstSelectedItem().isPresent()));

        // Every change of the text is assembled into the stored document, so that saving the report or leaving
        // the data set cannot drop an edit.
        llmGeneratedQueryCodeEditor.addValueChangeListener(event -> assembleEditedQuery());

        setLlmQueryEditing(false);
    }

    @SuppressWarnings("unchecked")
    protected Component createLlmColumnNameField(LlmQueryColumn column) {
        TypedTextField<String> field = uiComponents.create(TypedTextField.class);
        field.setWidthFull();

        // A name typed into the last field must reach the stored document even if editing ends on the button
        // right away: the default mode would only send it once the field loses focus, and finishing the mode
        // removes the field before that happens.
        field.setValueChangeMode(ValueChangeMode.EAGER);

        field.setValue(StringUtils.defaultString(column.getName()));
        field.addTypedValueChangeListener(event -> column.setName(event.getValue()));

        field.addFocusListener(event -> llmGeneratedColumnsDataGrid.select(column));
        return field;
    }

    /**
     * Returns the column the names of an LLM data set's query columns are shown in, or {@code null} when the
     * grid has none. FlowUI removes a column whose attribute the current user may not read, and
     * {@link LlmQueryColumn} is an entity like any other: a role written by hand, without a policy for it,
     * leaves this grid without its only column. The panel is then read-only for the columns rather than broken —
     * a missing policy must not take the report designer down with it.
     */
    protected Grid.@Nullable Column<LlmQueryColumn> llmColumnNameColumn() {
        return llmGeneratedColumnsDataGrid.getColumnByKey(LLM_COLUMN_NAME_KEY);
    }

    /**
     * Renders a column name as a field that survives its own edit. A name typed into it renames the column,
     * which refreshes the row it is in; a renderer that can only create would answer that refresh with a new
     * field, and the one being typed into would leave the grid, taking the focus and the caret with it.
     * <p>
     * Keeping the field as it is shows the current name all the same: while the panel is unlocked, that field is
     * the only thing that renames its column, and every other change to the list — filling it, dropping the
     * nameless rows, locking the panel again — replaces the items or the renderer and re-renders the grid.
     */
    protected Renderer<LlmQueryColumn> createLlmColumnNameRenderer() {
        return new ComponentRenderer<>(this::createLlmColumnNameField, (field, column) -> field);
    }

    protected void setLlmQueryEditing(boolean editing) {
        if (editing && !isLlmPanelEditable()) {
            return;
        }

        DataSet editedDataSet = editing ? dataSetsDc.getItemOrNull() : null;
        if (editing && (!llmQueryEditing || llmEditedDataSet != editedDataSet)) {
            touchLlmQueryDraft(editedDataSet);
        }

        llmQueryEditing = editing;
        llmEditedDataSet = editedDataSet;

        updateLlmQueryEditingControls();
    }

    protected void updateLlmQueryEditingControls() {
        boolean editorEditable = isLlmQueryEditorEditable();

        llmGeneratedQueryCodeEditor.setReadOnly(!editorEditable);
        llmColumnsButtonsLayout.setVisible(editorEditable);
        llmAddColumnBtn.setEnabled(editorEditable);
        llmRemoveColumnBtn.setEnabled(editorEditable
                && llmGeneratedColumnsDataGrid.getSingleSelectedItem() != null);

        // The button carries the mode in its icon: a pencil offers the edit, a check ends it.
        llmEditQueryBtn.setIcon(icons.get(llmQueryEditing ? JmixFontIcon.CHECK : JmixFontIcon.PENCIL));
        llmEditQueryBtn.setTooltipText(messageBundle.getMessage(llmQueryEditing
                ? "bandsTab.dataSetTypeLayout.llmEditQueryBtn.doneTooltip"
                : "bandsTab.dataSetTypeLayout.llmEditQueryBtn.editTooltip"));

        Grid.Column<LlmQueryColumn> nameColumn = llmColumnNameColumn();
        if (nameColumn != null && llmColumnNameRenderer != null) {
            nameColumn.setRenderer(editorEditable ? createLlmColumnNameRenderer() : llmColumnNameRenderer);
        }
    }

    protected boolean isLlmQueryEditorEditable() {
        return llmQueryEditing && isLlmPanelEditable();
    }

    protected void assembleEditedQuery() {
        DataSet dataSet = dataSetsDc.getItemOrNull();
        if (!llmQueryEditing || dataSet == null || dataSet.getType() != DataSetType.LLM) {
            return;
        }

        touchLlmQueryDraft(dataSet);

        // Blank text in the middle of an edit is a query about to be retyped, not a query being dropped: the
        // document is only cleared when the editing ends, so that a cut-and-paste keeps what it described.
        llmDataSetGenerationSupport.storeEditedQuery(dataSet, llmGeneratedQueryCodeEditor.getValue(),
                editedLlmQueryColumns());
    }

    protected void touchLlmQueryDraft(@Nullable DataSet dataSet) {
        if (dataSet != null) {
            llmQueryDraftRevisions.merge(dataSet, 1L, Long::sum);
        }
    }

    protected long getLlmQueryDraftRevision(DataSet dataSet) {
        return llmQueryDraftRevisions.getOrDefault(dataSet, 0L);
    }

    protected List<String> editedLlmQueryColumns() {
        return llmQueryColumnsDc.getItems().stream()
                .map(LlmQueryColumn::getName)
                .toList();
    }

    /**
     * Ends the editing of the query the panel was unlocked for, whichever way it ends: the check button, moving
     * to another data set, or successfully saving the report. Only here do the rows left without a name go away
     * and a query left blank clear the stored document.
     */
    protected void finishLlmQueryEditing() {
        if (!llmQueryEditing) {
            return;
        }

        DataSet dataSet = llmEditedDataSet;
        setLlmQueryEditing(false);

        if (dataSet == null || dataSet.getType() != DataSetType.LLM) {
            return;
        }

        removeBlankLlmQueryColumns();
        llmDataSetGenerationSupport.finishEditedQuery(dataSet, llmGeneratedQueryCodeEditor.getValue(),
                editedLlmQueryColumns());
        showEditedQueryProblems(llmDataSetGenerationSupport.readStoredQuery(dataSet));
    }

    /**
     * Says what would make a freshly generated query fail a report run. Generation already gave it one chance
     * to be corrected, so what is left is what the model could not fix and the author now can.
     */
    protected void showGeneratedQueryProblems(@Nullable LlmDataQuery query) {
        showLlmQueryProblems(query, "bandsTab.dataSetTypeLayout.llmGeneratedQueryProblems");
    }

    /**
     * Says what would make a hand-edited query fail a report run. Nothing corrects such a query — it is the
     * author's — so this is only ever a report of what is wrong with it.
     */
    protected void showEditedQueryProblems(@Nullable LlmDataQuery query) {
        showLlmQueryProblems(query, "bandsTab.dataSetTypeLayout.llmQueryProblems");
    }

    /**
     * Says what would make the stored query fail a report run, right after it is stored. A query is checked
     * without running it and without asking the model anything, so an author learns of a broken query while
     * the panel that produced it is still open, instead of on the next run of the report.
     */
    protected void showLlmQueryProblems(@Nullable LlmDataQuery query, String messageKey) {
        if (query == null) {
            return;
        }

        List<String> problems = llmDataSetGenerationSupport.validate(query);
        if (problems.isEmpty()) {
            return;
        }

        notifications.create(messageBundle.formatMessage(messageKey, String.join("; ", problems)))
                .withType(Notifications.Type.WARNING)
                .show();
    }

    /**
     * Says which optional report parameters the stored queries of this report compare without a guard — the one
     * way this data set type prints wrong data instead of failing.
     * <p>
     * A run binds an empty optional parameter as {@code null}, and an unguarded comparison against {@code null}
     * matches nothing: the band comes out empty with no error anywhere. Generation is told to write
     * {@code (:name is null or …)}, but a model can ignore the rule, a hand edit can miss it, and — the case
     * nothing else would catch — making a parameter optional turns a comparison written for a required one into
     * exactly this. Every query is therefore read on save, which is where the whole report is in its stored form.
     */
    protected void warnAboutUnguardedOptionalParametersInReport() {
        List<String> affected = new ArrayList<>();
        for (BandDefinition band : getEditedEntity().getBands()) {
            if (band.getDataSets() == null) {
                continue;
            }

            for (DataSet dataSet : band.getDataSets()) {
                if (dataSet.getType() != DataSetType.LLM) {
                    continue;
                }

                LlmDataQuery query = llmDataSetGenerationSupport.readStoredQuery(dataSet);
                if (query == null) {
                    continue;
                }

                List<String> unguarded =
                        llmDataSetGenerationSupport.unguardedOptionalParameters(dataSet, query);
                if (!unguarded.isEmpty()) {
                    affected.add(dataSet.getName() + " (" + String.join(", ", unguarded) + ")");
                }
            }
        }

        if (affected.isEmpty()) {
            return;
        }

        notifications.create(messageBundle.formatMessage(
                        "bandsTab.dataSetTypeLayout.llmUnguardedOptionalParametersInReport",
                        String.join("; ", affected)))
                .withType(Notifications.Type.WARNING)
                .show();
    }

    /**
     * Says whether the stored query of the data set on screen answers a prompt that has since been edited.
     * <p>
     * Only that data set: the container reports a property change of every data set of the band, while the
     * notice belongs to the panel, so a prompt edited elsewhere must leave it as it is — the same reason the
     * type branch refreshes the panel only for the data set it shows.
     */
    protected void updateLlmStaleQueryNotice(DataSet dataSet) {
        if (dataSet != dataSetsDc.getItemOrNull() || dataSet.getType() != DataSetType.LLM) {
            return;
        }

        // The prompt was edited, so a query generated earlier answers the previous wording.
        llmStaleQueryNotice.setVisible(StringUtils.isNotBlank(dataSet.getLlmGeneratedQuery()));
    }

    /**
     * Drops what only an LLM data set is described by when the data set becomes one of another type. Kept
     * otherwise, a stored query would be saved and exported with a data set nothing reads it for, and would
     * come back as the current query if the type were switched back.
     */
    protected void clearLlmPropertiesIfNotLlm(DataSet dataSet) {
        // A data set left without a type is one being retyped, not one that stopped being an LLM data set.
        if (dataSet.getType() == null || dataSet.getType() == DataSetType.LLM) {
            return;
        }

        dataSet.setLlmGeneratedQuery(null);
    }

    protected void fillLlmQueryColumns(@Nullable LlmDataQuery storedQuery) {
        llmQueryColumnsDc.setItems(storedQuery == null
                ? Collections.emptyList()
                : storedQuery.getResultProperties().stream()
                        .map(this::createLlmQueryColumn)
                        .toList());
    }

    protected void refreshLlmPanelIfShown(DataSet dataSet) {
        if (dataSet != dataSetsDc.getItemOrNull()) {
            return;
        }

        if (dataSet.getType() == DataSetType.LLM) {
            initLlmDataSetOptions(dataSet);
        } else {
            // The panel now belongs to a data set of another type, and the query it was unlocked for is gone.
            setLlmQueryEditing(false);
        }
    }

    protected void initLlmDataSetOptions(DataSet dataSet) {
        setLlmQueryEditing(false);
        // What the last generation changed is said about the query the panel is leaving, not about this one.
        llmColumnsChangedNotice.setVisible(false);
        // The stale notice talks about a stored query; without one there is nothing for it to be stale about.
        llmStaleQueryNotice.setVisible(llmStaleQueryNotice.isVisible()
                && StringUtils.isNotBlank(dataSet.getLlmGeneratedQuery()));
        updateLlmPanelAvailability();

        LlmDataQuery storedQuery;
        List<String> warnings;
        try {
            storedQuery = llmDataSetGenerationSupport.readStoredQueryOrFail(dataSet);
            warnings = storedQuery != null ? storedQuery.getWarnings() : Collections.emptyList();
        } catch (LlmDataQueryException e) {
            // The document is there but unreadable: saying so is the only way the author learns of it before
            // the first run does.
            storedQuery = null;
            warnings = List.of(e.getMessage());
        }

        llmGeneratedQueryCodeEditor.setValue(storedQuery != null ? storedQuery.getJpql() : "");
        fillLlmQueryColumns(storedQuery);
        String explanation = storedQuery != null
                ? StringUtils.defaultString(storedQuery.getExplanation())
                : "";
        llmGeneratedExplanationSpan.setText(explanation);

        // A badge with no text would still paint its background and its icon, hence the visibility.
        boolean warningsExists = !warnings.isEmpty();
        llmGeneratedWarningsBadge.setVisible(warningsExists);
        if (warningsExists) {
            llmGeneratedWarningsBadge.setText(String.join("; ", warnings));
        }

        llmGeneratedQueryNotesBox.setVisible(StringUtils.isNotEmpty(explanation) || warningsExists);
    }

    /**
     * Keeps the panel read-only when either the application cannot serve the type or the report itself was
     * opened without editing rights.
     */
    protected void updateLlmPanelAvailability() {
        boolean editable = isLlmPanelEditable();

        // Everything but generation works without a model behind it: a stored query is edited by hand, checked
        // and run, so only the button that calls the model follows generation availability.
        llmGenerateBtn.setEnabled(editable && llmDataSetGenerationSupport.isGenerationAvailable());
        llmEditQueryBtn.setEnabled(editable);
        llmPromptField.setReadOnly(!editable);
        updateLlmQueryEditingControls();
    }

    protected boolean isLlmPanelEditable() {
        return !isReadOnly() && llmDataSetGenerationSupport.isTypeSupported();
    }

    @Subscribe
    public void onReadOnlyChangeEvent(ReadOnlyTracker.ReadOnlyChangeEvent event) {
        if (event.isReadOnly()) {
            // An attempt started with editing rights must not become applicable again if the view is later
            // switched back to writable before its response arrives.
            latestLlmGeneration.clear();
        }

        // Read-only changes only whether an open draft can be touched. Its logical editing state is kept so
        // that returning to writable mode resumes the same draft and a later save still finalizes it.
        DataSet dataSet = dataSetsDc.getItemOrNull();
        if (dataSet != null && dataSet.getType() == DataSetType.LLM) {
            updateLlmPanelAvailability();
        }
    }

    protected void showLlmColumnsChangedNotice(List<String> previousColumns, List<String> generatedColumns) {
        LlmDataSetGenerationSupport.ColumnsChange change =
                llmDataSetGenerationSupport.compareColumns(previousColumns, generatedColumns);

        llmColumnsChangedNotice.setVisible(!change.isEmpty());
        if (change.isEmpty()) {
            return;
        }

        List<String> parts = new ArrayList<>();
        if (!change.added().isEmpty()) {
            parts.add(messageBundle.formatMessage("bandsTab.dataSetTypeLayout.llmColumnsChangedNotice.added",
                    String.join(", ", change.added())));
        }
        if (!change.disappeared().isEmpty()) {
            parts.add(messageBundle.formatMessage("bandsTab.dataSetTypeLayout.llmColumnsChangedNotice.disappeared",
                    String.join(", ", change.disappeared())));
        }

        llmColumnsChangedNotice.setText(String.join("; ", parts));
    }

    protected LlmQueryColumn createLlmQueryColumn(String name) {
        LlmQueryColumn column = metadata.create(LlmQueryColumn.class);
        column.setName(name);
        return column;
    }

    protected void applyVisibilityRulesForEntityType(DataSet item) {
        fetchPlanNameField.setVisible(false);
        fetchPlanEditButton.setVisible(false);
        isUseExistingFetchPlanField.setVisible(false);

        if (Boolean.TRUE.equals(item.getUseExistingFetchPLan())) {
            fetchPlanNameField.setVisible(true);
        } else {
            fetchPlanEditButton.setVisible(true);
        }

        isUseExistingFetchPlanField.setVisible(true);
    }

    protected void initJsonDataSetOptions(DataSet dataSet) {
        setJsonDataSetFieldsVisibility(false);

        jsonSourceTypeField.setVisible(true);
        jsonPathQueryTextAreaField.setVisible(true);

        if (dataSet.getJsonSourceType() == null) {
            dataSet.setJsonSourceType(JsonSourceType.GROOVY_SCRIPT);
        }

        switch (dataSet.getJsonSourceType()) {
            case GROOVY_SCRIPT:
                jsonGroovyCodeEditorBox.setVisible(true);
                jsonDataSetTypeVBox.expand(jsonGroovyCodeEditor);
                break;
            case URL:
                jsonSourceURLTextArea.setVisible(true);
                jsonDataSetTypeVBox.expand(jsonSourceURLTextArea);
                break;
            case PARAMETER:
                jsonQueryParameterField.setVisible(true);
                break;
            default:
                break;
        }

        updateGroovyEditorsState(dataSet);
    }

    protected void setJsonDataSetFieldsVisibility(boolean visible) {
        jsonSourceTypeField.setVisible(visible);
        jsonPathQueryTextAreaField.setVisible(visible);
        jsonSourceURLTextArea.setVisible(visible);
        jsonQueryParameterField.setVisible(visible);
        jsonGroovyCodeEditorBox.setVisible(visible);
    }

    protected void initDataStoreField() {
        List<String> stores = new ArrayList<>(this.stores.getAdditional());
        stores.add(Stores.MAIN);
        dataStoreField.setItems(new ListDataProvider<>(stores));
        dataStoreField.setItemLabelGenerator(storeName -> {
            if (Stores.MAIN.equals(storeName)) {
                return messageBundle.getMessage("bandsTab.dataSet.dataStoreMain");
            }
            if (storeName == null) {
                return dataStoreField.getEmptySelectionCaption();
            }
            return storeName;
        });
    }

    protected void initEntitiesParamField() {
        entitiesParamField.addCustomValueSetListener(customValueEvent ->
                dataSetsDc.getItem().setListEntitiesParamName(customValueEvent.getDetail()));

        entityParamFieldBinder = new JmixComboBoxBinder(entityParamField);
        entityParamFieldBinder.setValueChangeListener(this::onEntityParamFieldComponentValueChange);
    }

    @Subscribe("entitiesParamFieldHelperButton")
    protected void onEntitiesParamFieldHelperButtonClick(ClickEvent<JmixButton> event) {
        entitiesParamField.getTooltip().setOpened(!entitiesParamField.getTooltip().isOpened());
    }

    protected void initEntityParamField() {
        entityParamField.addCustomValueSetListener(customValueEvent ->
                dataSetsDc.getItem().setEntityParamName(customValueEvent.getDetail()));

        entitiesParamFieldBinder = new JmixComboBoxBinder(entitiesParamField);
        entitiesParamFieldBinder.setValueChangeListener(this::onEntitiesParamFieldComponentValueChange);
    }

    @Subscribe("entityParamFieldHelperButton")
    protected void onEntityParamFieldHelperButtonClick(ClickEvent<JmixButton> event) {
        entityParamField.getTooltip().setOpened(!entityParamField.getTooltip().isOpened());
    }

    protected void initFetchPlanNameField() {
        fetchPlanNameField.addCustomValueSetListener(customValueEvent ->
                dataSetsDc.getItem().setFetchPlanName(customValueEvent.getDetail()));

        fetchPlanNameFieldBinder = new JmixComboBoxBinder(fetchPlanNameField);
        fetchPlanNameFieldBinder.setValueChangeListener(this::onFetchPlanNameFieldComponentValueChange);
    }

    @Subscribe("dataSetScriptFullScreenBtn")
    protected void onDataSetScriptFullScreenBtnClick(ClickEvent<Button> event) {
        onDataSetScriptFieldExpandIconClick();
    }

    @Subscribe("llmAddColumnBtn")
    public void onLlmAddColumnBtnClick(ClickEvent<Button> event) {
        if (!isLlmQueryEditorEditable()) {
            return;
        }

        List<LlmQueryColumn> columns = llmQueryColumnsDc.getMutableItems();
        LlmQueryColumn selected = llmGeneratedColumnsDataGrid.getSingleSelectedItem();

        // Columns are positional against the select clause, so a new one goes right after the selected row.
        LlmQueryColumn column = createLlmQueryColumn("");
        columns.add(selected != null ? columns.indexOf(selected) + 1 : columns.size(), column);
        llmGeneratedColumnsDataGrid.select(column);
    }

    @Subscribe("llmRemoveColumnBtn")
    public void onLlmRemoveColumnBtnClick(ClickEvent<Button> event) {
        if (!isLlmQueryEditorEditable()) {
            return;
        }

        LlmQueryColumn selected = llmGeneratedColumnsDataGrid.getSingleSelectedItem();
        if (selected != null) {
            llmQueryColumnsDc.getMutableItems().remove(selected);
        }
    }

    @Subscribe("llmGeneratedQueryHelpBtn")
    public void onLlmGeneratedQueryHelpBtnClick(ClickEvent<Button> event) {
        dialogs.createMessageDialog()
                .withHeader(messageBundle.getMessage(
                        "bandsTab.dataSetTypeLayout.llmGeneratedQueryCodeEditor.helpIcon.dialog.header"))
                .withContent(new Html(messageBundle.getMessage(
                        "bandsTab.dataSetTypeLayout.llmGeneratedQueryCodeEditor.helpIcon.dialog.content")))
                .withResizable(true)
                .withModal(false)
                .withWidth("50em")
                .open();
    }

    @Subscribe("llmGenerateBtn")
    public void onLlmGenerateBtnClick(ClickEvent<Button> event) {
        DataSet dataSet = dataSetsDc.getItemOrNull();
        if (dataSet == null || !isLlmPanelEditable() || !llmDataSetGenerationSupport.isGenerationAvailable()) {
            return;
        }

        if (StringUtils.isBlank(dataSet.getText())) {
            notifications.create(messageBundle.getMessage("bandsTab.dataSetTypeLayout.llmPromptRequired"))
                    .withType(Notifications.Type.WARNING)
                    .show();
            return;
        }

        LlmQueryGenerationRequest request = llmDataSetGenerationSupport.createGenerationRequest(dataSet);
        BackgroundTask<Integer, LlmDataQuery> task = createLlmGenerationTask(request, dataSet);

        dialogs.createBackgroundTaskDialog(task)
                .withHeader(messageBundle.getMessage("bandsTab.dataSetTypeLayout.llmGenerationDialog.header"))
                .withText(messageBundle.getMessage("bandsTab.dataSetTypeLayout.llmGenerationDialog.text"))
                .withCancelAllowed(true)
                .open();
    }

    /**
     * Creates the task that generates a query for the data set, and issues the token that makes it the current
     * attempt for that data set: a task created later supersedes whatever was created before it.
     */
    protected BackgroundTask<Integer, LlmDataQuery> createLlmGenerationTask(LlmQueryGenerationRequest request,
                                                                           DataSet dataSet) {
        long timeoutMs = reportsClientProperties.getLlmQueryGenerationTimeout().toMillis();
        long generationToken = ++llmGenerationSequence;
        latestLlmGeneration.put(dataSet, generationToken);
        LlmGenerationAttempt attempt = new LlmGenerationAttempt(dataSet, request,
                dataSet.getLlmGeneratedQuery(), getLlmQueryDraftRevision(dataSet), generationToken);

        return new BackgroundTask<>(timeoutMs, TimeUnit.MILLISECONDS, ReportDetailView.this) {

            @Override
            public LlmDataQuery run(TaskLifeCycle<Integer> taskLifeCycle) {
                return llmDataSetGenerationSupport.generate(request);
            }

            @Override
            public void done(LlmDataQuery generatedQuery) {
                applyLlmGeneratedQuery(attempt, generatedQuery);
            }

            @Override
            public void canceled() {
                forgetLlmGenerationAttempt(attempt);
            }

            @Override
            public boolean handleTimeoutException() {
                forgetLlmGenerationAttempt(attempt);
                showLlmGenerationTimeout();
                return true;
            }

            @Override
            public boolean handleException(Exception ex) {
                forgetLlmGenerationAttempt(attempt);
                showLlmGenerationFailure(ex);
                return true;
            }
        };
    }

    /**
     * Says that generation ran out of the time it was given. Left unhandled it would be said to no one, as a
     * failure would.
     */
    protected void showLlmGenerationTimeout() {
        notifications.create(messageBundle.getMessage("bandsTab.dataSetTypeLayout.llmGenerationTimedOut"))
                .withType(Notifications.Type.ERROR)
                .show();
    }

    /**
     * Says that generation failed, and why. Nothing in the platform reports an unhandled failure of a
     * background task to the person who started it, so without this a failed generation would leave the author
     * with a closed dialog and no query.
     */
    protected void showLlmGenerationFailure(Exception exception) {
        log.error("Cannot generate the query of an LLM data set", exception);

        notifications.create(messageBundle.getMessage("bandsTab.dataSetTypeLayout.llmGenerationFailed"),
                        describeLlmGenerationFailure(exception))
                .withType(Notifications.Type.ERROR)
                .show();
    }

    /**
     * Describes a failed generation in the words of what actually went wrong. The innermost cause carries that:
     * the layers above it say no more than the notice already does. Overly long text — a model's answer quoted
     * back in a parsing failure, say — is cut, and the log keeps all of it.
     */
    protected String describeLlmGenerationFailure(Exception exception) {
        String message = ExceptionUtils.getThrowableList(exception).reversed().stream()
                .map(Throwable::getMessage)
                .filter(StringUtils::isNotBlank)
                .findFirst()
                .orElseGet(() -> exception.getClass().getSimpleName());

        return StringUtils.abbreviate(message, LLM_FAILURE_MESSAGE_LIMIT);
    }

    /**
     * Stores the query a finished generation produced and brings the panel up to date with it. An attempt the
     * data set has moved on from is discarded instead.
     */
    protected void applyLlmGeneratedQuery(LlmGenerationAttempt attempt, LlmDataQuery generatedQuery) {
        if (!isLlmGenerationAttemptCurrent(attempt)) {
            discardLlmGenerationAttempt(attempt);
            return;
        }

        DataSet dataSet = attempt.dataSet();
        LlmDataQuery previousQuery = llmDataSetGenerationSupport.readStoredQuery(dataSet);

        // A failed generation never reaches this point, so the previously stored query stays as it was.
        llmDataSetGenerationSupport.storeGeneratedQuery(dataSet, generatedQuery);

        // Generation is long enough for another data set to be selected meanwhile. The query belongs to the data
        // set it was requested for, but the panel must only be refreshed if that one is still shown — otherwise
        // it would describe someone else's data set.
        if (dataSetsDc.getItemOrNull() == dataSet) {
            initLlmDataSetOptions(dataSet);
            llmStaleQueryNotice.setVisible(false);
            showLlmColumnsChangedNotice(
                    previousQuery != null ? previousQuery.getResultProperties() : Collections.emptyList(),
                    generatedQuery.getResultProperties());
            showGeneratedQueryProblems(generatedQuery);
        }
    }

    protected boolean isLlmGenerationAttemptCurrent(LlmGenerationAttempt attempt) {
        return isLlmPanelEditable()
                && attempt.dataSet().getType() == DataSetType.LLM
                && Objects.equals(latestLlmGeneration.get(attempt.dataSet()), attempt.token())
                && Objects.equals(attempt.dataSet().getLlmGeneratedQuery(), attempt.storedQuery())
                && getLlmQueryDraftRevision(attempt.dataSet()) == attempt.draftRevision()
                && llmDataSetGenerationSupport.isGenerationRequestCurrent(attempt.dataSet(), attempt.request());
    }

    protected void forgetLlmGenerationAttempt(LlmGenerationAttempt attempt) {
        Long latestToken = latestLlmGeneration.get(attempt.dataSet());
        if (latestToken != null && latestToken == attempt.token()) {
            latestLlmGeneration.remove(attempt.dataSet());
        }
    }

    /**
     * Ends an attempt whose result cannot be applied any more and says why nothing changed, so that a finished
     * generation is never dropped silently. An attempt whose data set has since been generated again stays
     * silent: the author is already waiting for, or already has, that newer result.
     */
    protected void discardLlmGenerationAttempt(LlmGenerationAttempt attempt) {
        Long latestToken = latestLlmGeneration.get(attempt.dataSet());
        forgetLlmGenerationAttempt(attempt);

        if (latestToken == null || latestToken == attempt.token()) {
            notifications.create(messageBundle.getMessage("bandsTab.dataSetTypeLayout.llmGenerationDiscarded"))
                    .withType(Notifications.Type.WARNING)
                    .show();
        }
    }

    protected record LlmGenerationAttempt(DataSet dataSet,
                                          LlmQueryGenerationRequest request,
                                          @Nullable String storedQuery,
                                          long draftRevision,
                                          long token) {
    }

    @Subscribe("llmEditQueryBtn")
    public void onLlmEditQueryBtnClick(ClickEvent<Button> event) {
        if (!isLlmPanelEditable()) {
            return;
        }

        if (!llmQueryEditing) {
            setLlmQueryEditing(true);
            return;
        }

        DataSet dataSet = llmEditedDataSet;
        finishLlmQueryEditing();

        if (dataSet != null && dataSet == dataSetsDc.getItemOrNull()) {
            // A locked panel describes the stored query, so finishing shows what the data set now holds rather
            // than what was typed: blank text clears the stored query altogether, and a name is stored trimmed.
            initLlmDataSetOptions(dataSet);
        }
    }

    /**
     * Drops the rows left without a name when the author finishes editing — a row added and never filled in. A
     * nameless column is of no use to a template and would only take a position in the list the add-on names
     * the selected values by.
     * <p>
     * Only on finishing, not on every change: while editing, an empty row is a row about to be typed into.
     */
    protected void removeBlankLlmQueryColumns() {
        List<LlmQueryColumn> blankColumns = llmQueryColumnsDc.getItems().stream()
                .filter(column -> StringUtils.isBlank(column.getName()))
                .toList();

        if (!blankColumns.isEmpty()) {
            llmQueryColumnsDc.getMutableItems().removeAll(blankColumns);
        }
    }

    @Subscribe("dataSetScriptCodeEditorHelpBtn")
    protected void onDataSetScriptCodeEditorHelpBtnClick(ClickEvent<Button> event) {
        onJsonGroovyCodeEditorHelpIconClick();
    }

    @Subscribe("jsonGroovyCodeEditorHelpBtn")
    protected void onJsonGroovyCodeEditorHelpBtnClick(ClickEvent<Button> event) {
        onJsonGroovyCodeEditorHelpIconClick();
    }

    protected void onDataSetScriptFieldExpandIconClick() {
        DataSet dataSet = dataSetsDc.getItem();
        if (isGroovyDataSetLocked(dataSet)) {
            return;
        }
        CodeEditorMode codeEditorMode = getCodeEditorMode(dataSet);
        ReportScriptEditor.Builder reportScriptEditorBuilder = reportScriptEditor.create(this)
                .withTitle(getScriptEditorDialogCaption())
                .withValue(dataSet.getText())
                .withEditorMode(codeEditorMode)
                .withCloseOnClick(dataSet::setText);

        if (codeEditorMode == CodeEditorMode.GROOVY) {
            reportScriptEditorBuilder.withHelpOnClick(this::onJsonGroovyCodeEditorHelpIconClick);
        }

        reportScriptEditorBuilder.open();
    }

    protected void initJsonPathQueryTextAreaField() {
        FontIcon icon = JmixFontIcon.QUESTION_CIRCLE.create();
        icon.addClickListener(this::onJsonPathQueryTextAreaFieldHelpIconClick);
        icon.addClassName(ReportStyleConstants.FIELD_ICON_CLASS_NAME);

        jsonPathQueryTextAreaField.setSuffixComponent(icon);
    }

    protected void onJsonPathQueryTextAreaFieldHelpIconClick(ClickEvent<?> event) {
        Html content = new Html(messageBundle.getMessage(
                "bandsTab.dataSetTypeLayout.jsonPathQueryTextAreaField.helpIcon.dialog.content"));
        content.addClassName("help-dialog-json");

        dialogs.createMessageDialog()
                .withHeader(messageBundle.getMessage(
                        "bandsTab.dataSetTypeLayout.jsonPathQueryTextAreaField.helpIcon.dialog.header"))
                .withContent(content)
                .withResizable(true)
                .withModal(false)
                .withWidth("50em")
                .open();
    }

    @Subscribe("jsonGroovyCodeEditorFullScreenBtn")
    public void onJsonGroovyCodeEditorFullScreenBtnClick(final ClickEvent<Button> event) {
        if (isJsonGroovyEditorLocked(dataSetsDc.getItem())) {
            return;
        }
        reportScriptEditor.create(this)
                .withTitle(getScriptEditorDialogCaption())
                .withValue(dataSetsDc.getItem().getJsonSourceText())
                .withEditorMode(CodeEditorMode.GROOVY)
                .withCloseOnClick(value -> dataSetsDc.getItem().setJsonSourceText(value))
                .withHelpOnClick(this::onJsonGroovyCodeEditorHelpIconClick)
                .open();
    }

    protected String getScriptEditorDialogCaption() {
        String reportName = reportDc.getItem().getName();
        String bandName = bandsDc.getItem().getName();

        if (ObjectUtils.isNotEmpty(bandName) && ObjectUtils.isNotEmpty(reportName)) {
            return messageBundle.formatMessage(
                    "bandsTab.dataSetTypeLayout.jsonGroovyCodeEditor.expandIcon.dialog.header", reportName, bandName);
        }
        return StringUtils.EMPTY;
    }

    protected void onJsonGroovyCodeEditorHelpIconClick() {
        dialogs.createMessageDialog()
                .withHeader(messageBundle.getMessage(
                        "bandsTab.dataSetTypeLayout.jsonGroovyCodeEditor.helpIcon.dialog.header"))
                .withContent(new Html(messageBundle.getMessage(
                        "bandsTab.dataSetTypeLayout.jsonGroovyCodeEditor.helpIcon.dialog.content")))
                .withResizable(true)
                .withModal(false)
                .withWidth("50em")
                .open();
    }

    protected void setCommonEntityGridVisibility(boolean visibleEntityGrid, boolean visibleEntitiesGrid) {
        entityParamLayout.setVisible(visibleEntityGrid);
        entityParamField.getTooltip().setOpened(false);
        entitiesParamLayout.setVisible(visibleEntitiesGrid);
        entitiesParamField.getTooltip().setOpened(false);
    }
//todo AN implement value provider
//    @Install(to = "inputParametersDataGrid.name", subject = "valueProvider")
//    protected String inputParametersDataGridNameValueProvider(ReportInputParameter parameter) {
//        return metadataTools.getInstanceName(parameter);
//    }

    @Install(to = "inputParametersDataGrid.up", subject = "enabledRule")
    protected boolean inputParametersDataGridUpEnabledRule() {
        if (inputParametersDataGrid != null) {
            ReportInputParameter item = inputParametersDataGrid.getSingleSelectedItem();
            if (item != null) {
                return item.getPosition() > 0 && isUpdatePermitted();
            }
        }

        return false;
    }

    @Subscribe("inputParametersDataGrid.up")
    protected void oninputParametersDataGridUp(ActionPerformedEvent event) {
        replaceParameters(true);
    }

    @Install(to = "inputParametersDataGrid.down", subject = "enabledRule")
    protected boolean inputParametersDataGridDownEnabledRule() {
        if (inputParametersDataGrid != null) {
            ReportInputParameter item = inputParametersDataGrid.getSingleSelectedItem();
            if (item != null) {
                parametersDc.getItems();
                return item.getPosition() < parametersDc.getItems().size() - 1 && isUpdatePermitted();
            }
        }

        return false;
    }

    @Subscribe("inputParametersDataGrid.down")
    protected void oninputParametersDataGridDown(ActionPerformedEvent event) {
        replaceParameters(false);
    }

    @Install(to = "inputParametersDataGrid.createParameter", subject = "initializer")
    protected void inputParametersDataGridCreateInitializer(ReportInputParameter reportInputParameter) {
        reportInputParameter.setReport(reportDc.getItem());
        reportInputParameter.setPosition(parametersDc.getItems().size());
    }


    @Install(to = "inputParametersDataGrid.removeParameter", subject = "afterActionPerformedHandler")
    private void inputParametersDataGridRemoveParameterAfterActionPerformedHandler(RemoveOperation.AfterActionPerformedEvent<ReportInputParameter> afterActionPerformedEvent) {
        orderParameters();
    }

    protected void orderParameters() {
        Report report = reportDc.getItem();
        if (report.getInputParameters() == null) {
            report.setInputParameters(new ArrayList<>());
        }

        for (int i = 0; i < report.getInputParameters().size(); i++) {
            report.getInputParameters().get(i).setPosition(i);
        }
    }

    protected void replaceParameters(boolean up) {
        List<ReportInputParameter> items = parametersDc.getMutableItems();
        ReportInputParameter currentItem = parametersDc.getItem();
        if ((up && currentItem.getPosition() != 0)
                || (!up && currentItem.getPosition() != items.size() - 1)) {

            ReportInputParameter itemToSwap = IterableUtils.find(items,
                    e -> e.getPosition().equals(currentItem.getPosition() - (up ? 1 : -1)));
            int currentPosition = currentItem.getPosition();

            currentItem.setPosition(itemToSwap.getPosition());
            itemToSwap.setPosition(currentPosition);

            Collections.swap(items, itemToSwap.getPosition(), currentItem.getPosition());
        }

    }

    @Install(to = "valuesFormatsDataGrid.createValueFormat", subject = "initializer")
    protected void valuesFormatsDataGridCreateInitializer(ReportValueFormat reportValueFormat) {
        reportValueFormat.setReport(reportDc.getItem());
    }

    protected void initLocaleDetailReportTextField() {
        FontIcon icon = JmixFontIcon.QUESTION_CIRCLE.create();
        icon.addClickListener(this::onLocaleHelpIconClick);
        icon.addClassName(ReportStyleConstants.FIELD_ICON_CLASS_NAME);
        localeTextField.setSuffixComponent(icon);
    }

    protected void onLocaleHelpIconClick(ClickEvent<?> event) {
        dialogs.createMessageDialog()
                .withHeader(messageBundle.getMessage("detailsTab.localeFieldHelp.header"))
                .withContent(new Html(messageBundle.getMessage("detailsTab.localeFieldHelp.text")))
                .withResizable(true)
                .withModal(false)
                .withWidth("40em")
                .open();
    }

    @Subscribe("validationScriptFullScreenBtn")
    public void onValidationScriptFullScreenBtnClick(final ClickEvent<Button> event) {
        if (!isReportsGroovyEnabled()) {
            return;
        }
        reportScriptEditor.create(this)
                .withTitle(messageBundle.getMessage("fullScreenBtn.title"))
                .withValue(reportDc.getItem().getValidationScript())
                .withEditorMode(CodeEditorMode.GROOVY)
                .withCloseOnClick(value -> reportDc.getItem().setValidationScript(value))
                .withHelpOnClick(this::onValidationScriptCodeEditorHelpBtnClick)
                .open();
    }

    @Subscribe("validationScriptCodeEditorHelpBtn")
    protected void onValidationScriptCodeEditorHelpBtnClick(ClickEvent<Button> event) {
        onValidationScriptCodeEditorHelpBtnClick();
    }

    protected void onValidationScriptCodeEditorHelpBtnClick() {
        dialogs.createMessageDialog()
                .withHeader(messageBundle.getMessage("parametersTab.validationFieldHelp.header"))
                .withContent(new Html(messageBundle.getMessage("parametersTab.crossValidationFieldHelp.text")))
                .withResizable(true)
                .withModal(false)
                .withWidth("40em")
                .open();
    }

    protected void initScreenIdField() {
        Collection<ViewInfo> viewInfoCollection = viewRegistry.getViewInfos();
        Map<String, String> screens = new LinkedHashMap<>();
        for (ViewInfo windowInfo : viewInfoCollection) {
            String id = windowInfo.getId();
            String menuId = "menu-config." + id;
            String localeMsg = messageBundle.getMessage(menuId);
            String title = menuId.equals(localeMsg) ? id : id + " ( " + localeMsg + " )";
            screens.put(id, title);
        }
        ComponentUtils.setItemsMap(screenIdField, screens);
    }

    protected void initRoleField() {
        Map<BaseRole, String> roles = new LinkedHashMap<>();
        for (BaseRole baseRole : resourceRoleRepository.getAllRoles()) {
            roles.put(baseRole, baseRole.getName());
        }

        ComponentUtils.setItemsMap(rolesField, roles);
    }

    protected void initSingleDataSetTypeField() {
        singleDataSetTypeField.setItems(getDataSetTypeOptions());
        // The same indicator the type editor of the data sets grid carries: one property, edited in two places.
        singleDataSetTypeField.setRequired(true);
    }

    protected void initJsonSourceTypeField() {
        ArrayList<JsonSourceType> options = new ArrayList<>(Arrays.asList(JsonSourceType.values()));
        options.remove(JsonSourceType.DELEGATE); // can't set it up in runtime editor

        jsonSourceTypeField.setItems(options);
    }

    protected boolean isReportsGroovyEnabled() {
        return coreProperties.isUnsafeRuntimeFeaturesEnabled() && reportsProperties.isGroovyEnabled();
    }

    protected void updateGroovyEditorsState(@Nullable DataSet dataSet) {
        boolean groovyDataSetLocked = isGroovyDataSetLocked(dataSet);
        boolean jsonGroovyLocked = isJsonGroovyEditorLocked(dataSet);

        dataSetScriptCodeEditor.setReadOnly(isReadOnly() || groovyDataSetLocked);
        dataSetScriptFullScreenBtn.setEnabled(!groovyDataSetLocked);

        jsonGroovyCodeEditor.setReadOnly(isReadOnly() || jsonGroovyLocked);
        jsonGroovyCodeEditorFullScreenBtn.setEnabled(!jsonGroovyLocked);

        validationScriptCodeEditor.setReadOnly(isReadOnly() || !isReportsGroovyEnabled());
        validationScriptFullScreenBtn.setEnabled(isReportsGroovyEnabled());
    }

    protected boolean isGroovyDataSetLocked(@Nullable DataSet dataSet) {
        return dataSet != null
                && dataSet.getType() == DataSetType.GROOVY
                && !isReportsGroovyEnabled();
    }

    protected boolean isJsonGroovyEditorLocked(@Nullable DataSet dataSet) {
        return dataSet != null
                && dataSet.getType() == DataSetType.JSON
                && dataSet.getJsonSourceType() == JsonSourceType.GROOVY_SCRIPT
                && !isReportsGroovyEnabled();
    }

    @Install(to = "rolesDataGrid.exclude", subject = "enabledRule")
    protected boolean rolesDataGridExcludeEnabledRule() {
        return isUpdatePermitted();
    }

    @Install(to = "rolesDataGrid.add", subject = "enabledRule")
    protected boolean rolesDataGridAddEnabledRule() {
        return isUpdatePermitted();
    }

    @Subscribe("rolesDataGrid.add")
    public void onrolesDataGridAdd(ActionPerformedEvent event) {
        if (rolesField.getValue() != null) {
            BaseRole role = rolesField.getValue();

            boolean exists = reportRolesDc.getItems()
                    .stream()
                    .anyMatch(reportRole -> role.getCode().equalsIgnoreCase(reportRole.getRoleCode()));

            if (!exists) {
                ReportRole reportRole = metadata.create(ReportRole.class);
                reportRole.setRoleName(role.getName());
                reportRole.setRoleCode(role.getCode());
                reportRolesDc.getMutableItems().add(reportRole);
            }
        }
    }


    @Subscribe("screenDataGrid.add")
    public void onscreenDataGridAdd(ActionPerformedEvent event) {
        if (screenIdField.getValue() != null) {
            String screenId = screenIdField.getValue();

            boolean exists = reportScreensDc.getItems()
                    .stream()
                    .anyMatch(reportScreen -> screenId.equalsIgnoreCase(reportScreen.getScreenId()));

            if (!exists) {
                ReportScreen reportScreen = metadata.create(ReportScreen.class);
                reportScreen.setScreenId(screenId);
                reportScreensDc.getMutableItems().add(reportScreen);
            }
        }
    }

    @Subscribe("templatesDataGrid.create")
    protected void ontemplatesDataGridCreate(ActionPerformedEvent event) {
        View<?> view = UiComponentUtils.getView(this);
        DialogWindow<ReportTemplateDetailView> templateDetailViewDialog = dialogWindows
                .detail(view, ReportTemplate.class)
                .withViewClass(ReportTemplateDetailView.class)
                .withContainer(templatesDc)
                .newEntity()
                .withInitializer(item -> {
                    Report report = reportDc.getItem();
                    item.setReport(report);
                })
                .withAfterCloseListener(this::templatesDataGridCreateAfterSaveHandler)
                .build();
        templateDetailViewDialog.open();
    }

    protected void templatesDataGridCreateAfterSaveHandler(DialogWindow.AfterCloseEvent<ReportTemplateDetailView> event) {
        if (event.closedWith(StandardOutcome.SAVE)) {
            Report report = reportDc.getItem();
            ReportTemplate defaultTemplate = reportDc.getItem().getDefaultTemplate();

            if (defaultTemplate == null) {
                report.setDefaultTemplate(event.getView().getEditedEntity());
            }
        }
    }

    @Subscribe("templatesDataGrid.edit")
    protected void onTemplatesDataGridEdit(ActionPerformedEvent event) {
        ReportTemplate selectedTemplate = templatesDataGrid.getSingleSelectedItem();
        if (selectedTemplate == null) {
            return;
        }
        DialogWindow<ReportTemplateDetailView> templateDetailViewDialog = dialogWindows.detail(templatesDataGrid)
                .withViewClass(ReportTemplateDetailView.class)
                .withContainer(templatesDc)
                .editEntity(selectedTemplate)
                .build();
        templateDetailViewDialog.open();
    }

    @Install(to = "templatesDataGrid.copy", subject = "enabledRule")
    protected boolean templatesDataGridCopyEnabledRule() {
        if (templatesDataGrid != null) {
            Object selectedItem = templatesDataGrid.getSingleSelectedItem();
            return selectedItem != null && isUpdatePermitted();

        }
        return false;
    }

    @Subscribe("templatesDataGrid.copy")
    protected void ontemplatesDataGridCopy(ActionPerformedEvent event) {
        ReportTemplate template = templatesDataGrid.getSingleSelectedItem();
        if (template != null) {

            ReportTemplate copy = metadataTools.copy(template);
            copy.setId(entityUuidGenerator.generate());
            copy.setVersion(null);

            String copyNamingPattern = messageBundle.getMessage("template.copyNamingPattern");
            String copyCode = String.format(copyNamingPattern, StringUtils.isEmpty(copy.getCode())
                    ? StringUtils.EMPTY
                    : copy.getCode());

            List<String> codes = templatesDc.getItems().stream()
                    .map(ReportTemplate::getCode)
                    .filter(o -> !StringUtils.isEmpty(o))
                    .collect(Collectors.toList());
            if (codes.contains(copyCode)) {
                String code = copyCode;
                int i = 0;
                while ((codes.contains(code))) {
                    i += 1;
                    code = copyCode + " " + i;
                }
                copyCode = code;
            }
            copy.setCode(copyCode);

            templatesDc.getMutableItems().add(copy);
        }
    }


    @Install(to = "templatesDataGrid.defaultAction", subject = "enabledRule")
    protected boolean templatesDataGridDefaultEnabledRule() {
        if (templatesDataGrid != null) {
            ReportTemplate selectedItem = templatesDataGrid.getSingleSelectedItem();
            if (selectedItem != null) {
                return !Objects.equals(reportDc.getItem().getDefaultTemplate(), selectedItem) && isUpdatePermitted();
            }
        }

        return false;
    }

    @Subscribe("templatesDataGrid.defaultAction")
    protected void ontemplatesDataGridDefault(ActionPerformedEvent event) {
        ReportTemplate template = templatesDataGrid.getSingleSelectedItem();
        if (template != null) {
            reportDc.getItem().setDefaultTemplate(template);
        }
        event.getSource().refreshState();

        templatesDataGrid.focus();
        templatesDataGrid.getDataProvider().refreshAll();
    }

    protected CodeEditorMode getCodeEditorMode(DataSet dataSet) {
        return switch (dataSet.getType()) {
            case SQL, JPQL -> CodeEditorMode.SQL;
            case GROOVY -> CodeEditorMode.GROOVY;
            default -> CodeEditorMode.TEXT;
        };
    }


    protected void setupEntityParamFieldValue(DataSet dataSet) {
        entityParamField.setValue(dataSet.getEntityParamName());
    }

    protected void setupEntitiesParamFieldValue(DataSet dataSet) {
        entitiesParamField.setValue(dataSet.getListEntitiesParamName());
    }

    /**
     * Class wraps ComboBox value change listener and manages its registration.
     *
     * @param <V> type of field value
     */
    protected static class JmixComboBoxBinder<V> {

        protected JmixComboBox<V> comboBox;
        protected Registration valueChangeRegistration;
        protected ValueChangeListener<ComponentValueChangeEvent<JmixComboBox<V>, V>> listener;

        public JmixComboBoxBinder(JmixComboBox<V> comboBox) {
            this.comboBox = comboBox;
        }

        public void setValueChangeListener(ValueChangeListener<ComponentValueChangeEvent<JmixComboBox<V>, V>> listener) {
            this.listener = listener;
            bind();
        }

        /**
         * Sets items without triggering {@link ComponentValueChangeEvent}.
         * <p>
         * Note that field's value will be unset.
         *
         * @param items items to set
         */
        public void setItemsSilently(Collection<V> items) {
            setItemsSilently(items, false);
        }

        /**
         * Sets items without triggering {@link ComponentValueChangeEvent}. If the {@code restoreValue} parameter is
         * {@code true}, the field's value will be restored.
         *
         * @param items        items to set
         * @param restoreValue whether field's value should be restored after setting items
         */
        public void setItemsSilently(Collection<V> items, boolean restoreValue) {
            unbind();

            V value = comboBox.getValue();

            comboBox.setItems(items);

            if (restoreValue) {
                comboBox.setValue(value);
            }

            bind();
        }

        @SuppressWarnings("unchecked")
        private void bind() {
            valueChangeRegistration = comboBox.addValueChangeListener((ValueChangeListener) listener);
        }

        private void unbind() {
            if (valueChangeRegistration != null) {
                valueChangeRegistration.remove();
                valueChangeRegistration = null;
            }
        }
    }
}
