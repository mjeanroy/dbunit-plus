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

import com.github.mjeanroy.dbunit.commons.reflection.Annotations;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitConfig;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitConnection;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitDataSet;
import com.github.mjeanroy.dbunit.core.configuration.DbUnitConfigInterceptor;
import com.github.mjeanroy.dbunit.core.jdbc.JdbcConnectionFactory;
import com.github.mjeanroy.dbunit.core.jdbc.JdbcDataSourceConnectionFactory;
import com.github.mjeanroy.dbunit.core.replacement.Replacements;
import com.github.mjeanroy.dbunit.exception.DbUnitException;
import com.github.mjeanroy.dbunit.exception.JdbcException;
import com.github.mjeanroy.dbunit.loggers.Logger;
import com.github.mjeanroy.dbunit.loggers.Loggers;
import org.dbunit.DefaultDatabaseTester;
import org.dbunit.IDatabaseTester;
import org.dbunit.database.DatabaseConnection;
import org.dbunit.database.IDatabaseConnection;
import org.dbunit.dataset.IDataSet;
import org.dbunit.dataset.ReplacementDataSet;

import javax.sql.DataSource;
import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

import static com.github.mjeanroy.dbunit.commons.lang.PreConditions.notNull;

/// Generic class to run DbUnit before/after test method invocation.
///
/// This runner is the core of the DbUnit+ integrations (JUnit 4 rule/runner, JUnit Jupiter extension, Spring
/// test execution listener): it reads the DbUnit+ annotations of the test class (and test methods), and:
/// - When it is created: executes SQL initialization scripts ([com.github.mjeanroy.dbunit.core.annotations.DbUnitInit]) and liquibase changelogs
///   ([com.github.mjeanroy.dbunit.core.annotations.DbUnitLiquibase]).
/// - Before each test: loads the dataset and executes the setup operation.
/// - After each test: executes the tear down operation.
public class DbUnitRunner {

	/// Class Logger.
	private static final Logger log = Loggers.getLogger(DbUnitRunner.class);

	/// Test Class.
	private final Class<?> testClass;

	/// The test class context, containing initialization context.
	private final DbUnitClassContext ctx;

	/// Factory used to retrieve SQL connection before and
	/// after execution of test method.
	private final JdbcConnectionFactory factory;

	/// Create runner.
	///
	/// DbUnit DataSet will be automatically detected:
	/// 1. If the test method is annotated with [DbUnitDataSet], it is used.
	/// 2. Otherwise, the [DbUnitDataSet] annotation of the test class is used.
	/// 3. If no [DbUnitDataSet] annotation is found, nothing is loaded, but runner **will not fail.**
	///
	/// Note that SQL initialization scripts and liquibase changelogs are executed by this constructor.
	///
	/// @param testClass Class to test.
	/// @param factory Factory to get new SQL connection before and after test methods.
	/// @throws NullPointerException If `testClass` or `factory` is `null`.
	/// @throws DbUnitException If dataSet parsing failed.
	public DbUnitRunner(Class<?> testClass, JdbcConnectionFactory factory) {
		this(testClass, notNull(factory, "JDBC Connection Factory must be specified"), DbUnitClassContextFactory.from(testClass));
	}

	/// Create runner.
	///
	/// @param testClass Class to test.
	/// @param dataSource DataSource to get new SQL connection before and after test methods.
	/// @throws NullPointerException If `testClass` or `dataSource` is `null`.
	/// @throws DbUnitException If dataSet parsing failed.
	/// @see #DbUnitRunner(Class, JdbcConnectionFactory)
	public DbUnitRunner(Class<?> testClass, DataSource dataSource) {
		this(testClass, new JdbcDataSourceConnectionFactory(notNull(dataSource, "DataSource must not be null")));
	}

	/// Create runner and extract the JDBC Connection factory from the `testClass` that should
	/// be annotated with [DbUnitConnection].
	///
	/// @param testClass The tested class.
	/// @throws DbUnitException If `testClass` is not annotated with [DbUnitConnection], or if dataSet parsing failed.
	/// @see #DbUnitRunner(Class, JdbcConnectionFactory)
	public DbUnitRunner(Class<?> testClass) {
		this(testClass, null, DbUnitClassContextFactory.from(testClass));
	}

	/// Create runner.
	///
	/// @param testClass Class to test.
	/// @param connectionFactory The connection factory, may be `null` (the one from the test context is then used).
	/// @param ctx The test class context.
	private DbUnitRunner(Class<?> testClass, JdbcConnectionFactory connectionFactory, DbUnitClassContext ctx) {
		this.testClass = notNull(testClass, "Test Class must not be null");
		this.ctx = ctx;
		this.factory = readConnectionFactory(connectionFactory, ctx);

		// Then, run SQL and/or liquibase initialization
		runSqlScript(this.factory);
		runLiquibase(this.factory);
	}

	/// Load data set before test execution:
	/// 1. Get new SQL connection.
	/// 2. Load DataSet and execute setup operation.
	/// 3. Close SQL connection.
	///
	/// Nothing is done if no dataset is defined for this test.
	///
	/// @param testMethod Method to execute, may be `null` (class configuration is then used).
	/// @throws JdbcException If an error occurred while executing setup operation.
	public void beforeTest(Method testMethod) {
		setupOrTearDown(testMethod, SetupDbOperation.getInstance());
	}

	/// Unload data set after test execution:
	/// 1. Get new SQL connection.
	/// 2. Remove DataSet and execute tear down operation.
	/// 3. Close SQL connection.
	///
	/// Nothing is done if no dataset is defined for this test.
	///
	/// @param testMethod Executed method, may be `null` (class configuration is then used).
	/// @throws JdbcException If an error occurred while executing tear down operation.
	public void afterTest(Method testMethod) {
		setupOrTearDown(testMethod, TearDownDbOperation.getInstance());
	}

