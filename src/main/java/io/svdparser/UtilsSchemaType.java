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
	private static final Pattern ENUMERATED_VALUE_DATA_TYPE_PATTERN = Pattern
			.compile("\\+?(?:0[xX](?<hex>[0-9a-fA-F]+)|(?:#|0b)(?<bin>[01xX]+)|(?<dec>[0-9]+))");
	private static final Pattern BIT_RANGE_TYPE_PATTERN = Pattern.compile("\\[([0-6]?[0-9]):([0-6]?[0-9])\\]");

	// No SVD quantity is wider than this, so wider values are rejected.
	private static final int MAX_BITS = 64;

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
		if (parsed.bitLength() > MAX_BITS)
			throw new SvdParserException("scaledNonNegativeInteger value out of range: \"" + value + "\"");
		return parsed;
	}

	/**
	 * A number in which some bits may be marked as don't-care. It stands for every
	 * number that agrees with {@code value} on the bits that are not set in
	 * {@code dontCareMask}.
	 *
	 * @param value        The number, with every don't-care bit as 0.
	 * @param dontCareMask A mask with a 1 at every don't-care bit; zero when the
	 *                     number is fully specified.
	 */
	record MaskedValue(BigInteger value, BigInteger dontCareMask) {
	}

	/**
	 * Parse a CMSIS-SVD {@code enumeratedValueDataType} value.
	 * <p>
	 * The value may be decimal, hexadecimal prefixed with {@code 0x}/{@code 0X},
	 * or binary prefixed with {@code #} or {@code 0b}. An optional leading
	 * {@code +} is accepted. A binary value may use {@code x} or {@code X} in
	 * place of a digit to mark that bit as don't-care.
	 * <p>
	 * Values wider than 64 bits are rejected.
	 *
	 * @param value The SVD text value.
	 * @return The parsed number and the mask of its don't-care bits.
	 * @throws SvdParserException if the value is null, malformed, or does not fit
	 *                            in 64 bits.
	 */
	static MaskedValue parseEnumeratedValueDataType(String value) throws SvdParserException {
		if (value == null)
			throw new SvdParserException("Cannot parse a null enumeratedValueDataType value!");

		Matcher matcher = ENUMERATED_VALUE_DATA_TYPE_PATTERN.matcher(value.trim());
		if (!matcher.matches())
			throw new SvdParserException("Invalid enumeratedValueDataType value: \"" + value + "\"");

		// As above, the pattern only lets through digits that are valid for the
		// radix, so only the range has to be checked.
		BigInteger parsed;
		BigInteger dontCareMask = BigInteger.ZERO;
		if (matcher.group("hex") != null) {
			parsed = new BigInteger(matcher.group("hex"), 16);
		} else if (matcher.group("bin") != null) {
			String digits = matcher.group("bin");
			parsed = new BigInteger(digits.replaceAll("[xX]", "0"), 2);
			dontCareMask = new BigInteger(digits.replace('1', '0').replaceAll("[xX]", "1"), 2);
		} else {
			parsed = new BigInteger(matcher.group("dec"), 10);
		}

		if (parsed.bitLength() > MAX_BITS || dontCareMask.bitLength() > MAX_BITS)
			throw new SvdParserException("enumeratedValueDataType value out of range: \"" + value + "\"");
		return new MaskedValue(parsed, dontCareMask);
	}

	/**
	 * Parse an XML Schema {@code boolean} value, which is the type of every
	 * CMSIS-SVD boolean element.
	 * <p>
	 * The value is one of {@code true}, {@code false}, {@code 1} or {@code 0},
	 * in lower case.
	 *
	 * @param value The SVD text value.
	 * @return The parsed boolean value.
	 * @throws SvdParserException if the value is null or malformed.
	 */
	static boolean parseBoolean(String value) throws SvdParserException {
		if (value == null)
			throw new SvdParserException("Cannot parse a null boolean value!");

		switch (value.trim()) {
		case "true":
		case "1":
			return true;
		case "false":
		case "0":
			return false;
		default:
			throw new SvdParserException("Invalid boolean value: \"" + value + "\"");
		}
	}

	/**
	 * A range of bits, from the most to the least significant one.
	 *
	 * @param msb The position of the most significant bit.
	 * @param lsb The position of the least significant bit.
	 */
	record BitRange(int msb, int lsb) {
	}

	/**
	 * Parse a CMSIS-SVD {@code bitRangeType} value, written as
	 * {@code [msb:lsb]} with bit positions of one or two decimal digits, from 0
	 * to 69.
	 *
	 * @param value The SVD text value.
	 * @return The parsed bit range.
	 * @throws SvdParserException if the value is null or malformed.
	 */
	static BitRange parseBitRangeType(String value) throws SvdParserException {
		if (value == null)
			throw new SvdParserException("Cannot parse a null bitRangeType value!");

		Matcher matcher = BIT_RANGE_TYPE_PATTERN.matcher(value.trim());
		if (!matcher.matches())
			throw new SvdParserException("Invalid bitRangeType value: \"" + value + "\"");

		return new BitRange(Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)));
	}
}
