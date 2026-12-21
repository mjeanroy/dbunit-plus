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

import com.github.mjeanroy.dbunit.commons.lang.ToStringBuilder;
import com.github.mjeanroy.dbunit.commons.jdbc.ResultSetMapFunction;

import java.sql.Connection;
import java.sql.ResultSet;
import java.util.List;
import java.util.Objects;

import static com.github.mjeanroy.dbunit.commons.lang.PreConditions.notEmpty;
import static com.github.mjeanroy.dbunit.commons.jdbc.JdbcUtils.executeQuery;
import static com.github.mjeanroy.dbunit.commons.jdbc.JdbcUtils.quoteIdentifier;
import static java.util.Collections.singletonList;

/// Implementation of [JdbcForeignKeyManager] for databases implementing the standard `INFORMATION_SCHEMA` system
/// used to introspect database.
///
/// Foreign keys are dropped when disabled, and re-created (with the same columns, references, update/delete rules
/// and deferrability) when enabled.
///
/// Note that the introspection query uses the `GROUP_CONCAT` aggregate function, which is not part of the SQL
/// standard (it is supported by H2 and HSQLDB, for example).
public final class InformationSchemaForeignKeyManager extends AbstractJdbcDropCreateForeignKeyManager<InformationSchemaForeignKeyManager.ForeignKeyConstraint> {

	/// Name of the column containing the constraint schema.
	private static final String C_CONSTRAINT_SCHEMA = "CONSTRAINT_SCHEMA";
	/// Name of the column containing the constraint name.
	private static final String C_CONSTRAINT_NAME = "CONSTRAINT_NAME";
	/// Name of the column containing the table schema.
	private static final String C_TABLE_SCHEMA = "TABLE_SCHEMA";
	/// Name of the column containing the table name.
	private static final String C_TABLE_NAME = "TABLE_NAME";
	/// Name of the column containing the (comma-separated) table columns.
	private static final String C_TABLE_COLUMNS = "TABLE_COLUMNS";
	/// Name of the column containing the referenced table schema.
	private static final String C_REFERENCED_TABLE_SCHEMA = "REFERENCED_TABLE_SCHEMA";
	/// Name of the column containing the referenced table name.
	private static final String C_REFERENCED_TABLE_NAME = "REFERENCED_TABLE_NAME";
	/// Name of the column containing the (comma-separated) referenced table columns.
	private static final String C_REFERENCED_TABLE_COLUMNS = "REFERENCED_COLUMNS";
	/// Name of the column containing the update rule.
	private static final String C_UPDATE_RULE = "UPDATE_RULE";
	/// Name of the column containing the delete rule.
	private static final String C_DELETE_RULE = "DELETE_RULE";
	/// Name of the column containing the deferrable clause.
	private static final String C_DEFERRABLE = "DEFERRABLE";

	/// Function used to map introspection query results.
	private static final ForeignKeyConstraintsMapFunction mapFunction = new ForeignKeyConstraintsMapFunction();

	/// Create FK Manager.
	public InformationSchemaForeignKeyManager() {
	}

