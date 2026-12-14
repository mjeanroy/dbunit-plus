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

package com.github.mjeanroy.dbunit.core.annotations;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/// Set the DbUnit connection configuration: this annotation is used to create JDBC connections
/// when no connection factory (or [javax.sql.DataSource]) is explicitly given to the DbUnit runner.
///
/// This annotation can be used on a class (i.e. test class).
///
/// All values may contain placeholders, using the `${name}` syntax, that are replaced with environment
/// variables or system properties (system properties take precedence over environment variables). For example:
///
/// ```
/// @DbUnitConnection(url = "${DB_URL}", user = "${DB_USER}", password = "${DB_PASSWORD}")
/// public class TestClass {
/// }
/// ```
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@Documented
@Target({
	ElementType.TYPE,
})
public @interface DbUnitConnection {

	/// Database driver class name to use: default is the empty string, meaning that the driver will automatically
	/// be selected, based on the connection URL.
	///
	/// @return Database driver.
	String driver() default "";

	/// Get JDBC connection URL.
	///
	/// @return Connection URL.
	String url();

	/// Get JDBC user name.
	///
	/// @return User.
	String user();

	/// Get JDBC password.
	///
	/// @return Password.
	String password();
}
