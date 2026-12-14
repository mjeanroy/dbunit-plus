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

import com.github.mjeanroy.dbunit.core.jdbc.JdbcConnectionFactory;
import com.github.mjeanroy.dbunit.exception.DbUnitException;
import com.github.mjeanroy.dbunit.loggers.Logger;
import com.github.mjeanroy.dbunit.loggers.Loggers;

import java.sql.Connection;
import java.sql.SQLException;

import static com.github.mjeanroy.dbunit.commons.jdbc.JdbcUtils.executeQueries;
import static com.github.mjeanroy.dbunit.commons.lang.PreConditions.notNull;

/// Function to execute SQL scripts against SQL connection.
///
/// Each script is executed using a new connection (all queries of a script being executed in a single
/// batch statement). If an [SQLException] occurs, it will be wrapped into an instance
/// of [DbUnitException] exception.
class SqlScriptExecutor {

	/// Class Logger.
	private static final Logger log = Loggers.getLogger(SqlScriptExecutor.class);

	/// Factory to get new [Connection] before executing SQL scripts.
	private final JdbcConnectionFactory factory;

	/// Create function.
	///
	/// @param factory Connection factory.
	/// @throws NullPointerException If `factory` is `null`.
	SqlScriptExecutor(JdbcConnectionFactory factory) {
		this.factory = notNull(factory, "JDBC Connection Factory must not be null");
	}

	/// Execute given SQL script.
	///
	/// @param script The SQL script.
	/// @throws DbUnitException If an error occurred while closing the connection.
	/// @throws com.github.mjeanroy.dbunit.exception.JdbcException If an error occurred while executing queries.
	void execute(SqlScript script) {
		try (Connection connection = factory.getConnection()) {
			executeQueries(connection, script.getQueries());
		}
		catch (SQLException ex) {
			log.error(ex.getMessage(), ex);
			throw new DbUnitException(ex);
		}
	}
}