	@Override
	List<ForeignKeyConstraint> introspectForeignKeys(Connection connection) {
		String query = String.format(
			"SELECT" +
				" KCU1.CONSTRAINT_SCHEMA AS %s," +
				" KCU1.CONSTRAINT_NAME AS %s," +
				" KCU1.TABLE_SCHEMA AS %s," +
				" KCU1.TABLE_NAME AS %s," +
				// Column names are quoted here, as the list cannot be safely split once concatenated.
				" GROUP_CONCAT('\"' || REPLACE(KCU1.COLUMN_NAME, '\"', '\"\"') || '\"' ORDER BY KCU1.ORDINAL_POSITION SEPARATOR ', ') AS %s," +
				" KCU2.TABLE_SCHEMA AS %s," +
				" KCU2.TABLE_NAME AS %s," +
				" GROUP_CONCAT('\"' || REPLACE(KCU2.COLUMN_NAME, '\"', '\"\"') || '\"' ORDER BY KCU2.ORDINAL_POSITION SEPARATOR ', ') AS %s," +
				" RC.UPDATE_RULE AS %s," +
				" RC.DELETE_RULE AS %s," +
				" CASE" +
				"  WHEN TC.IS_DEFERRABLE = 'NO' THEN 'NOT DEFERRABLE'" +
				"  ELSE 'DEFERRABLE'" +
				" END AS %s " +
				"FROM INFORMATION_SCHEMA.REFERENTIAL_CONSTRAINTS AS RC " +
				"INNER JOIN INFORMATION_SCHEMA.TABLE_CONSTRAINTS TC" +
				" ON TC.CONSTRAINT_CATALOG = RC.CONSTRAINT_CATALOG" +
				" AND TC.CONSTRAINT_SCHEMA = RC.CONSTRAINT_SCHEMA" +
				" AND TC.CONSTRAINT_NAME = RC.CONSTRAINT_NAME " +
				"INNER JOIN INFORMATION_SCHEMA.KEY_COLUMN_USAGE AS KCU1" +
				" ON KCU1.CONSTRAINT_CATALOG = RC.CONSTRAINT_CATALOG" +
				" AND KCU1.CONSTRAINT_SCHEMA = RC.CONSTRAINT_SCHEMA" +
				" AND KCU1.CONSTRAINT_NAME = RC.CONSTRAINT_NAME " +
				"INNER JOIN INFORMATION_SCHEMA.KEY_COLUMN_USAGE AS KCU2" +
				" ON KCU2.CONSTRAINT_CATALOG = RC.UNIQUE_CONSTRAINT_CATALOG" +
				" AND KCU2.CONSTRAINT_SCHEMA = RC.UNIQUE_CONSTRAINT_SCHEMA" +
				"  AND KCU2.CONSTRAINT_NAME = RC.UNIQUE_CONSTRAINT_NAME" +
				" AND KCU2.ORDINAL_POSITION = KCU1.ORDINAL_POSITION " +
				"GROUP BY " +
				" KCU1.CONSTRAINT_SCHEMA," +
				" KCU1.CONSTRAINT_NAME," +
				" KCU1.TABLE_SCHEMA," +
				" KCU1.TABLE_NAME," +
				" KCU2.CONSTRAINT_SCHEMA," +
				" KCU2.CONSTRAINT_NAME," +
				" KCU2.TABLE_SCHEMA," +
				" KCU2.TABLE_NAME," +
				" RC.UPDATE_RULE," +
				" RC.DELETE_RULE," +
				" TC.IS_DEFERRABLE;",

			C_CONSTRAINT_SCHEMA,
			C_CONSTRAINT_NAME,
			C_TABLE_SCHEMA,
			C_TABLE_NAME,
			C_TABLE_COLUMNS,
			C_REFERENCED_TABLE_SCHEMA,
			C_REFERENCED_TABLE_NAME,
			C_REFERENCED_TABLE_COLUMNS,
			C_UPDATE_RULE,
			C_DELETE_RULE,
			C_DEFERRABLE
		);

		return executeQuery(
			connection,
			query,
			mapFunction
		);
	}

	@Override
	List<String> generateDropForeignKeyQueries(ForeignKeyConstraint fk) {
		return singletonList(
			String.format(
				"ALTER TABLE %s.%s DROP CONSTRAINT %s;",
				quote(fk.tableSchema),
				quote(fk.tableName),
				quote(fk.constraintName)
			)
		);
	}

	@Override
	List<String> generateAddForeignKeyQueries(ForeignKeyConstraint fk) {
		return singletonList(
			String.format(
				"ALTER TABLE %s.%s " +
					"ADD CONSTRAINT %s " +
					"FOREIGN KEY (%s) " +
					"REFERENCES %s.%s (%s) " +
					"ON UPDATE %s " +
					"ON DELETE %s " +
					"%s;",
				quote(fk.tableSchema),
				quote(fk.tableName),
				quote(fk.constraintName),
				fk.columnName,
				quote(fk.referencedTableSchema),
				quote(fk.referencedTableName),
				fk.referencedColumnName,
				fk.updateRule,
				fk.deleteRule,
				fk.deferrable
			)
		);
	}

	/// Quote given identifier with double quotes (standard SQL).
	///
	/// @param identifier The identifier.
	/// @return The quoted identifier.
	private static String quote(String identifier) {
		return quoteIdentifier(identifier, '"');
	}

	/// Introspected foreign key constraint.
	static final class ForeignKeyConstraint {
		/// The constraint schema.
		private final String constraintSchema;
		/// The constraint name.
		private final String constraintName;
		/// The table schema.
		private final String tableSchema;
		/// The table name.
		private final String tableName;
		/// The (comma-separated) table columns.
		private final String columnName;
		/// The referenced table schema.
		private final String referencedTableSchema;
		/// The referenced table name.
		private final String referencedTableName;
		/// The (comma-separated) referenced table columns.
		private final String referencedColumnName;
		/// The update rule (e.g. `CASCADE`).
		private final String updateRule;
		/// The delete rule (e.g. `CASCADE`).
		private final String deleteRule;
		/// The deferrable clause (`DEFERRABLE` or `NOT DEFERRABLE`).
		private final String deferrable;

