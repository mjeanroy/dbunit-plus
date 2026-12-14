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

/// Implementation of [JdbcForeignKeyManager] for MariaDB DBMS.
///
/// MariaDB being a fork of MySQL, this implementation delegates to [MySQLForeignKeyManager].
/// As with MySQL, only foreign keys of the current database are changed by default: other databases can be
/// explicitly listed using [#MariaDBForeignKeyManager(String, String...)] (see [MySQLForeignKeyManager] for an example).
public class MariaDBForeignKeyManager implements JdbcForeignKeyManager {

	/// The internal manager: MariaDB is "just" a fork of MySQL, so it's a "MySQL" like engine.
	/// Let's reuse the MySQL implementation.
	private final MySQLForeignKeyManager fkManager;

	/// Create FK Manager, handling foreign keys of the current database only.
	public MariaDBForeignKeyManager() {
		fkManager = new MySQLForeignKeyManager();
	}

	/// Create FK Manager, handling foreign keys of the current database and of given other databases.
	///
	/// Note that the connection user must be allowed to alter tables of all these databases.
	///
	/// @param otherDatabase Name of another database (in addition to the current one) whose foreign keys must
	/// be disabled and re-enabled.
	/// @param otherDatabases Names of more databases (optional) whose foreign keys must be disabled and re-enabled.
	/// @throws NullPointerException If `otherDatabases`, or one of the names, is `null`.
	/// @throws IllegalArgumentException If one of the names is empty or blank.
	/// @see MySQLForeignKeyManager#MySQLForeignKeyManager(String, String...)
	public MariaDBForeignKeyManager(String otherDatabase, String... otherDatabases) {
		fkManager = new MySQLForeignKeyManager(otherDatabase, otherDatabases);
	}

	@Override
	public void disable(Connection connection) {
		fkManager.disable(connection);
	}

	@Override
	public void enable(Connection connection) {
		fkManager.enable(connection);
	}
}
