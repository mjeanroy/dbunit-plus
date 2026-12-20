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
import com.github.mjeanroy.dbunit.core.annotations.DbUnitSetup;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitTearDown;
import com.github.mjeanroy.dbunit.core.operation.DbUnitOperation;
import com.github.mjeanroy.dbunit.core.runner.DbUnitRunner;
import com.github.mjeanroy.dbunit.tests.jupiter.EmbeddedDatabaseTest;
import com.github.mjeanroy.dbunit.tests.jupiter.FakeExtensionContext;
import com.github.mjeanroy.dbunit.tests.jupiter.FakeParameterContext;
import com.github.mjeanroy.dbunit.tests.jupiter.FakeStore;
import org.hsqldb.jdbc.JDBCConnection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.platform.launcher.Launcher;
import org.junit.platform.launcher.LauncherDiscoveryRequest;
import org.junit.platform.launcher.core.LauncherFactory;
import org.junit.platform.launcher.listeners.SummaryGeneratingListener;
import org.junit.platform.launcher.listeners.TestExecutionSummary;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.sql.Connection;

import static com.github.mjeanroy.dbunit.tests.db.TestDbUtils.countUsers;
import static com.github.mjeanroy.dbunit.tests.jupiter.EmbeddedDatabaseTest.Lifecycle.BEFORE_EACH;
import static com.github.mjeanroy.dbunit.tests.utils.TestDatasets.XML_DATASET;
import static com.github.mjeanroy.dbunit.tests.utils.TestUtils.lookupMethod;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;
import static org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder.request;

@EmbeddedDatabaseTest(lifecycle = BEFORE_EACH)
class DbUnitExtensionTest {

	@Test
	void it_should_initialize_dbunit_runner_before_all_tests(EmbeddedDatabase db) throws Exception {
		DbUnitExtension extension = new DbUnitExtension();
		TestFixtures testInstance = new TestFixtures();
		Method testMethod = null;
		FakeExtensionContext extensionContext = new FakeExtensionContext(testInstance, testMethod);

		extension.beforeAll(extensionContext);
		verifyState(db, extensionContext, 0);
	}

	@Test
	void it_should_populate_db_using_dbunit_runner_before_each_tests(EmbeddedDatabase db) throws Exception {
		DbUnitExtension extension = new DbUnitExtension();
		TestFixtures testInstance = new TestFixtures();
		Method testMethod = lookupMethod(TestFixtures.class, "test_method");
		FakeExtensionContext extensionContext = new FakeExtensionContext(testInstance, testMethod);

		extension.beforeAll(extensionContext);
		verifyState(db, extensionContext, 0);

		extension.beforeEach(extensionContext);
		verifyState(db, extensionContext, 2);
	}

	@Test
	void it_should_populate_db_and_clean_it_after_each_test(EmbeddedDatabase db) throws Exception {
		DbUnitExtension extension = new DbUnitExtension();
		TestFixtures testInstance = new TestFixtures();
		Method testMethod = lookupMethod(TestFixtures.class, "test_method");
		FakeExtensionContext extensionContext = new FakeExtensionContext(testInstance, testMethod);

		extension.beforeAll(extensionContext);
		verifyState(db, extensionContext, 0);

		extension.beforeEach(extensionContext);
		verifyState(db, extensionContext, 2);

		extension.afterEach(extensionContext);
		verifyEmptyStore(db, extensionContext);
	}

	@Test
	void it_clean_store_after_all_tests(EmbeddedDatabase db) throws Exception {
		DbUnitExtension extension = new DbUnitExtension();
		TestFixtures testInstance = new TestFixtures();
		Method testMethod = lookupMethod(TestFixtures.class, "test_method");
		FakeExtensionContext extensionContext = new FakeExtensionContext(testInstance, testMethod);

		extension.beforeAll(extensionContext);
		verifyState(db, extensionContext, 0);

		extension.beforeEach(extensionContext);
		verifyState(db, extensionContext, 2);

		extension.afterEach(extensionContext);
		verifyEmptyStore(db, extensionContext);

		extension.afterAll(extensionContext);
		verifyEmptyStore(db, extensionContext);
	}

	@Test
	void it_should_clean_store_after_all_tests_without_running_any_test(EmbeddedDatabase db) throws Exception {
		DbUnitExtension extension = new DbUnitExtension();
		TestFixtures testInstance = new TestFixtures();
		Method testMethod = null;
		FakeExtensionContext extensionContext = new FakeExtensionContext(testInstance, testMethod);

		extension.beforeAll(extensionContext);
		verifyState(db, extensionContext, 0);

		extension.afterAll(extensionContext);
		verifyEmptyStore(db, extensionContext);
	}

	@Test
	void it_should_initialize_dbunit_and_populate_db_before_each_test_when_use_as_instance_field(EmbeddedDatabase db) throws Exception {
		DbUnitExtension extension = new DbUnitExtension();
		TestFixtures testInstance = new TestFixtures();
		Method testMethod = lookupMethod(TestFixtures.class, "test_method");
		FakeExtensionContext extensionContext = new FakeExtensionContext(testInstance, testMethod);

		extension.beforeEach(extensionContext);
		verifyState(db, extensionContext, 2);
	}

