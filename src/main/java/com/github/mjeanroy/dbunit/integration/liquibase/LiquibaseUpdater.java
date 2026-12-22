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

package com.github.mjeanroy.dbunit.integration.liquibase;

import com.github.mjeanroy.dbunit.core.jdbc.JdbcConnectionFactory;
import com.github.mjeanroy.dbunit.core.resources.Resource;
import com.github.mjeanroy.dbunit.core.resources.ResourceLoader;
import com.github.mjeanroy.dbunit.exception.DbUnitException;
import com.github.mjeanroy.dbunit.exception.ResourceNotFoundException;
import com.github.mjeanroy.dbunit.loggers.Logger;
import com.github.mjeanroy.dbunit.loggers.Loggers;
import liquibase.Contexts;
import liquibase.Liquibase;
import liquibase.database.DatabaseConnection;
import liquibase.database.jvm.JdbcConnection;
import liquibase.exception.LiquibaseException;
import liquibase.resource.ClassLoaderResourceAccessor;
import liquibase.resource.CompositeResourceAccessor;
import liquibase.resource.ResourceAccessor;

import java.io.File;
import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.github.mjeanroy.dbunit.commons.io.Files.stripRootSeparator;
import static com.github.mjeanroy.dbunit.commons.lang.Objects.firstNonNull;
import static com.github.mjeanroy.dbunit.commons.lang.PreConditions.notBlank;
import static com.github.mjeanroy.dbunit.commons.lang.PreConditions.notNull;
import static com.github.mjeanroy.dbunit.commons.lang.Strings.stripPrefixIgnoreCase;
import static com.github.mjeanroy.dbunit.commons.reflection.ClassUtils.instantiate;
import static com.github.mjeanroy.dbunit.commons.reflection.ClassUtils.isPresent;

/// Run liquibase change sets against SQL connection.
///
/// Note that liquibase must be available on the classpath.
public class LiquibaseUpdater {

	/// Class Logger.
	private static final Logger log = Loggers.getLogger(LiquibaseUpdater.class);

	/// The (case-insensitive) prefix of classpath resources.
	private static final String CLASSPATH_PREFIX = "classpath:";

	/// Liquibase change log path:
	/// 1. If `path` is prefixed with `classpath:`, then file will be loaded from classpath.
	/// 2. If `path` is prefixed with `file:`, then file will be loaded from file system.
	/// 3. If `path` is not prefixed with anything, then default is classpath loading.
	///
	/// Note that a classpath change log may be packaged inside a JAR file, but loading a change log
	/// from an URL (i.e. `http:` or `https:`) is not supported.
	private final String changeLog;

	/// Factory used to get instance of [Connection].
	private final JdbcConnectionFactory factory;

	/// Create updater.
	///
	/// @param changeLog Change Log path.
	/// @param factory JDBC Factory.
	/// @throws NullPointerException If `changeLog` or `factory` is `null`.
	/// @throws IllegalArgumentException If `changeLog` is empty or blank.
	public LiquibaseUpdater(String changeLog, JdbcConnectionFactory factory) {
		this.changeLog = notBlank(changeLog, "Change log path must be defined");
		this.factory = notNull(factory, "JDBC factory must not be null");
	}

	/// Run liquibase update with `dbunit` and `test` contexts, using a new connection (closed once
	/// the update is done). If an error occurred, an instance of [DbUnitException] will be thrown.
	///
	/// @throws DbUnitException If an error occurred while running update.
	public void update() {
		try (Connection connection = factory.getConnection()) {
			runLiquibaseUpdate(connection);
		}
		catch (DbUnitException ex) {
			throw ex;
		}
		catch (Exception ex) {
			log.error(ex.getMessage(), ex);
			throw new DbUnitException(ex);
		}
	}

	/// Run liquibase update using given connection.
	///
	/// @param connection The SQL connection.
	/// @throws DbUnitException If an error occurred while running update.
	private void runLiquibaseUpdate(Connection connection) {
		final DatabaseConnection db = new JdbcConnection(connection);
		final String changeLogPath = getChangeLogPath();
		final ResourceAccessor resourceAccessor = createResourceAccessor();

		log.debug("Run liquibase update from: {}", changeLogPath);
		log.debug("Use resource accessor: {}", resourceAccessor);

		Liquibase liquibase = null;

		try {
			liquibase = liquibaseUpdate(
				changeLogPath,
				resourceAccessor,
				db
			);
		}
		catch (Exception ex) {
			log.error(ex.getMessage(), ex);
			throw new DbUnitException(ex);
		}
		finally {
			// Liquibase < 3.7 is not autocloseable.
			// noinspection ConstantConditions
			if (liquibase instanceof AutoCloseable) {
				try {
					((AutoCloseable) liquibase).close();
				}
				catch (Exception ex) {
					log.error(ex.getMessage(), ex);
				}
			}
		}
	}

