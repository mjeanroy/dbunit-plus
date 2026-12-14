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

package com.github.mjeanroy.dbunit.core.sql;

import com.github.mjeanroy.dbunit.core.resources.Resource;
import com.github.mjeanroy.dbunit.core.resources.ResourceLoader;
import com.github.mjeanroy.dbunit.exception.SqlParserException;
import com.github.mjeanroy.dbunit.loggers.Logger;
import com.github.mjeanroy.dbunit.loggers.Loggers;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

import static com.github.mjeanroy.dbunit.commons.io.Io.readLines;
import static com.github.mjeanroy.dbunit.commons.jdbc.JdbcUtils.executeQueries;
import static com.github.mjeanroy.dbunit.commons.lang.Objects.firstNonNull;

/// Parse SQL scripts, and run them against SQL [java.sql.Connection].
///
/// Scripts are split into queries using the configured delimiter (comments are removed, and the
/// delimiter is kept at the end of each query). Note that scripts are read using the platform
/// default charset.
public final class SqlScriptParser {

	/// Class logger.
	private static final Logger log = Loggers.getLogger(SqlScriptParser.class);

	/// Ensure non instantiation.
	private SqlScriptParser() {
	}

	/// Parse SQL scripts and return list of SQL queries.
	///
	/// Note that the stream is closed once it has been read.
	///
	/// @param stream Stream input.
	/// @param configuration Parsing configuration.
	/// @return List of queries parsed in given input.
	/// @throws SqlParserException If an error occurred during parsing (for example, an unterminated string).
	public static List<String> parseScript(InputStream stream, SqlScriptParserConfiguration configuration) {
		SqlScriptParserContext ctx = new SqlScriptParserContext();

		try {
			readLines(stream, new SqlLineVisitor(ctx, configuration));
		}
		catch (IOException ex) {
			log.error(ex.getMessage(), ex);
			throw new SqlParserException(ex);
		}

		// Flush remaining query.
		ctx.flush();

		return ctx.getQueries();
	}

	/// Parse SQL scripts and return list of SQL queries.
	///
	/// The path may use a prefix to specify where the file should be loaded from: `classpath:` (the default),
	/// `file:`, `http:` or `https:`.
	///
	/// @param path SQL file path.
	/// @param configuration Parsing configuration.
	/// @return List of queries parsed in given input.
	/// @throws SqlParserException If an error occurred during parsing.
	/// @throws com.github.mjeanroy.dbunit.exception.ResourceNotFoundException If the file does not exist.
	public static List<String> parseScript(String path, SqlScriptParserConfiguration configuration) {
		ResourceLoader loader = firstNonNull(ResourceLoader.find(path), ResourceLoader.CLASSPATH);
		return parseScript(loader.load(path), configuration);
	}

	/// Parse SQL scripts file and return list of SQL queries.
	///
	/// @param sqlFile SQL File.
	/// @param configuration Parsing configuration.
	/// @return List of queries parsed in given input.
	/// @throws SqlParserException If an error occurred during parsing.
	public static List<String> parseScript(Resource sqlFile, SqlScriptParserConfiguration configuration) {
		try (InputStream stream = sqlFile.openStream()) {
			return parseScript(stream, configuration);
		}
		catch (IOException ex) {
			log.error(ex.getMessage(), ex);
			throw new SqlParserException(ex);
		}
	}

	/// Parse SQL scripts and execute queries one by one (queries are executed in a single batch statement).
	///
	/// @param connection SQL Connection.
	/// @param stream Stream of SQL Script.
	/// @param configuration SQL parser configuration.
	/// @throws SQLException Declared for compatibility, never thrown in practice.
	/// @throws com.github.mjeanroy.dbunit.exception.JdbcException If a query failed.
	public static void executeScript(Connection connection, InputStream stream, SqlScriptParserConfiguration configuration) throws SQLException {
		List<String> queries = parseScript(stream, configuration);
		executeQueries(connection, queries);
	}

	/// Parse SQL scripts file and execute queries one by one (queries are executed in a single batch statement).
	///
	/// @param connection SQL Connection.
	/// @param sqlFile SQL Script.
	/// @param configuration SQL parser configuration.
	/// @throws SQLException Declared for compatibility, never thrown in practice.
	/// @throws com.github.mjeanroy.dbunit.exception.JdbcException If a query failed.
	public static void executeScript(Connection connection, Resource sqlFile, SqlScriptParserConfiguration configuration) throws SQLException {
		List<String> queries = parseScript(sqlFile, configuration);
		executeQueries(connection, queries);
	}

	/// Parse SQL scripts file and execute queries one by one (queries are executed in a single batch statement).
	///
	/// @param connection SQL connection.
	/// @param sqlFilePath SQL scripts path.
	/// @param configuration SQL parser configuration.
	/// @throws SQLException Declared for compatibility, never thrown in practice.
	/// @throws com.github.mjeanroy.dbunit.exception.JdbcException If a query failed.
	public static void executeScript(Connection connection, String sqlFilePath, SqlScriptParserConfiguration configuration) throws SQLException {
		List<String> queries = parseScript(sqlFilePath, configuration);
		executeQueries(connection, queries);
	}
}
