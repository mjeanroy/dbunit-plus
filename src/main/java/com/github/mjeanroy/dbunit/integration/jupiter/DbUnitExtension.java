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

package com.github.mjeanroy.dbunit.integration.jupiter;

import com.github.mjeanroy.dbunit.core.annotations.DbUnitConnection;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitDataSet;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitInit;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitLiquibase;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitSetup;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitTearDown;
import com.github.mjeanroy.dbunit.core.jdbc.JdbcConfiguration;
import com.github.mjeanroy.dbunit.core.jdbc.JdbcConnectionFactory;
import com.github.mjeanroy.dbunit.core.jdbc.JdbcDataSourceConnectionFactory;
import com.github.mjeanroy.dbunit.core.jdbc.JdbcDefaultConnectionFactory;
import com.github.mjeanroy.dbunit.core.runner.DbUnitRunner;
import com.github.mjeanroy.dbunit.integration.spring.jupiter.EmbeddedDatabaseExtension;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;
import org.junit.jupiter.api.extension.ExtensionContext.Store;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolutionException;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.junit.jupiter.api.extension.RegisterExtension;

import javax.sql.DataSource;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.sql.Connection;
import java.util.function.Function;

import static com.github.mjeanroy.dbunit.commons.lang.PreConditions.notNull;

/// A simple JUnit Jupiter extension for DbUnit.
///
/// Basically, this class will:
/// - Read database configuration, configured with [DbUnitConnection], **before all** tests.
/// - Run (optional) initialization scripts, configured with [DbUnitInit], **before all** tests.
/// - Run (optional) liquibase changelogs, configured with [DbUnitLiquibase], **before all** tests.
/// - Load dataset, configured with [DbUnitDataSet], and execute DbUnit SETUP operation, configured with
///   [DbUnitSetup], **before each** test.
/// - Execute DbUnit TEARDOWN operation, configured with [DbUnitTearDown], **after each** test.
///
/// Note that if you are using Spring Test Framework in your application, this extension can be combined with [EmbeddedDatabaseExtension]
/// to initiate an embedded database (HSQL or H2 database).
///
/// This extension can also be used with [RegisterExtension] annotation as a static field or as an instance field.
///
/// This extension also supports injection of [Connection] parameters in test methods: a new connection is created
/// for each parameter, and it is automatically closed when the test (or the test class, for a constructor or a
/// `@BeforeAll`/`@AfterAll` method) is over.
///
/// Here is an example:
///
/// ```
///   @ExtendWith({EmbeddedDatabaseExtension.class, DbUnitExtension.class})
///   @DbUnitConnection(url = "jdbc:hsqldb:mem:testdb", user = "SA", password = "")
///   @DbUnitDataSet("classpath:/dataset/xml")
///   class MyDaoTest {
///     @Test
///     void test1() {
///       // ...
///     }
///   }
/// ```
public class DbUnitExtension implements BeforeAllCallback, AfterAllCallback, BeforeEachCallback, AfterEachCallback, ParameterResolver {

	/// The namespace in which extension data will be stored.
	private static final Namespace NAMESPACE = Namespace.create(DbUnitExtension.class.getName());

	/// The JDBC Connection Factory to use, may be `null` (in this case, it is extracted from the test class annotations).
	private final JdbcConnectionFactory connectionFactory;

	/// Create the extension: the JDBC connection factory is extracted from the test class annotations (the test class
	/// must be annotated with [DbUnitConnection]).
	public DbUnitExtension() {
		this.connectionFactory = null;
	}

	/// Create extension using [JdbcConfiguration] instance.
	/// This constructor should be used with [RegisterExtension] annotation.
	///
	/// @param configuration JDBC Configuration.
	public DbUnitExtension(JdbcConfiguration configuration) {
		this(new JdbcDefaultConnectionFactory(configuration));
	}

	/// Create extension using [JdbcConnectionFactory] to create SQL Connection.
	/// This constructor should be used with [RegisterExtension] annotation.
	///
	/// @param factory JDBC Connection factory.
	/// @throws NullPointerException If `factory` is `null`.
	public DbUnitExtension(JdbcConnectionFactory factory) {
		this.connectionFactory = notNull(factory, "The JDBC Connection Factory must not be null");
	}

	/// Create extension using [DataSource] to create SQL Connection.
	/// This constructor should be used with [RegisterExtension] annotation.
	///
	/// @param dataSource The datasource to use.
	public DbUnitExtension(DataSource dataSource) {
		this(new JdbcDataSourceConnectionFactory(dataSource));
	}

