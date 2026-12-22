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

import com.github.mjeanroy.dbunit.commons.lang.ToStringBuilder;
import com.github.mjeanroy.dbunit.json.JsonsFactory;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import static com.github.mjeanroy.dbunit.commons.lang.PreConditions.notNull;
import static com.github.mjeanroy.dbunit.commons.lang.Strings.trimToNull;

/// Immutable value object representing a single column name and its value.
///
/// Getters convert the value to the requested type when possible: numeric getters accept any
/// [Number] value (with possible narrowing or loss of precision), [#getString()] accepts any value
/// (using its `toString` representation), and other getters require a value of the exact type.
public final class DataSetBuilderRowValue {

	/// The column name.
	private final String columnName;

	/// Column value.
	private final Object value;

	/// A binder used to serialize input value to a value
	/// supported by DbUnit [org.dbunit.dataset.Column].
	private final Binder<?, ?> binder;

	/// Create value.
	///
	/// @param columnName Column name (trimmed).
	/// @param value Column value, may be `null`.
	/// @param binder Binder used to convert value to a value supported by DbUnit.
	/// @throws NullPointerException If `columnName` is `null` or blank, or if `binder` is `null`.
	DataSetBuilderRowValue(String columnName, Object value, Binder<?, ?> binder) {
		this.columnName = notNull(trimToNull(columnName), "Column name must not be empty");
		this.binder = notNull(binder, "Binder must not be null");
		this.value = value;
	}

	/// Returns the column name.
	///
	/// @return Column name (never `null` or blank).
	public String getColumnName() {
		return columnName;
	}

	/// Returns the stored value for this column.
	///
	/// @return Value (may be `null`).
	public Object getValue() {
		return value;
	}

	/// Get value to bind to DbUnit [org.dbunit.dataset.Column].
	///
	/// @return Value to bind to (may be `null`).
	@SuppressWarnings("unchecked")
	Object bindValue() {
		return value == null ? null : ((Binder<Object, Object>) binder).bindTo(value);
	}

	/// Get [Short] value.
	///
	/// @return Value (may be `null`).
	/// @throws UnsupportedOperationException If current value cannot be converted to [Short].
	public Short getShort() {
		Number nb = getValueAs(Number.class);
		return nb == null ? null : nb.shortValue();
	}

	/// Get [Integer] value.
	///
	/// @return Value (may be `null`).
	/// @throws UnsupportedOperationException If current value cannot be converted to [Integer].
	public Integer getInteger() {
		Number nb = getValueAs(Number.class);
		return nb == null ? null : nb.intValue();
	}

	/// Get [Long] value.
	///
	/// @return Value (may be `null`).
	/// @throws UnsupportedOperationException If current value cannot be converted to [Long].
	public Long getLong() {
		Number nb = getValueAs(Number.class);
		return nb == null ? null : nb.longValue();
	}

	/// Get [Float] value.
	///
	/// @return Value (may be `null`).
	/// @throws UnsupportedOperationException If current value cannot be converted to [Float].
	public Float getFloat() {
		Number nb = getValueAs(Number.class);
		return nb == null ? null : nb.floatValue();
	}

	/// Get [Double] value.
	///
	/// @return Value (may be `null`).
	/// @throws UnsupportedOperationException If current value cannot be converted to [Double].
	public Double getDouble() {
		Number nb = getValueAs(Number.class);
		return nb == null ? null : nb.doubleValue();
	}

	/// Get [Boolean] value.
	///
	/// @return Value (may be `null`).
	/// @throws UnsupportedOperationException If current value cannot be converted to [Boolean].
	public Boolean getBoolean() {
		return getValueAs(Boolean.class);
	}

	/// Get [String] value, i.e. the `toString` representation of the value.
	///
	/// @return Value (may be `null`).
	public String getString() {
		Object o = getValueAs(Object.class);
		return o == null ? null : o.toString();
	}

	/// Get [BigInteger] value (note that the fractional part, if any, is discarded).
	///
	/// @return Value (may be `null`).
	/// @throws UnsupportedOperationException If current value cannot be converted to [BigInteger].
	public BigInteger getBigInteger() {
		Number nb = getValueAs(Number.class);

		if (nb == null) {
			return null;
		}

		if (nb instanceof BigInteger) {
			return (BigInteger) nb;
		}

		return toBigDecimal(nb).toBigInteger();
	}

	/// Get [BigDecimal] value (note that integral numbers are converted exactly, other
	/// non-[BigDecimal] numbers are converted using their `double` value).
	///
	/// @return Value (may be `null`).
	/// @throws UnsupportedOperationException If current value cannot be converted to [BigDecimal].
	public BigDecimal getBigDecimal() {
		Number nb = getValueAs(Number.class);
		return nb == null ? null : toBigDecimal(nb);
	}

