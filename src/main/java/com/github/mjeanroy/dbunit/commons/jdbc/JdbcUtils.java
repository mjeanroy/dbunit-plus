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
import com.github.mjeanroy.dbunit.loggers.Logger;
import com.github.mjeanroy.dbunit.loggers.Loggers;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/// Static JDBC utilities, should only be used internally.
public final class JdbcUtils {

	/// Class logger.
	private static final Logger log = Loggers.getLogger(JdbcUtils.class);

	/// Ensure non instantiation.
	private JdbcUtils() {
	}

	/// Quote an SQL identifier (schema, table, column or constraint name), so that it can be used in a query
	/// even if it is a reserved word (such as `order`), if it contains special characters, or if it is case-sensitive.
	///
	/// The quote character is doubled inside the identifier, as required by SQL.
	///
	/// For example:
	/// - `quoteIdentifier("order", '"')` returns `"order"` (standard SQL, H2, HSQLDB, Oracle, PostgreSQL)
	/// - `quoteIdentifier("order", '`')` returns `` `order` `` (MySQL, MariaDB)
	/// - `quoteIdentifier("my\"table", '"')` returns `"my""table"`
	///
	/// @param identifier The identifier.
	/// @param quote The quote character.
	/// @return The quoted identifier.
	public static String quoteIdentifier(String identifier, char quote) {
		String q = String.valueOf(quote);
		return q + identifier.replace(q, q + q) + q;
	}

	/// Load JDBC driver class (so that it can register itself in the `DriverManager`).
	///
	/// @param driverClassName Fully qualified driver class name.
	/// @throws JdbcException If JDBC driver cannot be loaded.
	public static void loadDriver(String driverClassName) {
		log.info("Loading driver: {}", driverClassName);

		try {
			Class.forName(driverClassName);
		}
		catch (ClassNotFoundException ex) {
			throw new JdbcException("Cannot load JDBC Driver: " + driverClassName, ex);
		}
	}

	/// Execute SQL query and return the mapped results.
	///
	/// The [ResultSet] (and its statement) is closed once all rows have been mapped.
	///
	/// @param connection JDBC Connection.
	/// @param query SQL Query.
	/// @param mapFunction The result set mapping function, executed for each returned row.
	/// @param <T> Type of results being returned.
	/// @return Mapped results, in the order they were returned by the database.
	/// @throws JdbcException If the SQL query cannot be executed, or if a row cannot be mapped.
	public static <T> List<T> executeQuery(Connection connection, String query, ResultSetMapFunction<T> mapFunction) {
		log.debug("Executing query: {}", query);

		try (Statement statement = connection.createStatement(); ResultSet resultSet = statement.executeQuery(query)) {
			log.debug("Extracting query results");

			int i = 0;
			List<T> outputs = new ArrayList<>();
			while (resultSet.next()) {
				log.debug("Extracting query result #{}", i++);
				outputs.add(mapFunction.apply(resultSet));
			}

			return outputs;
		}
		catch (Exception ex) {
			log.error("Error while executing query: {}", query);
			throw new JdbcException("Cannot execute query: " + query, ex);
		}
		finally {
			log.debug("Query executed: {}", query);
		}
	}

	/// Execute SQL query with given parameters and return the mapped results.
	///
	/// The query is executed with a [PreparedStatement]: each parameter is bound, in order, to a `?` placeholder
	/// of the query. The [ResultSet] (and its statement) is closed once all rows have been mapped.
	///
	/// @param connection JDBC Connection.
	/// @param query SQL Query, with one `?` placeholder for each parameter.
	/// @param parameters The query parameters.
	/// @param mapFunction The result set mapping function, executed for each returned row.
	/// @param <T> Type of results being returned.
	/// @return Mapped results, in the order they were returned by the database.
	/// @throws JdbcException If the SQL query cannot be executed, or if a row cannot be mapped.
	public static <T> List<T> executeQuery(Connection connection, String query, List<?> parameters, ResultSetMapFunction<T> mapFunction) {
		log.debug("Executing query: {} with parameters: {}", query, parameters);

		try (PreparedStatement statement = connection.prepareStatement(query)) {
			for (int i = 0; i < parameters.size(); i++) {
				statement.setObject(i + 1, parameters.get(i));
			}

			try (ResultSet resultSet = statement.executeQuery()) {
				log.debug("Extracting query results");

				int i = 0;
				List<T> outputs = new ArrayList<>();
				while (resultSet.next()) {
					log.debug("Extracting query result #{}", i++);
					outputs.add(mapFunction.apply(resultSet));
				}

				return outputs;
			}
		}
		catch (Exception ex) {
			log.error("Error while executing query: {} with parameters: {}", query, parameters);
			throw new JdbcException("Cannot execute query: " + query, ex);
		}
	}

	/// Execute SQL queries in a batch statement.
	///
	/// Note that:
	/// - Nothing is executed if `queries` is empty.
	/// - If `queries` contains only one query, it is executed directly (without a batch statement), using
	///   [Statement#execute(String)] so that any kind of statement (DDL, DML or query) is supported.
	///
	/// @param connection JDBC Connection.
	/// @param queries SQL Queries.
	/// @throws JdbcException If the SQL queries cannot be executed.
	public static void executeQueries(Connection connection, Collection<String> queries) {
		if (queries.isEmpty()) {
			return;
		}

		if (queries.size() == 1) {
			execute(connection, queries.iterator().next());
			return;
		}

		log.debug("Executing batched queries: {}", queries);

		try (Statement statement = connection.createStatement()) {
			for (String query : queries) {
				log.debug("Adding batched query: {}", query);
				statement.addBatch(query);
			}

			log.debug("Executing batch with #{} queries", queries.size());
			int[] result = statement.executeBatch();
			log.debug("Batched queries successfully executed, row counts: {}", result);
		}
		catch (SQLException ex) {
			log.error("Error while executing batched queries: {}", queries);
			throw new JdbcException("Cannot execute queries: " + queries, ex);
		}
		finally {
			log.debug("Batched queries executed: {}", queries);
		}
	}

	/// Execute a single SQL statement, whatever its kind (DDL, DML or query), and close it.
	///
	/// @param connection JDBC Connection.
	/// @param query SQL statement.
	/// @throws JdbcException If the SQL statement cannot be executed.
	private static void execute(Connection connection, String query) {
		log.debug("Executing query: {}", query);

		try (Statement statement = connection.createStatement()) {
			statement.execute(query);
			log.debug("Query successfully executed: {}", query);
		}
		catch (SQLException ex) {
			log.error("Error while executing query: {}", query);
			throw new JdbcException("Cannot execute query: " + query, ex);
		}
	}
}
