/*
 * Copyright 2020 Haulmont.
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

package io.jmix.core;

import io.micrometer.observation.Observation;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@ConfigurationProperties(prefix = "jmix.core")
public class CoreProperties {

    /**
     * This web application host name.
     */
    String webHostName;

    /**
     * This web application port.
     */
    String webPort;
    String confDir;
    String workDir;
    String tempDir;
    String dbDir;
    String defaultFileStorage;

    /**
     * Key that is used in {@link org.springframework.security.authentication.AnonymousAuthenticationProvider} and
     * {@link org.springframework.security.web.authentication.AnonymousAuthenticationFilter}
     */
    String anonymousAuthenticationTokenKey;

    /**
     * List of locales supported by the application. If not specified, contains the single {@code Locale.ENGLISH}
     * element.
     */
    List<Locale> availableLocales;
    int crossDataStoreReferenceLoadingBatchSize;

    /**
     * Whether to generate identifiers for entities located in additional data stores.
     */
    boolean idGenerationForEntitiesInAdditionalDataStoresEnabled;

    /**
     * Maximum number of SAXParser instances available for concurrent use.
     */
    int dom4jMaxPoolSize;

    /**
     * Timeout to borrow SAXParser instance from object pool.
     */
    int dom4jMaxBorrowWaitMillis;

    /**
     * Whether entity serialization uses security token data for deserialization entities with row level security
     */
    boolean entitySerializationTokenRequired;
    String entitySerializationTokenEncryptionKey;

    /**
     * Whether the @PostConstruct methods of entities are invoked when an entity instance is created during
     * deserialization from JSON. The entity is not new in this case, so the default value is false.
     */
    boolean invokePostConstructOnEntityDeserialization;

    /**
     * Whether potentially dangerous runtime features are enabled.
     */
    boolean unsafeRuntimeFeaturesEnabled;

    /**
     * Whether loading of classes from the file system is enabled.
     */
    boolean hotDeployEnabled;

    /**
     * Whether the processing of bean invocation trigger files is enabled. Default value: true The trigger file is a
     * file that is placed in the triggers subdirectory of the application's temporary directory. The file name consists
     * of two parts separated with a #: the first part is the bean class, the second part is the method name of the bean
     * to invoke. For example: io.jmix.core.Messages#clearCache. The trigger files handler monitors the folder for new
     * trigger files, invokes the appropriate methods and then removes the files.
     */
    boolean triggerFilesEnabled;

    /**
     * Period in milliseconds of trigger files processing.
     */
    Duration triggerFilesProcessInterval;

    /**
     * Whether BigDecimalDatatype, DoubleDatatype and FloatDatatype should round the actual parsed value
     * according to format settings.
     */
    boolean roundDecimalValueByFormat;

    /**
     *
     * Whether JpqlCondition and PropertyСondition should be skipped by default if property value is null or empty
     * @see io.jmix.core.querycondition.SkippableCondition
     */
    boolean skipNullOrEmptyConditionsByDefault;

    /**
     * Whether to use ancestor's @InstanceName definition in case of unfetched attributes.
     * <p>
     * Specifies how to proceed when getting the instance name if some required attributes are not loaded.
     * <ul>
     *      <li>If set to false, an "unfetched attribute" exception will be thrown.</li>
     *      <li>If set to true, ancestor instance name definitions will be checked until the value is successfully evaluated
     * or no ancestor remains to try.</li>
     * </ul>
     * */
    boolean instanceNameFallbackEnabled;

    /**
     * Whether to enable data observation for loading and saving data using {@link UnconstrainedDataManager}.
     * <p>
     * When observation is enabled, {@link io.micrometer.observation.Observation}s are created, which produce spans
     * and {@code jmix.data.*} metrics when tracing and metrics are configured in the application.
     */
    boolean dataObservationEnabled;

    /**
     * Whether data observation writes the values of query parameters to spans, in the {@code jpql.parameters}
     * attribute. The values can contain personal data, for example an e-mail an application searches by.
     * <p>
     * The names of query parameters are written to the {@code jpql.parameter_names} attribute regardless
     * of this property. Parameters of query conditions, such as UI filter conditions, are written to neither
     * attribute.
     */
    boolean dataObservationQueryParameterValuesEnabled;

    /**
     * Whether to add the username and, with the Multitenancy add-on, the tenant ID of the current user
     * to every {@link Observation} of the application, including observations of other libraries,
     * as high cardinality values, which become span attributes.
     */
    boolean useUserInfoForObservation;

    /**
     * Whether to enable application info file generation.
     * <p>
     * When enabled, application info file is created in the conf directory.
     */
    boolean applicationInfoFileEnabled;

    /**
     * Whether a file storage calculates the digest of a file on save: it adds the digest to the {@link FileRef}
     * parameters, or verifies the digest passed in the parameters against the saved content. Switched off, a passed
     * digest is kept without a check.
     * <p>
     * The digest allows to check the integrity of the file later with {@link FileIntegrityChecker}.
     */
    boolean fileDigestOnSaveEnabled;

    public CoreProperties(
            String webHostName,
            String webPort,
            String confDir,
            String workDir,
            String tempDir,
            String dbDir,
            List<String> availableLocales,
            @DefaultValue("50") int crossDataStoreReferenceLoadingBatchSize,
            @DefaultValue("true") boolean idGenerationForEntitiesInAdditionalDataStoresEnabled,
            @DefaultValue("100") int dom4jMaxPoolSize,
            @DefaultValue("1000") int dom4jMaxBorrowWaitMillis,
            @DefaultValue("de72c623-6d3d-458c-a187-c526de515ecd") String anonymousAuthenticationTokenKey,
            String defaultFileStorage,
            @DefaultValue("false") boolean entitySerializationTokenRequired,
            @DefaultValue("KEY") String entitySerializationTokenEncryptionKey,
            @DefaultValue("true") boolean unsafeRuntimeFeaturesEnabled,
            @DefaultValue("true") boolean hotDeployEnabled,
            @DefaultValue("false") boolean legacyFetchPlanSerializationAttributeName,
            @DefaultValue("true") boolean triggerFilesEnabled,
            @DefaultValue("5000") Duration triggerFilesProcessInterval,
            @DefaultValue("true") boolean roundDecimalValueByFormat,
            @DefaultValue("false") boolean skipNullOrEmptyConditionsByDefault,
            @DefaultValue("true") boolean instanceNameFallbackEnabled,
            @DefaultValue("false") boolean dataObservationEnabled,
            @DefaultValue("false") boolean dataObservationQueryParameterValuesEnabled,
            @DefaultValue("false") boolean useUserInfoForObservation,
            @DefaultValue("true") boolean applicationInfoFileEnabled,
            @DefaultValue("false") boolean invokePostConstructOnEntityDeserialization,
            @DefaultValue("true") boolean fileDigestOnSaveEnabled) {
        this.webHostName = webHostName;
        this.webPort = webPort;
        this.confDir = confDir;
        this.workDir = workDir;
        this.tempDir = tempDir;
        this.dbDir = dbDir;
        this.defaultFileStorage = defaultFileStorage;
        this.anonymousAuthenticationTokenKey = anonymousAuthenticationTokenKey;

        if (availableLocales == null) {
            this.availableLocales = Collections.singletonList(Locale.ENGLISH);
        } else {
            this.availableLocales = availableLocales.stream()
                    .map(LocaleResolver::resolve)
                    .collect(Collectors.toList());
        }

        this.crossDataStoreReferenceLoadingBatchSize = crossDataStoreReferenceLoadingBatchSize;
        this.idGenerationForEntitiesInAdditionalDataStoresEnabled = idGenerationForEntitiesInAdditionalDataStoresEnabled;
        this.dom4jMaxPoolSize = dom4jMaxPoolSize;
        this.dom4jMaxBorrowWaitMillis = dom4jMaxBorrowWaitMillis;

        this.entitySerializationTokenRequired = entitySerializationTokenRequired;
        this.entitySerializationTokenEncryptionKey = entitySerializationTokenEncryptionKey;
        this.unsafeRuntimeFeaturesEnabled = unsafeRuntimeFeaturesEnabled;
        this.hotDeployEnabled = hotDeployEnabled;
        this.triggerFilesEnabled = triggerFilesEnabled;
        this.triggerFilesProcessInterval = triggerFilesProcessInterval;
        this.roundDecimalValueByFormat = roundDecimalValueByFormat;
        this.skipNullOrEmptyConditionsByDefault = skipNullOrEmptyConditionsByDefault;
        this.instanceNameFallbackEnabled = instanceNameFallbackEnabled;
        this.dataObservationEnabled = dataObservationEnabled;
        this.dataObservationQueryParameterValuesEnabled = dataObservationQueryParameterValuesEnabled;
        this.useUserInfoForObservation = useUserInfoForObservation;
        this.applicationInfoFileEnabled = applicationInfoFileEnabled;
        this.invokePostConstructOnEntityDeserialization = invokePostConstructOnEntityDeserialization;
        this.fileDigestOnSaveEnabled = fileDigestOnSaveEnabled;
    }

    public String getWebHostName() {
        return webHostName;
    }

    public String getWebPort() {
        return webPort;
    }

    public String getConfDir() {
        return confDir;
    }

    public String getWorkDir() {
        return workDir;
    }

    public String getTempDir() {
        return tempDir;
    }

    public String getDbDir() {
        return dbDir;
    }

    @Nullable
    public String getDefaultFileStorage() {
        return defaultFileStorage;
    }

    public List<Locale> getAvailableLocales() {
        return availableLocales;
    }

    public int getCrossDataStoreReferenceLoadingBatchSize() {
        return crossDataStoreReferenceLoadingBatchSize;
    }

    /**
     * @see #idGenerationForEntitiesInAdditionalDataStoresEnabled
     */
    public boolean isIdGenerationForEntitiesInAdditionalDataStoresEnabled() {
        return idGenerationForEntitiesInAdditionalDataStoresEnabled;
    }

    /**
     * @see #dom4jMaxPoolSize
     */
    public int getDom4jMaxPoolSize() {
        return dom4jMaxPoolSize;
    }

    /**
     * @see #dom4jMaxBorrowWaitMillis
     */
    public int getDom4jMaxBorrowWaitMillis() {
        return dom4jMaxBorrowWaitMillis;
    }

    /**
     * @see #anonymousAuthenticationTokenKey
     */
    public String getAnonymousAuthenticationTokenKey() {
        return anonymousAuthenticationTokenKey;
    }

    /**
     * @see #entitySerializationTokenRequired
     */
    public boolean isEntitySerializationTokenRequired() {
        return entitySerializationTokenRequired;
    }

    /**
     * @see #invokePostConstructOnEntityDeserialization
     */
    public boolean isInvokePostConstructOnEntityDeserialization() {
        return invokePostConstructOnEntityDeserialization;
    }

    public String getEntitySerializationTokenEncryptionKey() {
        return entitySerializationTokenEncryptionKey;
    }

    public boolean isUnsafeRuntimeFeaturesEnabled() {
        return unsafeRuntimeFeaturesEnabled;
    }

    public boolean isHotDeployEnabled() {
        return unsafeRuntimeFeaturesEnabled && hotDeployEnabled;
    }

    /**
     * @see #triggerFilesEnabled
     */
    public boolean isTriggerFilesEnabled() {
        return unsafeRuntimeFeaturesEnabled && triggerFilesEnabled;
    }

    /**
     * @see #triggerFilesProcessInterval
     */
    public Duration getTriggerFilesProcessInterval() {
        return triggerFilesProcessInterval;
    }

    /**
     * @see #roundDecimalValueByFormat
     */
    public boolean isRoundDecimalValueByFormat() {
        return roundDecimalValueByFormat;
    }

    /**
     *
     * @see #skipNullOrEmptyConditionsByDefault
     */
    public boolean isSkipNullOrEmptyConditionsByDefault() {
        return skipNullOrEmptyConditionsByDefault;
    }

    /**
     *
     * @see #instanceNameFallbackEnabled
     */
    public boolean isInstanceNameFallbackEnabled() {
        return instanceNameFallbackEnabled;
    }

    /**
     * @see #dataObservationEnabled
     */
    public boolean isDataObservationEnabled() {
        return dataObservationEnabled;
    }

    /**
     * @see #dataObservationQueryParameterValuesEnabled
     */
    public boolean isDataObservationQueryParameterValuesEnabled() {
        return dataObservationQueryParameterValuesEnabled;
    }

    /**
     * @see #useUserInfoForObservation
     */
    public boolean isUseUserInfoForObservation() {
        return useUserInfoForObservation;
    }

    /**
     * @see #applicationInfoFileEnabled
     */
    public boolean isApplicationInfoFileEnabled() {
        return applicationInfoFileEnabled;
    }

    /**
     * @see #fileDigestOnSaveEnabled
     */
    public boolean isFileDigestOnSaveEnabled() {
        return fileDigestOnSaveEnabled;
    }
}
