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

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static java.util.Collections.newSetFromMap;

/// Static annotation utilities, should only be used internally.
///
/// Note that annotations are also looked up as meta-annotations (i.e. annotations
/// present on other annotations), so that users can create their own composed annotations.
public final class Annotations {

	/// The list of packages that should not be scanned for meta-annotations (since these packages cannot
	/// contain DbUnit+ annotations).
	private static final List<String> BLACKLISTED_PACKAGES = asList(
		"java.lang.",
		"org.junit."
	);

	/// Ensure non instantiation.
	private Annotations() {
	}

	/// Find expected annotation on method (directly present, or as a meta-annotation).
	///
	/// Note that annotations of overridden methods are not inspected.
	///
	/// @param method The method.
	/// @param annotationClass Annotation class to look for.
	/// @param <T> Type of annotation.
	/// @return Annotation if found, `null` otherwise.
	public static <T extends Annotation> T findAnnotation(Method method, Class<T> annotationClass) {
		Collection<T> annotations = findAnnotationOn(method, annotationClass);
		return annotations.isEmpty() ? null : annotations.iterator().next();
	}

	/// Find expected annotation on:
	/// - Method if annotation is defined.
	/// - Class (or its hierarchy) otherwise.
	///
	/// @param klass Class.
	/// @param method Method in given `class`, may be `null`.
	/// @param annotationClass Annotation class to look for.
	/// @param <T> Type of annotation.
	/// @return Annotation if found, `null` otherwise.
	public static <T extends Annotation> T findAnnotation(Class<?> klass, Method method, Class<T> annotationClass) {
		// First, search on method.
		if (method != null) {
			T annotation = findAnnotation(method, annotationClass);
			if (annotation != null) {
				return annotation;
			}
		}

		// Then, search on class.
		return findAnnotation(klass, annotationClass);
	}

	/// Find expected annotation on class, or a class in the hierarchy.
	///
	/// The annotation is looked up on (in this order): the class itself, its annotations
	/// (meta-annotations), its interfaces, its superclasses and, finally, its enclosing classes.
	/// The first annotation found is returned.
	///
	/// @param klass Class.
	/// @param annotationClass Annotation class to look for.
	/// @param <T> Type of annotation.
	/// @return Annotation if found, `null` otherwise.
	public static <T extends Annotation> T findAnnotation(Class<?> klass, Class<T> annotationClass) {
		Collection<T> annotations = findAnnotationOn(klass, annotationClass);
		return annotations.isEmpty() ? null : annotations.iterator().next();
	}

	/// Find all occurrences of expected annotation on class, or a class in the hierarchy.
	///
	/// The annotation is looked up on (in this order): the class itself, its annotations
	/// (meta-annotations), its interfaces, its superclasses and, finally, its enclosing classes.
	///
	/// @param klass Class.
	/// @param annotationClass Annotation class to look for.
	/// @param <T> Type of annotation.
	/// @return All annotations found (closest first), an empty list if the annotation is not found.
	public static <T extends Annotation> List<T> findAnnotations(Class<?> klass, Class<T> annotationClass) {
		return findAnnotationOn(klass, annotationClass);
	}

	/// Find all occurrences of expected annotation on method (directly present, or as meta-annotations).
	///
	/// @param method The method.
	/// @param annotationClass Annotation class to look for.
	/// @param <T> Type of annotation.
	/// @return All annotations found, an empty list if the annotation is not found.
	public static <T extends Annotation> List<T> findAnnotations(Method method, Class<T> annotationClass) {
		return findAnnotationOn(method, annotationClass);
	}

	/// Find all occurrences of expected annotation on given element.
	///
	/// Each annotation is returned only once: an [java.lang.annotation.Inherited] annotation is returned by
	/// [AnnotatedElement#getAnnotation(Class)] on a subclass, and found again when the parent class is scanned,
	/// so the second occurrence is ignored.
	///
	/// @param element Annotated element (class or method), may be `null`.
	/// @param annotationClass Annotation class to look for.
	/// @param <T> Type of annotation.
	/// @return All annotations found, an empty list if the annotation is not found.
	private static <T extends Annotation> List<T> findAnnotationOn(AnnotatedElement element, Class<T> annotationClass) {
		if (element == null) {
			return emptyList();
		}

		final List<T> results = new ArrayList<>();
		final Set<T> found = newSetFromMap(new IdentityHashMap<>());
		collectAnnotations(element, annotationClass, results, found);
		return results;
	}

	/// Collect all occurrences of expected annotation on given element, its interfaces, its
	/// parent classes and its outer classes, in this order.
	///
	/// @param element Annotated element (class or method), must not be `null`.
	/// @param annotationClass Annotation class to look for.
	/// @param results The annotations found so far, in order.
	/// @param found The annotations found so far (compared by identity), used to skip duplicates.
	/// @param <T> Type of annotation.
	private static <T extends Annotation> void collectAnnotations(AnnotatedElement element, Class<T> annotationClass, List<T> results, Set<T> found) {
		// Is it directly present (or inherited)?
		addIfAbsent(element.getAnnotation(annotationClass), results, found);

		// Search for meta-annotation
		for (Annotation candidate : element.getAnnotations()) {
			Class<? extends Annotation> candidateAnnotationType = candidate.annotationType();
			if (shouldScan(candidateAnnotationType)) {
				addIfAbsent(findAnnotation(candidateAnnotationType, annotationClass), results, found);
			}
		}

		if (element instanceof Class) {
			Class<?> klass = (Class<?>) element;

			// Look on interfaces.
			for (Class<?> intf : klass.getInterfaces()) {
				if (shouldScan(intf)) {
					collectAnnotations(intf, annotationClass, results, found);
				}
			}

			// Go up in the class hierarchy.
			Class<?> superClass = klass.getSuperclass();
			if (shouldScan(superClass)) {
				collectAnnotations(superClass, annotationClass, results, found);
			}

			// Search in outer class.
			Class<?> declaringClass = klass.getDeclaringClass();
			if (shouldScan(declaringClass)) {
				collectAnnotations(declaringClass, annotationClass, results, found);
			}
		}
	}

	/// Add given annotation to the results, unless it is `null` or has already been found
	/// (i.e. the same annotation instance found twice).
	///
	/// @param annotation The annotation, may be `null`.
	/// @param results The annotations found so far, in order.
	/// @param found The annotations found so far (compared by identity).
	/// @param <T> Type of annotation.
	private static <T extends Annotation> void addIfAbsent(T annotation, List<T> results, Set<T> found) {
		if (annotation != null && found.add(annotation)) {
			results.add(annotation);
		}
	}

	/// Check if it is worth scanning this element (i.e. there is a chance to find useful
	/// annotations).
	///
	/// @param elementType The element class type.
	/// @return `true` if element should be scanned, `false` otherwise.
	private static boolean shouldScan(Class<?> elementType) {
		if (elementType == null) {
			return false;
		}

		String name = elementType.getName();

		for (String pkg : BLACKLISTED_PACKAGES) {
			if (name.startsWith(pkg)) {
				return false;
			}
		}

		return true;
	}
}
