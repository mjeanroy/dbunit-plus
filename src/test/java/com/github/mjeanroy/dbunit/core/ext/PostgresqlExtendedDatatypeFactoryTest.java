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

package com.github.mjeanroy.dbunit.core.ext;

import com.github.mjeanroy.dbunit.core.annotations.DbUnitConfig;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitDataSet;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitInit;
import com.github.mjeanroy.dbunit.it.configuration.DbUnitTestContainersTest;
import com.github.mjeanroy.dbunit.tests.jupiter.TestContainersTest;
import org.dbunit.Assertion;
import org.dbunit.database.DatabaseConfig;
import org.dbunit.database.DatabaseConnection;
import org.dbunit.database.IDatabaseConnection;
import org.dbunit.dataset.ITable;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

import static com.github.mjeanroy.dbunit.tests.db.JdbcQueries.countFrom;
import static com.github.mjeanroy.dbunit.tests.utils.TestContainersImages.POSTGRES_15;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@TestContainersTest(image = POSTGRES_15)
@DbUnitTestContainersTest
@DbUnitConfig(datatypeFactory = PostgresqlExtendedDatatypeFactory.class)
@DbUnitInit(sql = "classpath:/extended_datatype_factory_test/postgresql.sql")
@DbUnitDataSet({
	"classpath:/extended_datatype_factory_test/postgresql.xml",
})
class PostgresqlExtendedDatatypeFactoryTest {

	@Test
	void it_should_support_extended_columns(Connection connection) {
		assertThat(countFrom(connection, "postgresql_extended_datatype_factory_test")).isEqualTo(1);
	}

	@Test
	void it_should_report_difference_between_null_and_non_null_extended_values(Connection connection) throws Exception {
		insertRowWithNullValues(connection);

		// The row with null values is compared to the row with values (from the dataset).
		ITable expected = queryExtendedValues(connection, "varchar_value = 'null values'");
		ITable actual = queryExtendedValues(connection, "varchar_value <> 'null values'");

		// A difference must be reported, not a NullPointerException.
		assertThatThrownBy(() -> Assertion.assertEquals(expected, actual))
			.isInstanceOf(AssertionError.class)
			.hasMessageContaining("json_value");
	}

	/// Extended columns that may contain null values.
	private static final String[] EXTENDED_COLUMNS = {
		"json_value",
		"jsonb_value",
		"xml_value",
		"status_value",
	};

	private static void insertRowWithNullValues(Connection connection) throws SQLException {
		try (Statement statement = connection.createStatement()) {
			statement.executeUpdate("INSERT INTO postgresql_extended_datatype_factory_test (varchar_value) VALUES ('null values')");
		}
	}

	private static ITable queryExtendedValues(Connection connection, String where) throws Exception {
		// Do not close this DbUnit connection: it would close the test connection.
		IDatabaseConnection dbConnection = new DatabaseConnection(connection);
		dbConnection.getConfig().setProperty(DatabaseConfig.PROPERTY_DATATYPE_FACTORY, new PostgresqlExtendedDatatypeFactory());

		return dbConnection.createQueryTable(
			"postgresql_extended_datatype_factory_test",
			"SELECT " + String.join(", ", EXTENDED_COLUMNS) + " " +
				"FROM postgresql_extended_datatype_factory_test " +
				"WHERE " + where
		);
	}
}
