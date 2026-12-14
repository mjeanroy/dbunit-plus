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

import java.util.Objects;

import static com.github.mjeanroy.dbunit.commons.lang.PreConditions.notBlank;
import static com.github.mjeanroy.dbunit.commons.lang.PreConditions.notNull;
import static com.github.mjeanroy.dbunit.commons.lang.PreConditions.startsWith;
import static com.github.mjeanroy.dbunit.commons.lang.Strings.trimToNull;

/// JDBC Configuration, defined by:
/// - Driver class name (optional: if not defined, the driver is detected using the connection URL).
/// - Connection URL.
/// - User.
/// - Password.
public class JdbcConfiguration {

	/// Create JDBC Configuration object.
	///
	/// @param url JDBC Connection URL.
	/// @param user JDBC Connection User.
	/// @param password JDBC Connection Password.
	/// @return JDBC Connection Configuration.
	/// @throws NullPointerException If `url`, `user` or `password` are `null`.
	/// @throws IllegalArgumentException If `url` or `user` are blank, or if `url` does not start with `jdbc:`.
	public static JdbcConfiguration newJdbcConfiguration(String url, String user, String password) {
		return newJdbcConfiguration(null, url, user, password);
	}

	/// Create JDBC Configuration object.
	///
	/// @param driver JDBC Driver class name, may be `null` or empty (the driver is then detected using the connection URL).
	/// @param url JDBC Connection URL.
	/// @param user JDBC Connection User.
	/// @param password JDBC Connection Password.
	/// @return JDBC Connection Configuration.
	/// @throws NullPointerException If `url`, `user` or `password` are `null`.
	/// @throws IllegalArgumentException If `url` or `user` are blank, or if `url` does not start with `jdbc:`.
	public static JdbcConfiguration newJdbcConfiguration(String driver, String url, String user, String password) {
		return new JdbcConfiguration(driver, url, user, password);
	}

	/// JDBC Driver class name, may be `null`.
	private final String driver;

	/// JDBC Connection URL.
	/// URL should look like `jdbc:[driver]:[connection]`.
	private final String url;

	/// JDBC Connection User.
	private final String user;

	/// JDBC Connection Password.
	private final String password;

	/// Create new configuration.
	///
	/// @param driver JDBC Driver.
	/// @param url JDBC Connection URL.
	/// @param user JDBC Connection User.
	/// @param password JDBC Connection Password.
	/// @throws NullPointerException If `url`, `user` or `password` are `null`.
	/// @throws IllegalArgumentException If `url` or `user` are blank, or if `url` does not start with `jdbc:`.
	private JdbcConfiguration(
		String driver,
		String url,
		String user,
		String password
	) {
		this.driver = trimToNull(driver);
		this.url = startsWith(url, "jdbc:", "Jdbc URL should be defined");
		this.user = notBlank(user, "Jdbc user should be defined");
		this.password = notNull(password, "Jdbc password should be set");
	}

	/// Get [#driver]
	///
	/// @return [#driver]
	public String getDriver() {
		return driver;
	}

	/// Gets [#url].
	///
	/// @return [#url]
	public String getUrl() {
		return url;
	}

	/// Gets [#user].
	///
	/// @return [#user]
	public String getUser() {
		return user;
	}

	/// Gets [#password].
	///
	/// @return [#password]
	public String getPassword() {
		return password;
	}

	@Override
	public boolean equals(Object o) {
		if (o == this) {
			return true;
		}

		if (o instanceof JdbcConfiguration) {
			JdbcConfiguration c = (JdbcConfiguration) o;
			return Objects.equals(driver, c.driver)
				&& Objects.equals(url, c.url)
				&& Objects.equals(user, c.user)
				&& Objects.equals(password, c.password);
		}

		return false;
	}

	@Override
	public int hashCode() {
		return Objects.hash(driver, url, user, password);
	}

	@Override
	public String toString() {
		return ToStringBuilder.create(getClass())
			.append("driver", driver)
			.append("url", url)
			.append("user", user)
			.append("password", password)
			.build();
	}
}
