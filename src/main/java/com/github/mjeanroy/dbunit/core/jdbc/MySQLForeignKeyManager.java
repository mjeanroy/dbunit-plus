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
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static com.github.mjeanroy.dbunit.commons.lang.PreConditions.notBlank;
import static com.github.mjeanroy.dbunit.commons.lang.PreConditions.notEmpty;
import static com.github.mjeanroy.dbunit.commons.lang.PreConditions.notNull;
import static com.github.mjeanroy.dbunit.commons.jdbc.JdbcUtils.executeQuery;
import static com.github.mjeanroy.dbunit.commons.jdbc.JdbcUtils.quoteIdentifier;
import static java.util.Collections.emptyList;
import static java.util.Collections.nCopies;
import static java.util.Collections.singletonList;
import static java.util.Collections.unmodifiableList;

/// Implementation of [JdbcForeignKeyManager] for MySQL DBMS.
///
/// Foreign keys of the current database (i.e. `DATABASE()`) are dropped when disabled, and re-created
/// (with the same columns, references and update/delete rules) when enabled.
///
/// Note that in MySQL, a schema is a database: by default, foreign keys of other databases on the same server
/// are never changed, even if the connection user can see them. If your datasets also load tables of other
/// databases (i.e. tables with a qualified name such as `other_db.users`), these databases must be explicitly
/// listed, using [#MySQLForeignKeyManager(String, String...)]. For example:
///
/// ```
///   // A foreign key manager handling foreign keys of the current database, and of "other_db".
///   public class AppForeignKeyManager extends MySQLForeignKeyManager {
///     public AppForeignKeyManager() {
///       super("other_db");
///     }
///   }
///
///   @DbUnitConfig(qualifiedTableNames = true, fkManagers = AppForeignKeyManager.class)
///   @DbUnitDataSet("/dataset")
///   class MyDaoTest {
///     // ...
///   }
/// ```
///
/// Note that the connection user must be allowed to alter tables of all these databases.
public class MySQLForeignKeyManager extends AbstractJdbcDropCreateForeignKeyManager<MySQLForeignKeyManager.ForeignKeyConstraint> {

	/// Name of the column containing the constraint schema.
	private static final String C_CONSTRAINT_SCHEMA = "constraint_schema";
	/// Name of the column containing the constraint name.
	private static final String C_CONSTRAINT_NAME = "constraint_name";
	/// Name of the column containing the table schema.
	private static final String C_TABLE_SCHEMA = "table_schema";
	/// Name of the column containing the table name.
	private static final String C_TABLE_NAME = "table_name";
	/// Name of the column containing the referenced table schema.
	private static final String C_REFERENCED_TABLE_SCHEMA = "referenced_table_schema";
	/// Name of the column containing the referenced table name.
	private static final String C_REFERENCED_TABLE_NAME = "referenced_table_name";
	/// Name of the column containing the update rule.
	private static final String C_UPDATE_RULE = "update_rule";
	/// Name of the column containing the delete rule.
	private static final String C_DELETE_RULE = "delete_rule";
	/// Name of the column containing the (comma-separated) table columns.
	private static final String C_TABLE_COLUMNS = "table_columns";
	/// Name of the column containing the (comma-separated) referenced table columns.
	private static final String C_REFERENCED_TABLE_COLUMNS = "referenced_table_columns";

	/// Function used to map introspection query results.
	private static final ForeignKeyConstraintsMapFunction mapFunction = new ForeignKeyConstraintsMapFunction();

	/// Other databases (in addition to the current one) whose foreign keys are handled.
	private final List<String> otherDatabases;

	/// Create FK Manager, handling foreign keys of the current database only.
	public MySQLForeignKeyManager() {
		this.otherDatabases = emptyList();
	}

	/// Create FK Manager, handling foreign keys of the current database and of given other databases.
	///
	/// This is useful when datasets also load tables of other databases (on the same server), using
	/// qualified table names (such as `other_db.users`): see the class documentation for an example.
	///
	/// Note that the connection user must be allowed to alter tables of all these databases.
	///
	/// @param otherDatabase Name of another database (in addition to the current one) whose foreign keys must
	/// be disabled and re-enabled.
	/// @param otherDatabases Names of more databases (optional) whose foreign keys must be disabled and re-enabled.
	/// @throws NullPointerException If `otherDatabases`, or one of the names, is `null`.
	/// @throws IllegalArgumentException If one of the names is empty or blank.
	public MySQLForeignKeyManager(String otherDatabase, String... otherDatabases) {
		notNull(otherDatabases, "Other databases must not be null");

		List<String> databases = new ArrayList<>(otherDatabases.length + 1);
		databases.add(notBlank(otherDatabase, "Database name must not be blank"));
		for (String database : otherDatabases) {
			databases.add(notBlank(database, "Database name must not be blank"));
		}

		this.otherDatabases = unmodifiableList(databases);
	}