	/// Get [#factory]
	///
	/// @return Returns [#factory]
	public JdbcConnectionFactory getFactory() {
		return factory;
	}

	/// Get a new JDBC Connection to the target database.
	///
	/// The caller is responsible for closing the returned connection.
	///
	/// @return SQL Connection.
	public Connection getConnection() {
		return factory.getConnection();
	}

	/// Execute setup or tear down operation.
	///
	/// @param testMethod The test method, may be `null`.
	/// @param op The operation to execute.
	/// @throws JdbcException If an error occurred while executing operation.
	private void setupOrTearDown(Method testMethod, DbOperation op) {
		// Read dataSet from method.
		IDataSet dataSet = readDataSet(testMethod);
		if (dataSet == null) {
			return;
		}

		Config config = readConfig(testMethod);
		IDatabaseConnection dbConnection = null;

		try (Connection connection = factory.getConnection()) {
			log.trace(" 1- Get SQL connection");
			dbConnection = new DatabaseConnection(connection, config.getSchema());

			log.trace(" 2- Try to apply DbUnit connection configuration");
			List<DbUnitConfigInterceptor> interceptors = config.getInterceptors();
			if (!interceptors.isEmpty()) {
				for (DbUnitConfigInterceptor interceptor : interceptors) {
					interceptor.applyConfiguration(dbConnection.getConfig(), dbConnection);
				}
			}

			IDatabaseTester dbTester = new DefaultDatabaseTester(dbConnection);

			log.trace(" 3- Load data set");

			List<Replacements> allReplacements = ctx.getReplacements();
			if (!allReplacements.isEmpty()) {
				dataSet = new ReplacementDataSet(dataSet);
				for (Replacements replacements : allReplacements) {
					for (Map.Entry<String, Object> entry : replacements.getReplacements().entrySet()) {
						((ReplacementDataSet) dataSet).addReplacementObject(entry.getKey(), entry.getValue());
					}
				}
			}

			dbTester.setDataSet(dataSet);

			// Apply operation (setup or tear down).
			log.trace(" 4- Apply database operation");
			op.apply(
				testClass,
				testMethod,
				dbTester,
				config.getFkManagers()
			);

			log.trace(" 5- Closing SQL connection");
			dbConnection.close();
		}
		catch (Exception ex) {
			log.error(ex.getMessage(), ex);
			throw new JdbcException(ex);
		}
		finally {
			if (dbConnection != null) {
				try {
					dbConnection.close();
				}
				catch (SQLException ex) {
					// No Worries.
					log.warn(ex.getMessage());
				}
			}
		}
	}

	/// Read DbUnit configuration of given method: if the method is not annotated with [DbUnitConfig], the
	/// class configuration is returned.
	///
	/// @param method The method to scan for, may be `null`.
	/// @return The configuration, never `null`.
	/// @throws com.github.mjeanroy.dbunit.exception.ClassInstantiationException If instantiating an interceptor failed.
	private Config readConfig(Method method) {
		DbUnitConfig annotation = Annotations.findAnnotation(method, DbUnitConfig.class);
		return annotation == null ? ctx.getConfig() : DbUnitAnnotationsParser.readConfig(annotation);
	}

	/// Read DbUnit dataset of tested method.
	///
	/// If method is not annotated with [DbUnitDataSet], dataSet from
	/// class annotation is returned.
	///
	/// @param method Tested method, may be `null`.
	/// @return DataSet, may be `null`.
	private IDataSet readDataSet(Method method) {
		final IDataSet parentDataSet = ctx.getDataSet();
		if (method == null) {
			return parentDataSet;
		}

		final List<DbUnitDataSet> annotations = Annotations.findAnnotations(method, DbUnitDataSet.class);
		final boolean isAnnotated = !annotations.isEmpty();
		return isAnnotated ? DbUnitAnnotationsParser.readDataSet(annotations, parentDataSet) : parentDataSet;
	}

	/// Run SQL initialization scripts when runner is initialized.
	///
	/// If a script fails, then entire process is stopped and an exception is thrown.
	///
	/// @param factory The JDBC Connection Factory.
	private void runSqlScript(JdbcConnectionFactory factory) {
		SqlScriptExecutor executor = new SqlScriptExecutor(factory);
		ctx.getInitScripts().forEach(
			executor::execute
		);
	}

	/// Run liquibase changelogs scripts when runner is initialized.
	///
	/// If a script fails, then entire process is stopped and an exception is thrown.
	///
	/// @param factory The JDBC Connection Factory.
	private void runLiquibase(JdbcConnectionFactory factory) {
		LiquibaseChangeLogExecutor executor = new LiquibaseChangeLogExecutor(factory);
		ctx.getLiquibaseChangeLogs().forEach(
			executor::execute
		);
	}

	/// Choose connection factory to use: the one given in parameter or the one from the DbUnit test context.
	///
	/// If no connection factory can be found, a [DbUnitException] will be thrown.
	///
	/// @param connectionFactory The (explicit) connection factory.
	/// @param ctx The DbUnit test context.
	/// @return The connection factory.
	private static JdbcConnectionFactory readConnectionFactory(JdbcConnectionFactory connectionFactory, DbUnitClassContext ctx) {
		if (connectionFactory != null) {
			return connectionFactory;
		}
		else if (ctx.getConnectionFactory() != null) {
			return ctx.getConnectionFactory();
		}
		else {
			throw new DbUnitException("Cannot find database configuration, please annotate your class with @DbUnitConnection");
		}
	}
}
