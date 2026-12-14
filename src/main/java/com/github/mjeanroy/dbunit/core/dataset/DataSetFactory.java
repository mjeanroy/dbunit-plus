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
import com.github.mjeanroy.dbunit.core.resources.ResourceLoader;
import com.github.mjeanroy.dbunit.loggers.Logger;
import com.github.mjeanroy.dbunit.loggers.Loggers;
import org.dbunit.dataset.CompositeDataSet;
import org.dbunit.dataset.DataSetException;
import org.dbunit.dataset.IDataSet;
import org.dbunit.dataset.csv.CsvDataSet;

import java.util.Arrays;
import java.util.Collection;

import static com.github.mjeanroy.dbunit.commons.lang.PreConditions.notNull;

/// Factory to create instance of [IDataSet].
public final class DataSetFactory {

	/// Class Logger.
	private static final Logger log = Loggers.getLogger(DataSetFactory.class);

	/// Ensure non instantiation.
	private DataSetFactory() {
	}

	/// Create data set from an array of file paths.
	///
	/// Each path may use a prefix to specify where the resource should be loaded from (see
	/// [ResourceLoader]): `classpath:` (the default), `file:`, `http:` or `https:`. A path may
	/// point to a single file (JSON, YAML, flat XML or CSV, detected using the file extension) or
	/// to a directory.
	///
	/// @param paths List of file paths.
	/// @return Instance of [IDataSet], `null` if `paths` is empty.
	/// @throws DataSetException If data set cannot be created.
	public static IDataSet createDataSet(String[] paths) throws DataSetException {
		IDataSet[] dataSets = new IDataSet[paths.length];

		for (int i = 0; i < paths.length; ++i) {
			dataSets[i] = createDataSet(paths[i]);
		}

		return createDataSet(dataSets);
	}

	/// Creates a single [org.dbunit.dataset.IDataSet] by merging the
	/// contents of multiple datasets into one composite instance.
	///
	/// The resulting dataset is a dataset that exposes the combined tables of
	/// all datasets in the order they are provided:
	/// - If `dataSets` is empty, `null` is returned.
	/// - If `dataSets` contains one, and only one, element, this single dataset is returned.
	/// - Otherwise, a [org.dbunit.dataset.CompositeDataSet] is returned.
	///
	/// @param dataSets A non-null collection of individual [IDataSet] instances to merge.
	/// @return The merged dataset, may be `null` (see above).
	/// @throws org.dbunit.dataset.DataSetException if the composite dataset cannot be created.
	/// @throws NullPointerException If `dataSets` is `null` or contains `null` elements.
	public static IDataSet createDataSet(Collection<IDataSet> dataSets) throws DataSetException {
		if (dataSets.isEmpty()) {
			log.warn("Empty dataset, returning null");
			return null;
		}

		if (dataSets.size() == 1) {
			IDataSet dataSet = dataSets.iterator().next();
			log.debug("Single dataset, returning {}", dataSet);
			return dataSet;
		}

		log.debug("Returning composite datasets from: {}", dataSets);
		return new CompositeDataSet(
			dataSets.toArray(new IDataSet[0])
		);
	}

	/// Merge given datasets into a single [org.dbunit.dataset.CompositeDataSet], in the order they are provided.
	///
	/// @param first The first dataset to merge.
	/// @param second The second dataset to merge.
	/// @param others Additional datasets to merge.
	/// @return Instance of [IDataSet].
	/// @throws DataSetException If data set cannot be created.
	public static IDataSet mergeDataSet(IDataSet first, IDataSet second, IDataSet... others) throws DataSetException {
		IDataSet[] inputs = new IDataSet[2 + others.length];
		inputs[0] = first;
		inputs[1] = second;

		int i = 2;
		for (IDataSet other : others) {
			inputs[i] = other;
			++i;
		}

		return createDataSet(inputs);
	}

	/// Create data set from array of datasets:
	/// - If `dataSets` is empty, `null` is returned.
	/// - If `dataSets` contains one, and only one, element, this single dataset is returned.
	/// - Otherwise, all datasets in this array are merged into one single dataset.
	///
	/// @param dataSets List of datasets.
	/// @return Instance of [IDataSet].
	/// @throws DataSetException If data set cannot be created.
	static IDataSet createDataSet(IDataSet[] dataSets) throws DataSetException {
		if (dataSets.length == 0) {
			log.warn("Empty dataset, skipping.");
			return null;
		}

		if (dataSets.length == 1) {
			return dataSets[0];
		}

		return new CompositeDataSet(dataSets);
	}

	/// Create data set from file path.
	///
	/// The resource loader is selected using the path prefix (see [ResourceLoader]), and the
	/// classpath loader is used if the path does not have any prefix.
	/// See also [#createDataSet(Resource)].
	///
	/// @param path File path.
	/// @return Instance of [IDataSet].
	/// @throws DataSetException If data set cannot be created.
	static IDataSet createDataSet(String path) throws DataSetException {
		ResourceLoader loader = ResourceLoader.find(
			notNull(path, "Path must not be null to create data set")
		);

		if (loader == null) {
			log.debug("Cannot find resource loader with path: {}, use default (CLASSPATH)", path);
			loader = ResourceLoader.CLASSPATH;
		}

		Resource resource = loader.load(path);
		return createDataSet(resource);
	}

	/// Create data set from given resource.
	/// Data set implementation will be selected using the resource type:
	/// - If `resource` is a JSON file (i.e. with `json` extension), then an instance of [JsonDataSet] is returned.
	/// - If `resource` is a YAML file (i.e. with `yml` or `yaml` extension), then an instance of [YamlDataSet] is returned.
	/// - If `resource` is an XML file (i.e. with `xml` extension), then an instance of [org.dbunit.dataset.xml.FlatXmlDataSet] is returned.
	/// - If `resource` is a directory, then an instance of [DirectoryDataSet] is returned.
	/// - If `resource` is a CSV file (i.e. with `csv` extension), then an instance of [org.dbunit.dataset.csv.CsvDataSet] is
	///   returned: note that the whole parent directory is loaded (see DbUnit CSV dataset documentation) and that
	///   the resource must be available on the file system.
	///
	/// @param resource Resource.
	/// @return Instance of [IDataSet].
	/// @throws DataSetException If data set cannot be created.
	static IDataSet createDataSet(Resource resource) throws DataSetException {
		notNull(resource, "Resource must not be null to create data set");

		log.debug("Create data set from file: {}", resource);
		DataSetType type = extractFileType(resource);

		log.trace(" - Found type: {}", type);
		log.trace(" -> Create associated DataSet implementation");

		return type.create(resource);
	}

	/// Extract type from given resource.
	///
	/// @param resource Resource.
	/// @return Type.
	/// @throws DataSetException If resource type is not supported.
	private static DataSetType extractFileType(Resource resource) throws DataSetException {
		return Arrays.stream(DataSetType.values())
			.filter(input -> input.match(resource))
			.findFirst()
			.orElseThrow(() ->
				new DataSetException("Cannot extract type of resource '" + resource + "'")
			);
	}
}
