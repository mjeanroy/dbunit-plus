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

import com.github.mjeanroy.dbunit.commons.lang.ToStringBuilder;
import org.dbunit.database.DatabaseConfig;

import java.util.Objects;

/// An abstract and simple implementation of [DbUnitConfigInterceptor], setting a single
/// property on the DbUnit [DatabaseConfig].
///
/// @param <T> Type of the property value.
abstract class AbstractDbUnitPropertyInterceptor<T> implements DbUnitConfigInterceptor {

	/// The property name (see [DatabaseConfig] constants).
	private final String property;

	/// The property value.
	private final T value;

	/// Create interceptor.
	///
	/// @param property The property name.
	/// @param value The property value.
	AbstractDbUnitPropertyInterceptor(String property, T value) {
		this.property = property;
		this.value = value;
	}

	@Override
	public final void applyConfiguration(DatabaseConfig config) {
		config.setProperty(property, value);
	}

	@Override
	public boolean equals(Object o) {
		if (o == this) {
			return true;
		}

		if (o instanceof AbstractDbUnitPropertyInterceptor) {
			AbstractDbUnitPropertyInterceptor<?> i = (AbstractDbUnitPropertyInterceptor<?>) o;
			return Objects.equals(property, i.property) && Objects.equals(value, i.value);
		}

		return false;
	}

	@Override
	public int hashCode() {
		return Objects.hash(property, value);
	}

	@Override
	public String toString() {
		return ToStringBuilder.create(getClass())
			.append("property", property)
			.append("value", value)
			.build();
	}
}