	@Override
	List<ForeignKeyConstraint> introspectForeignKeys(Connection connection) {
		String query = String.format(
			"SELECT" +
				" KCU.CONSTRAINT_SCHEMA AS %s," +
				" KCU.CONSTRAINT_NAME AS %s," +
				" KCU.TABLE_SCHEMA AS %s," +
				" KCU.TABLE_NAME AS %s," +
				" KCU.REFERENCED_TABLE_SCHEMA AS %s," +
				" KCU.REFERENCED_TABLE_NAME AS %s," +
				" RC.UPDATE_RULE AS %s," +
				" RC.DELETE_RULE AS %s," +
				// Column names are quoted here, as the list cannot be safely split once concatenated.
				" GROUP_CONCAT(CONCAT('`', REPLACE(KCU.COLUMN_NAME, '`', '``'), '`') ORDER BY KCU.ORDINAL_POSITION SEPARATOR ', ') AS %s," +
				" GROUP_CONCAT(CONCAT('`', REPLACE(KCU.REFERENCED_COLUMN_NAME, '`', '``'), '`') ORDER BY KCU.ORDINAL_POSITION SEPARATOR ', ') AS %s " +
				"FROM information_schema.KEY_COLUMN_USAGE KCU " +
				"INNER JOIN information_schema.REFERENTIAL_CONSTRAINTS RC ON RC.CONSTRAINT_NAME = KCU.CONSTRAINT_NAME AND RC.CONSTRAINT_SCHEMA = KCU.CONSTRAINT_SCHEMA " +
				// In MySQL, a schema is a database: only handle foreign keys of the current database (and of explicitly
				// listed databases), never foreign keys of other databases on the same server (that the user may
				// not be allowed to alter).
				"WHERE KCU.CONSTRAINT_SCHEMA IN (DATABASE()%s) " +
				"GROUP BY" +
				" %s," +
				" %s," +
				" %s," +
				" %s," +
				" %s," +
				" %s," +
				" %s," +
				" %s " +
				"ORDER BY %s",

			// Select
			C_CONSTRAINT_SCHEMA,
			C_CONSTRAINT_NAME,
			C_TABLE_SCHEMA,
			C_TABLE_NAME,
			C_REFERENCED_TABLE_SCHEMA,
			C_REFERENCED_TABLE_NAME,
			C_UPDATE_RULE,
			C_DELETE_RULE,
			C_TABLE_COLUMNS,
			C_REFERENCED_TABLE_COLUMNS,

			// Where: one placeholder for each other database.
			String.join("", nCopies(otherDatabases.size(), ", ?")),

			// Group by
			C_CONSTRAINT_SCHEMA,
			C_CONSTRAINT_NAME,
			C_TABLE_SCHEMA,
			C_TABLE_NAME,
			C_REFERENCED_TABLE_SCHEMA,
			C_REFERENCED_TABLE_NAME,
			C_UPDATE_RULE,
			C_DELETE_RULE,

			// Order by
			C_CONSTRAINT_NAME
		);

		return executeQuery(
			connection,
			query,
			otherDatabases,
			mapFunction
		);
	}

	@Override
	List<String> generateDropForeignKeyQueries(ForeignKeyConstraint fk) {
		return singletonList(
			String.format(
				"ALTER TABLE %s.%s DROP FOREIGN KEY %s;",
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
				"ALTER TABLE %s.%s ADD CONSTRAINT %s FOREIGN KEY (%s) REFERENCES %s.%s (%s) ON UPDATE %s ON DELETE %s;",
				quote(fk.tableSchema),
				quote(fk.tableName),
				quote(fk.constraintName),
				fk.columnName,
				quote(fk.referencedTableSchema),
				quote(fk.referencedTableName),
				fk.referencedColumnName,
				fk.updateRule,
				fk.deleteRule
			)
		);
	}

	/// Quote given identifier with backticks, as expected by MySQL (and MariaDB).
	///
	/// @param identifier The identifier.
	/// @return The quoted identifier.
	private static String quote(String identifier) {
		return quoteIdentifier(identifier, '`');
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
			String deleteRule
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
					&& Objects.equals(deleteRule, fk.deleteRule);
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
				deleteRule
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
				resultSet.getString(C_DELETE_RULE)
			);
		}
	}
}
