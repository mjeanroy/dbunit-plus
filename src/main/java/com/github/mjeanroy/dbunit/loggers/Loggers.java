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

package com.github.mjeanroy.dbunit.loggers;

import com.github.mjeanroy.dbunit.commons.lang.SPI;
import com.github.mjeanroy.dbunit.commons.reflection.ClassUtils;

/// Logger factory.
///
/// The logger implementation is selected using the following strategy:
/// 1. A custom [LoggerProvider], registered using the [java.util.ServiceLoader] mechanism.
/// 2. SLF4J, if available on the classpath.
/// 3. Log4j 2, if available on the classpath.
/// 4. Otherwise, a logger that does nothing.
public final class Loggers {

	/// SLF4J class name, used to detect SLF4J on the classpath.
	private static final String SLF4J_CLASS = "org.slf4j.Logger";

	/// Flag to know if SLF4J is available on the classpath.
	private static final boolean SLF4J_AVAILABLE = ClassUtils.isPresent(SLF4J_CLASS);

	/// Log4j 2 class name, used to detect Log4j 2 on the classpath.
	private static final String LOG4J_CLASS = "org.apache.logging.log4j.Logger";

	/// Flag to know if Log4j 2 is available on the classpath.
	private static final boolean LOG4J_AVAILABLE = ClassUtils.isPresent(LOG4J_CLASS);

	/// The custom logger provider provided using the Service Provider Interface, may be `null`.
	private static final LoggerProvider loggerProvider;

	static {
		// First, discover using the ServiceProvider API.
		loggerProvider = SPI.loadFirst(LoggerProvider.class);
	}

	/// Ensure non instantiation.
	private Loggers() {
	}

	/// Create logger.
	///
	/// @param klass Class used to identify the logger.
	/// @return The logger.
	public static Logger getLogger(Class<?> klass) {
		// First, discover using the ServiceProvider API.
		if (loggerProvider != null) {
			return loggerProvider.getLogger(klass);
		}

		// Then, use classpath detection.
		if (SLF4J_AVAILABLE) {
			return new Slf4jLogger(klass);
		}

		if (LOG4J_AVAILABLE) {
			return new Log4jLogger(klass);
		}

		return new NoopLogger();
	}
}