		/// Create foreign key constraint.
		///
		/// @param constraintSchema The constraint schema.
		/// @param constraintName The constraint name.
		/// @param tableSchema The table schema.
		/// @param tableName The table name.
		/// @param columnName The (comma-separated) table columns.
		/// @param referencedTableSchema The referenced table schema.
		/// @param referencedTableName The referenced table name.
		/// @param referencedColumnName The (comma-separated) referenced table columns.
		/// @param updateRule The update rule (e.g. `CASCADE`).
		/// @param deleteRule The delete rule (e.g. `CASCADE`).
		/// @param deferrable The deferrable clause (`DEFERRABLE` or `NOT DEFERRABLE`).
		/// @throws NullPointerException If one parameter is `null`.
		/// @throws IllegalArgumentException If one parameter is empty.
		private ForeignKeyConstraint(
			String constraintSchema,
			String constraintName,
			String tableSchema,
			String tableName,
			String columnName,
			String referencedTableSchema,
			String referencedTableName,
			String referencedColumnName,
			String updateRule,
			String deleteRule,
			String deferrable
		) {
			this.constraintSchema = notEmpty(constraintSchema, "constraintSchema must be defined");
			this.constraintName = notEmpty(constraintName, "constraintName must be defined");
			this.tableSchema = notEmpty(tableSchema, "tableSchema must be defined");
			this.tableName = notEmpty(tableName, "tableName must be defined");
			this.columnName = notEmpty(columnName, "columnName must be defined");
			this.referencedTableSchema = notEmpty(referencedTableSchema, "referencedTableSchema must be defined");
			this.referencedTableName = notEmpty(referencedTableName, "referencedTableName must be defined");
			this.referencedColumnName = notEmpty(referencedColumnName, "referencedColumnName must be defined");
			this.updateRule = notEmpty(updateRule, "updateRule must be defined");
			this.deleteRule = notEmpty(deleteRule, "deleteRule must be defined");
			this.deferrable = notEmpty(deferrable, "deferrable must be defined");
		}

		@Override
		public boolean equals(Object o) {
			if (o == this) {
				return true;
			}

			if (o instanceof ForeignKeyConstraint) {
				ForeignKeyConstraint fk = (ForeignKeyConstraint) o;
				return Objects.equals(constraintSchema, fk.constraintSchema)
					&& Objects.equals(constraintName, fk.constraintName)
					&& Objects.equals(tableSchema, fk.tableSchema)
					&& Objects.equals(tableName, fk.tableName)
					&& Objects.equals(columnName, fk.columnName)
					&& Objects.equals(referencedTableSchema, fk.referencedTableSchema)
					&& Objects.equals(referencedTableName, fk.referencedTableName)
					&& Objects.equals(referencedColumnName, fk.referencedColumnName)
					&& Objects.equals(updateRule, fk.updateRule)
					&& Objects.equals(deleteRule, fk.deleteRule)
					&& Objects.equals(deferrable, fk.deferrable);
			}

			return false;
		}

		@Override
		public int hashCode() {
			return Objects.hash(
				constraintSchema,
				constraintName,
				tableSchema,
				tableName,
				columnName,
				referencedTableSchema,
				referencedTableName,
				referencedColumnName,
				updateRule,
				deleteRule,
				deferrable
			);
		}

		@Override
		public String toString() {
			return ToStringBuilder.create(this)
				.append("constraintSchema", constraintSchema)
				.append("constraintName", constraintName)
				.append("tableSchema", tableSchema)
				.append("tableName", tableName)
				.append("columnName", columnName)
				.append("referencedTableSchema", referencedTableSchema)
				.append("referencedTableName", referencedTableName)
				.append("referencedColumnName", referencedColumnName)
				.append("updateRule", updateRule)
				.append("deleteRule", deleteRule)
				.append("deferrable", deferrable)
				.build();
		}
	}

	/// Function mapping introspection query results to [ForeignKeyConstraint].
	private static final class ForeignKeyConstraintsMapFunction implements ResultSetMapFunction<ForeignKeyConstraint> {

		/// Create function.
		private ForeignKeyConstraintsMapFunction() {
		}

		@Override
		public ForeignKeyConstraint apply(ResultSet resultSet) throws Exception {
			return new ForeignKeyConstraint(
				resultSet.getString(C_CONSTRAINT_SCHEMA),
				resultSet.getString(C_CONSTRAINT_NAME),
				resultSet.getString(C_TABLE_SCHEMA),
				resultSet.getString(C_TABLE_NAME),
				resultSet.getString(C_TABLE_COLUMNS),
				resultSet.getString(C_REFERENCED_TABLE_SCHEMA),
				resultSet.getString(C_REFERENCED_TABLE_NAME),
				resultSet.getString(C_REFERENCED_TABLE_COLUMNS),
				resultSet.getString(C_UPDATE_RULE),
				resultSet.getString(C_DELETE_RULE),
				resultSet.getString(C_DEFERRABLE)
			);
		}
	}
}
