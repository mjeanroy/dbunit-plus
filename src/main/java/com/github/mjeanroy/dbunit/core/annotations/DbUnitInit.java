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

import com.github.mjeanroy.dbunit.core.sql.SqlScriptParserConfiguration;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/// DbUnit initialization: allow user to run SQL scripts before
/// loading DbUnit data set.
///
/// This annotation can be used on a class (i.e. test class): scripts are executed
/// each time the DbUnit runner is created. Depending on the integration, this may happen
/// once per test class (JUnit Jupiter extension) or before each test (JUnit 4 rule or runner,
/// Spring test execution listener), so scripts should be idempotent (for example, using
/// `DROP TABLE IF EXISTS` / `CREATE TABLE` statements).
///
/// Scripts are executed in the order they are declared: if a script fails, the
/// remaining scripts are not executed and an exception is thrown.
///
/// For example:
///
/// ```
///   @DbUnitInit(sql = "/sql/schema.sql")
///   @DbUnitDataSet("/dataset/xml")
///   public class TestClass {
///     @Rule
///     public DbUnitRule rule = new DbUnitRule(connectionFactory);
///
///     @Test
///     public void test1() {
///     }
///   }
/// ```
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@Documented
@Target({
	ElementType.TYPE,
})
public @interface DbUnitInit {

	/// Set of SQL scripts to execute, these are typically classpath resources such as
	/// `"/sql/schema.sql"` (the `classpath:`, `file:`, `http:` and `https:` prefixes are also supported).
	///
	/// @return SQL script files to execute.
	String[] sql() default {};

	/// Delimiter used to split SQL queries in these SQL scripts, default is `;`.
	///
	/// @return Delimiter.
	char delimiter() default SqlScriptParserConfiguration.DEFAULT_DELIMITER;
}
