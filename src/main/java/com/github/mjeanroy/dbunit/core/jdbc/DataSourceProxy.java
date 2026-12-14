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
import com.github.mjeanroy.dbunit.loggers.Loggers;

import javax.sql.DataSource;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.Objects;
import java.util.logging.Logger;

import static com.github.mjeanroy.dbunit.commons.lang.PreConditions.notNull;

/// Wrapper for [DataSource], that allows to add some logs when a new connection is created.
///
/// Created connections are also wrapped into a [ConnectionProxy].
final class DataSourceProxy implements DataSource {

	/// Class logger.
	private static final com.github.mjeanroy.dbunit.loggers.Logger log = Loggers.getLogger(DataSourceProxy.class);

	/// Return given `dataSource` if it is already a proxy, otherwise
	/// wrap it in a proxy and return the new proxy instance.
	///
	/// @param dataSource Datasource.
	/// @return The proxied datasource.
	/// @throws NullPointerException If `dataSource` is `null`.
	static DataSourceProxy of(DataSource dataSource) {
		if (dataSource instanceof DataSourceProxy) {
			return (DataSourceProxy) dataSource;
		}

		return new DataSourceProxy(dataSource);
	}

	/// The internal datasource.
	private final DataSource dataSource;

	/// Create the delegated datasource.
	///
	/// @param dataSource Internal datasource.
	private DataSourceProxy(DataSource dataSource) {
		this.dataSource = notNull(dataSource, "DataSource must not be null");
	}

	@Override
	public Connection getConnection() throws SQLException {
		log.debug("Getting datasource connection");
		return ConnectionProxy.of(
			dataSource.getConnection()
		);
	}

	@Override
	public Connection getConnection(String username, String password) throws SQLException {
		log.debug("Getting datasource connection with credentials: '{}'", username);
		return ConnectionProxy.of(
			dataSource.getConnection(username, password)
		);
	}

	@Override
	public PrintWriter getLogWriter() throws SQLException {
		return dataSource.getLogWriter();
	}

	@Override
	public void setLogWriter(PrintWriter out) throws SQLException {
		dataSource.setLogWriter(out);
	}

	@Override
	public void setLoginTimeout(int seconds) throws SQLException {
		dataSource.setLoginTimeout(seconds);
	}

	@Override
	public int getLoginTimeout() throws SQLException {
		return dataSource.getLoginTimeout();
	}

	@Override
	public Logger getParentLogger() throws SQLFeatureNotSupportedException {
		return dataSource.getParentLogger();
	}

	@Override
	public <T> T unwrap(Class<T> iface) throws SQLException {
		return dataSource.unwrap(iface);
	}

	@Override
	public boolean isWrapperFor(Class<?> iface) throws SQLException {
		return dataSource.isWrapperFor(iface);
	}

	@Override
	public boolean equals(Object o) {
		if (o == this) {
			return true;
		}

		if (o instanceof DataSourceProxy) {
			DataSourceProxy dds = (DataSourceProxy) o;
			return Objects.equals(dataSource, dds.dataSource);
		}

		return false;
	}

	@Override
	public int hashCode() {
		return Objects.hash(dataSource);
	}

	@Override
	public String toString() {
		return ToStringBuilder.create(getClass())
			.append("dataSource", dataSource)
			.build();
	}
}
