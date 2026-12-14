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

package com.github.mjeanroy.dbunit.commons.reflection;

import com.github.mjeanroy.dbunit.exception.ClassInstantiationException;
import com.github.mjeanroy.dbunit.loggers.Logger;
import com.github.mjeanroy.dbunit.loggers.Loggers;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.Arrays;

import static com.github.mjeanroy.dbunit.exception.ClassInstantiationException.instantiationException;
import static com.github.mjeanroy.dbunit.exception.ClassInstantiationException.missingConstructor;

/// Static class utilities, should only be used internally.
public final class ClassUtils {

	/// Class logger.
	private static final Logger log = Loggers.getLogger(ClassUtils.class);

	/// Ensure non instantiation.
	private ClassUtils() {
	}

	/// Check if a given class is available on classpath.
	///
	/// Note that the class is loaded (and initialized) by this method.
	///
	/// @param className Class FQN.
	/// @return `true` if class is available, `false` otherwise.
	public static boolean isPresent(String className) {
		try {
			Class.forName(className);
			return true;
		}
		catch (Exception ex) {
			// If the class cannot be loaded, whatever the reason, we consider
			// the class not to be present.
			return false;
		}
		catch (Error e) {
			// In case we try to load a class that is not compatible with the current java version,
			// we get an UnsupportedClassVersionError, which is not an exception.
			return false;
		}
	}

	/// Check if given classes are available on classpath.
	///
	/// @param c1 First Class FQN.
	/// @param c2 Second Class FQN.
	/// @param others Other Class FQN.
	/// @return `true` if **all** classes are available, `false` otherwise.
	public static boolean isPresent(String c1, String c2, String... others) {
		if (!isPresent(c1) || !isPresent(c2)) {
			return false;
		}

		for (String other : others) {
			if (!isPresent(other)) {
				return false;
			}
		}

		return true;
	}

	/// Instantiate class using fully qualified class name.
	///
	/// @param rawClass Fully qualified class name.
	/// @param parameters Constructor parameters (`null` forbidden).
	/// @return The instantiated object.
	/// @throws ClassInstantiationException If the class cannot be found, or if an error occurred while instantiating it.
	/// @see #instantiate(Class, Object...)
	public static Object instantiate(String rawClass, Object... parameters) {
		try {
			Class<?> klass = Class.forName(rawClass);
			return instantiate(klass, parameters);
		}
		catch (ClassNotFoundException ex) {
			throw instantiationException(ex);
		}
	}

	/// Create new instance of given class using the constructor matching given parameters.
	///
	/// The constructor is selected by comparing its declared parameter types with the exact runtime
	/// types of given parameters (sub-types are not supported): for example, with no parameters, the
	/// empty constructor is used. Non-public constructors are supported (a warning is logged).
	///
	/// @param klass The class.
	/// @param parameters Constructor parameters (`null` forbidden).
	/// @param <T> Instance type.
	/// @return The new instance.
	/// @throws ClassInstantiationException If no matching constructor exists, or if an error occurred while instantiating class.
	@SuppressWarnings("deprecation")
	public static <T> T instantiate(Class<T> klass, Object... parameters) {
		Class<?>[] parameterTypes = toParameterTypes(parameters);
		Constructor<T> ctor = findConstructor(klass, parameterTypes);

		boolean wasAccessible = true;
		if (!ctor.isAccessible()) {
			log.warn("Empty constructor of class {} should be public", klass);
			ctor.setAccessible(true);
			wasAccessible = false;
		}

		try {
			return ctor.newInstance(parameters);
		}
		catch (InstantiationException | IllegalAccessException | InvocationTargetException ex) {
			throw instantiationException(klass, ex);
		}
		finally {
			if (!wasAccessible) {
				ctor.setAccessible(false);
			}
		}
	}

	/// Get the runtime types of given parameters.
	///
	/// @param parameters Parameters (`null` forbidden).
	/// @return Parameter types.
	private static Class<?>[] toParameterTypes(Object[] parameters) {
		Class<?>[] parameterTypes = new Class<?>[parameters.length];

		int i = 0;
		for (Object parameter : parameters) {
			parameterTypes[i] = parameter.getClass();
			++i;
		}

		return parameterTypes;
	}

	/// Find declared constructor (public or not) of given class matching given parameter types.
	///
	/// @param klass The class.
	/// @param parameterTypes Expected parameter types.
	/// @param <T> Class type.
	/// @return The constructor.
	/// @throws ClassInstantiationException If no matching constructor exists.
	@SuppressWarnings("unchecked")
	private static <T> Constructor<T> findConstructor(Class<T> klass, Class<?>[] parameterTypes) {
		Constructor<T>[] ctors = (Constructor<T>[]) klass.getDeclaredConstructors();

		for (Constructor<T> ctor : ctors) {
			if (Arrays.equals(ctor.getParameterTypes(), parameterTypes)) {
				return ctor;
			}
		}

		throw missingConstructor(klass);
	}
}
