/*
 * SPDX-License-Identifier: Apache-2.0
 * SPDX-FileCopyrightText: Antonio Vázquez Blanco 2023-2026
 */
package io.svdparser;

import java.math.BigInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parsers for the value types defined by the CMSIS-SVD schema.
 */
final class UtilsSchemaType {
	private static final Pattern SCALED_NON_NEGATIVE_INTEGER_PATTERN = Pattern
			.compile("\\+?(0[xX][0-9a-fA-F]+|#[01]+|[0-9]+)([kKmMgGtT])?");
	private static final int SCALED_NON_NEGATIVE_INTEGER_MAX_BITS = 64;

	private UtilsSchemaType() {
	}

	/**
	 * Parse a CMSIS-SVD {@code scaledNonNegativeInteger} value.
	 * <p>
	 * The value may be decimal, hexadecimal prefixed with {@code 0x}/{@code 0X},
	 * or binary prefixed with {@code #}. An optional leading {@code +} is
	 * accepted. The value may also end in a magnitude suffix: {@code k} or
	 * {@code K} (2^10), {@code m} or {@code M} (2^20), {@code g} or {@code G}
	 * (2^30), or {@code t} or {@code T} (2^40).
	 * <p>
	 * The schema sets no upper limit on the value, so the result is returned as a
	 * {@link BigInteger} and is never negative. Values wider than 64 bits are
	 * rejected, as no SVD quantity is wider than that. Callers are expected to
	 * narrow the result to the range of the element they are parsing.
	 *
	 * @param value The SVD text value.
	 * @return The parsed numeric value, with any scale suffix applied.
	 * @throws SvdParserException if the value is null, malformed, or does not fit
	 *                            in 64 bits once the scale suffix is applied.
	 */
	static BigInteger parseScaledNonNegativeInteger(String value) throws SvdParserException {
		if (value == null)
			throw new SvdParserException("Cannot parse a null scaledNonNegativeInteger value!");

		Matcher matcher = SCALED_NON_NEGATIVE_INTEGER_PATTERN.matcher(value.trim());
		if (!matcher.matches())
			throw new SvdParserException("Invalid scaledNonNegativeInteger value: \"" + value + "\"");

		String number = matcher.group(1);
		int scaleShift = 0;
		String suffix = matcher.group(2);
		if (suffix != null) {
			switch (suffix.charAt(0)) {
			case 'k':
			case 'K':
				scaleShift = 10;
				break;
			case 'm':
			case 'M':
				scaleShift = 20;
				break;
			case 'g':
			case 'G':
				scaleShift = 30;
				break;
			case 't':
			case 'T':
				scaleShift = 40;
				break;
			}
		}

		int radix = 10;
		if (number.startsWith("#")) {
			radix = 2;
			number = number.substring(1);
		} else if (number.startsWith("0x") || number.startsWith("0X")) {
			radix = 16;
			number = number.substring(2);
		}

		// The pattern only lets through digits that are valid for the radix, so the
		// conversion itself cannot fail; only the range has to be checked.
		BigInteger parsed = new BigInteger(number, radix).shiftLeft(scaleShift);
		if (parsed.bitLength() > SCALED_NON_NEGATIVE_INTEGER_MAX_BITS)
			throw new SvdParserException("scaledNonNegativeInteger value out of range: \"" + value + "\"");
		return parsed;
	}
}
