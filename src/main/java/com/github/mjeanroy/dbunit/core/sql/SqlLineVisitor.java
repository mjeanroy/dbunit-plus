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

import com.github.mjeanroy.dbunit.commons.io.ReaderVisitor;

/// Visit lines from SQL scripts: each character is handled by the current parsing state.
///
/// Line breaks are replaced with a single space, except inside a string value, where they are kept
/// (as `\n`) so that multi-line values are not changed.
class SqlLineVisitor implements ReaderVisitor {

	/// Parser Context.
	///
	/// Will be used during line parsing to handle character and
	/// compute next state.
	private final SqlScriptParserContext ctx;

	/// Parser configuration (used to detect delimiter, etc.).
	private final SqlScriptParserConfiguration configuration;

	/// Create visitor.
	///
	/// @param ctx Parser context.
	/// @param configuration Parser configuration.
	SqlLineVisitor(SqlScriptParserContext ctx, SqlScriptParserConfiguration configuration) {
		this.ctx = ctx;
		this.configuration = configuration;
	}

	@Override
	public void visit(String line) {
		for (int i = 0; i < line.length(); i++) {
			i = ctx.getState().handleToken(line, i, ctx, configuration);
		}

		appendLineBreak();
	}

	/// Append the line break that ends the current line, depending on the current parsing state.
	private void appendLineBreak() {
		final SqlQueryState state = ctx.getState();

		if (state == SqlQueryState.VARCHAR) {
			// Inside a string value: keep the line break as it is part of the value.
			ctx.append('\n');
		}
		else if (state == SqlQueryState.ESCAPE) {
			// The line ends with an escape character: the line break is the escaped character.
			ctx.append('\n');
			ctx.stopEscaping();
		}
		else {
			// Outside a string value: a single space is enough to separate tokens.
			ctx.append(' ');
		}
	}
}
