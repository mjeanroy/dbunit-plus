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

import org.dbunit.dataset.ITable;
import org.dbunit.dataset.datatype.DataType;
import org.junit.jupiter.api.Test;

import java.sql.Types;

import static java.util.Arrays.asList;
import static org.assertj.core.api.Assertions.assertThat;

/// Tests of the data types created by [PostgresqlExtendedDatatypeFactory] (these tests do not need a database).
class PostgresqlExtendedDatatypeFactoryDataTypeTest {

	@Test
	void it_should_type_cast_values() throws Exception {
		for (String sqlTypeName : asList("json", "jsonb", "xml")) {
			DataType dataType = new PostgresqlExtendedDatatypeFactory().createDataType(Types.OTHER, sqlTypeName);

			assertThat(dataType.typeCast("{}")).as(sqlTypeName).isEqualTo("{}");
			assertThat(dataType.typeCast(null)).as(sqlTypeName).isNull();
			assertThat(dataType.typeCast(ITable.NO_VALUE)).as(sqlTypeName).isNull();
		}
	}

	@Test
	void it_should_compare_null_values() throws Exception {
		for (String sqlTypeName : asList("json", "jsonb", "xml")) {
			DataType dataType = new PostgresqlExtendedDatatypeFactory().createDataType(Types.OTHER, sqlTypeName);

			assertThat(dataType.compare(null, null)).as(sqlTypeName).isZero();
			assertThat(dataType.compare(null, "{}")).as(sqlTypeName).isNotZero();
			assertThat(dataType.compare("{}", null)).as(sqlTypeName).isNotZero();
			assertThat(dataType.compare("{}", "{}")).as(sqlTypeName).isZero();
		}
	}

	@Test
	void it_should_type_cast_enum_values() throws Exception {
		// PostgreSQL enums are reported as VARCHAR columns, with the name of the enum type.
		DataType dataType = new PostgresqlExtendedDatatypeFactory().createDataType(Types.VARCHAR, "my_enum");

		assertThat(dataType.typeCast("ACTIVE")).isEqualTo("ACTIVE");
		assertThat(dataType.typeCast(null)).isNull();
		assertThat(dataType.compare(null, null)).isZero();
	}
}
