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

package com.github.mjeanroy.dbunit.core.jdbc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.JdbcDatabaseContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/// Tests for MySQL-like databases (MySQL, MariaDB): in these databases, a schema is a database, so
/// a user may see foreign keys of other databases on the same server: these must never be changed.
abstract class AbstractMySQLForeignKeyManagerTest extends AbstractForeignKeyManagerTest {

	private static final String OTHER_DATABASE = "other_app";
	private static final String READER = "reader";

	private JdbcDatabaseContainer<?> container;

	@BeforeEach
	void createOtherDatabase(JdbcDatabaseContainer<?> container) throws SQLException {
		this.container = container;
		rootExecute(
			"DROP DATABASE IF EXISTS " + OTHER_DATABASE,
			"CREATE DATABASE " + OTHER_DATABASE,
			"CREATE TABLE " + OTHER_DATABASE + ".parent (id INT PRIMARY KEY) ENGINE=InnoDB",
			"CREATE TABLE " + OTHER_DATABASE + ".child (id INT PRIMARY KEY, parent_id INT, CONSTRAINT fk_other_child FOREIGN KEY (parent_id) REFERENCES " + OTHER_DATABASE + ".parent (id)) ENGINE=InnoDB"
		);
	}

	@Override
	String quote(String identifier) {
		return "`" + identifier + "`";
	}

	@AfterEach
	void dropOtherDatabase() throws SQLException {
		rootExecute(
			"DROP USER IF EXISTS '" + READER + "'@'%'",
			"DROP DATABASE IF EXISTS " + OTHER_DATABASE
		);
	}

	@Test
	void it_should_not_change_foreign_keys_of_other_databases() throws Exception {
		JdbcForeignKeyManager manager = foreignKeyManager();

		// Root user can see (and change) all databases.
		try (Connection root = rootConnection()) {
			manager.disable(root);
			assertThat(countOtherDatabaseForeignKeys()).isEqualTo(1);

			manager.enable(root);
			assertThat(countOtherDatabaseForeignKeys()).isEqualTo(1);
		}
	}

	@Test
	void it_should_disable_foreign_keys_with_read_only_access_to_other_databases() throws Exception {
		rootExecute(
			"CREATE USER '" + READER + "'@'%' IDENTIFIED BY '" + READER + "'",
			"GRANT ALL ON " + container.getDatabaseName() + ".* TO '" + READER + "'@'%'",
			"GRANT SELECT ON " + OTHER_DATABASE + ".* TO '" + READER + "'@'%'"
		);

		JdbcForeignKeyManager manager = foreignKeyManager();

		try (Connection reader = DriverManager.getConnection(container.getJdbcUrl(), READER, READER)) {
			manager.disable(reader);

			execute(reader,
				"INSERT INTO users_movies (user_id, movie_id) VALUES (1, 1)",
				"INSERT INTO users (id, name) VALUES (1, 'John Doe')",
				"INSERT INTO movies (id, title) VALUES (1, 'Star Wars')"
			);

			manager.enable(reader);
		}

		assertThat(countOtherDatabaseForeignKeys()).isEqualTo(1);
	}

	@Test
	void it_should_handle_foreign_keys_of_listed_databases() throws Exception {
		JdbcForeignKeyManager manager = foreignKeyManager(OTHER_DATABASE);

		try (Connection root = rootConnection()) {
			manager.disable(root);
			assertThat(countOtherDatabaseForeignKeys()).isZero();

			// Foreign keys of the other database are disabled: inserting an orphan row must work.
			execute(root, "INSERT INTO " + OTHER_DATABASE + ".child (id, parent_id) VALUES (1, 42)");
			execute(root, "INSERT INTO " + OTHER_DATABASE + ".parent (id) VALUES (42)");

			manager.enable(root);
			assertThat(countOtherDatabaseForeignKeys()).isEqualTo(1);
		}
	}

	@Test
	void it_should_handle_foreign_keys_of_several_listed_databases() throws Exception {
		JdbcForeignKeyManager manager = foreignKeyManager("unknown_db", OTHER_DATABASE);

		try (Connection root = rootConnection()) {
			manager.disable(root);
			assertThat(countOtherDatabaseForeignKeys()).isZero();

			manager.enable(root);
			assertThat(countOtherDatabaseForeignKeys()).isEqualTo(1);
		}
	}

	@Test
	void it_should_fail_with_null_database_name() {
		assertThatThrownBy(() -> foreignKeyManager(null))
			.isInstanceOf(NullPointerException.class)
			.hasMessage("Database name must not be blank");

		assertThatThrownBy(() -> foreignKeyManager("other_db", "another_db", null))
			.isInstanceOf(NullPointerException.class)
			.hasMessage("Database name must not be blank");

		assertThatThrownBy(() -> foreignKeyManager("other_db", (String[]) null))
			.isInstanceOf(NullPointerException.class)
			.hasMessage("Other databases must not be null");
	}

	@Test
	void it_should_fail_with_blank_database_name() {
		assertThatThrownBy(() -> foreignKeyManager("  "))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("Database name must not be blank");

		assertThatThrownBy(() -> foreignKeyManager("other_db", ""))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("Database name must not be blank");
	}

	/// Create foreign key manager, handling foreign keys of the current database, and of given other databases.
	///
	/// @param otherDatabase Another database.
	/// @param otherDatabases More databases.
	/// @return The foreign key manager.
	abstract JdbcForeignKeyManager foreignKeyManager(String otherDatabase, String... otherDatabases);

	private int countOtherDatabaseForeignKeys() throws SQLException {
		try (Connection root = rootConnection();
		     Statement statement = root.createStatement();
		     ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM information_schema.REFERENTIAL_CONSTRAINTS WHERE CONSTRAINT_SCHEMA = '" + OTHER_DATABASE + "'")) {
			rs.next();
			return rs.getInt(1);
		}
	}

	private void rootExecute(String... queries) throws SQLException {
		try (Connection root = rootConnection()) {
			execute(root, queries);
		}
	}

	private Connection rootConnection() throws SQLException {
		// Test containers use the same password for the root user.
		return DriverManager.getConnection(container.getJdbcUrl(), "root", container.getPassword());
	}

	private static void execute(Connection connection, String... queries) throws SQLException {
		try (Statement statement = connection.createStatement()) {
			for (String query : queries) {
				statement.execute(query);
			}
		}
	}
}
