/*
 * The MIT License (MIT)
 *
 * Copyright (c) 2015-2026 Mickael Jeanroy
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package com.github.mjeanroy.dbunit.core.runner;

import com.github.mjeanroy.dbunit.commons.lang.SPI;
import com.github.mjeanroy.dbunit.commons.reflection.ClassUtils;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitConfig;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitConnection;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitDataSet;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitInit;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitLiquibase;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitReplacements;
import com.github.mjeanroy.dbunit.core.configuration.DbUnitAllowEmptyFieldsInterceptor;
import com.github.mjeanroy.dbunit.core.configuration.DbUnitBatchSizeInterceptor;
import com.github.mjeanroy.dbunit.core.configuration.DbUnitBatchedStatementsInterceptor;
import com.github.mjeanroy.dbunit.core.configuration.DbUnitCaseSensitiveTableNamesInterceptor;
import com.github.mjeanroy.dbunit.core.configuration.DbUnitConfigInterceptor;
import com.github.mjeanroy.dbunit.core.configuration.DbUnitDatatypeFactoryInterceptor;
import com.github.mjeanroy.dbunit.core.configuration.DbUnitDatatypeWarningInterceptor;
import com.github.mjeanroy.dbunit.core.configuration.DbUnitFetchSizeInterceptor;
import com.github.mjeanroy.dbunit.core.configuration.DbUnitMetadataHandlerInterceptor;
import com.github.mjeanroy.dbunit.core.configuration.DbUnitQualifiedTableNamesInterceptor;
import com.github.mjeanroy.dbunit.core.dataset.DataSetFactory;
import com.github.mjeanroy.dbunit.core.dataset.DataSetProvider;
import com.github.mjeanroy.dbunit.core.jdbc.JdbcConnectionFactory;
import com.github.mjeanroy.dbunit.core.jdbc.JdbcDefaultConnectionFactory;
import com.github.mjeanroy.dbunit.core.jdbc.JdbcForeignKeyManager;
import com.github.mjeanroy.dbunit.core.replacement.Replacements;
import com.github.mjeanroy.dbunit.core.replacement.ReplacementsProvider;
import com.github.mjeanroy.dbunit.core.sql.SqlScriptParserConfiguration;
import com.github.mjeanroy.dbunit.exception.DbUnitException;
import com.github.mjeanroy.dbunit.loggers.Logger;
import com.github.mjeanroy.dbunit.loggers.Loggers;
import org.dbunit.database.IMetadataHandler;
import org.dbunit.dataset.DataSetException;
import org.dbunit.dataset.IDataSet;
import org.dbunit.dataset.datatype.IDataTypeFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.github.mjeanroy.dbunit.commons.lang.Strings.substitute;
import static com.github.mjeanroy.dbunit.commons.reflection.ClassUtils.instantiate;
import static com.github.mjeanroy.dbunit.core.dataset.DataSetFactory.createDataSet;
import static com.github.mjeanroy.dbunit.core.jdbc.JdbcConfiguration.newJdbcConfiguration;
import static com.github.mjeanroy.dbunit.core.sql.SqlScriptParser.parseScript;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static java.util.Collections.singletonList;
import static java.util.Collections.unmodifiableMap;

/// Static utilities used to parse DbUnit+ annotations.
final class DbUnitAnnotationsParser {

	/// Prefix of placeholders that can be used in [DbUnitConnection] values.
	private static final String SUBSTITUTION_PREFIX = "${";

	/// Suffix of placeholders that can be used in [DbUnitConnection] values.
	private static final String SUBSTITUTION_SUFFIX = "}";

	/// Class Logger.
	private static final Logger log = Loggers.getLogger(DbUnitAnnotationsParser.class);

	/// Ensure non instantiation.
	private DbUnitAnnotationsParser() {
	}

	/// Builds a combined DbUnit [org.dbunit.dataset.IDataSet] from the
	/// configuration supplied by a [com.github.mjeanroy.dbunit.core.annotations.DbUnitDataSet]
	/// annotation.
	///
	/// This method inspects all sources defined in the annotation:
	/// - **Service loader providers** – [com.github.mjeanroy.dbunit.core.dataset.DataSetProvider] implementations discovered using the [java.util.ServiceLoader] (if enabled).
	/// - **Providers** – classes implementing [com.github.mjeanroy.dbunit.core.dataset.DataSetProvider] that construct datasets programmatically.
	/// - **Paths** – string paths to static dataset files (for example, XML files on the classpath).
	///
	/// The resulting dataset is determined as follows:
	/// 1. If no source produces a dataset, `null` is returned.
	/// 2. If only one source produces a dataset, this dataset is returned.
	/// 3. Otherwise, datasets are merged into a single composite dataset, in this order:
	///    service loader providers, providers, and finally paths.
	///
	/// @param annotation The `@DbUnitDataSet` annotation whose configuration supplies the dataset sources, may be `null`.
	/// @return a fully constructed [org.dbunit.dataset.IDataSet], or `null` if no dataset is defined.
	/// @throws DbUnitException If any provider throws an exception or if merging/reading a dataset fails.
	static IDataSet readDataSet(DbUnitDataSet annotation) {
		if (annotation == null) {
			return null;
		}

		List<IDataSet> dataSets = new ArrayList<>(3);

		IDataSet d1 = parseDataSetProvidersFromServiceLoader(annotation);
		if (d1 != null) {
			dataSets.add(d1);
		}

		IDataSet d2 = parseDataSetProviders(annotation);
		if (d2 != null) {
			dataSets.add(d2);
		}

		IDataSet d3 = parseDataSetPaths(annotation);
		if (d3 != null) {
			dataSets.add(d3);
		}

		if (dataSets.isEmpty()) {
			return null;
		}

		if (dataSets.size() == 1) {
			return dataSets.get(0);
		}

		try {
			return createDataSet(dataSets);
		}
		catch (DataSetException ex) {
			log.error(ex.getMessage(), ex);
			throw new DbUnitException(ex);
		}
	}

	/// Loads and merges [IDataSet] instances discovered via the [java.util.ServiceLoader] mechanism.
	///
	/// This method is invoked when the supplied [DbUnitDataSet] annotation
	/// is configured to use the service loader (i.e. [DbUnitDataSet#useServiceLoader()]
	/// returns `true`).
	///
	/// It scans the runtime classpath for all
	/// [DataSetProvider] service implementations declared under
	/// `META-INF/services/com.github.mjeanroy.dbunit.core.dataset.DataSetProvider`,
	/// instantiates each provider, calls its [DataSetProvider#get()] method,
	/// and merges the returned datasets into a single composite [IDataSet].
	///
	/// If no providers are discovered or if `useServiceLoader` is
	/// `false`, this method returns `null`.
	///
	/// **Error Handling:**
	///
	/// If a provider cannot be instantiated, or if its `get()` method throws
	/// an exception, the error is logged and wrapped in a [DbUnitException].
	/// Likewise, if merging the resulting datasets fails, a [DbUnitException]
	/// is thrown.
	///
	/// @param annotation The [DbUnitDataSet] annotation controlling service-loader usage; never `null`.
	/// @return A merged [IDataSet] composed of all datasets returned by
	///         discovered [DataSetProvider]s, or `null` if no providers
	///         are found or service loading is disabled.
	/// @throws DbUnitException if a provider cannot be instantiated, if a provider's [DataSetProvider#get()]
	///                         invocation fails, or if the merged dataset cannot be created.
	/// @see java.util.ServiceLoader
	/// @see DataSetProvider
	private static IDataSet parseDataSetProvidersFromServiceLoader(DbUnitDataSet annotation) {
		log.debug("Parsing dataset providers from service loader");
		if (!annotation.useServiceLoader()) {
			log.debug("No dataset providers registered in service loader, skipping.");
			return null;
		}

		List<IDataSet> dataSets = new ArrayList<>();

		for (DataSetProvider provider : SPI.load(DataSetProvider.class)) {
			try {
				log.info("Loading dataset from provider: {}", provider);
				IDataSet dataSet = provider.get();
				if (dataSet != null) {
					log.debug("Found dataset: {}", dataSet);
					dataSets.add(dataSet);
				}
				else {
					log.warn("Got null dataset from provider: {}", provider);
				}
			}
			catch (Exception ex) {
				log.error(ex.getMessage(), ex);
				throw new DbUnitException(ex);
			}
		}

		if (dataSets.isEmpty()) {
			log.warn("No dataset produced from providers, skipping.");
			return null;
		}

		try {
			log.info("Creating dataset from: {}", dataSets);
			return createDataSet(dataSets);
		}
		catch (DataSetException ex) {
			log.error(ex.getMessage(), ex);
			throw new DbUnitException(ex);
		}
	}

	/// Builds a dataset by invoking each [DataSetProvider] declared in the
	/// given annotation.
	///
	/// Returns `null` if no providers are specified.
	///
	/// @param annotation The dataset annotation (never `null`).
	/// @return A merged [IDataSet] from all providers, or `null` if none are declared.
	/// @throws DbUnitException if any provider cannot be instantiated or its `get()` method fails.
	private static IDataSet parseDataSetProviders(DbUnitDataSet annotation) {
		log.debug("Parsing data set providers");
		Class<? extends DataSetProvider>[] providers = annotation.providers();
		if (providers.length == 0) {
			log.debug("No dataset providers found, skipping.");
			return null;
		}

		List<IDataSet> dataSets = new ArrayList<>(providers.length);
		for (Class<? extends DataSetProvider> providerClass : providers) {
			DataSetProvider provider = instantiate(providerClass);

			try {
				log.info("Loading dataset from provider: {}", provider);
				IDataSet dataSet = provider.get();
				if (dataSet != null) {
					log.debug("Found dataset: {}", dataSet);
					dataSets.add(dataSet);
				}
				else {
					log.warn("Got null dataset for provider: {}", provider);
				}
			}
			catch (Exception ex) {
				log.error(ex.getMessage(), ex);
				throw new DbUnitException(ex);
			}
		}

		if (dataSets.isEmpty()) {
			log.warn("No dataset produced from providers, skipping.");
			return null;
		}

		try {
			log.info("Creating datasets from: {}", dataSets);
			return createDataSet(dataSets);
		}
		catch (DataSetException ex) {
			log.error(ex.getMessage(), ex);
			throw new DbUnitException(ex);
		}
	}

	/// Builds a dataset by loading the resource paths declared in the annotation.
	/// Returns `null` if no paths are specified.
	///
	/// @param annotation The dataset annotation (never `null`).
	/// @return A merged [IDataSet] from the configured resource paths, or `null` if none are declared.
	/// @throws DbUnitException If any resource cannot be read or parsed.
	private static IDataSet parseDataSetPaths(DbUnitDataSet annotation) {
		log.info("Parsing dataset paths");
		String[] paths = annotation.value();
		if (paths.length == 0) {
			log.debug("No dataset paths found, skipping.");
			return null;
		}

		try {
			log.info("Creating dataset paths from: {}", (Object) paths);
			return createDataSet(paths);
		}
		catch (DataSetException ex) {
			log.error(ex.getMessage(), ex);
			throw new DbUnitException(ex);
		}
	}

	/// Read DbUnit datasets from annotations, and merge them with parent dataset if:
	/// - The input annotations should inherit from given parent dataset.
	/// - The parent dataset is not `null`.
	///
	/// Annotations are read in order, until an annotation that does not inherit (i.e. with
	/// [DbUnitDataSet#inherit()] set to `false`) is found.
	///
	/// @param annotations The configured annotations (closest first).
	/// @param parentDataSet The parent dataset, may be `null`.
	/// @return Parsed dataSet (the parent dataset if annotations do not define any dataset).
	/// @throws DbUnitException If dataSet parsing failed.
	static IDataSet readDataSet(List<DbUnitDataSet> annotations, IDataSet parentDataSet) {
		final List<IDataSet> dataSets = new ArrayList<>(annotations.size());

		boolean inheritable = false;

		for (DbUnitDataSet annotation : annotations) {
			final IDataSet input = DbUnitAnnotationsParser.readDataSet(annotation);
			if (input != null) {
				dataSets.add(input);
			}

			inheritable = annotation.inherit();

			// If we found an annotation that should not inherit, we can stop here.
			if (!inheritable) {
				break;
			}
		}

		if (dataSets.isEmpty()) {
			return parentDataSet;
		}

		try {
			final IDataSet dataSet = createDataSet(dataSets);
			return !inheritable || parentDataSet == null ? dataSet : DataSetFactory.mergeDataSet(parentDataSet, dataSet);
		}
		catch (DataSetException ex) {
			log.error(ex.getMessage(), ex);
			throw new DbUnitException(ex);
		}
	}

	/// Read and parse SQL initialization scripts configured (with [DbUnitInit] annotation).
	///
	/// @param annotation The configured annotation, may be `null`.
	/// @return The list of SQL Scripts (empty if `annotation` is `null`).
	static List<SqlScript> extractSqlScript(DbUnitInit annotation) {
		if (annotation == null) {
			return emptyList();
		}

		final char delimiter = annotation.delimiter();
		final SqlScriptParserConfiguration configuration = SqlScriptParserConfiguration.builder().setDelimiter(delimiter).build();
		final String[] sql = annotation.sql();
		return Arrays.stream(sql)
			.map(input -> parseScript(input, configuration))
			.map(SqlScript::new)
			.collect(Collectors.toList());
	}

	/// Extract liquibase changelogs to execute when runner is initialized.
	///
	/// @param annotation The configured annotation, may be `null`.
	/// @return The list of liquibase changelogs (empty if `annotation` is `null`).
	static List<LiquibaseChangeLog> extractLiquibaseChangeLogs(DbUnitLiquibase annotation) {
		if (annotation == null) {
			return emptyList();
		}

		return Arrays.stream(annotation.value())
			.map(LiquibaseChangeLog::new)
			.collect(Collectors.toList());
	}

	/// Extract [JdbcConnectionFactory] configuration from [DbUnitConnection].
	///
	/// Placeholders (i.e. `${name}`) in annotation values are replaced with system properties or environment variables.
	///
	/// @param annotation The annotation, may be `null`.
	/// @return The JDBC Connection Factory, `null` if `annotation` is `null`.
	static JdbcConnectionFactory extractJdbcConnectionFactory(DbUnitConnection annotation) {
		if (annotation == null) {
			return null;
		}

		Map<String, String> env = buildEnv();

		String driver = evaluate(annotation.driver(), env);
		String url = evaluate(annotation.url(), env);
		String user = evaluate(annotation.user(), env);
		String password = evaluate(annotation.password(), env);

		return new JdbcDefaultConnectionFactory(
			newJdbcConfiguration(driver, url, user, password)
		);
	}

	/// Evaluate given input against given environment: if the string contains a "substituted string",
	/// it will be replaced with value provided in given environment.
	///
	/// Note: a substituted string is a string surrounded by [#SUBSTITUTION_PREFIX] and [#SUBSTITUTION_SUFFIX].
	///
	/// @param value Value to evaluate.
	/// @param env Environment.
	/// @return The evaluated string.
	private static String evaluate(String value, Map<String, String> env) {
		return substitute(value, SUBSTITUTION_PREFIX, SUBSTITUTION_SUFFIX, env);
	}

	/// Build environment, based on environment variables and system properties.
	/// Note that system properties take precedence over environment variables.
	///
	/// @return Environment.
	private static Map<String, String> buildEnv() {
		Map<String, String> env = new HashMap<>(System.getenv());

		for (String property : System.getProperties().stringPropertyNames()) {
			env.put(property, System.getProperty(property));
		}

		return unmodifiableMap(env);
	}

	/// Extract replacements from given providers configuration.
	///
	/// Annotations are read in order, until an annotation that does not inherit (i.e. with
	/// [DbUnitReplacements#inherit()] set to `false`) is found.
	///
	/// @param annotations The replacements configuration (closest first).
	/// @return The list of replacements, may be empty.
	/// @throws com.github.mjeanroy.dbunit.exception.ClassInstantiationException If a provider cannot be instantiated.
	static List<Replacements> extractReplacements(List<DbUnitReplacements> annotations) {
		if (annotations.isEmpty()) {
			return emptyList();
		}

		List<Replacements> replacements = new ArrayList<>();

		for (DbUnitReplacements annotation : annotations) {
			Class<? extends ReplacementsProvider>[] providers = annotation.providers();
			List<Replacements> additionalReplacements = Arrays.stream(providers)
				.map(ClassUtils::instantiate)
				.map(ReplacementsProvider::create)
				.collect(Collectors.toList());

			replacements.addAll(additionalReplacements);

			if (!annotation.inherit()) {
				break;
			}
		}

		return replacements;
	}

	/// Read DbUnit configuration from given annotation.
	///
	/// If `annotation` is `null`, the default configuration is returned (i.e. with datatype factory
	/// auto-detection only).
	///
	/// @param annotation The configured annotation, may be `null`.
	/// @return The configuration (never `null`).
	/// @throws com.github.mjeanroy.dbunit.exception.ClassInstantiationException If instantiating an interceptor or a foreign key manager failed.
	static Config readConfig(DbUnitConfig annotation) {
		if (annotation == null) {
			return new Config(defaultInterceptors());
		}

		String schema = annotation.schema();
		boolean allowEmptyFields = annotation.allowEmptyFields();
		boolean qualifiedTableNames = annotation.qualifiedTableNames();
		boolean caseSensitiveTableNames = annotation.caseSensitiveTableNames();
		boolean batchedStatements = annotation.batchedStatements();
		boolean datatypeWarning = annotation.datatypeWarning();
		Class<? extends IDataTypeFactory> dataTypeFactoryClass = annotation.datatypeFactory();
		int fetchSize = annotation.fetchSize();
		int batchSize = annotation.batchSize();
		Class<? extends IMetadataHandler> metadataHandlerClass = annotation.metadataHandler();

		List<DbUnitConfigInterceptor> defaultInterceptors = asList(
			new DbUnitAllowEmptyFieldsInterceptor(allowEmptyFields),
			new DbUnitQualifiedTableNamesInterceptor(qualifiedTableNames),
			new DbUnitCaseSensitiveTableNamesInterceptor(caseSensitiveTableNames),
			new DbUnitBatchedStatementsInterceptor(batchedStatements),
			new DbUnitDatatypeWarningInterceptor(datatypeWarning),
			new DbUnitDatatypeFactoryInterceptor(dataTypeFactoryClass),
			new DbUnitFetchSizeInterceptor(fetchSize),
			new DbUnitBatchSizeInterceptor(batchSize),
			new DbUnitMetadataHandlerInterceptor(metadataHandlerClass)
		);

		List<JdbcForeignKeyManager> fkManagers = Arrays.stream(annotation.fkManagers())
			.map(ClassUtils::instantiate)
			.collect(Collectors.toList());

		Class<? extends DbUnitConfigInterceptor>[] interceptorClasses = annotation.value();
		if (interceptorClasses.length == 0) {
			return new Config(schema, defaultInterceptors, fkManagers);
		}

		List<DbUnitConfigInterceptor> customInterceptors = Arrays.stream(interceptorClasses)
			.map(ClassUtils::instantiate)
			.collect(Collectors.toList());

		List<DbUnitConfigInterceptor> interceptors = new ArrayList<>(customInterceptors.size() + defaultInterceptors.size());
		interceptors.addAll(defaultInterceptors);
		interceptors.addAll(customInterceptors);
		return new Config(schema, interceptors, fkManagers);
	}

	/// Get default interceptors, used when no configuration is defined.
	///
	/// @return Default interceptors.
	private static List<DbUnitConfigInterceptor> defaultInterceptors() {
		return singletonList(
			new DbUnitDatatypeFactoryInterceptor(DbUnitConfig.AutoDetectDataTypeFactory.class)
		);
	}
}
