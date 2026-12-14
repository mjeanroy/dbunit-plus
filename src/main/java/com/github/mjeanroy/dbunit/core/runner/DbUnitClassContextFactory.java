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

import com.github.mjeanroy.dbunit.commons.reflection.Annotations;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitConfig;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitConnection;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitDataSet;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitInit;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitLiquibase;
import com.github.mjeanroy.dbunit.core.annotations.DbUnitReplacements;
import com.github.mjeanroy.dbunit.core.jdbc.JdbcConnectionFactory;
import com.github.mjeanroy.dbunit.core.replacement.Replacements;
import com.github.mjeanroy.dbunit.exception.DbUnitException;
import org.dbunit.dataset.IDataSet;

import java.util.List;

import static com.github.mjeanroy.dbunit.commons.reflection.Annotations.findAnnotation;
import static com.github.mjeanroy.dbunit.commons.reflection.Annotations.findAnnotations;

/// Factory to create [DbUnitClassContext] from given input class.
///
/// Contexts are cached per class (using [ClassValue]), so annotations of a given class are parsed only once.
final class DbUnitClassContextFactory {

	/// A cache, using [ClassValue] under the hood.
	private static final DbUnitClassContextValue CACHE = new DbUnitClassContextValue();

	/// Ensure non instantiation.
	private DbUnitClassContextFactory() {
	}

	/// Extract [DbUnitClassContext] from given class.
	///
	/// @param klass The input class.
	/// @return The DbUnit context.
	static DbUnitClassContext from(Class<?> klass) {
		return CACHE.get(klass);
	}

	/// The [ClassValue] implementation.
	private static class DbUnitClassContextValue extends ClassValue<DbUnitClassContext> {
		@Override
		protected DbUnitClassContext computeValue(Class<?> type) {
			final IDataSet dataSet = readDataSet(type);
			final JdbcConnectionFactory connectionFactory = extractJdbcConnectionFactory(type);
			final List<SqlScript> initScripts = extractSqlScript(type);
			final List<LiquibaseChangeLog> liquibaseChangeLogs = extractLiquibaseChangeLogs(type);
			final List<Replacements> replacements = extractReplacements(type);
			final Config config = readConfig(type);

			return new DbUnitClassContext(
				config,
				dataSet,
				connectionFactory,
				initScripts,
				liquibaseChangeLogs,
				replacements
			);
		}
	}

	/// Read DbUnit dataSet from test class annotations.
	///
	/// @param testClass The tested class.
	/// @return Parsed dataSet, `null` if no dataset is defined.
	/// @throws DbUnitException If dataSet parsing failed.
	private static IDataSet readDataSet(Class<?> testClass) {
		final List<DbUnitDataSet> annotations = findAnnotations(testClass, DbUnitDataSet.class);

		if (annotations.isEmpty()) {
			return null;
		}

		if (annotations.size() == 1) {
			return DbUnitAnnotationsParser.readDataSet(annotations.iterator().next());
		}

		return DbUnitAnnotationsParser.readDataSet(annotations, null);
	}

	/// Read and parse SQL initialization scripts configured (with [DbUnitInit] annotation) on given class.
	///
	/// @param testClass The tested class.
	/// @return The SQL scripts.
	private static List<SqlScript> extractSqlScript(Class<?> testClass) {
		DbUnitInit annotation = findAnnotation(testClass, DbUnitInit.class);
		return DbUnitAnnotationsParser.extractSqlScript(annotation);
	}

	/// Extract liquibase changelogs to execute when runner is initialized.
	///
	/// @param testClass The tested class.
	/// @return The liquibase changelogs.
	private static List<LiquibaseChangeLog> extractLiquibaseChangeLogs(Class<?> testClass) {
		DbUnitLiquibase annotation = findAnnotation(testClass, DbUnitLiquibase.class);
		return DbUnitAnnotationsParser.extractLiquibaseChangeLogs(annotation);
	}

	/// Extract [JdbcConnectionFactory] configuration from test annotated with [DbUnitConnection].
	///
	/// @param testClass The tested class.
	/// @return The JDBC Connection Factory, `null` if the class is not annotated.
	private static JdbcConnectionFactory extractJdbcConnectionFactory(Class<?> testClass) {
		DbUnitConnection annotation = findAnnotation(testClass, DbUnitConnection.class);
		return DbUnitAnnotationsParser.extractJdbcConnectionFactory(annotation);
	}

	/// Find replacements objects from given test class.
	///
	/// @param testClass Test class.
	/// @return The replacements values.
	private static List<Replacements> extractReplacements(Class<?> testClass) {
		final List<DbUnitReplacements> annotations = Annotations.findAnnotations(testClass, DbUnitReplacements.class);
		return DbUnitAnnotationsParser.extractReplacements(annotations);
	}

	/// Read DbUnit configuration from given class (default configuration is returned if no configuration is set).
	///
	/// @param testClass The class to scan for.
	/// @return The configuration (never `null`).
	private static Config readConfig(Class<?> testClass) {
		DbUnitConfig annotation = findAnnotation(testClass, DbUnitConfig.class);
		return DbUnitAnnotationsParser.readConfig(annotation);
	}
}
