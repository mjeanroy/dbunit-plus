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

import java.sql.Connection;
import java.sql.SQLException;

/// Instance of [JdbcForeignKeyManager] that will auto-detect the underlying implementation
/// to use based on the JDBC connection URL (MySQL, MariaDB, PostgreSQL, MS SQL Server, Oracle, H2 and HSQLDB
/// are currently supported).
///
/// The implementation is detected each time foreign keys are disabled, and the same implementation is used
/// to re-enable them.
///
/// @see PostgresForeignKeyManager
/// @see MySQLForeignKeyManager
/// @see MariaDBForeignKeyManager
/// @see MsSQLForeignKeyManager
/// @see OracleForeignKeyManager
/// @see H2ForeignKeyManager
/// @see HsqldbForeignKeyManager
public final class AutoDetectForeignKeyManager implements JdbcForeignKeyManager {

	/// The detected driver, `null` if foreign keys are not currently disabled.
	private JdbcDriver driver;

	/// The detected foreign key manager, `null` if foreign keys are not currently disabled.
	private JdbcForeignKeyManager fkManager;

	/// Create foreign key manager.
	public AutoDetectForeignKeyManager() {
		super();
	}

	/// {@inheritDoc}
	///
	/// @throws IllegalStateException If foreign keys are already disabled.
	/// @throws UnsupportedOperationException If the database cannot be detected from the connection URL.
	@Override
	public synchronized void disable(Connection connection) throws SQLException {
		checkInitialState();
		autoDetectJdbcDriver(connection);
		disableForeignKeys(connection);
	}

	/// {@inheritDoc}
	///
	/// @throws IllegalStateException If foreign keys have not been disabled before, or if the database has changed.
	@Override
	public synchronized void enable(Connection connection) throws SQLException {
		checkState();
		checkJdbcDriver(connection);
		enableForeignKeys(connection);
		restoreInitialState();
	}

	/// Disable foreign keys using the detected foreign key manager.
	///
	/// @param connection SQL Connection.
	/// @throws SQLException If an error occurred while disabling foreign keys.
	private void disableForeignKeys(Connection connection) throws SQLException {
		fkManager.disable(connection);
	}

	/// Enable foreign keys using the detected foreign key manager.
	///
	/// @param connection SQL Connection.
	/// @throws SQLException If an error occurred while enabling foreign keys.
	private void enableForeignKeys(Connection connection) throws SQLException {
		fkManager.enable(connection);
	}

	/// Ensure that foreign keys are not already disabled.
	///
	/// @throws IllegalStateException If foreign keys are already disabled.
	private void checkInitialState() {
		if (driver != null || fkManager != null) {
			throw new IllegalStateException(
				"Cannot disable foreign keys, please re-enable them before"
			);
		}
	}

	/// Detect JDBC driver (and the associated foreign key manager) using the connection URL.
	///
	/// @param connection SQL Connection.
	/// @throws SQLException If database metadata cannot be read.
	/// @throws UnsupportedOperationException If the database cannot be detected.
	private void autoDetectJdbcDriver(Connection connection) throws SQLException {
		String jdbcUrl = connection.getMetaData().getURL();
		driver = JdbcDriver.findOne(jdbcUrl);

		if (driver == null) {
			throw new UnsupportedOperationException(
				"Cannot load " + getClass().getSimpleName() + ", " +
					"jdbc driver cannot be detected from " +
					"this connection URL: " + jdbcUrl
			);
		}

		fkManager = driver.fkManager();
	}

	/// Ensure that the JDBC driver has not changed since foreign keys have been disabled.
	///
	/// @param connection SQL Connection.
	/// @throws SQLException If database metadata cannot be read.
	/// @throws IllegalStateException If the JDBC driver has changed.
	private void checkJdbcDriver(Connection connection) throws SQLException {
		String jdbcUrl = connection.getMetaData().getURL();
		JdbcDriver currentDriver = JdbcDriver.findOne(jdbcUrl);

		if (currentDriver != driver) {
			throw new IllegalStateException(
				"Cannot load " + getClass().getSimpleName() + ", " +
					"jdbc driver has changed during the process " +
					"(previous: " + driver + ", now: " + currentDriver + ")"
			);
		}
	}

	/// Ensure that foreign keys have been disabled.
	///
	/// @throws IllegalStateException If foreign keys have not been disabled.
	private void checkState() {
		if (driver == null || fkManager == null) {
			throw new IllegalStateException(
				"Cannot enable foreign keys, please disable them before"
			);
		}
	}

	/// Restore initial state (i.e. foreign keys are not disabled).
	private void restoreInitialState() {
		this.driver = null;
		this.fkManager = null;
	}
}
