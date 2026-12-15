/*
 * Copyright 2021 Haulmont.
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
package io.jmix.reports.entity;

import io.jmix.reports.delegate.FetchPlanProvider;
import io.jmix.reports.delegate.JsonInputProvider;
import io.jmix.reports.yarg.loaders.ReportDataLoader;
import io.jmix.reports.yarg.structure.ReportQuery;
import io.jmix.core.CopyingSystemState;
import io.jmix.core.FetchPlan;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.entity.annotation.SystemLevel;
import io.jmix.core.metamodel.annotation.JmixEntity;
import org.jspecify.annotations.Nullable;
import io.jmix.core.metamodel.annotation.JmixProperty;

import jakarta.persistence.Id;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@JmixEntity(name = "report_DataSet", annotatedPropertiesOnly = true)
@SystemLevel
public class DataSet implements ReportQuery, CopyingSystemState<DataSet> {

    public static final String ENTITY_PARAM_NAME = "entityParamName";
    public static final String LIST_ENTITIES_PARAM_NAME = "listEntitiesParamName";
    public static final String DATA_STORE_PARAM_NAME = "dataStore";
    public static final String JSON_SOURCE_TYPE = "jsonSourceType";
    public static final String JSON_SOURCE_TEXT = "jsonSourceText";
    public static final String JSON_INPUT_PROVIDER = "jsonInputProvider";
    public static final String JSON_PATH_QUERY = "jsonPathQuery";
    public static final String JSON_INPUT_PARAMETER = "jsonSourceInputParameter";
    public static final String LLM_GENERATED_QUERY = "llmGeneratedQuery";
    public static final String USE_DATA_MANAGER = "useDataManager";

    /**
     * Name of the band this data set belongs to, published so that a loader can tell what belongs to its own
     * band. A loader is given a {@code ReportQuery} and the params of the run, and the params of a run are one
     * mutable map shared by every band of it ({@code ExtractionContextImpl#extendParams}), so an entry named
     * after another band is indistinguishable from one's own by name alone.
     */
    public static final String BAND_NAME = "bandName";

    /**
     * Orientation of the band this data set belongs to, published for the same reason as {@link #BAND_NAME}:
     * only a cross-tab band is handed the values of its axes, so a loader that reads them has to know whether
     * its own band is one.
     */
    public static final String BAND_ORIENTATION = "bandOrientation";

    private static final long serialVersionUID = -3706206933129963303L;

    protected FetchPlan fetchPlan;

    /* The following attributes are excluded from JSON serialization as they aren't meta properties */
    protected FetchPlanProvider fetchPlanProvider;
    protected JsonInputProvider jsonInputProvider;
    protected ReportDataLoader loaderDelegate;

    @Id
    @JmixProperty
    @JmixGeneratedValue
    protected UUID id;
    @JmixProperty
    protected String name;
    @JmixProperty
    protected Boolean useExistingFetchPLan = false;
    @JmixProperty
    protected String fetchPlanName;
    @JmixProperty
    protected String text;
    @JmixProperty
    protected Integer type;
    @JmixProperty
    protected Integer jsonSourceType = JsonSourceType.GROOVY_SCRIPT.getId();
    @JmixProperty
    protected String jsonSourceText;
    @JmixProperty
    protected String jsonPathQuery;
    @JmixProperty
    protected ReportInputParameter jsonSourceInputParameter;
    @JmixProperty
    protected String llmGeneratedQuery;
    @JmixProperty
    protected String entityParamName;
    @JmixProperty
    protected String listEntitiesParamName;
    @JmixProperty
    protected BandDefinition bandDefinition;
    @JmixProperty
    protected String linkParameterName;
    @JmixProperty
    protected String dataStore;
    @JmixProperty
    protected Boolean processTemplate;
    @JmixProperty
    protected Boolean useDataManager;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public FetchPlan getFetchPlan() {
        return fetchPlan;
    }

    public void setFetchPlan(FetchPlan fetchPlan) {
        this.fetchPlan = fetchPlan;
    }

    public FetchPlanProvider getFetchPlanProvider() {
        return fetchPlanProvider;
    }

    public void setFetchPlanProvider(FetchPlanProvider fetchPlanProvider) {
        this.fetchPlanProvider = fetchPlanProvider;
    }

    public Boolean getUseExistingFetchPLan() {
        return useExistingFetchPLan;
    }

    public void setUseExistingFetchPLan(Boolean useExistingFetchPLan) {
        this.useExistingFetchPLan = useExistingFetchPLan;
    }

    @Override
    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getFetchPlanName() {
        return fetchPlanName;
    }

    public void setFetchPlanName(String fetchPlanName) {
        this.fetchPlanName = fetchPlanName;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public DataSetType getType() {
        return DataSetType.fromId(type);
    }

    public void setType(DataSetType type) {
        this.type = type != null ? type.getId() : null;
    }

    public String getEntityParamName() {
        return entityParamName;
    }

    public void setEntityParamName(String entityParamName) {
        this.entityParamName = entityParamName;
    }

    public String getListEntitiesParamName() {
        return listEntitiesParamName;
    }

    public void setListEntitiesParamName(String listEntitiesParamName) {
        this.listEntitiesParamName = listEntitiesParamName;
    }

    public BandDefinition getBandDefinition() {
        return bandDefinition;
    }

    public void setBandDefinition(BandDefinition bandDefinition) {
        this.bandDefinition = bandDefinition;
    }

    public String getDataStore() {
        return dataStore;
    }

    public void setDataStore(String dataStore) {
        this.dataStore = dataStore;
    }

    @Override
    public String getLinkParameterName() {
        return linkParameterName;
    }

    public void setLinkParameterName(String linkParameterName) {
        this.linkParameterName = linkParameterName;
    }

    @Override
    public Boolean getProcessTemplate() {
        return processTemplate;
    }

    public void setProcessTemplate(Boolean processTemplate) {
        this.processTemplate = processTemplate;
    }

    /**
     * @return whether a {@link DataSetType#JPQL} query is executed through {@code DataManager}, with the
     * permissions of the user running the report applied, rather than through {@code EntityManager}; {@code null}
     * for a data set created before this option existed, which keeps running through {@code EntityManager}
     */
    public Boolean getUseDataManager() {
        return useDataManager;
    }

    public void setUseDataManager(Boolean useDataManager) {
        this.useDataManager = useDataManager;
    }

    @Override
    public String getScript() {
        return text;
    }

    @Override
    @Nullable
    public String getLoaderType() {
        DataSetType type = getType();
        return type != null ? type.getCode() : null;
    }

    public JsonSourceType getJsonSourceType() {
        return jsonSourceType != null ? JsonSourceType.fromId(jsonSourceType) : null;
    }

    public void setJsonSourceType(JsonSourceType jsonSourceType) {
        this.jsonSourceType = jsonSourceType != null ? jsonSourceType.getId() : null;
    }

    public String getJsonSourceText() {
        return jsonSourceText;
    }

    public void setJsonSourceText(String jsonSourceText) {
        this.jsonSourceText = jsonSourceText;
    }

    public ReportInputParameter getJsonSourceInputParameter() {
        return jsonSourceInputParameter;
    }

    public void setJsonSourceInputParameter(ReportInputParameter jsonSourceInputParameter) {
        this.jsonSourceInputParameter = jsonSourceInputParameter;
    }

    public String getJsonPathQuery() {
        return jsonPathQuery;
    }

    public void setJsonPathQuery(String jsonPathQuery) {
        this.jsonPathQuery = jsonPathQuery;
    }

    /**
     * @return the query generated for the {@link DataSetType#LLM} prompt, or {@code null} if it has not
     * been generated yet
     */
    @Nullable
    public String getLlmGeneratedQuery() {
        return llmGeneratedQuery;
    }

    public void setLlmGeneratedQuery(@Nullable String llmGeneratedQuery) {
        this.llmGeneratedQuery = llmGeneratedQuery;
    }

    public JsonInputProvider getJsonInputProvider() {
        return jsonInputProvider;
    }

    public void setJsonInputProvider(JsonInputProvider jsonInputProvider) {
        this.jsonInputProvider = jsonInputProvider;
    }

    @Override
    public ReportDataLoader getLoaderDelegate() {
        return loaderDelegate;
    }

    public void setLoaderDelegate(ReportDataLoader loaderDelegate) {
        this.loaderDelegate = loaderDelegate;
    }

    @Override
    public Map<String, Object> getAdditionalParams() {
        Map<String, Object> params = new HashMap<>();
        params.put(ENTITY_PARAM_NAME, entityParamName);
        params.put(LIST_ENTITIES_PARAM_NAME, listEntitiesParamName);
        params.put(DATA_STORE_PARAM_NAME, dataStore);
        params.put(JSON_SOURCE_TYPE, getJsonSourceType());
        params.put(JSON_SOURCE_TEXT, jsonSourceText);
        params.put(JSON_PATH_QUERY, jsonPathQuery);
        params.put(JSON_INPUT_PARAMETER, jsonSourceInputParameter);
        params.put(JSON_INPUT_PROVIDER, jsonInputProvider);
        params.put(LLM_GENERATED_QUERY, llmGeneratedQuery);
        params.put(USE_DATA_MANAGER, useDataManager);
        params.put(BAND_NAME, bandDefinition != null ? bandDefinition.getName() : null);
        params.put(BAND_ORIENTATION, bandDefinition != null ? bandDefinition.getBandOrientation() : null);

        return params;
    }

    @Override
    public void copyFrom(DataSet source) {
        this.fetchPlan = source.fetchPlan;
        this.fetchPlanProvider = source.fetchPlanProvider;
        this.jsonInputProvider = source.jsonInputProvider;
        this.loaderDelegate = source.loaderDelegate;
    }
}