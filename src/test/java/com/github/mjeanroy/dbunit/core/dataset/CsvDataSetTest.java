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
import org.dbunit.dataset.IDataSet;
import org.dbunit.dataset.ITable;
import org.dbunit.dataset.csv.CsvDataSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static com.github.mjeanroy.dbunit.tests.utils.TestDatasets.CSV_DATASET;
import static org.assertj.core.api.Assertions.assertThat;

/// Tests for CSV datasets, using real files.
class CsvDataSetTest {

	@TempDir
	Path tmp;

	private Path csvDirectory;

	@BeforeEach
	void setUp() throws IOException {
		csvDirectory = Files.createDirectory(tmp.resolve("csv"));
		write(csvDirectory.resolve("table-ordering.txt"), "users\nmovies\n");
		write(csvDirectory.resolve("users.csv"), "id,name\n1,John Doe\n2,Jane Doe\n");
		write(csvDirectory.resolve("movies.csv"), "id,title\n1,Star Wars\n");
	}

	@Test
	void it_should_load_csv_directory() throws Exception {
		IDataSet dataSet = DataSetFactory.createDataSet("file:" + csvDirectory);

		assertThat(dataSet).isExactlyInstanceOf(CsvDataSet.class);
		assertThat(dataSet.getTableNames()).containsExactly("users", "movies");

		ITable users = dataSet.getTable("users");
		assertThat(users.getRowCount()).isEqualTo(2);
		assertThat(users.getValue(0, "name")).isEqualTo("John Doe");
		assertThat(users.getValue(1, "name")).isEqualTo("Jane Doe");

		ITable movies = dataSet.getTable("movies");
		assertThat(movies.getRowCount()).isEqualTo(1);
		assertThat(movies.getValue(0, "title")).isEqualTo("Star Wars");
	}

	@Test
	void it_should_load_csv_directory_from_classpath() throws Exception {
		IDataSet dataSet = DataSetFactory.createDataSet("classpath:" + CSV_DATASET);

		assertThat(dataSet.getTableNames()).containsExactly("users");
		assertThat(dataSet.getTable("users").getRowCount()).isEqualTo(2);
	}

	@Test
	void it_should_load_whole_csv_directory_from_a_single_csv_file() throws Exception {
		IDataSet dataSet = DataSetFactory.createDataSet("file:" + csvDirectory.resolve("users.csv"));

		// DbUnit cannot load a single CSV file: the whole directory is loaded.
		assertThat(dataSet.getTableNames()).containsExactly("users", "movies");
	}

	@Test
	void it_should_load_csv_directory_inside_a_directory_dataset() throws Exception {
		Path parent = tmp;
		write(parent.resolve("tags.xml"), "<dataset><tags id=\"1\" name=\"sci-fi\"/></dataset>");

		IDataSet dataSet = DataSetFactory.createDataSet("file:" + parent);

		assertThat(dataSet.getTableNames()).containsExactlyInAnyOrder("users", "movies", "tags");
		assertThat(dataSet.getTable("users").getRowCount()).isEqualTo(2);
	}

	@Test
	void it_should_match_csv_directory_as_csv_only() {
		Resource csv = load(csvDirectory);
		assertThat(DataSetType.CSV.match(csv)).isTrue();
		assertThat(DataSetType.DIRECTORY.match(csv)).isFalse();
	}

	@Test
	void it_should_match_other_directories_as_directory_only() throws IOException {
		Path other = Files.createDirectory(tmp.resolve("other"));
		write(other.resolve("users.xml"), "<dataset/>");

		Resource directory = load(other);
		assertThat(DataSetType.DIRECTORY.match(directory)).isTrue();
		assertThat(DataSetType.CSV.match(directory)).isFalse();
	}

	private static Resource load(Path path) {
		String value = "file:" + path;
		return ResourceLoader.find(value).load(value);
	}

	private static void write(Path path, String content) throws IOException {
		Files.write(path, content.getBytes(StandardCharsets.UTF_8));
	}
}
