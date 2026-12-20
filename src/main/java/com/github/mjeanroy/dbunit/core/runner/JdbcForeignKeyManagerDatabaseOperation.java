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

import com.github.mjeanroy.dbunit.commons.lang.ToStringBuilder;
import com.github.mjeanroy.dbunit.core.jdbc.JdbcForeignKeyManager;
import com.github.mjeanroy.dbunit.loggers.Logger;
import com.github.mjeanroy.dbunit.loggers.Loggers;
import org.dbunit.DatabaseUnitException;
import org.dbunit.database.IDatabaseConnection;
import org.dbunit.dataset.IDataSet;
import org.dbunit.operation.DatabaseOperation;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static com.github.mjeanroy.dbunit.commons.lang.PreConditions.notNull;
import static java.util.Collections.unmodifiableList;

/// DbUnit [DatabaseOperation] that runs a database operation with foreign keys disabled, using
/// [JdbcForeignKeyManager] instances.
///
/// Foreign keys are always re-enabled once they have been disabled, even if the database operation fails:
/// otherwise, they would stay disabled for the following tests.
class JdbcForeignKeyManagerDatabaseOperation extends DatabaseOperation {

	/// Class logger.
	private static final Logger log = Loggers.getLogger(JdbcForeignKeyManagerDatabaseOperation.class);

	/// Create a database operation that:
	/// 1. Disables foreign keys, using all given foreign key managers.
	/// 2. Executes given operation.
	/// 3. Re-enables foreign keys, using all given foreign key managers, even if step 2 fails.
	///
	/// @param operation The database operation, may be `null`.
	/// @param fkManagers The foreign key managers, may be `null` or empty.
	/// @return The new operation, or `operation` if there is no foreign key manager.
	static DatabaseOperation merge(DatabaseOperation operation, List<JdbcForeignKeyManager> fkManagers) {
		log.debug("Create database operation with foreign key managers: {}", fkManagers);

		if (fkManagers == null || fkManagers.isEmpty()) {
			log.debug("No foreign key managers detected, using database operation: {}", operation);
			return operation;
		}

		return new JdbcForeignKeyManagerDatabaseOperation(operation, fkManagers);
	}

	/// The database operation to run with foreign keys disabled, may be `null`.
	private final DatabaseOperation operation;

	/// The foreign key managers.
	private final List<JdbcForeignKeyManager> fkManagers;

	/// Create operation.
	///
	/// @param operation The database operation, may be `null`.
	/// @param fkManagers The foreign key managers.
	/// @throws NullPointerException If `fkManagers` is `null`.
	private JdbcForeignKeyManagerDatabaseOperation(DatabaseOperation operation, List<JdbcForeignKeyManager> fkManagers) {
		this.operation = operation;
		this.fkManagers = unmodifiableList(new ArrayList<>(notNull(fkManagers, "Foreign key managers must be defined")));
	}

	@Override
	public void execute(IDatabaseConnection dbConnection, IDataSet dataSet) throws DatabaseUnitException, SQLException {
		final Connection connection = dbConnection.getConnection();

		// Keep track of the managers that disabled foreign keys: these are the ones to re-enable.
		final List<JdbcForeignKeyManager> disabledFkManagers = new ArrayList<>(fkManagers.size());

		try {
			for (JdbcForeignKeyManager fkManager : fkManagers) {
				log.debug("Disabling database FK constraints with: {}", fkManager);
				fkManager.disable(connection);
				disabledFkManagers.add(fkManager);
			}

			if (operation != null) {
				log.debug("Executing database operation: {}", operation);
				operation.execute(dbConnection, dataSet);
			}
		}
		catch (Exception ex) {
			// Re-enable foreign keys, but do not hide the original failure.
			final Exception enableFailure = enable(disabledFkManagers, connection);
			if (enableFailure != null) {
				ex.addSuppressed(enableFailure);
			}

			throw ex;
		}

		final Exception enableFailure = enable(disabledFkManagers, connection);
		if (enableFailure instanceof SQLException) {
			throw (SQLException) enableFailure;
		}

		if (enableFailure != null) {
			throw (RuntimeException) enableFailure;
		}
	}

	/// Re-enable foreign keys with each given manager: each manager is tried, even if a previous one fails.
	///
	/// @param fkManagers The foreign key managers.
	/// @param connection The SQL connection.
	/// @return The first failure (with the next ones added as suppressed exceptions), or `null` if all succeed.
	private static Exception enable(List<JdbcForeignKeyManager> fkManagers, Connection connection) {
		Exception failure = null;

		for (JdbcForeignKeyManager fkManager : fkManagers) {
			try {
				log.debug("Enabling database FK constraints with: {}", fkManager);
				fkManager.enable(connection);
			}
			catch (SQLException | RuntimeException ex) {
				if (failure == null) {
					failure = ex;
				}
				else {
					failure.addSuppressed(ex);
				}
			}
		}

		return failure;
	}

	@Override
	public String toString() {
		return ToStringBuilder.create(getClass())
			.append("operation", operation)
			.append("fkManagers", fkManagers)
			.build();
	}
}
