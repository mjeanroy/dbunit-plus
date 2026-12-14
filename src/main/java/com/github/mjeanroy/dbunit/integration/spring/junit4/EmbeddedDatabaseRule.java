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

package com.github.mjeanroy.dbunit.integration.spring.junit4;

import com.github.mjeanroy.dbunit.integration.spring.EmbeddedDatabaseConfiguration;
import com.github.mjeanroy.dbunit.integration.spring.EmbeddedDatabaseRunner;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.rules.ExternalResource;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;

/// A JUnit 4 [Rule] that can be used to start/stop embedded database.
///
/// Note that:
/// - The embedded database is created (and started) when the rule is instantiated.
/// - When used as a [ClassRule], the embedded database will be stopped after all tests.
/// - When used as a [Rule], the embedded database will be stopped after each test (JUnit 4 creates a new test
///   instance, and so a new rule, for each test).
/// - A database given to the constructor is also shut down by the rule, so it must not be shared between
///   several rules (see [#EmbeddedDatabaseRule(EmbeddedDatabase)]).
///
/// Here is an example using the [ClassRule] annotation:
///
/// ```
///   public class MyDaoTest {
///     @ClassRule
///     public static EmbeddedDatabaseRule rule = new EmbeddedDatabaseRule(
///       new EmbeddedDatabaseBuilder()
///         .generateUniqueName(true)
///         .addScript("classpath:/sql/init.sql")
///         .addScript("classpath:/sql/data.sql")
///         .build()
///     );
///
///     @Test
///     public void test1() throws Exception {
///       Assert.assertEquals(2, count(rule.getDb().getConnection()));
///     }
///   }
/// ```
public class EmbeddedDatabaseRule extends ExternalResource {

	/// Runner managing the [EmbeddedDatabase] instance.
	private final EmbeddedDatabaseRunner dbRunner;

	/// Create rule with given [EmbeddedDatabase].
	///
	/// **Important**: the given database is shut down by the rule once it is done: after each test when used
	/// as a [org.junit.Rule], after all tests when used as a [org.junit.ClassRule]. Do not share the same
	/// database instance between several rules (for example, a `static` database given to a [org.junit.Rule]):
	/// following tests would run against a database that has been shut down (an in-memory database
	/// may even be silently recreated empty, so tables would be missing).
	///
	/// @param db Embedded database.
	/// @throws NullPointerException If `db` is `null`.
	public EmbeddedDatabaseRule(EmbeddedDatabase db) {
		this.dbRunner = new EmbeddedDatabaseRunner(db);
	}

	/// Create rule with default builder (i.e. an HSQL database).
	public EmbeddedDatabaseRule() {
		this.dbRunner = new EmbeddedDatabaseRunner();
	}

	/// Create rule and lookup for [EmbeddedDatabaseConfiguration] in the `testClass`
	/// to initialize the embedded database.
	///
	/// @param testClass The tested class.
	public EmbeddedDatabaseRule(Class<?> testClass) {
		this.dbRunner = new EmbeddedDatabaseRunner(testClass);
	}

	@Override
	protected void before() {
		dbRunner.before();
	}

	@Override
	protected void after() {
		dbRunner.after();
	}

	/// Get the database instance.
	///
	/// @return Database instance, never `null`.
	public EmbeddedDatabase getDb() {
		return dbRunner.getDb();
	}
}
