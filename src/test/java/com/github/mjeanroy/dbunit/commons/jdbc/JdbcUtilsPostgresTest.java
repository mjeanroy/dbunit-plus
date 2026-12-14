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

import com.github.mjeanroy.dbunit.tests.jupiter.TestContainersTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collections;

import static com.github.mjeanroy.dbunit.tests.utils.TestContainersImages.POSTGRES_13;
import static org.assertj.core.api.Assertions.assertThat;

/// The PostgreSQL driver rejects statements that do not return a result set (DDL, DML)
/// when they are executed with `Statement#executeQuery`: run [JdbcUtils] against a real
/// PostgreSQL database to check that any kind of statement is supported.
@TestContainersTest(
	image = POSTGRES_13,
	resolveConnection = true
)
class JdbcUtilsPostgresTest {

	@AfterEach
	void tearDown(Connection connection) throws SQLException {
		try (Statement statement = connection.createStatement()) {
			statement.execute("DROP TABLE IF EXISTS jdbc_utils_test");
		}
	}

	@Test
	void it_should_execute_single_ddl_statement(Connection connection) throws SQLException {
		JdbcUtils.executeQueries(connection, Collections.singletonList("CREATE TABLE jdbc_utils_test (id INT)"));
		assertThat(count(connection)).isZero();
	}

	@Test
	void it_should_execute_single_dml_statement(Connection connection) throws SQLException {
		JdbcUtils.executeQueries(connection, Collections.singletonList("CREATE TABLE jdbc_utils_test (id INT)"));
		JdbcUtils.executeQueries(connection, Collections.singletonList("INSERT INTO jdbc_utils_test VALUES (1)"));
		assertThat(count(connection)).isEqualTo(1);
	}

	private static int count(Connection connection) throws SQLException {
		try (Statement statement = connection.createStatement(); ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM jdbc_utils_test")) {
			rs.next();
			return rs.getInt(1);
		}
	}
}
