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

package com.github.mjeanroy.dbunit.tests.jupiter;

import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;
import org.junit.jupiter.api.extension.ExtensionContext.Store;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolutionException;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.junit.platform.commons.util.AnnotationUtils;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.JdbcDatabaseContainer;
import org.testcontainers.containers.MSSQLServerContainer;
import org.testcontainers.containers.MariaDBContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.containers.OracleContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.ext.ScriptUtils;
import org.testcontainers.jdbc.JdbcDatabaseDelegate;
import org.testcontainers.utility.DockerImageName;

import java.lang.reflect.Parameter;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.function.Function;

import static org.junit.jupiter.api.extension.ConditionEvaluationResult.disabled;
import static org.junit.jupiter.api.extension.ConditionEvaluationResult.enabled;

/// A custom and simple JUnit Jupiter extension providing a database container to a test class.
///
/// Starting a container is slow (especially with Oracle or MsSQL), so a container is started
/// once per image, the first time a test class needs it, and is shared by all the following test
/// classes using the same image: containers are stopped once all tests have been executed.
///
/// Since a container is shared, the database is reset before each test class: everything in the
/// default schema is dropped, then the `sql/schema.sql` script is executed (unless disabled), so
/// each test class starts with the same database as with a brand-new container.
class TestContainersExtension implements BeforeAllCallback, AfterAllCallback, AfterEachCallback, ExecutionCondition, ParameterResolver {

	private static final Namespace NAMESPACE = Namespace.create(TestContainersExtension.class);
	private static final String CONTAINER_KEY = JdbcDatabaseContainer.class.getName();
	private static final String CONNECTION_KEY = Connection.class.getName();
	private static final String PROP_KEY = "prop";
	private static final String INIT_SCRIPT = "sql/schema.sql";

	private static final Map<String, DbProduct> products;

	static {
		products = new HashMap<>();
		products.put("mysql", new DbProduct(MySQLContainer::new, TestContainersExtension::resetMySQL));
		products.put("mariadb", new DbProduct(MariaDBContainer::new, TestContainersExtension::resetMySQL));
		products.put("postgres", new DbProduct(PostgreSQLContainer::new, TestContainersExtension::resetPostgres));
		products.put("gvenzl/oracle-xe", new DbProduct(OracleContainer::new, TestContainersExtension::resetOracle));
		products.put("mcr.microsoft.com/mssql/server", new DbProduct(
			(image) -> new MSSQLServerContainer<>(image).acceptLicense(),
			TestContainersExtension::resetMsSQL
		));
	}

	@Override
	public void beforeAll(ExtensionContext context) {
		initialize(context);
	}

	@Override
	public void afterAll(ExtensionContext context) throws Exception {
		try {
			closeConnection(context);
		}
		finally {
			clean(context);
		}
	}

	@Override
	public void afterEach(ExtensionContext context) throws Exception {
		closeConnection(context);
	}

