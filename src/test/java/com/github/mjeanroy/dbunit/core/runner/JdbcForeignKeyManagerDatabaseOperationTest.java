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

import com.github.mjeanroy.dbunit.core.jdbc.H2ForeignKeyManager;
import com.github.mjeanroy.dbunit.core.jdbc.JdbcForeignKeyManager;
import com.github.mjeanroy.dbunit.tests.jupiter.EmbeddedDatabaseTest;
import org.dbunit.database.DatabaseConnection;
import org.dbunit.database.IDatabaseConnection;
import org.dbunit.dataset.DefaultDataSet;
import org.dbunit.dataset.IDataSet;
import org.dbunit.operation.DatabaseOperation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static java.util.Collections.singletonList;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@EmbeddedDatabaseTest(
	type = EmbeddedDatabaseTest.Type.H2,
	resolveConnection = true
)
class JdbcForeignKeyManagerDatabaseOperationTest {

	@BeforeEach
	@AfterEach
	void cleanupDatabase(Connection connection) throws SQLException {
		executeUpdate(connection, "DELETE FROM users_movies");
		executeUpdate(connection, "DELETE FROM users");
		executeUpdate(connection, "DELETE FROM movies");
	}

	@Test
	void it_should_return_operation_without_foreign_key_managers() {
		DatabaseOperation operation = DatabaseOperation.CLEAN_INSERT;
		assertThat(JdbcForeignKeyManagerDatabaseOperation.merge(operation, null)).isSameAs(operation);
	}

	@Test
	void it_should_run_operation_with_foreign_keys_disabled(Connection connection) throws Exception {
		List<JdbcForeignKeyManager> fkManagers = singletonList(new H2ForeignKeyManager());
		DatabaseOperation operation = JdbcForeignKeyManagerDatabaseOperation.merge(insertChildBeforeParents(), fkManagers);

		// The child row is inserted before its parents: it fails unless foreign keys are disabled.
		executeOperation(connection, operation);
		assertThat(countRows(connection, "users_movies")).isEqualTo(1);

		// Foreign keys must be enabled again.
		assertThatThrownBy(() -> executeUpdate(connection, "INSERT INTO users_movies (user_id, movie_id) VALUES (2, 2)"))
			.isInstanceOf(SQLException.class);
	}

	@Test
	void it_should_re_enable_foreign_keys_if_operation_fails(Connection connection) throws Exception {
		List<JdbcForeignKeyManager> fkManagers = singletonList(new H2ForeignKeyManager());
		DatabaseOperation failingOperation = JdbcForeignKeyManagerDatabaseOperation.merge(
			new SqlOperation("INSERT INTO unknown_table (id) VALUES (1)"),
			fkManagers
		);

		assertThatThrownBy(() -> executeOperation(connection, failingOperation))
			.isInstanceOf(SQLException.class)
			.hasMessageContaining("UNKNOWN_TABLE");

		// Foreign keys must be enabled again.
		assertThatThrownBy(() -> executeUpdate(connection, "INSERT INTO users_movies (user_id, movie_id) VALUES (1, 1)"))
			.isInstanceOf(SQLException.class);

		// The same foreign key managers can be used again for the next test.
		DatabaseOperation operation = JdbcForeignKeyManagerDatabaseOperation.merge(insertChildBeforeParents(), fkManagers);
		executeOperation(connection, operation);
		assertThat(countRows(connection, "users_movies")).isEqualTo(1);
	}

	private static DatabaseOperation insertChildBeforeParents() {
		return new SqlOperation(
			"INSERT INTO users_movies (user_id, movie_id) VALUES (1, 1)",
			"INSERT INTO users (id, name) VALUES (1, 'John Doe')",
			"INSERT INTO movies (id, title) VALUES (1, 'Star Wars')"
		);
	}

	private static int countRows(Connection connection, String table) throws SQLException {
		try (Statement statement = connection.createStatement(); ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
			rs.next();
			return rs.getInt(1);
		}
	}

	private static void executeOperation(Connection connection, DatabaseOperation operation) throws Exception {
		IDatabaseConnection dbConnection = new DatabaseConnection(connection);
		IDataSet dataSet = new DefaultDataSet();
		operation.execute(dbConnection, dataSet);
	}

	private static void executeUpdate(Connection connection, String query) throws SQLException {
		try (Statement statement = connection.createStatement()) {
			statement.executeUpdate(query);
		}
	}

	/// A database operation executing SQL queries.
	private static final class SqlOperation extends DatabaseOperation {

		private final String[] queries;

		private SqlOperation(String... queries) {
			this.queries = queries;
		}

		@Override
		public void execute(IDatabaseConnection connection, IDataSet dataSet) throws SQLException {
			for (String query : queries) {
				executeUpdate(connection.getConnection(), query);
			}
		}
	}
}
