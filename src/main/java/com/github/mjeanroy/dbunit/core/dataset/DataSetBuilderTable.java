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

package com.github.mjeanroy.dbunit.core.dataset;

import com.github.mjeanroy.dbunit.commons.lang.ToStringBuilder;
import org.dbunit.dataset.Column;
import org.dbunit.dataset.DefaultTable;
import org.dbunit.dataset.ITable;
import org.dbunit.dataset.datatype.DataType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import static com.github.mjeanroy.dbunit.commons.lang.PreConditions.notEmpty;
import static com.github.mjeanroy.dbunit.commons.lang.PreConditions.notNull;
import static com.github.mjeanroy.dbunit.commons.lang.Strings.trimToNull;
import static java.util.Collections.unmodifiableList;

/// Immutable representation of a database table consisting of a name and an
/// ordered list of rows.
public final class DataSetBuilderTable {

	/// Create builder.
	///
	/// @param tableName Table name.
	/// @return The builder.
	static Builder builder(String tableName) {
		return new Builder(tableName);
	}

	/// Table name.
	private final String tableName;

	/// Table rows.
	private final List<DataSetBuilderRow> rows;

	/// Create table.
	///
	/// @param tableName Table name (trimmed).
	/// @param rows Table rows.
	/// @throws NullPointerException If `tableName` is `null` or blank, or if `rows` is `null`.
	DataSetBuilderTable(String tableName, Collection<DataSetBuilderRow> rows) {
		this.tableName = notNull(trimToNull(tableName), "Table name must not be empty");
		this.rows = unmodifiableList(new ArrayList<>(rows));
	}

	/// Returns the logical table name.
	///
	/// @return Table name (never `null` or empty).
	public String getTableName() {
		return tableName;
	}

	/// Returns the number of rows in this table.
	///
	/// @return Row count.
	public int rowCount() {
		return rows.size();
	}

	/// Returns an unmodifiable list of all rows.
	///
	/// @return List of rows.
	public List<DataSetBuilderRow> getRows() {
		return rows;
	}

	/// Returns the row at the specified index.
	///
	/// @param index Zero-based row index.
	/// @return The matching row.
	/// @throws IndexOutOfBoundsException if index is invalid.
	public DataSetBuilderRow getRow(int index) {
		if (index < 0 || index >= rows.size()) {
			throw new IndexOutOfBoundsException("Index: " + index + ", Size: " + rows.size());
		}

		return rows.get(index);
	}

	/// Finds the first row matching the given predicate.
	///
	/// @param predicate Test to apply to each row.
	/// @return An [java.util.Optional] containing the first matching row, or empty if none match.
	public Optional<DataSetBuilderRow> getRow(Predicate<DataSetBuilderRow> predicate) {
		return rows.stream().filter(predicate).findFirst();
	}

	/// Create DbUnit table: the columns are the union of the columns of all rows (columns
	/// missing in a row are set to `null`).
	///
	/// @return DbUnit table.
	/// @throws Exception If the table cannot be created.
	ITable toITable() throws Exception {
		Set<String> columnNames = new LinkedHashSet<>();
		for (DataSetBuilderRow row : rows) {
			columnNames.addAll(row.getColumnNames());
		}

		Column[] columns = columnNames.stream()
			.map((columnName) -> new Column(columnName, DataType.UNKNOWN))
			.toArray(Column[]::new);

		DefaultTable table = new DefaultTable(tableName, columns);

		for (DataSetBuilderRow row : rows) {
			table.addRow(
				Arrays.stream(columns)
					.map((column) -> row.bindValue(column.getColumnName()))
					.toArray(Object[]::new)
			);
		}

		return table;
	}

	/// Create a new table containing rows of this table, followed by rows of given table.
	///
	/// @param table The table to merge.
	/// @return The new table.
	/// @throws IllegalArgumentException If table names are not the same.
	DataSetBuilderTable merge(DataSetBuilderTable table) {
		if (!Objects.equals(getTableName(), table.getTableName())) {
			throw new IllegalArgumentException("Table name mismatch, got '" + getTableName() + "' and '" + table.getTableName() + "'");
		}

		List<DataSetBuilderRow> mergedRows = new ArrayList<>(rowCount() + table.rowCount());
		mergedRows.addAll(getRows());
		mergedRows.addAll(table.getRows());
		return new DataSetBuilderTable(tableName, mergedRows);
	}

	@Override
	public boolean equals(Object o) {
		if (o == this) {
			return true;
		}

		if (o instanceof DataSetBuilderTable) {
			DataSetBuilderTable that = (DataSetBuilderTable) o;
			return Objects.equals(getTableName(), that.getTableName()) && Objects.equals(getRows(), that.getRows());
		}

		return false;
	}

	@Override
	public int hashCode() {
		return Objects.hash(getTableName(), getRows());
	}

	@Override
	public String toString() {
		return ToStringBuilder.create(this)
			.append("tableName", tableName)
			.append("rows", rows)
			.build();
	}

	/// Mutable builder for [DataSetBuilderTable], used to add rows one by one.
	///
	/// Instances can be created using [DataSetBuilder#table(String)].
	public static final class Builder {

		/// Table name.
		private final String tableName;

		/// Table rows.
		private final List<DataSetBuilderRow> rows;

		/// Create builder.
		///
		/// @param tableName Table name.
		/// @throws NullPointerException If `tableName` is `null`.
		/// @throws IllegalArgumentException If `tableName` is empty.
		private Builder(String tableName) {
			this.tableName = notEmpty(tableName, "Table name must not be empty");
			this.rows = new ArrayList<>();
		}

		/// Add row.
		///
		/// @param row Row to add.
		/// @return The builder.
		public Builder row(DataSetBuilderRow row) {
			this.rows.add(row);
			return this;
		}

		/// Add row from given column values.
		///
		/// @param value First column value.
		/// @param others Optional additional values.
		/// @return The builder.
		/// @see DataSetBuilder#row(DataSetBuilderRowValue, DataSetBuilderRowValue...)
		public Builder row(DataSetBuilderRowValue value, DataSetBuilderRowValue... others) {
			return row(DataSetBuilder.row(value, others));
		}

		/// Add row from a map of column names to values.
		///
		/// @param values Column values.
		/// @return The builder.
		/// @see DataSetBuilder#row(Map)
		public Builder row(Map<String, Object> values) {
			return row(DataSetBuilder.row(values));
		}

		/// Add row by introspecting the fields of given object.
		///
		/// @param value Object to introspect.
		/// @return The builder.
		/// @see DataSetBuilder#rowFromObject(Object)
		public Builder row(Object value) {
			return row(DataSetBuilder.rowFromObject(value));
		}

		/// Build the table.
		///
		/// @return The table.
		public DataSetBuilderTable build() {
			return new DataSetBuilderTable(tableName, rows);
		}
	}
}
