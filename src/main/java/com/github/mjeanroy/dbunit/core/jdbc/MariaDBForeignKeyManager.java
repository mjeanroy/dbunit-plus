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
public final class MariaDBForeignKeyManager implements JdbcForeignKeyManager {

	/// The internal manager: MariaDB is "just" a fork of MySQL, so it's a "MySQL" like engine.
	/// Let's reuse the MySQL implementation.
	private final MySQLForeignKeyManager fkManager;

	/// Create FK Manager.
	public MariaDBForeignKeyManager() {
		fkManager = new MySQLForeignKeyManager();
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
