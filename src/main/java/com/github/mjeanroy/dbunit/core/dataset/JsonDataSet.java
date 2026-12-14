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

package com.github.mjeanroy.dbunit.core.dataset;

import com.github.mjeanroy.dbunit.core.parsers.JsonDatasetParser;
import com.github.mjeanroy.dbunit.core.resources.Resource;
import org.dbunit.dataset.DataSetException;
import org.dbunit.dataset.IDataSet;

/// Implementation of [IDataSet] with JSON file as input.
///
/// A valid JSON file must respect this schema:
///
/// ```json
///   {
///     "table_name_1": [
///       { "col1": 1, "col2": "value" }
///     ],
///
///     "table_name_2": [
///       { "col1": 1, "col2": "value" },
///       { "col1": 2, "col2": "value" }
///     ]
///   }
/// ```
///
/// Note that rows of the same table may define different columns: missing columns are set to `null`.
public class JsonDataSet extends AbstractParseableDataSet {

	/// Create JSON DataSet.
	///
	/// @param resource Input resource.
	/// @param caseSensitiveTableNames Case sensitivity flag for table names.
	/// @param parser JSON Parser (will be used to parse input resource).
	/// @throws DataSetException If JSON parsing fails.
	JsonDataSet(
		Resource resource,
		boolean caseSensitiveTableNames,
		JsonDatasetParser parser
	) throws DataSetException {
		super(resource, caseSensitiveTableNames, parser);
	}
}
