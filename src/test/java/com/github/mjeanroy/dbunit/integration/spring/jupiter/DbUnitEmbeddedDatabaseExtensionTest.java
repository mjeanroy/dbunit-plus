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

package com.github.mjeanroy.dbunit.integration.spring.jupiter;

import com.github.mjeanroy.dbunit.integration.spring.EmbeddedDatabaseConfiguration;
import com.github.mjeanroy.dbunit.it.configuration.DbUnitTest;
import com.github.mjeanroy.dbunit.tests.jupiter.FakeExtensionContext;
import com.github.mjeanroy.dbunit.tests.jupiter.FakeParameterContext;
import org.hsqldb.jdbc.JDBCConnection;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.sql.Connection;
import java.sql.Statement;

import static com.github.mjeanroy.dbunit.tests.db.TestDbUtils.countMovies;
import static com.github.mjeanroy.dbunit.tests.db.TestDbUtils.countUsers;
import static com.github.mjeanroy.dbunit.tests.utils.TestUtils.lookupMethod;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

class DbUnitEmbeddedDatabaseExtensionTest {

	@Test
	void it_should_start_database_and_load_data_set() throws Exception {
		EmbeddedDatabase db = spy(new EmbeddedDatabaseBuilder()
			.setType(EmbeddedDatabaseType.HSQL)
			.addScript("classpath:/sql/drop.sql")
			.addScript("classpath:/sql/schema.sql")
			.build());

		DbUnitEmbeddedDatabaseExtension extension = new DbUnitEmbeddedDatabaseExtension(db);
		FixtureClass testInstance = new FixtureClass();
		Method testMethod = lookupMethod(FixtureClass.class, "test_method");
		FakeExtensionContext extensionContext = new FakeExtensionContext(testInstance, testMethod);

		extension.beforeAll(extensionContext);
		extension.beforeEach(extensionContext);

		try {
			verifyData(db.getConnection(), 2, 3);
			verify(db, never()).shutdown();
		}
		finally {
			tearDown(extension, extensionContext);
		}
	}

	@Test
	void it_should_stop_database_and_remove_data_set_after_each_test() throws Exception {
		EmbeddedDatabase db = spy(new EmbeddedDatabaseBuilder()
			.setType(EmbeddedDatabaseType.HSQL)
			.addScript("classpath:/sql/drop.sql")
			.addScript("classpath:/sql/schema.sql")
			.build());

		DbUnitEmbeddedDatabaseExtension extension = new DbUnitEmbeddedDatabaseExtension(db);
		FixtureClass testInstance = new FixtureClass();
		Method testMethod = lookupMethod(FixtureClass.class, "test_method");
		FakeExtensionContext extensionContext = new FakeExtensionContext(testInstance, testMethod);

		extension.beforeAll(extensionContext);
		extension.beforeEach(extensionContext);
		verifyData(db.getConnection(), 2, 3);

		extension.afterEach(extensionContext);
		verifyData(db.getConnection(), 0, 0);
		verify(db, never()).shutdown();

		extension.afterAll(extensionContext);
		verify(db).shutdown();
	}

	@Test
	void it_should_stop_database_even_if_dbunit_tear_down_fails() throws Exception {
		EmbeddedDatabase db = spy(new EmbeddedDatabaseBuilder()
			.setType(EmbeddedDatabaseType.HSQL)
			.addScript("classpath:/sql/drop.sql")
			.addScript("classpath:/sql/schema.sql")
			.build());

		DbUnitEmbeddedDatabaseExtension extension = new DbUnitEmbeddedDatabaseExtension(db);
		FixtureClass testInstance = new FixtureClass();
		Method testMethod = lookupMethod(FixtureClass.class, "test_method");
		FakeExtensionContext extensionContext = new FakeExtensionContext(testInstance, testMethod);

		// Per-method mode: the embedded database is started in beforeEach and shut down in afterEach.
		extension.beforeEach(extensionContext);
		verifyData(db.getConnection(), 2, 3);

		// Drop all tables, so that the DbUnit tear-down operation fails.
		try (Connection connection = db.getConnection(); Statement statement = connection.createStatement()) {
			statement.execute("DROP SCHEMA PUBLIC CASCADE");
		}

		assertThatThrownBy(() -> extension.afterEach(extensionContext)).isInstanceOf(RuntimeException.class);
		verify(db).shutdown();
	}

