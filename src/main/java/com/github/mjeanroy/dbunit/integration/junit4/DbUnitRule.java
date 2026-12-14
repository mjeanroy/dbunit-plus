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

package com.github.mjeanroy.dbunit.integration.junit4;

import com.github.mjeanroy.dbunit.core.jdbc.JdbcConfiguration;
import com.github.mjeanroy.dbunit.core.jdbc.JdbcConnectionFactory;
import com.github.mjeanroy.dbunit.core.jdbc.JdbcDataSourceConnectionFactory;
import com.github.mjeanroy.dbunit.core.jdbc.JdbcDefaultConnectionFactory;
import com.github.mjeanroy.dbunit.core.runner.DbUnitRunner;
import org.junit.rules.TestRule;
import org.junit.runner.Description;
import org.junit.runners.model.Statement;

import javax.sql.DataSource;
import java.lang.reflect.Method;
import java.sql.Connection;

/// JUnit 4 Rule to setup DbUnit database for each test.
///
/// For each test, this rule:
/// - Creates a new [DbUnitRunner] (so SQL initialization scripts and liquibase changelogs, if any, are executed).
/// - Loads the dataset and executes the setup operation before the test.
/// - Executes the tear down operation after the test (even if the test failed).
///
/// This rule should be used with the [org.junit.Rule] annotation.
public class DbUnitRule implements TestRule {

	/// Factory to create instance of [Connection] for each test, may be `null` (in this case, it
	/// is extracted from the test class annotations).
	private final JdbcConnectionFactory connectionFactory;

	/// Create rule using [JdbcConfiguration] instance.
	///
	/// @param configuration JDBC Configuration.
	public DbUnitRule(JdbcConfiguration configuration) {
		this(new JdbcDefaultConnectionFactory(configuration));
	}

	/// Create rule using [JdbcConnectionFactory] to create SQL Connection.
	///
	/// @param factory JDBC Connection factory.
	public DbUnitRule(JdbcConnectionFactory factory) {
		this.connectionFactory = factory;
	}

	/// Create rule using `dataSource` to get database [Connection].
	///
	/// @param dataSource The dataSource.
	public DbUnitRule(DataSource dataSource) {
		this(new JdbcDataSourceConnectionFactory(dataSource));
	}

	/// Create rule, extract [JdbcConnectionFactory] from test class annotations (the test class must be annotated
	/// with [com.github.mjeanroy.dbunit.core.annotations.DbUnitConnection]).
	public DbUnitRule() {
		this.connectionFactory = null;
	}

	@Override
	public Statement apply(final Statement statement, final Description description) {
		return new Statement() {
			@Override
			public void evaluate() throws Throwable {
				final Class<?> testClass = description.getTestClass();
				final String methodName = description.getMethodName();
				final Method method = methodName == null ? null : testClass.getMethod(methodName);
				final DbUnitRunner runner = connectionFactory == null ?
					new DbUnitRunner(testClass) :
					new DbUnitRunner(testClass, connectionFactory);

				runner.beforeTest(method);

				try {
					statement.evaluate();
				}
				finally {
					runner.afterTest(method);
				}
			}
		};
	}
}
