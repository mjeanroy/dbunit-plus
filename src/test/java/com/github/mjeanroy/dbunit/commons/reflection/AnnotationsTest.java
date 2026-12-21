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

import org.junit.jupiter.api.Test;

import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.reflect.Method;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AnnotationsTest {

	@Test
	void it_should_find_annotation_on_class() {
		Class<TestClassAnnotation> klass = TestClassAnnotation.class;
		TestAnnotation annotation = Annotations.findAnnotation(klass, TestAnnotation.class);

		assertThat(annotation).isNotNull();
		assertThat(annotation.value()).isEqualTo("TestClassAnnotation");
	}

	@Test
	void it_should_find_annotation_on_meta_annotation() {
		Class<TestClassMetaAnnotated> klass = TestClassMetaAnnotated.class;
		TestAnnotation annotation = Annotations.findAnnotation(klass, TestAnnotation.class);

		assertThat(annotation).isNotNull();
		assertThat(annotation.value()).isEqualTo("MetaAnnotation");
	}

	@Test
	void it_should_find_annotation_on_interface() {
		Class<TestClassAnnotatedOnInterface> klass = TestClassAnnotatedOnInterface.class;
		TestAnnotation annotation = Annotations.findAnnotation(klass, TestAnnotation.class);

		assertThat(annotation).isNotNull();
		assertThat(annotation.value()).isEqualTo("InterfaceAnnotated");
	}

	@Test
	void it_should_find_annotation_on_super_class() {
		Class<TestClassAnnotationChild> klass = TestClassAnnotationChild.class;
		TestAnnotation annotation = Annotations.findAnnotation(klass, TestAnnotation.class);

		assertThat(annotation).isNotNull();
		assertThat(annotation.value()).isEqualTo("TestClassAnnotation");
	}

	@Test
	void it_should_find_annotation_on_class_if_method_is_not_annotated() throws Exception {
		Class<TestClassAnnotation> klass = TestClassAnnotation.class;
		Method method = klass.getMethod("method1");
		TestAnnotation annotation = Annotations.findAnnotation(klass, method, TestAnnotation.class);

		assertThat(annotation).isNotNull();
		assertThat(annotation.value()).isEqualTo("TestClassAnnotation");
	}

	@Test
	void it_should_find_annotation_on_super_class_if_method_is_not_annotated() throws Exception {
		Class<TestClassAnnotationChild> klass = TestClassAnnotationChild.class;
		Method method = klass.getMethod("method1");
		TestAnnotation annotation = Annotations.findAnnotation(klass, method, TestAnnotation.class);

		assertThat(annotation).isNotNull();
		assertThat(annotation.value()).isEqualTo("TestClassAnnotation");
	}

	@Test
	void it_should_find_annotation_on_method() throws Exception {
		Method method = TestClassAnnotation.class.getDeclaredMethod("method2");
		TestAnnotation annotation = Annotations.findAnnotation(method, TestAnnotation.class);

		assertThat(annotation).isNotNull();
		assertThat(annotation.value()).isEqualTo("method2");
	}

	@Test
	void it_should_not_find_annotation_on_method() throws Exception {
		Method method = TestClassWithoutAnnotation.class.getMethod("method1");
		TestAnnotation annotation = Annotations.findAnnotation(method, TestAnnotation.class);

		assertThat(annotation).isNull();
	}

	@Test
	void it_should_find_annotation_directly_on_method() throws Exception {
		Class<TestClassAnnotation> klass = TestClassAnnotation.class;
		Method method = klass.getDeclaredMethod("method2");
		TestAnnotation annotation = Annotations.findAnnotation(klass, method, TestAnnotation.class);

		assertThat(annotation).isNotNull();
		assertThat(annotation.value()).isEqualTo("method2");
	}

	@Test
	void it_should_not_find_annotation_nor_on_method_nor_on_class() throws Exception {
		Class<TestClassWithoutAnnotation> klass = TestClassWithoutAnnotation.class;
		Method method = klass.getMethod("method1");
		TestAnnotation annotation = Annotations.findAnnotation(TestClassWithoutAnnotation.class, method, TestAnnotation.class);

		assertThat(annotation).isNull();
	}

	@Test
	void it_should_find_all_annotation_starting_from_class() {
		Class<TestClassWithMultipleAnnotations> klass = TestClassWithMultipleAnnotations.class;
		List<TestAnnotation> annotations = Annotations.findAnnotations(klass, TestAnnotation.class);

		assertThat(annotations).hasSize(4);
		assertThat(annotations.get(0).value()).isEqualTo("TestClassWithMultipleAnnotations");
		assertThat(annotations.get(1).value()).isEqualTo("MetaAnnotation");
		assertThat(annotations.get(2).value()).isEqualTo("InterfaceAnnotated");
		assertThat(annotations.get(3).value()).isEqualTo("TestClassAnnotation");
	}

	@Test
	void it_should_find_annotation_on_outer_class() {
		Class<TestClassWithInnerClass.InnerClass> klass = TestClassWithInnerClass.InnerClass.class;
		List<TestAnnotation> annotations = Annotations.findAnnotations(klass, TestAnnotation.class);

		assertThat(annotations).hasSize(4);
		assertThat(annotations.get(0).value()).isEqualTo("TestClassWithMultipleAnnotations");
		assertThat(annotations.get(1).value()).isEqualTo("MetaAnnotation");
		assertThat(annotations.get(2).value()).isEqualTo("InterfaceAnnotated");
		assertThat(annotations.get(3).value()).isEqualTo("TestClassAnnotation");
	}

	@Test
	void it_should_not_return_inherited_annotation_twice() {
		// An inherited annotation is the same instance on the subclass and on the parent class.
		assertThat(InheritedChild.class.getAnnotation(InheritedTestAnnotation.class)).isSameAs(
			InheritedBase.class.getAnnotation(InheritedTestAnnotation.class)
		);

		assertThat(Annotations.findAnnotations(InheritedChild.class, InheritedTestAnnotation.class))
			.extracting(InheritedTestAnnotation::value)
			.containsExactly("InheritedBase", "InheritedRoot");

		assertThat(Annotations.findAnnotations(InheritedGrandChild.class, InheritedTestAnnotation.class))
			.extracting(InheritedTestAnnotation::value)
			.containsExactly("InheritedBase", "InheritedRoot");
	}

	@Test
	void it_should_find_parent_class_annotation_before_interface_annotation() {
		Class<InheritedChildWithInterface> klass = InheritedChildWithInterface.class;

		assertThat(Annotations.findAnnotation(klass, InheritedTestAnnotation.class).value()).isEqualTo("InheritedBase");
		assertThat(Annotations.findAnnotations(klass, InheritedTestAnnotation.class))
			.extracting(InheritedTestAnnotation::value)
			.containsExactly("InheritedBase", "InheritedInterface", "InheritedRoot");
	}

	// == Fixtures

	@Retention(RetentionPolicy.RUNTIME)
	@interface TestAnnotation {
		String value();
	}

	@Retention(RetentionPolicy.RUNTIME)
	@Inherited
	@interface InheritedTestAnnotation {
		String value();
	}

	@InheritedTestAnnotation("InheritedRoot")
	private static class InheritedRoot {
	}

	@InheritedTestAnnotation("InheritedBase")
	private static class InheritedBase extends InheritedRoot {
	}

	private static class InheritedChild extends InheritedBase {
	}

	private static class InheritedGrandChild extends InheritedChild {
	}

	@InheritedTestAnnotation("InheritedInterface")
	private interface InheritedInterface {
	}

	private static class InheritedChildWithInterface extends InheritedBase implements InheritedInterface {
	}

	@Retention(RetentionPolicy.RUNTIME)
	@TestAnnotation("MetaAnnotation")
	@interface MetaAnnotation {
	}

	@TestAnnotation("InterfaceAnnotated")
	interface InterfaceAnnotated {
	}

	@SuppressWarnings("unused")
	@TestAnnotation("TestClassAnnotation")
	public static class TestClassAnnotation {

		@TestAnnotation("i1")
		private static int i1;

		private static int i2;

		@MetaAnnotation
		private static int i3;

		@TestAnnotation("m1")
		public static void m1() {
		}

		public static void m2() {
		}

		@MetaAnnotation
		public static void m3() {
		}

		public void method1() {
		}

		@TestAnnotation("method2")
		void method2() {
		}
	}

	private class TestClassAnnotationChild extends TestClassAnnotation {
	}

	@MetaAnnotation
	private class TestClassMetaAnnotated {
	}

	private class TestClassAnnotatedOnInterface implements InterfaceAnnotated {
	}

	@TestAnnotation("TestClassWithMultipleAnnotations")
	@MetaAnnotation
	private class TestClassWithMultipleAnnotations extends TestClassAnnotation implements InterfaceAnnotated {
	}

	@SuppressWarnings("unused")
	private static class TestClassWithoutAnnotation {
		public void method1() {
		}
	}

	@TestAnnotation("TestClassWithMultipleAnnotations")
	@MetaAnnotation
	private class TestClassWithInnerClass extends TestClassAnnotation implements InterfaceAnnotated {
		private class InnerClass {
		}
	}
}
