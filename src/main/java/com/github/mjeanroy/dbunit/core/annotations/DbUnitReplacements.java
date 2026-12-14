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

package com.github.mjeanroy.dbunit.core.annotations;

import com.github.mjeanroy.dbunit.core.replacement.ReplacementsProvider;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/// Annotation that defines the list of [com.github.mjeanroy.dbunit.core.replacement.Replacements]
/// to use during test suite: replacements are applied to datasets before they are loaded into the database
/// (for example, to replace `[NULL]` with a `null` value).
///
/// This annotation can be used on a class (i.e. test class).
///
/// These replacements are created by given [#providers()] (note that these providers must have a
/// no-argument constructor, that should be public).
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Target(ElementType.TYPE)
@Inherited
public @interface DbUnitReplacements {

	/// The list of providers to use.
	///
	/// @return Providers.
	Class<? extends ReplacementsProvider>[] providers();

	/// A flag indicating if given annotation should be merged with "parent" annotations. For example, a class can
	/// define additional replacements providers to the ones defined by its superclass.
	///
	/// The default value is `false`, this means that the providers for the annotated class
	/// will **shadow** and effectively replace any providers defined by superclasses.
	///
	/// If `true`, this means that an annotated class will **inherit**
	/// the providers defined by test superclasses (or meta-annotations).
	///
	/// @return The inherit flag value.
	boolean inherit() default false;
}