	/// Create liquibase instance and run update, with `dbunit` and `test` contexts.
	///
	/// @param changeLogPath The change log path.
	/// @param resourceAccessor The liquibase resource accessor.
	/// @param db The liquibase database connection.
	/// @return The liquibase instance (that should be closed by the caller).
	/// @throws LiquibaseException If an error occurred while running update.
	@SuppressWarnings("deprecation")
	private Liquibase liquibaseUpdate(String changeLogPath, ResourceAccessor resourceAccessor, DatabaseConnection db) throws LiquibaseException {
		Liquibase liquibase = new Liquibase(changeLogPath, resourceAccessor, db);
		liquibase.update(new Contexts("dbunit", "test"));
		return liquibase;
	}

	/// Resolve the change log path given to liquibase:
	/// - The absolute path, if the change log is available on the file system.
	/// - The classpath name, if the change log is a classpath resource packaged inside a JAR file.
	///
	/// Note that liquibase identifies change sets using (among others) the path of the change log: the absolute path
	/// must be kept for files, otherwise change sets already applied on existing databases may be executed again.
	///
	/// @return The change log path.
	private String getChangeLogPath() {
		ResourceLoader loader = firstNonNull(ResourceLoader.find(changeLog), ResourceLoader.CLASSPATH);
		Resource resource = loader.load(changeLog);

		try {
			return resource.toFile().getAbsolutePath();
		}
		catch (ResourceNotFoundException ex) {
			if (loader != ResourceLoader.CLASSPATH) {
				throw ex;
			}

			// The change log is inside a JAR: liquibase will read it using the class loader.
			return toClasspathName(changeLog);
		}
	}

	/// Remove the `classpath:` prefix and leading slashes, since class loader names are always relative
	/// to the root of the classpath.
	///
	/// @param path The classpath resource path.
	/// @return The class loader resource name.
	private static String toClasspathName(String path) {
		return stripRootSeparator(
			stripPrefixIgnoreCase(path, CLASSPATH_PREFIX)
		);
	}

	/// Create the liquibase resource accessor: a composite accessor reading from the file system
	/// first (if supported by the liquibase version), then from the thread context class loader.
	///
	/// @return The resource accessor.
	private static ResourceAccessor createResourceAccessor() {
		ResourceAccessor fsResourceAccessor = fileSystemResourceAccessor();
		ResourceAccessor classLoaderResourceAccessor = classLoaderResourceAccessor();
		if (fsResourceAccessor == null) {
			return classLoaderResourceAccessor;
		}

		return new CompositeResourceAccessor(
			fsResourceAccessor,
			classLoaderResourceAccessor
		);
	}

	/// Create a liquibase resource accessor reading from the file system root, using the implementation
	/// available in the liquibase version on the classpath.
	///
	/// @return The resource accessor, `null` if no implementation is available.
	/// @throws LiquibaseUpdaterException If the resource accessor cannot be created.
	private static ResourceAccessor fileSystemResourceAccessor() {
		Map<String, FsResourceAccessInstantiator> rawClasses = new LinkedHashMap<>();

		// Liquibase <= 4.16
		rawClasses.put("liquibase.resource.FileSystemResourceAccessor", (rawClass, root) ->
			(ResourceAccessor) instantiate(rawClass, root.getAbsolutePath())
		);

		// Liquibase >= 4.17
		rawClasses.put("liquibase.resource.DirectoryResourceAccessor", (rawClass, root) ->
			(ResourceAccessor) instantiate(rawClass, root)
		);

		File root = new File("/");

		try {
			for (Map.Entry<String, FsResourceAccessInstantiator> entry : rawClasses.entrySet()) {
				String rawClass = entry.getKey();
				if (isPresent(rawClass)) {
					return entry.getValue().instantiate(rawClass, root);
				}
			}
		}
		catch (Exception ex) {
			if (ex.getMessage().equals("URI is not hierarchical")) {
				log.error("That looks like a bug with liquibase 3.6.1 or 3.6.2, it should have been fixed with liquibase >= 3.6.3 (see https://liquibase.jira.com/browse/CORE-3262), please upgrade...");
			}

			throw new LiquibaseUpdaterException(ex);
		}

		log.warn("Cannot find resource access among: {}", rawClasses);
		return null;
	}

	/// Create a liquibase resource accessor reading from the thread context class loader.
	///
	/// @return The resource accessor.
	private static ResourceAccessor classLoaderResourceAccessor() {
		return new ClassLoaderResourceAccessor(Thread.currentThread().getContextClassLoader());
	}

	/// Function used to instantiate a file system resource accessor.
	private interface FsResourceAccessInstantiator {

		/// Instantiate resource accessor.
		///
		/// @param rawClass The resource accessor class name.
		/// @param file The root directory.
		/// @return The resource accessor.
		ResourceAccessor instantiate(String rawClass, File file);
	}
}
