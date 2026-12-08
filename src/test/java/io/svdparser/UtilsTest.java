/*
 * SPDX-License-Identifier: Apache-2.0
 * SPDX-FileCopyrightText: Antonio Vázquez Blanco 2023-2026
 */
package io.svdparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigInteger;

import org.junit.jupiter.api.Test;

class UtilsTest {

	private static BigInteger big(long value) {
		return BigInteger.valueOf(value);
	}

	@Test
	void testDecimalValues() throws SvdParserException {
		assertEquals(big(0), Utils.parseScaledNonNegativeInteger("0"));
		assertEquals(big(42), Utils.parseScaledNonNegativeInteger("42"));
		assertEquals(big(42), Utils.parseScaledNonNegativeInteger("+42"));

		// SVD decimals are decimal even when they have a leading zero; Java's
		// Long.decode would interpret this as octal.
		assertEquals(big(10), Utils.parseScaledNonNegativeInteger("010"));
	}

	@Test
	void testHexadecimalValues() throws SvdParserException {
		assertEquals(big(42), Utils.parseScaledNonNegativeInteger("0x2A"));
		assertEquals(big(42), Utils.parseScaledNonNegativeInteger("0X2a"));
		assertEquals(big(42), Utils.parseScaledNonNegativeInteger("+0x2A"));
	}

	@Test
	void testBinaryValues() throws SvdParserException {
		assertEquals(big(42), Utils.parseScaledNonNegativeInteger("#101010"));
		assertEquals(big(42), Utils.parseScaledNonNegativeInteger("+#101010"));
	}

	@Test
	void testScaledValues() throws SvdParserException {
		assertEquals(big(1L << 10), Utils.parseScaledNonNegativeInteger("1k"));
		assertEquals(big(1L << 10), Utils.parseScaledNonNegativeInteger("1K"));
		assertEquals(big(2L << 20), Utils.parseScaledNonNegativeInteger("2m"));
		assertEquals(big(3L << 30), Utils.parseScaledNonNegativeInteger("3G"));
		assertEquals(big(1L << 40), Utils.parseScaledNonNegativeInteger("1T"));

		assertEquals(big(1L << 11), Utils.parseScaledNonNegativeInteger("#10k"));
		assertEquals(big(16L << 10), Utils.parseScaledNonNegativeInteger("0x10k"));
	}

	@Test
	void testWhitespaceIsIgnored() throws SvdParserException {
		assertEquals(big(42), Utils.parseScaledNonNegativeInteger("  42  "));
		assertEquals(big(42), Utils.parseScaledNonNegativeInteger("\n#101010\t"));
	}

	@Test
	void testInvalidValues() {
		assertThrows(SvdParserException.class, () -> Utils.parseScaledNonNegativeInteger(null));
		assertThrows(SvdParserException.class, () -> Utils.parseScaledNonNegativeInteger(""));
		assertThrows(SvdParserException.class, () -> Utils.parseScaledNonNegativeInteger("  "));
		assertThrows(SvdParserException.class, () -> Utils.parseScaledNonNegativeInteger("-1"));
		assertThrows(SvdParserException.class, () -> Utils.parseScaledNonNegativeInteger("++1"));
		assertThrows(SvdParserException.class, () -> Utils.parseScaledNonNegativeInteger("0x"));
		assertThrows(SvdParserException.class, () -> Utils.parseScaledNonNegativeInteger("#"));
		assertThrows(SvdParserException.class, () -> Utils.parseScaledNonNegativeInteger("12x"));
		assertThrows(SvdParserException.class, () -> Utils.parseScaledNonNegativeInteger("1.5"));
		assertThrows(SvdParserException.class, () -> Utils.parseScaledNonNegativeInteger("1kk"));
		assertThrows(SvdParserException.class, () -> Utils.parseScaledNonNegativeInteger("0xGG"));
		assertThrows(SvdParserException.class, () -> Utils.parseScaledNonNegativeInteger("0b101"));
		assertThrows(SvdParserException.class, () -> Utils.parseScaledNonNegativeInteger("#102"));
	}

