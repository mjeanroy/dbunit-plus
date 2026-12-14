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

/// DbUnit liquibase integration: allow test to initialize database with
/// liquibase and load DbUnit data set next.
///
/// This annotation can be used on a class (i.e. test class): change logs are executed
/// each time the DbUnit runner is created, after SQL scripts defined with [DbUnitInit] (if any).
/// Depending on the integration, this may happen once per test class (JUnit Jupiter extension)
/// or before each test (JUnit 4 rule or runner, Spring test execution listener).
///
/// Note that change logs are executed with the `dbunit` and `test` liquibase contexts, and must
/// be available on the file system (i.e. not packaged in a JAR file).
///
/// Note that liquibase must be available on the classpath.
///
/// For example:
///
/// ```
///   @DbUnitLiquibase("/liquibase/changelogs.xml")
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
public @interface DbUnitLiquibase {

	/// List of liquibase change logs to run (in order), these are typically classpath resources such as
	/// `"/liquibase/changelogs.xml"`.
	///
	/// @return Liquibase change logs.
	String[] value() default {};
}
