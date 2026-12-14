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

import com.github.mjeanroy.dbunit.core.resources.Resource;
import com.github.mjeanroy.dbunit.loggers.Logger;
import com.github.mjeanroy.dbunit.loggers.Loggers;
import org.dbunit.dataset.DataSetException;
import org.dbunit.dataset.IDataSet;
import org.dbunit.dataset.csv.CsvDataSet;
import org.dbunit.dataset.xml.FlatXmlDataSetBuilder;

import java.io.File;

import static com.github.mjeanroy.dbunit.commons.lang.PreConditions.notNull;

/// Set of data set implementations supported out of the box.
///
/// Note that types are checked in declaration order, the first matching type is used.
enum DataSetType {

	/// JSON dataset, matching files with the `.json` extension.
	JSON {
		@Override
		boolean doMatch(Resource resource) {
			return resource.getFilename().toLowerCase().endsWith(".json");
		}

		@Override
		IDataSet doCreate(Resource resource) throws Exception {
			return new JsonDataSetBuilder(resource).build();
		}
	},

	/// YAML dataset, matching files with the `.yml` or `.yaml` extension.
	YAML {
		@Override
		boolean doMatch(Resource resource) {
			final String lowerCaseName = resource.getFilename().toLowerCase();
			return lowerCaseName.endsWith(".yml") || lowerCaseName.endsWith(".yaml");
		}

		@Override
		IDataSet doCreate(Resource resource) throws Exception {
			return new YamlDataSetBuilder(resource).build();
		}
	},

	/// Flat XML dataset (with column sensing enabled), matching files with the `.xml` extension.
	XML {
		@Override
		boolean doMatch(Resource resource) {
			return resource.getFilename().toLowerCase().endsWith(".xml");
		}

		@Override
		IDataSet doCreate(Resource resource) throws Exception {
			return new FlatXmlDataSetBuilder()
				.setColumnSensing(true)
				.build(resource.openStream());
		}
	},

	/// Directory dataset, matching directories.
	DIRECTORY {
		@Override
		boolean doMatch(Resource resource) {
			return resource.isDirectory();
		}

		@Override
		IDataSet doCreate(Resource resource) throws Exception {
			return new DirectoryDataSetBuilder(resource).build();
		}
	},

	/// CSV dataset, matching files with the `.csv` extension: note that DbUnit CSV datasets are
	/// read from the parent directory of the file (that must be available on the file system).
	CSV {
		@Override
		boolean doMatch(Resource resource) {
			return resource.getFilename().toLowerCase().endsWith(".csv");
		}

		@Override
		IDataSet doCreate(Resource resource) throws Exception {
			final File file = resource.toFile();
			final String parent = file.getParent();
			final File parentDirectory = new File(parent);
			return new CsvDataSet(parentDirectory);
		}
	};

	/// Class Logger.
	private static final Logger log = Loggers.getLogger(DataSetType.class);

	/// Create type.
	DataSetType() {
	}

	/// Check if given resource matches type.
	///
	/// @param resource Resource.
	/// @return `true` if resource matches given type, `false` otherwise.
	/// @throws NullPointerException If `resource` is `null`.
	public boolean match(Resource resource) {
		notNull(resource, "File should not be null");
		return doMatch(resource);
	}

	/// Create data set from given resource.
	///
	/// @param resource Resource.
	/// @return Instance of [org.dbunit.dataset.IDataSet].
	/// @throws DataSetException If data set cannot be created.
	/// @throws NullPointerException If `resource` is `null`.
	public IDataSet create(Resource resource) throws DataSetException {
		notNull(resource, "File should not be null");
		try {
			return doCreate(resource);
		}
		catch (DataSetException ex) {
			log.error(ex.getMessage(), ex);
			throw ex;
		}
		catch (Exception ex) {
			log.error(ex.getMessage(), ex);
			throw new DataSetException(ex);
		}
	}

	/// Check if given resource matches data set type.
	///
	/// @param resource Resource, never `null`.
	/// @return `true` if type matches given resource, `false` otherwise.
	abstract boolean doMatch(Resource resource);

	/// Create data set from given resource.
	///
	/// @param resource Resource, never `null`.
	/// @return The data set.
	/// @throws Exception If data set cannot be created.
	abstract IDataSet doCreate(Resource resource) throws Exception;
}
