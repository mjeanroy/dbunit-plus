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
import com.github.mjeanroy.dbunit.json.JsonsFactory;
import org.dbunit.dataset.DataSetException;

/// Builder for [JsonDataSet] instances.
///
/// If not set, JSON parser will be created using SPI lookup first, then using classpath detection
/// (see [JsonsFactory#createDefaultParser()]).
///
/// Supported implementations are (checked in order):
/// - Jackson 3
/// - Jackson 2
/// - Gson
/// - Jackson 1
public class JsonDataSetBuilder extends AbstractParseableDataSetBuilder<
	JsonDataSetBuilder,
	JsonDatasetParser,
	JsonDataSet
> {

	/// Create builder.
	public JsonDataSetBuilder() {
		super();
	}

	/// Create builder with JSON resource.
	///
	/// @param resource JSON resource.
	public JsonDataSetBuilder(Resource resource) {
		super(resource);
	}

	/// Initialize JSON resource.
	///
	/// @param resource JSON resource.
	/// @return Builder.
	public JsonDataSetBuilder setJsonFile(Resource resource) {
		return setResource(resource);
	}

	@Override
	JsonDataSet build(
		JsonDatasetParser parser,
		Resource resource,
		boolean caseSensitiveTableNames
	) throws DataSetException {
		return new JsonDataSet(resource, caseSensitiveTableNames, parser);
	}

	@Override
	JsonDatasetParser getDefaultParser() {
		return new JsonDatasetParser(
			JsonsFactory.createDefaultParser()
		);
	}
}