	/// Get [Date] value.
	///
	/// @return Value (may be `null`).
	/// @throws UnsupportedOperationException If current value cannot be converted to [Date].
	public Date getDate() {
		return getValueAs(Date.class);
	}

	/// Get [OffsetDateTime] value.
	///
	/// @return Value (may be `null`).
	/// @throws UnsupportedOperationException If current value cannot be converted to [OffsetDateTime].
	public OffsetDateTime getOffsetDateTime() {
		return getValueAs(OffsetDateTime.class);
	}

	/// Get [LocalDateTime] value.
	///
	/// @return Value (may be `null`).
	/// @throws UnsupportedOperationException If current value cannot be converted to [LocalDateTime].
	public LocalDateTime getLocalDateTime() {
		return getValueAs(LocalDateTime.class);
	}

	/// Get [ZonedDateTime] value.
	///
	/// @return Value (may be `null`).
	/// @throws UnsupportedOperationException If current value cannot be converted to [ZonedDateTime].
	public ZonedDateTime getZonedDateTime() {
		return getValueAs(ZonedDateTime.class);
	}

	/// Get [LocalDate] value.
	///
	/// @return Value (may be `null`).
	/// @throws UnsupportedOperationException If current value cannot be converted to [LocalDate].
	public LocalDate getLocalDate() {
		return getValueAs(LocalDate.class);
	}

	/// Get [UUID] value.
	///
	/// @return Value (may be `null`).
	/// @throws UnsupportedOperationException If current value cannot be converted to [UUID].
	public UUID getUUID() {
		return getValueAs(UUID.class);
	}

	/// Convert number to [BigDecimal], without any loss of precision for integral numbers.
	///
	/// @param nb The number.
	/// @return The [BigDecimal] value.
	private static BigDecimal toBigDecimal(Number nb) {
		if (nb instanceof BigDecimal) {
			return (BigDecimal) nb;
		}

		if (nb instanceof BigInteger) {
			return new BigDecimal((BigInteger) nb);
		}

		if (nb instanceof Byte || nb instanceof Short || nb instanceof Integer || nb instanceof Long) {
			return BigDecimal.valueOf(nb.longValue());
		}

		return BigDecimal.valueOf(nb.doubleValue());
	}

	/// Get value as an instance of given class.
	///
	/// @param klass Expected class.
	/// @param <T> Expected type.
	/// @return Value (may be `null`).
	/// @throws UnsupportedOperationException If value is not an instance of `klass`.
	@SuppressWarnings("unchecked")
	private <T> T getValueAs(Class<T> klass) {
		if (value == null) {
			return null;
		}

		Class<?> valueClass = value.getClass();
		if (klass != valueClass && !klass.isAssignableFrom(valueClass)) {
			throw new UnsupportedOperationException(
				"Cannot cast value '" + valueClass.getName() + "(" + value + ")' as '" + klass.getName() + "'"
			);
		}

		return (T) value;
	}

	@Override
	public boolean equals(Object o) {
		if (o == this) {
			return true;
		}

		if (o instanceof DataSetBuilderRowValue) {
			DataSetBuilderRowValue that = (DataSetBuilderRowValue) o;
			return Objects.equals(columnName, that.columnName)
				&& Objects.equals(value, that.value)
				&& Objects.equals(binder, that.binder);
		}

		return false;
	}

	@Override
	public int hashCode() {
		return Objects.hash(columnName, value, binder);
	}

	@Override
	public String toString() {
		return ToStringBuilder.create(this)
			.append("columnName", columnName)
			.append("value", value)
			.append("binder", binder.getClass().getName())
			.build();
	}

	/// Binder, used to convert a value to a value supported by DbUnit.
	///
	/// @param <T> Type of input values.
	/// @param <U> Type of output values.
	interface Binder<T, U> {

		/// Convert given value.
		///
		/// @param input Input value.
		/// @return Output value.
		U bindTo(T input);
	}

	/// Binder returning input value unchanged.
	private static final class IdentityBinder implements Binder<Object, Object> {
		@Override
		public Object bindTo(Object input) {
			return input;
		}

		@Override
		public String toString() {
			return ToStringBuilder.create(this).build();
		}
	}

	/// Binder converting [OffsetDateTime] to [Date].
	private static final class OffsetDateTimeBinder implements Binder<OffsetDateTime, Date> {
		@Override
		public Date bindTo(OffsetDateTime input) {
			if (input == null) {
				return null;
			}

			Instant instant = input.toInstant();
			return Date.from(instant);
		}