	@Test
	void it_should_clean_db_and_store_after_each_test_when_use_as_instance_field(EmbeddedDatabase db) throws Exception {
		DbUnitExtension extension = new DbUnitExtension();
		TestFixtures testInstance = new TestFixtures();
		Method testMethod = lookupMethod(TestFixtures.class, "test_method");
		FakeExtensionContext extensionContext = new FakeExtensionContext(testInstance, testMethod);

		extension.beforeEach(extensionContext);
		verifyState(db, extensionContext, 2);

		extension.afterEach(extensionContext);
		verifyEmptyStore(db, extensionContext);
	}

	@Test
	void it_should_resolve_connection_parameter() {
		DbUnitExtension extension = new DbUnitExtension();
		TestFixtures testInstance = new TestFixtures();
		Method testMethod = lookupMethod(TestFixtures.class, "test_method_with_connection_parameter", Connection.class);
		FakeExtensionContext extensionContext = new FakeExtensionContext(testInstance, testMethod);

		extension.beforeAll(extensionContext);
		extension.beforeEach(extensionContext);

		Parameter parameter = testMethod.getParameters()[0];
		FakeParameterContext parameterContext = new FakeParameterContext(parameter);
		assertThat(extension.supportsParameter(parameterContext, extensionContext)).isTrue();

		Connection connection = (Connection) extension.resolveParameter(parameterContext, extensionContext);
		assertThat(connection).isNotNull();
		verifyData(connection, 2);
	}

	@Test
	void it_should_resolve_specific_jdbc_connection_parameter() {
		DbUnitExtension extension = new DbUnitExtension();
		TestFixtures testInstance = new TestFixtures();
		Method testMethod = lookupMethod(TestFixtures.class, "test_method_with_jdbc_connection_parameter", JDBCConnection.class);
		FakeExtensionContext extensionContext = new FakeExtensionContext(testInstance, testMethod);

		extension.beforeAll(extensionContext);
		extension.beforeEach(extensionContext);

		Parameter parameter = testMethod.getParameters()[0];
		FakeParameterContext parameterContext = new FakeParameterContext(parameter);
		assertThat(extension.supportsParameter(parameterContext, extensionContext)).isTrue();

		Connection connection = (Connection) extension.resolveParameter(parameterContext, extensionContext);
		assertThat(connection).isNotNull();
		verifyData(connection, 2);
	}

	@Test
	void it_should_close_injected_connection_after_test() throws Exception {
		ConnectionParameterFixture.injectedConnection = null;

		LauncherDiscoveryRequest request = request().selectors(selectClass(ConnectionParameterFixture.class)).build();
		SummaryGeneratingListener listener = new SummaryGeneratingListener();
		Launcher launcher = LauncherFactory.create();
		launcher.execute(request, listener);

		TestExecutionSummary summary = listener.getSummary();
		assertThat(summary.getFailures()).isEmpty();
		assertThat(summary.getTestsSucceededCount()).isEqualTo(1);

		Connection connection = ConnectionParameterFixture.injectedConnection;
		assertThat(connection).isNotNull();
		assertThat(connection.isClosed()).isTrue();
	}

	private void verifyState(EmbeddedDatabase db, FakeExtensionContext extensionContext, int expectedRows) throws Exception {
		FakeStore store = extensionContext.getSingleStore();
		DbUnitRunner dbUnitExtensionContext = store.get(extensionContext.getRequiredTestClass(), DbUnitRunner.class);
		assertThat(dbUnitExtensionContext).isNotNull();
		verifyData(db.getConnection(), expectedRows);
	}

	private void verifyData(Connection connection, int expectedRows) {
		assertThat(countUsers(connection)).isEqualTo(expectedRows);
	}

	private void verifyEmptyStore(EmbeddedDatabase db, FakeExtensionContext extensionContext) throws Exception {
		FakeStore store = extensionContext.getSingleStore();
		assertThat(store.size()).isEqualTo(0);
		assertThat(countUsers(db.getConnection())).isEqualTo(0);
	}

	@SuppressWarnings("unused")
	@DbUnitConnection(url = "jdbc:hsqldb:mem:testdb", user = "SA", password = "")
	@DbUnitDataSet(XML_DATASET)
	@DbUnitSetup(DbUnitOperation.CLEAN_INSERT)
	@DbUnitTearDown(DbUnitOperation.TRUNCATE_TABLE)
	private static class TestFixtures {

		void test_method() {
		}

		void test_method_with_connection_parameter(Connection connection) {
		}

		void test_method_with_jdbc_connection_parameter(JDBCConnection connection) {
		}
	}

	/// Test class run by the JUnit launcher in [#it_should_close_injected_connection_after_test()]:
	/// it keeps the injected connection, so that the test can check it has been closed.
	/// It creates its own in-memory database, so it also passes when run on its own.
	@ExtendWith(DbUnitExtension.class)
	@DbUnitConnection(url = "jdbc:hsqldb:mem:dbunit_extension_connection_parameter", user = "SA", password = "")
	@DbUnitInit(sql = {"classpath:/sql/drop.sql", "classpath:/sql/schema.sql"})
	@DbUnitDataSet(XML_DATASET)
	@DbUnitSetup(DbUnitOperation.CLEAN_INSERT)
	@DbUnitTearDown(DbUnitOperation.TRUNCATE_TABLE)
	static class ConnectionParameterFixture {

		static Connection injectedConnection;

		@Test
		void test_method(Connection connection) throws Exception {
			assertThat(connection.isClosed()).isFalse();
			injectedConnection = connection;
		}
	}
}
