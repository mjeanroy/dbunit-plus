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

package com.github.mjeanroy.dbunit.core.resources;

import com.github.mjeanroy.dbunit.exception.ResourceNotValidException;
import com.github.mjeanroy.dbunit.tests.builders.ResourceMockBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static com.github.mjeanroy.dbunit.tests.assertj.InstanceOfCondition.isInstanceOf;
import static com.github.mjeanroy.dbunit.tests.utils.TestDatasets.JAR_DATASET;
import static com.github.mjeanroy.dbunit.tests.utils.TestDatasets.JAR_USERS_XML;
import static com.github.mjeanroy.dbunit.tests.utils.TestDatasets.JAR_XML_DATASET;
import static com.github.mjeanroy.dbunit.tests.utils.TestDatasets.XML_DATASET;
import static java.util.Collections.singletonMap;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JarResourceScannerTest extends AbstractResourceScannerTest {

	private JarResourceScanner scanner;

	@BeforeEach
	void setUp() {
		scanner = JarResourceScanner.getInstance();
	}

	@Test
	void it_should_scan_sub_resources() {
		Resource resource = new ResourceMockBuilder().fromJar(JAR_XML_DATASET).setDirectory().build();
		Collection<Resource> resources = scanner.scan(resource);

		assertThat(resources)
			.hasSize(2)
			.are(isInstanceOf(ClasspathResource.class))
			.extracting(Resource::getFilename)
			.containsOnly("users.xml", "movies.xml");
	}

	@Test
	void it_should_scan_sub_resources_with_trailing_slashes() {
		Resource resource = new ResourceMockBuilder().fromJar(JAR_XML_DATASET + "/").setDirectory().build();
		Collection<Resource> resources = scanner.scan(resource);

		assertThat(resources)
			.hasSize(2)
			.are(isInstanceOf(ClasspathResource.class))
			.extracting(Resource::getFilename)
			.containsOnly("users.xml", "movies.xml");
	}

	@Test
	void it_should_not_scan_recursively() {
		Resource resource = new ResourceMockBuilder().fromJar(JAR_DATASET).setDirectory().build();
		Collection<Resource> resources = scanner.scan(resource);

		assertThat(resources)
			.hasSize(1)
			.are(isInstanceOf(ClasspathResource.class))
			.extracting(Resource::getFilename)
			.containsOnly("xml");
	}

	@Test
	void it_should_returns_empty_list_without_directory() {
		Resource resource = new ResourceMockBuilder().fromJar(JAR_USERS_XML).setFile().build();
		Collection<Resource> resources = scanner.scan(resource);
		assertThat(resources).isNotNull().isEmpty();
	}

	@Test
	void it_should_fail_if_resource_does_not_resides_in_an_external_file() {
		String path = XML_DATASET;
		Resource resource = new ResourceMockBuilder().fromClasspath(path).build();

		assertThatThrownBy(() -> scanner.scan(resource))
			.isExactlyInstanceOf(ResourceNotValidException.class)
			.hasMessage(String.format("Resource <%s> does not seems to resides in an external JAR file", path));
	}

	@Test
	void it_should_fail_if_resource_does_not_resides_in_a_jar() {
		String path = "file:/tmp/dataset.zip!/dataset/foo.xml";
		Resource resource = new ResourceMockBuilder().setPath(path).setDirectory().setExists(true).build();

		assertThatThrownBy(() -> scanner.scan(resource))
			.isExactlyInstanceOf(ResourceNotValidException.class)
			.hasMessage(String.format("Resource <%s> does not seems to resides in an external JAR file", path));
	}

	@Test
	void it_should_read_entries_from_scanned_jar_even_if_classpath_has_the_same_entry(@TempDir Path tmp) throws Exception {
		// The classpath also contains this entry, in another JAR.
		assertThat(getClass().getResource(JAR_USERS_XML)).isNotNull();

		Path jar = createJar(tmp.resolve("other.jar"), singletonMap(JAR_USERS_XML, "<dataset />"));
		Resource resource = jarDirectory(jar, JAR_XML_DATASET);

		Collection<Resource> resources = scanner.scan(resource);

		assertThat(resources).hasSize(1);
		assertThat(read(resources.iterator().next())).isEqualTo("<dataset />");
	}

	@Test
	void it_should_scan_jar_that_is_not_on_the_classpath(@TempDir Path tmp) throws Exception {
		Map<String, String> entries = new LinkedHashMap<>();
		entries.put("/fixtures/users.xml", "users");
		entries.put("/fixtures/sub/movies.xml", "movies");

		// The JAR has no entry for directories: sub-directories are only known from file names.
		Path jar = createJar(tmp.resolve("fixtures.jar"), entries);
		Resource resource = jarDirectory(jar, "/fixtures");

		Collection<Resource> resources = scanner.scan(resource);

		assertThat(resources)
			.extracting(Resource::getFilename)
			.containsExactlyInAnyOrder("users.xml", "sub");

		Resource users = resources.stream().filter(r -> r.getFilename().equals("users.xml")).findFirst().orElseThrow(AssertionError::new);
		assertThat(read(users)).isEqualTo("users");
	}

	@Test
	void it_should_scan_jar_entries_with_special_characters(@TempDir Path tmp) throws Exception {
		Path jar = createJar(tmp.resolve("fixtures.jar"), singletonMap("/fixtures/my données 100%.xml", "users"));
		Resource resource = jarDirectory(jar, "/fixtures");

		Collection<Resource> resources = scanner.scan(resource);

		assertThat(resources).hasSize(1);
		assertThat(read(resources.iterator().next())).isEqualTo("users");
	}

	@Test
	void it_should_scan_jar_with_special_characters_in_its_path(@TempDir Path tmp) throws Exception {
		Path directory = Files.createDirectories(tmp.resolve("c++ données"));
		Path jar = createJar(directory.resolve("fixtures.jar"), singletonMap("/fixtures/users.xml", "users"));
		Resource resource = jarDirectory(jar, "/fixtures");

		Collection<Resource> resources = scanner.scan(resource);

		assertThat(resources).hasSize(1);
		assertThat(read(resources.iterator().next())).isEqualTo("users");
	}

	/// Create a JAR file with given entries (entry name to content), without directory entries.
	private static Path createJar(Path jar, Map<String, String> entries) throws Exception {
		try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
			for (Map.Entry<String, String> entry : entries.entrySet()) {
				out.putNextEntry(new JarEntry(entry.getKey().substring(1)));
				out.write(entry.getValue().getBytes(StandardCharsets.UTF_8));
				out.closeEntry();
			}
		}

		return jar;
	}

	/// Create a resource for a directory inside given JAR, with the same path as a resource found on the classpath.
	private static Resource jarDirectory(Path jar, String directory) throws Exception {
		URL url = new URL("jar:" + jar.toUri().toURL() + "!" + directory);
		return new ResourceMockBuilder().setPath(url.getPath()).setDirectory().setExists(true).build();
	}

	private static String read(Resource resource) throws Exception {
		try (InputStream stream = resource.openStream()) {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buffer = new byte[1024];
			int n;
			while ((n = stream.read(buffer)) != -1) {
				out.write(buffer, 0, n);
			}

			return new String(out.toByteArray(), StandardCharsets.UTF_8);
		}
	}

	@Override
	ResourceScanner getScanner() {
		return scanner;
	}
}
