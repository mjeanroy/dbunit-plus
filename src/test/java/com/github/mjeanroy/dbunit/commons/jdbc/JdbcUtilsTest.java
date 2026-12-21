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

package com.github.mjeanroy.dbunit.commons.jdbc;

import com.github.mjeanroy.dbunit.exception.JdbcException;
import com.github.mjeanroy.dbunit.tests.jupiter.EmbeddedDatabaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static com.github.mjeanroy.dbunit.tests.jupiter.EmbeddedDatabaseTest.Lifecycle.BEFORE_EACH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@EmbeddedDatabaseTest(
	db = "jdbc-utils-test",
	initScript = false,
	lifecycle = BEFORE_EACH,
	resolveConnection = true
)
class JdbcUtilsTest {

	private Connection connection;

	@BeforeEach
	void setUp(Connection connection) {
		this.connection = connection;
	}

	@Test
	void it_should_quote_identifier() {
		assertThat(JdbcUtils.quoteIdentifier("order", '"')).isEqualTo("\"order\"");
		assertThat(JdbcUtils.quoteIdentifier("Order_Line", '`')).isEqualTo("`Order_Line`");
		assertThat(JdbcUtils.quoteIdentifier("my\"table", '"')).isEqualTo("\"my\"\"table\"");
		assertThat(JdbcUtils.quoteIdentifier("my`table", '`')).isEqualTo("`my``table`");
	}

	@Test
	void it_should_execute_single_ddl_statement() throws SQLException {
		JdbcUtils.executeQueries(connection, Collections.singletonList("CREATE TABLE foo (id INT)"));
		assertThat(count("foo")).isZero();
	}

	@Test
	void it_should_execute_single_dml_statement() throws SQLException {
		JdbcUtils.executeQueries(connection, Collections.singletonList("CREATE TABLE foo (id INT)"));
		JdbcUtils.executeQueries(connection, Collections.singletonList("INSERT INTO foo VALUES (1)"));
		assertThat(count("foo")).isEqualTo(1);
	}

	@Test
	void it_should_execute_several_statements() throws SQLException {
		JdbcUtils.executeQueries(connection, Arrays.asList(
			"CREATE TABLE foo (id INT)",
			"INSERT INTO foo VALUES (1)",
			"INSERT INTO foo VALUES (2)"
		));

		assertThat(count("foo")).isEqualTo(2);
	}

	@Test
	void it_should_do_nothing_without_statements() {
		JdbcUtils.executeQueries(connection, Collections.emptyList());
	}

	@Test
	void it_should_fail_with_invalid_single_statement() {
		assertThatThrownBy(() -> JdbcUtils.executeQueries(connection, Collections.singletonList("INSERT INTO unknown VALUES (1)")))
			.isInstanceOf(JdbcException.class)
			.hasMessage("Cannot execute query: INSERT INTO unknown VALUES (1)");
	}

	@Test
	void it_should_close_statement_once_rows_are_mapped() throws SQLException {
		JdbcUtils.executeQueries(connection, Arrays.asList(
			"CREATE TABLE foo (id INT)",
			"INSERT INTO foo VALUES (1)",
			"INSERT INTO foo VALUES (2)"
		));

		List<Statement> statements = new ArrayList<>();
		List<Integer> ids = JdbcUtils.executeQuery(connection, "SELECT id FROM foo ORDER BY id", rs -> {
			statements.add(rs.getStatement());
			return rs.getInt("id");
		});

		assertThat(ids).containsExactly(1, 2);
		assertThat(statements).isNotEmpty().allSatisfy(statement -> assertThat(statement.isClosed()).isTrue());
	}

	@Test
	void it_should_execute_query_with_parameters() throws SQLException {
		JdbcUtils.executeQueries(connection, Arrays.asList(
			"CREATE TABLE foo (id INT, name VARCHAR(10))",
			"INSERT INTO foo VALUES (1, 'a')",
			"INSERT INTO foo VALUES (2, 'b')",
			"INSERT INTO foo VALUES (3, 'c')"
		));

		List<Integer> ids = JdbcUtils.executeQuery(
			connection,
			"SELECT id FROM foo WHERE name IN (?, ?) ORDER BY id",
			Arrays.asList("a", "c"),
			rs -> rs.getInt("id")
		);

		assertThat(ids).containsExactly(1, 3);
	}

	@Test
	void it_should_fail_with_invalid_query() {
		assertThatThrownBy(() -> JdbcUtils.executeQuery(connection, "SELECT * FROM unknown", rs -> rs.getInt(1)))
			.isInstanceOf(JdbcException.class)
			.hasMessage("Cannot execute query: SELECT * FROM unknown");
	}

	private int count(String table) throws SQLException {
		try (Statement statement = connection.createStatement(); ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
			rs.next();
			return rs.getInt(1);
		}
	}
}