	@Test
	void it_should_resolve_connection_parameter() {
		DbUnitEmbeddedDatabaseExtension extension = new DbUnitEmbeddedDatabaseExtension(new EmbeddedDatabaseBuilder()
			.setType(EmbeddedDatabaseType.HSQL)
			.addScript("classpath:/sql/drop.sql")
			.addScript("classpath:/sql/schema.sql")
			.build());

		FixtureClass testInstance = new FixtureClass();
		Method testMethod = lookupMethod(FixtureClass.class, "test_method_with_connection_parameter", Connection.class);
		FakeExtensionContext extensionContext = new FakeExtensionContext(testInstance, testMethod);

		extension.beforeAll(extensionContext);
		extension.beforeEach(extensionContext);

		try {
			Parameter parameter = testMethod.getParameters()[0];
			FakeParameterContext parameterContext = new FakeParameterContext(parameter);
			assertThat(extension.supportsParameter(parameterContext, extensionContext)).isTrue();

			Connection connection = (Connection) extension.resolveParameter(parameterContext, extensionContext);
			verifyData(connection, 2, 3);
		}
		finally {
			tearDown(extension, extensionContext);
		}
	}

	@Test
	void it_should_resolve_specific_jdbc_connection_parameter() {
		DbUnitEmbeddedDatabaseExtension extension = new DbUnitEmbeddedDatabaseExtension();
		FixtureClass testInstance = new FixtureClass();
		Method testMethod = lookupMethod(FixtureClass.class, "test_method_with_jdbc_connection_parameter", JDBCConnection.class);
		FakeExtensionContext extensionContext = new FakeExtensionContext(testInstance, testMethod);

		extension.beforeAll(extensionContext);
		extension.beforeEach(extensionContext);

		try {
			Parameter parameter = testMethod.getParameters()[0];
			FakeParameterContext parameterContext = new FakeParameterContext(parameter);
			assertThat(extension.supportsParameter(parameterContext, extensionContext)).isTrue();

			Connection connection = (Connection) extension.resolveParameter(parameterContext, extensionContext);
			verifyData(connection, 2, 3);
		}
		finally {
			tearDown(extension, extensionContext);
		}
	}

	@Test
	void it_should_support_embedded_database_parameter_injection() {
		EmbeddedDatabase db = spy(new EmbeddedDatabaseBuilder()
			.setType(EmbeddedDatabaseType.HSQL)
			.addScript("classpath:/sql/drop.sql")
			.addScript("classpath:/sql/schema.sql")
			.build());

		DbUnitEmbeddedDatabaseExtension extension = new DbUnitEmbeddedDatabaseExtension(db);
		FixtureClass testInstance = new FixtureClass();
		Method testMethod = lookupMethod(FixtureClass.class, "method_with_embedded_db", EmbeddedDatabase.class);
		FakeExtensionContext extensionContext = new FakeExtensionContext(testInstance, testMethod);

		extension.beforeAll(extensionContext);
		extension.beforeEach(extensionContext);

		try {
			Parameter parameter = testMethod.getParameters()[0];
			FakeParameterContext parameterContext = new FakeParameterContext(parameter);

			assertThat(extension.supportsParameter(parameterContext, extensionContext)).isTrue();
			assertThat(extension.resolveParameter(parameterContext, extensionContext)).isSameAs(db);
		}
		finally {
			tearDown(extension, extensionContext);
		}
	}

	/// Run the extension tear-down methods: the embedded database is shut down, so nothing
	/// remains once the test is over.
	private static void tearDown(DbUnitEmbeddedDatabaseExtension extension, FakeExtensionContext extensionContext) {
		try {
			extension.afterEach(extensionContext);
		}
		finally {
			extension.afterAll(extensionContext);
		}
	}

	private static void verifyData(Connection connection, int countFoo, int countBar) {
		assertThat(connection).isNotNull();
		assertThat(countUsers(connection)).isEqualTo(countFoo);
		assertThat(countMovies(connection)).isEqualTo(countBar);
	}

	@SuppressWarnings("unused")
	@DbUnitTest
	@EmbeddedDatabaseConfiguration(scripts = {
		"classpath:/sql/drop.sql",
		"classpath:/sql/schema.sql"
	})
	private static class FixtureClass {
		void test_method() {
		}

		void test_method_with_connection_parameter(Connection connection) {
		}

		void test_method_with_jdbc_connection_parameter(JDBCConnection jdbcConnection) {
		}

		void method_with_embedded_db(EmbeddedDatabase db) {
		}
	}
}
