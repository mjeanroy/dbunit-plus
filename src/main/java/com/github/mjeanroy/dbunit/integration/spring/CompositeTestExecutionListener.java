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

package com.github.mjeanroy.dbunit.integration.spring;

import com.github.mjeanroy.dbunit.loggers.Logger;
import com.github.mjeanroy.dbunit.loggers.Loggers;
import org.springframework.test.context.TestContext;
import org.springframework.test.context.TestExecutionListener;

import java.util.List;

/// Allow execution of several [TestExecutionListener] in the right order:
/// - "Before" callbacks are executed in the given order.
/// - "After" callbacks are executed in the reverse order.
///
/// Note that all listeners are always executed, even if one of them fails: in this case, the last
/// exception is rethrown once all listeners have been executed.
class CompositeTestExecutionListener implements TestExecutionListener {

	/// Class Logger.
	private static final Logger log = Loggers.getLogger(CompositeTestExecutionListener.class);

	/// Set of listeners to execute before test execution.
	private final TestExecutionListener[] listeners;

	/// Set of listeners to execute after test execution: basically only the original listeners in
	/// reverse order.
	private final TestExecutionListener[] reverseListeners;

	/// Create composite listener.
	///
	/// @param listeners The listeners, in the order "before" callbacks should be executed.
	CompositeTestExecutionListener(List<TestExecutionListener> listeners) {
		int size = listeners.size();

		this.listeners = new TestExecutionListener[size];
		this.reverseListeners = new TestExecutionListener[size];

		// Create both lists in one pass.
		int i = 0;
		for (TestExecutionListener listener : listeners) {
			this.listeners[i] = listener;
			this.reverseListeners[size - i - 1] = listener;
			i++;
		}
	}

	@Override
	public void beforeTestClass(final TestContext testContext) throws Exception {
		execute(listeners, input ->
			input.beforeTestClass(testContext)
		);
	}

	@Override
	public void prepareTestInstance(final TestContext testContext) throws Exception {
		execute(listeners, listener ->
			listener.prepareTestInstance(testContext)
		);
	}

	@Override
	public void beforeTestMethod(final TestContext testContext) throws Exception {
		execute(listeners, listener ->
			listener.beforeTestMethod(testContext)
		);
	}

	@Override
	public void afterTestMethod(final TestContext testContext) throws Exception {
		execute(reverseListeners, listener ->
			listener.afterTestMethod(testContext)
		);
	}

	@Override
	public void afterTestClass(final TestContext testContext) throws Exception {
		execute(reverseListeners, listener ->
			listener.afterTestClass(testContext)
		);
	}

	/// Execute given function on each listener.
	///
	/// @param listeners The listeners.
	/// @param func The function to execute.
	/// @throws Exception The last exception thrown by a listener, if any.
	private void execute(TestExecutionListener[] listeners, ListenerFunction func) throws Exception {
		Exception ex = null;

		for (TestExecutionListener listener : listeners) {
			try {
				func.apply(listener);
			}
			catch (Exception e) {
				log.error(e.getMessage(), e);
				ex = e;
			}
		}

		// Throw last exception.
		if (ex != null) {
			throw ex;
		}
	}

	/// Function executed on a listener.
	private interface ListenerFunction {

		/// Execute function.
		///
		/// @param listener The listener.
		/// @throws Exception If an error occurred.
		void apply(TestExecutionListener listener) throws Exception;
	}
}
