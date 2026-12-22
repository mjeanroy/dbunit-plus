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

import com.github.mjeanroy.dbunit.exception.ResourceNotFoundException;

import java.net.URL;

import static com.github.mjeanroy.dbunit.core.resources.Resources.toFile;

/// Load [Resource] from the classpath.
///
/// This is the default loader used when a path does not have any prefix. Paths are always resolved
/// from the root of the classpath, so the leading `/` is optional: `classpath:/dataset/users.xml` and
/// `classpath:dataset/users.xml` are the same resource.
class ClasspathResourceLoader extends AbstractResourceLoaderStrategy {

	/// Each resource must match this prefix, for example:
	/// - `classpath:/foo.txt` matches
	/// - `classpath/foo.txt` does not match
	/// - `foo.txt` does not match
	private static final String PREFIX = "classpath:";

	/// The singleton instance.
	private static final ClasspathResourceLoader INSTANCE = new ClasspathResourceLoader();

	/// Get the loader instance.
	///
	/// @return Loader instance.
	static ClasspathResourceLoader getInstance() {
		return INSTANCE;
	}

	/// Create the loader.
	/// This constructor should not be called directly, use [#getInstance()] instead.
	private ClasspathResourceLoader() {
		super(PREFIX);
	}

	@Override
	Resource doLoad(String path) throws Exception {
		final String prefix = extractPrefix(path);
		final String resourcePath = prefix != null && !prefix.isEmpty() ?
			path.substring(prefix.length()) :
			path;

		final URL url = findResource(resourcePath);
		if (url == null) {
			throw new ResourceNotFoundException(path);
		}

		return Resources.isFileURL(url) ?
			new FileResource(toFile(url)) :
			new ClasspathResource(url);
	}

	/// Find the resource with given path from the classpath, using the thread context class loader first,
	/// then the class loader of this library.
	///
	/// @param resourcePath Resource path, from the root of the classpath, with or without a leading `/`.
	/// @return The resource URL, `null` if it does not exist.
	private static URL findResource(String resourcePath) {
		// Class loader paths are always absolute, and must not start with "/".
		int start = 0;
		while (start < resourcePath.length() && resourcePath.charAt(start) == '/') {
			start++;
		}

		final String name = resourcePath.substring(start);

		final ClassLoader contextClassLoader = Thread.currentThread().getContextClassLoader();
		if (contextClassLoader != null) {
			final URL url = contextClassLoader.getResource(name);
			if (url != null) {
				return url;
			}
		}

		final ClassLoader classLoader = ClasspathResourceLoader.class.getClassLoader();
		return classLoader != null ? classLoader.getResource(name) : ClassLoader.getSystemResource(name);
	}
}