	@Override
	public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
		return isDockerAvailable() ?
			enabled("Docker is available") :
			disabled("Docker is not available");
	}

	@Override
	public boolean supportsParameter(ParameterContext parameterContext, ExtensionContext extensionContext) throws ParameterResolutionException {
		Parameter parameter = parameterContext.getParameter();
		Class<?> parameterClass = parameter.getType();

		if (JdbcDatabaseContainer.class.isAssignableFrom(parameterClass)) {
			return true;
		}

		if (Connection.class.isAssignableFrom(parameterClass)) {
			return findAnnotation(extensionContext).resolveConnection();
		}

		return false;
	}

	@Override
	public Object resolveParameter(ParameterContext parameterContext, ExtensionContext extensionContext) throws ParameterResolutionException {
		Store store = getStore(extensionContext);
		JdbcDatabaseContainer<?> dbContainer = store.get(CONTAINER_KEY, JdbcDatabaseContainer.class);

		Parameter parameter = parameterContext.getParameter();
		Class<?> parameterClass = parameter.getType();
		if (JdbcDatabaseContainer.class.isAssignableFrom(parameterClass)) {
			return dbContainer;
		}

		if (Connection.class.isAssignableFrom(parameterClass)) {
			return resolveConnection(store, dbContainer);
		}

		throw new IllegalStateException(
			"Cannot resolve parameter of type: " + parameterClass
		);
	}

	private static void initialize(ExtensionContext context) {
		TestContainersTest annotation = findAnnotation(context);
		String image = annotation.image();
		DbProduct dbProduct = dbProduct(image);
		JdbcDatabaseContainer<?> container = getOrStartContainer(context, image, dbProduct);

		dbProduct.reset(container);
		if (annotation.runInitScripts()) {
			runInitScript(container);
		}

		getStore(context).put(CONTAINER_KEY, container);

		storeSystemProperty(context, annotation.urlProperty(), container.getJdbcUrl());
		storeSystemProperty(context, annotation.usernameProperty(), container.getUsername());
		storeSystemProperty(context, annotation.passwordProperty(), container.getPassword());
	}

	private static void clean(ExtensionContext context) {
		// Do not stop the container: it is shared with the following test classes, and will be stopped
		// once all tests have been executed.
		getStore(context).remove(CONTAINER_KEY);

		TestContainersTest annotation = findAnnotation(context);
		resetSystemProperty(context, annotation.urlProperty());
		resetSystemProperty(context, annotation.usernameProperty());
		resetSystemProperty(context, annotation.passwordProperty());
	}

	/// Get the container already started for given image, or start it if it does not exist yet.
	///
	/// Containers are stored in the root context store: JUnit closes them (i.e. stops containers)
	/// once all tests have been executed.
	private static JdbcDatabaseContainer<?> getOrStartContainer(ExtensionContext context, String image, DbProduct dbProduct) {
		Store rootStore = context.getRoot().getStore(NAMESPACE);
		String key = CONTAINER_KEY + "." + image;
		return rootStore.getOrComputeIfAbsent(key, k -> startContainer(image, dbProduct), SharedContainer.class).container;
	}

	private static SharedContainer startContainer(String image, DbProduct dbProduct) {
		JdbcDatabaseContainer<?> container = dbProduct.containerFactory.apply(DockerImageName.parse(image));
		container.start();
		return new SharedContainer(container);
	}

	private static void runInitScript(JdbcDatabaseContainer<?> container) {
		try (JdbcDatabaseDelegate delegate = new JdbcDatabaseDelegate(container, "")) {
			ScriptUtils.runInitScript(delegate, INIT_SCRIPT);
		}
	}

	private static void resetPostgres(JdbcDatabaseContainer<?> container) {
		// Also drop types, sequences, etc.
		try (Connection connection = createConnection(container)) {
			execute(connection,
				"DROP SCHEMA public CASCADE",
				"CREATE SCHEMA public"
			);
		}
		catch (SQLException ex) {
			throw new AssertionError(ex);
		}
	}

	private static void resetMySQL(JdbcDatabaseContainer<?> container) {
		// The application user can only access the application database, drop it and create it again
		// with the root user: the privileges of the application user on this database are kept.
		String dbName = container.getDatabaseName();
		try (Connection connection = createConnection(container, "root", container.getPassword())) {
			execute(connection,
				"DROP DATABASE IF EXISTS " + dbName,
				"CREATE DATABASE " + dbName
			);
		}
		catch (SQLException ex) {
			throw new AssertionError(ex);
		}
	}

	private static void resetMsSQL(JdbcDatabaseContainer<?> container) {
		// Tables are created in the default database: drop foreign keys first, then the tables.
		try (Connection connection = createConnection(container)) {
			execute(connection,
				"DECLARE @sql NVARCHAR(MAX) = N''; " +
				"SELECT @sql += N'ALTER TABLE ' + QUOTENAME(SCHEMA_NAME(t.schema_id)) + N'.' + QUOTENAME(t.name) + N' DROP CONSTRAINT ' + QUOTENAME(fk.name) + N'; ' " +
				"FROM sys.foreign_keys fk JOIN sys.tables t ON fk.parent_object_id = t.object_id WHERE t.is_ms_shipped = 0; " +
				"EXEC sp_executesql @sql;",

				"DECLARE @sql NVARCHAR(MAX) = N''; " +
				"SELECT @sql += N'DROP TABLE ' + QUOTENAME(SCHEMA_NAME(t.schema_id)) + N'.' + QUOTENAME(t.name) + N'; ' " +
				"FROM sys.tables t WHERE t.is_ms_shipped = 0; " +
				"EXEC sp_executesql @sql;"
			);
		}
		catch (SQLException ex) {
			throw new AssertionError(ex);
		}
	}

	private static void resetOracle(JdbcDatabaseContainer<?> container) {
		// Tables are created in the application user schema.
		try (Connection connection = createConnection(container)) {
			execute(connection,
				"BEGIN " +
				"  FOR t IN (SELECT table_name FROM user_tables) LOOP " +
				"    EXECUTE IMMEDIATE 'DROP TABLE \"' || t.table_name || '\" CASCADE CONSTRAINTS PURGE'; " +
				"  END LOOP; " +
				"END;"
			);
		}
		catch (SQLException ex) {
			throw new AssertionError(ex);
		}
	}

	private static void execute(Connection connection, String... queries) throws SQLException {
		try (Statement statement = connection.createStatement()) {
			for (String query : queries) {
				statement.execute(query);
			}
		}
	}

	private static TestContainersTest findAnnotation(ExtensionContext context) {
		Optional<TestContainersTest> maybeAnnotation = AnnotationUtils.findAnnotation(
			context.getRequiredTestClass(),
			TestContainersTest.class
		);

		if (!maybeAnnotation.isPresent()) {
			throw new AssertionError("Cannot find @TestContainersTest annotation");
		}

		return maybeAnnotation.get();
	}

	private static Store getStore(ExtensionContext context) {
		return context.getStore(NAMESPACE);
	}

	private static void closeConnection(ExtensionContext context) throws Exception {
		Store store = getStore(context);
		Connection connection = store.remove(CONNECTION_KEY, Connection.class);
		if (connection != null) {
			connection.close();
		}
	}

	private static Connection resolveConnection(Store store, JdbcDatabaseContainer<?> dbContainer) {
		Connection currentConnection = store.get(CONNECTION_KEY, Connection.class);
		if (currentConnection != null) {
			throw new IllegalStateException(
				"Cannot create new connection, existing one already exists"
			);
		}

		return createConnection(dbContainer);
	}

	private static DbProduct dbProduct(String image) {
		String name = image.split(":", 2)[0].toLowerCase(Locale.ROOT);
		DbProduct dbProduct = products.get(name);
		if (dbProduct == null) {
			throw new AssertionError("Cannot start container for image: " + image);
		}

		return dbProduct;
	}

	private static void storeSystemProperty(ExtensionContext context, String name, String value) {
		String currentValue = System.getProperty(name);
		if (currentValue != null) {
			Store store = getStore(context);
			store.put(storeKey(name), currentValue);
		}

		System.setProperty(name, value);
	}

	private static void resetSystemProperty(ExtensionContext context, String name) {
		Store store = getStore(context);
		String oldValue = store.remove(storeKey(name), String.class);

		if (oldValue == null) {
			System.clearProperty(name);
		}
		else {
			System.setProperty(name, oldValue);
		}
	}

	private static String storeKey(String name) {
		return PROP_KEY + "." + name;
	}

	@SuppressWarnings("resource")
	private static boolean isDockerAvailable() {
		try {
			return DockerClientFactory.instance().client() != null;
		} catch (Throwable ex) {
			return false;
		}
	}

	private static Connection createConnection(JdbcDatabaseContainer<?> container) {
		return createConnection(container, container.getUsername(), container.getPassword());
	}

	private static Connection createConnection(JdbcDatabaseContainer<?> container, String user, String password) {
		try {
			Properties properties = new Properties();
			properties.setProperty("user", user);
			properties.setProperty("password", password);
			return container.getJdbcDriverInstance().connect(container.getJdbcUrl(), properties);
		}
		catch (Exception ex) {
			throw new AssertionError(ex);
		}
	}

	/// Database product: how to create the container, and how to reset its database.
	private static final class DbProduct {
		private final Function<DockerImageName, JdbcDatabaseContainer<?>> containerFactory;
		private final DbReset reset;

		private DbProduct(Function<DockerImageName, JdbcDatabaseContainer<?>> containerFactory, DbReset reset) {
			this.containerFactory = containerFactory;
			this.reset = reset;
		}

		private void reset(JdbcDatabaseContainer<?> container) {
			reset.reset(container);
		}
	}

	@FunctionalInterface
	private interface DbReset {
		void reset(JdbcDatabaseContainer<?> container);
	}

	/// A container shared between test classes, stopped by JUnit once all tests have been executed.
	private static final class SharedContainer implements Store.CloseableResource {
		private final JdbcDatabaseContainer<?> container;

		private SharedContainer(JdbcDatabaseContainer<?> container) {
			this.container = container;
		}

		@Override
		public void close() {
			container.stop();
		}
	}
}