	@Test
	void testLargeValuesAreNeverNegative() throws SvdParserException {
		BigInteger max = BigInteger.ONE.shiftLeft(64).subtract(BigInteger.ONE);

		assertEquals(big(Long.MAX_VALUE), Utils.parseScaledNonNegativeInteger("0x7FFFFFFFFFFFFFFF"));

		// Values of 2^63 and above do not fit in a signed long; they must come back
		// as positive numbers rather than wrap around.
		assertEquals(BigInteger.ONE.shiftLeft(63), Utils.parseScaledNonNegativeInteger("0x8000000000000000"));
		assertEquals(max, Utils.parseScaledNonNegativeInteger("0xFFFFFFFFFFFFFFFF"));
		assertEquals(max, Utils.parseScaledNonNegativeInteger("18446744073709551615"));

		// The scale suffix is applied before the range check: (2^24 - 1) * 2^40.
		assertEquals(big((1L << 24) - 1).shiftLeft(40), Utils.parseScaledNonNegativeInteger("16777215T"));
	}

	@Test
	void testOutOfRangeValues() {
		assertThrows(SvdParserException.class,
				() -> Utils.parseScaledNonNegativeInteger("0x10000000000000000"));
		assertThrows(SvdParserException.class,
				() -> Utils.parseScaledNonNegativeInteger("18446744073709551616"));
		assertThrows(SvdParserException.class,
				() -> Utils.parseScaledNonNegativeInteger("0xFFFFFFFFFFFFFFFFT"));

		// 2^24 * 2^40 is exactly 2^64, one past the largest accepted value.
		assertThrows(SvdParserException.class,
				() -> Utils.parseScaledNonNegativeInteger("16777216T"));
	}

	/**
	 * Literals taken verbatim from files in the cmsis-svd-data collection
	 * (https://github.com/cmsis-svd/cmsis-svd-data). The comment on each line
	 * names the file and the element the literal was found in.
	 */
	@Test
	void testRealWorldValues() throws SvdParserException {
		// STMicro/STM32U585.svd, baseAddress: upper case hexadecimal prefix.
		assertEquals(big(0x50021000L), Utils.parseScaledNonNegativeInteger("0X50021000"));

		// Fujitsu/S6E2CC.svd, lsb: not a valid octal number.
		assertEquals(big(9), Utils.parseScaledNonNegativeInteger("09"));

		// STMicro/STM32F765.svd, resetValue: decimal despite the leading zeros.
		assertEquals(big(10), Utils.parseScaledNonNegativeInteger("00000010"));

		// Renesas/R7FA6M3AH.svd, writeConstraint range minimum: binary.
		assertEquals(big(19), Utils.parseScaledNonNegativeInteger("#010011"));

		// Infineon/TLE987x.svd, resetMask: 32 binary digits.
		assertEquals(big(0xFFFFFC00L),
				Utils.parseScaledNonNegativeInteger("#11111111111111111111110000000000"));

		// SiliconLabs/Series2/ZGM23/ZGM230SA27HGN.svd, resetMask: 2^32 - 1 in
		// decimal.
		assertEquals(big(0xFFFFFFFFL), Utils.parseScaledNonNegativeInteger("4294967295"));

		// STMicro/STM32L15xxE.svd, addressOffset: does not fit in a signed int.
		assertEquals(big(0xFFFFFC4CL), Utils.parseScaledNonNegativeInteger("0xFFFFFC4C"));

		// Toshiba/M369.svd, resetValue: does not fit in a signed long.
		assertEquals(BigInteger.ONE.shiftLeft(64).subtract(big(15)),
				Utils.parseScaledNonNegativeInteger("0xfffffffffffffff1"));
	}
}