	@Override
	public void beforeAll(ExtensionContext context) {
		final Store store = getStore(context);
		final Class<?> testClass = getTestClass(context);
		getOrInitializeDbUnitExtensionContext(store, testClass);
	}

	@Override
	public void afterAll(ExtensionContext context) {
		clearStore(getStore(context), getTestClass(context));
	}

	@Override
	public void beforeEach(ExtensionContext context) {
		final Store store = getStore(context);
		final Class<?> testClass = getTestClass(context);
		final DbUnitRunner dbUnitRunner = getOrInitializeDbUnitExtensionContext(store, testClass);
		final Method testMethod = context.getRequiredTestMethod();
		dbUnitRunner.beforeTest(testMethod);
	}

	@Override
	public void afterEach(ExtensionContext context) {
		final Store store = getStore(context);
		final Class<?> testClass = getTestClass(context);
		final DbUnitRunner dbUnitRunner = getOrInitializeDbUnitExtensionContext(store, testClass);
		final Method testMethod = context.getRequiredTestMethod();

		try {
			dbUnitRunner.afterTest(testMethod);
		}
		finally {
			clearStore(store, testClass);
		}
	}

	@Override
	public boolean supportsParameter(ParameterContext parameterContext, ExtensionContext extensionContext) throws ParameterResolutionException {
		final Parameter parameter = parameterContext.getParameter();
		final Class<?> parameterClass = parameter.getType();
		return Connection.class.isAssignableFrom(parameterClass);
	}

	@Override
	public Object resolveParameter(ParameterContext parameterContext, ExtensionContext extensionContext) throws ParameterResolutionException {
		final Store store = getStore(extensionContext);
		final Class<?> testClass = getTestClass(extensionContext);
		final DbUnitRunner dbUnitRunner = getOrInitializeDbUnitExtensionContext(store, testClass);
		final Connection connection = dbUnitRunner.getConnection();

		// Register the connection in the store of the current context: JUnit closes it when this context is over.
		// The connection itself is the key, so each injected connection has its own entry.
		store.put(connection, new ClosableConnection(connection));

		return connection;
	}

	/// Get or create DbUnit runner from internal store.
	///
	/// @param store The internal store.
	/// @param testClass The tested class.
	/// @return The runner.
	private DbUnitRunner getOrInitializeDbUnitExtensionContext(Store store, Class<?> testClass) {
		final DbUnitRunnerFactory dbUnitRunnerFactory = new DbUnitRunnerFactory(connectionFactory);
		return store.getOrComputeIfAbsent(testClass, dbUnitRunnerFactory, DbUnitRunner.class);
	}

	/// Get the tested class from given JUnit Jupiter extension context.
	///
	/// @param extensionContext The extension context.
	/// @return The tested class.
	private static Class<?> getTestClass(ExtensionContext extensionContext) {
		return extensionContext.getRequiredTestClass();
	}

	/// Clear store from DbUnit runner previously created for given test class.
	///
	/// @param store The internal store.
	/// @param testClass The tested class.
	private static void clearStore(Store store, Class<?> testClass) {
		store.remove(testClass);
	}

	/// Get the internal store from the test context.
	///
	/// @param context The test context.
	/// @return The internal store.
	private static Store getStore(ExtensionContext context) {
		return context.getStore(NAMESPACE);
	}

	/// Wrap a [Connection] injected as a parameter, so that JUnit closes it when the context is over.
	///
	/// This implements [Store.CloseableResource] (and not only [AutoCloseable]) to support JUnit Jupiter
	/// versions older than 5.13, which close only [Store.CloseableResource] values.
	@SuppressWarnings("deprecation")
	private static final class ClosableConnection implements Store.CloseableResource {

		/// The connection to close.
		private final Connection connection;

		/// Create the wrapper.
		///
		/// @param connection The connection to close.
		private ClosableConnection(Connection connection) {
			this.connection = connection;
		}

		@Override
		public void close() throws Exception {
			connection.close();
		}
	}

	/// Function creating [DbUnitRunner] for a given test class.
	private static class DbUnitRunnerFactory implements Function<Class<?>, DbUnitRunner> {

		/// The JDBC connection factory, may be `null`.
		private final JdbcConnectionFactory connectionFactory;

		/// Create factory.
		///
		/// @param connectionFactory The JDBC connection factory, may be `null`.
		private DbUnitRunnerFactory(JdbcConnectionFactory connectionFactory) {
			this.connectionFactory = connectionFactory;
		}

		@Override
		public DbUnitRunner apply(Class<?> testClass) {
			return connectionFactory == null ? new DbUnitRunner(testClass) : new DbUnitRunner(testClass, connectionFactory);
		}
	}
}