		@Override
		public String toString() {
			return ToStringBuilder.create(this).build();
		}
	}

	/// Binder converting [LocalDateTime] to [Date], using the system default time zone.
	private static final class LocalDateTimeBinder implements Binder<LocalDateTime, Date> {
		@Override
		public Date bindTo(LocalDateTime input) {
			if (input == null) {
				return null;
			}

			return Date.from(
				input.atZone(ZoneId.systemDefault()).toInstant()
			);
		}

		@Override
		public String toString() {
			return ToStringBuilder.create(this).build();
		}
	}

	/// Binder converting [ZonedDateTime] to [Date].
	private static final class ZonedDateTimeBinder implements Binder<ZonedDateTime, Date> {
		@Override
		public Date bindTo(ZonedDateTime input) {
			if (input == null) {
				return null;
			}

			return Date.from(
				input.toInstant()
			);
		}

		@Override
		public String toString() {
			return ToStringBuilder.create(this).build();
		}
	}

	/// Binder converting [LocalDate] to [Date] (at start of day), using the system default time zone.
	private static final class LocalDateBinder implements Binder<LocalDate, Date> {
		@Override
		public Date bindTo(LocalDate input) {
			if (input == null) {
				return null;
			}

			return Date.from(
				input.atStartOfDay(ZoneId.systemDefault()).toInstant()
			);
		}

		@Override
		public String toString() {
			return ToStringBuilder.create(this).build();
		}
	}

	/// Binder serializing any value to a JSON string.
	private static final class JsonBinder implements Binder<Object, String> {
		@Override
		public String bindTo(Object input) {
			if (input == null) {
				return null;
			}

			return JsonsFactory.createDefaultSerializer().writeToString(
				input
			);
		}

		@Override
		public String toString() {
			return ToStringBuilder.create(this).build();
		}
	}

	/// Identity binder instance.
	private static final Binder<Object, Object> IDENTITY_BINDER = new IdentityBinder();
	/// [OffsetDateTime] binder instance.
	private static final Binder<OffsetDateTime, Date> OFFSET_DATE_TIME_BINDER = new OffsetDateTimeBinder();
	/// [LocalDateTime] binder instance.
	private static final Binder<LocalDateTime, Date> LOCALE_DATE_TIME_BINDER = new LocalDateTimeBinder();
	/// [ZonedDateTime] binder instance.
	private static final Binder<ZonedDateTime, Date> ZONED_DATE_TIME_BINDER = new ZonedDateTimeBinder();
	/// [LocalDate] binder instance.
	private static final Binder<LocalDate, Date> LOCALE_DATE_BINDER = new LocalDateBinder();
	/// JSON binder instance.
	private static final Binder<Object, String> JSON_BINDER = new JsonBinder();

	/// Binders, indexed by value type.
	private static final Map<Class<?>, Binder<?, ?>> binders;
	static {
		binders = new HashMap<>();

		// Default binders
		binders.put(Short.class, IDENTITY_BINDER);
		binders.put(Integer.class, IDENTITY_BINDER);
		binders.put(Long.class, IDENTITY_BINDER);
		binders.put(Float.class, IDENTITY_BINDER);
		binders.put(Double.class, IDENTITY_BINDER);
		binders.put(BigInteger.class, IDENTITY_BINDER);
		binders.put(BigDecimal.class, IDENTITY_BINDER);
		binders.put(Boolean.class, IDENTITY_BINDER);
		binders.put(String.class, IDENTITY_BINDER);
		binders.put(UUID.class, IDENTITY_BINDER);
		binders.put(Date.class, IDENTITY_BINDER);

		// Custom binders for types that are not supported natively
		// by DBUnit.
		binders.put(OffsetDateTime.class, OFFSET_DATE_TIME_BINDER);
		binders.put(LocalDateTime.class, LOCALE_DATE_TIME_BINDER);
		binders.put(ZonedDateTime.class, ZONED_DATE_TIME_BINDER);
		binders.put(LocalDate.class, LOCALE_DATE_BINDER);
	}

	/// Get binder associated with given value type.
	///
	/// @param value Value.
	/// @return The binder.
	/// @throws UnsupportedOperationException If value type is not supported.
	static Binder<?, ?> binder(Object value) {
		if (value == null) {
			return IDENTITY_BINDER;
		}

		if (binders.containsKey(value.getClass())) {
			return binders.get(value.getClass());
		}

		throw new UnsupportedOperationException(
			"Unsupported value type: " + value.getClass().getName()
		);
	}

	/// Get JSON binder.
	///
	/// @return JSON binder.
	static Binder<?, ?> jsonBinder() {
		return JSON_BINDER;
	}
}
