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

package com.github.mjeanroy.dbunit.core.configuration;

import org.dbunit.database.DatabaseConfig;
import org.dbunit.database.IDatabaseConnection;

/// An interceptor that can be used to apply some custom DbUnit configuration on a [DatabaseConfig] instance.
/// This can be used, for instance, to enable [DatabaseConfig#FEATURE_QUALIFIED_TABLE_NAMES].
///
/// Interceptors are executed each time a DbUnit connection is created, i.e. before each setup and
/// tear down operation.
///
/// Note that when used with [com.github.mjeanroy.dbunit.core.annotations.DbUnitConfig], the instance will be
/// created using reflection, therefore implementations must define a no-argument constructor (that should
/// be public).
public interface DbUnitConfigInterceptor {

	/// Apply customization on the database configuration instance.
	///
	/// @param config The database configuration instance.
	void applyConfiguration(DatabaseConfig config);

	/// Apply customization on the database configuration instance.
	///
	/// This is the method called by the DbUnit runner: the default implementation simply
	/// delegates to [#applyConfiguration(DatabaseConfig)], it can be overridden if the
	/// database connection is needed to apply the configuration.
	///
	/// @param config The database configuration instance.
	/// @param dbConnection The database connection.
	default void applyConfiguration(DatabaseConfig config, IDatabaseConnection dbConnection) {
		applyConfiguration(config);
	}
}
