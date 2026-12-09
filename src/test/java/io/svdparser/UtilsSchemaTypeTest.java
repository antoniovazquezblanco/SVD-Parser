/*
 * SPDX-License-Identifier: Apache-2.0
 * SPDX-FileCopyrightText: Antonio Vázquez Blanco 2023-2026
 */
package io.svdparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigInteger;

import org.junit.jupiter.api.Test;

class UtilsSchemaTypeTest {

	private static BigInteger big(long value) {
		return BigInteger.valueOf(value);
	}

	private static UtilsSchemaType.MaskedValue masked(long value, long dontCareMask) {
		return new UtilsSchemaType.MaskedValue(big(value), big(dontCareMask));
	}

	@Test
	void testDecimalValues() throws SvdParserException {
		assertEquals(big(0), UtilsSchemaType.parseScaledNonNegativeInteger("0"));
		assertEquals(big(42), UtilsSchemaType.parseScaledNonNegativeInteger("42"));
		assertEquals(big(42), UtilsSchemaType.parseScaledNonNegativeInteger("+42"));

		// SVD decimals are decimal even when they have a leading zero; Java's
		// Long.decode would interpret this as octal.
		assertEquals(big(10), UtilsSchemaType.parseScaledNonNegativeInteger("010"));
	}

	@Test
	void testHexadecimalValues() throws SvdParserException {
		assertEquals(big(42), UtilsSchemaType.parseScaledNonNegativeInteger("0x2A"));
		assertEquals(big(42), UtilsSchemaType.parseScaledNonNegativeInteger("0X2a"));
		assertEquals(big(42), UtilsSchemaType.parseScaledNonNegativeInteger("+0x2A"));
	}

	@Test
	void testBinaryValues() throws SvdParserException {
		assertEquals(big(42), UtilsSchemaType.parseScaledNonNegativeInteger("#101010"));
		assertEquals(big(42), UtilsSchemaType.parseScaledNonNegativeInteger("+#101010"));
	}

	@Test
	void testScaledValues() throws SvdParserException {
		assertEquals(big(1L << 10), UtilsSchemaType.parseScaledNonNegativeInteger("1k"));
		assertEquals(big(1L << 10), UtilsSchemaType.parseScaledNonNegativeInteger("1K"));
		assertEquals(big(2L << 20), UtilsSchemaType.parseScaledNonNegativeInteger("2m"));
		assertEquals(big(3L << 30), UtilsSchemaType.parseScaledNonNegativeInteger("3G"));
		assertEquals(big(1L << 40), UtilsSchemaType.parseScaledNonNegativeInteger("1T"));

		assertEquals(big(1L << 11), UtilsSchemaType.parseScaledNonNegativeInteger("#10k"));
		assertEquals(big(16L << 10), UtilsSchemaType.parseScaledNonNegativeInteger("0x10k"));
	}

	@Test
	void testWhitespaceIsIgnored() throws SvdParserException {
		assertEquals(big(42), UtilsSchemaType.parseScaledNonNegativeInteger("  42  "));
		assertEquals(big(42), UtilsSchemaType.parseScaledNonNegativeInteger("\n#101010\t"));
	}

	@Test
	void testInvalidValues() {
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseScaledNonNegativeInteger(null));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseScaledNonNegativeInteger(""));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseScaledNonNegativeInteger("  "));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseScaledNonNegativeInteger("-1"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseScaledNonNegativeInteger("++1"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseScaledNonNegativeInteger("0x"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseScaledNonNegativeInteger("#"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseScaledNonNegativeInteger("12x"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseScaledNonNegativeInteger("1.5"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseScaledNonNegativeInteger("1kk"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseScaledNonNegativeInteger("0xGG"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseScaledNonNegativeInteger("0b101"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseScaledNonNegativeInteger("#102"));
	}

	@Test
	void testLargeValuesAreNeverNegative() throws SvdParserException {
		BigInteger max = BigInteger.ONE.shiftLeft(64).subtract(BigInteger.ONE);

		assertEquals(big(Long.MAX_VALUE), UtilsSchemaType.parseScaledNonNegativeInteger("0x7FFFFFFFFFFFFFFF"));

		// Values of 2^63 and above do not fit in a signed long; they must come back
		// as positive numbers rather than wrap around.
		assertEquals(BigInteger.ONE.shiftLeft(63), UtilsSchemaType.parseScaledNonNegativeInteger("0x8000000000000000"));
		assertEquals(max, UtilsSchemaType.parseScaledNonNegativeInteger("0xFFFFFFFFFFFFFFFF"));
		assertEquals(max, UtilsSchemaType.parseScaledNonNegativeInteger("18446744073709551615"));

		// The scale suffix is applied before the range check: (2^24 - 1) * 2^40.
		assertEquals(big((1L << 24) - 1).shiftLeft(40), UtilsSchemaType.parseScaledNonNegativeInteger("16777215T"));
	}

	@Test
	void testOutOfRangeValues() {
		assertThrows(SvdParserException.class,
				() -> UtilsSchemaType.parseScaledNonNegativeInteger("0x10000000000000000"));
		assertThrows(SvdParserException.class,
				() -> UtilsSchemaType.parseScaledNonNegativeInteger("18446744073709551616"));
		assertThrows(SvdParserException.class,
				() -> UtilsSchemaType.parseScaledNonNegativeInteger("0xFFFFFFFFFFFFFFFFT"));

		// 2^24 * 2^40 is exactly 2^64, one past the largest accepted value.
		assertThrows(SvdParserException.class,
				() -> UtilsSchemaType.parseScaledNonNegativeInteger("16777216T"));
	}

	/**
	 * Literals taken verbatim from files in the cmsis-svd-data collection
	 * (https://github.com/cmsis-svd/cmsis-svd-data). The comment on each line
	 * names the file and the element the literal was found in.
	 */
	@Test
	void testRealWorldValues() throws SvdParserException {
		// STMicro/STM32U585.svd, baseAddress: upper case hexadecimal prefix.
		assertEquals(big(0x50021000L), UtilsSchemaType.parseScaledNonNegativeInteger("0X50021000"));

		// Fujitsu/S6E2CC.svd, lsb: not a valid octal number.
		assertEquals(big(9), UtilsSchemaType.parseScaledNonNegativeInteger("09"));

		// STMicro/STM32F765.svd, resetValue: decimal despite the leading zeros.
		assertEquals(big(10), UtilsSchemaType.parseScaledNonNegativeInteger("00000010"));

		// Renesas/R7FA6M3AH.svd, writeConstraint range minimum: binary.
		assertEquals(big(19), UtilsSchemaType.parseScaledNonNegativeInteger("#010011"));

		// Infineon/TLE987x.svd, resetMask: 32 binary digits.
		assertEquals(big(0xFFFFFC00L),
				UtilsSchemaType.parseScaledNonNegativeInteger("#11111111111111111111110000000000"));

		// SiliconLabs/Series2/ZGM23/ZGM230SA27HGN.svd, resetMask: 2^32 - 1 in
		// decimal.
		assertEquals(big(0xFFFFFFFFL), UtilsSchemaType.parseScaledNonNegativeInteger("4294967295"));

		// STMicro/STM32L15xxE.svd, addressOffset: does not fit in a signed int.
		assertEquals(big(0xFFFFFC4CL), UtilsSchemaType.parseScaledNonNegativeInteger("0xFFFFFC4C"));

		// Toshiba/M369.svd, resetValue: does not fit in a signed long.
		assertEquals(BigInteger.ONE.shiftLeft(64).subtract(big(15)),
				UtilsSchemaType.parseScaledNonNegativeInteger("0xfffffffffffffff1"));
	}

	@Test
	void testEnumeratedValueFullySpecifiedValues() throws SvdParserException {
		assertEquals(masked(0, 0), UtilsSchemaType.parseEnumeratedValueDataType("0"));
		assertEquals(masked(15, 0), UtilsSchemaType.parseEnumeratedValueDataType("15"));
		assertEquals(masked(15, 0), UtilsSchemaType.parseEnumeratedValueDataType("+15"));
		assertEquals(masked(15, 0), UtilsSchemaType.parseEnumeratedValueDataType("0xF"));
		assertEquals(masked(15, 0), UtilsSchemaType.parseEnumeratedValueDataType("0Xf"));
		assertEquals(masked(15, 0), UtilsSchemaType.parseEnumeratedValueDataType("#1111"));
		assertEquals(masked(15, 0), UtilsSchemaType.parseEnumeratedValueDataType("0b1111"));
		assertEquals(masked(15, 0), UtilsSchemaType.parseEnumeratedValueDataType("+0b1111"));

		// Decimal even with a leading zero; Java's Long.decode would read octal.
		assertEquals(masked(10, 0), UtilsSchemaType.parseEnumeratedValueDataType("010"));

		// Binary; Java's Long.decode would read "#" as a hexadecimal prefix.
		assertEquals(masked(2, 0), UtilsSchemaType.parseEnumeratedValueDataType("#10"));

		// Binary, although "b" and "1" are also hexadecimal digits.
		assertEquals(masked(1, 0), UtilsSchemaType.parseEnumeratedValueDataType("0b1"));
	}

	@Test
	void testEnumeratedValueDontCareBits() throws SvdParserException {
		// The "0x" after the "#" is a zero and a don't-care bit, not a hexadecimal
		// prefix.
		assertEquals(masked(0b00, 0b01), UtilsSchemaType.parseEnumeratedValueDataType("#0x"));
		assertEquals(masked(0b10, 0b01), UtilsSchemaType.parseEnumeratedValueDataType("#1x"));
		assertEquals(masked(0b0100, 0b1011), UtilsSchemaType.parseEnumeratedValueDataType("#x1xx"));
		assertEquals(masked(0b0100, 0b0011), UtilsSchemaType.parseEnumeratedValueDataType("0b01xx"));

		// Upper case, and every bit don't-care.
		assertEquals(masked(0b0100, 0b0011), UtilsSchemaType.parseEnumeratedValueDataType("0b01XX"));
		assertEquals(masked(0b00, 0b11), UtilsSchemaType.parseEnumeratedValueDataType("#xX"));
	}

	@Test
	void testEnumeratedValueWhitespaceIsIgnored() throws SvdParserException {
		assertEquals(masked(15, 0), UtilsSchemaType.parseEnumeratedValueDataType("  15  "));
		assertEquals(masked(0b00, 0b01), UtilsSchemaType.parseEnumeratedValueDataType("\n#0x\t"));
	}

	@Test
	void testEnumeratedValueInvalidValues() {
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseEnumeratedValueDataType(null));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseEnumeratedValueDataType(""));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseEnumeratedValueDataType("  "));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseEnumeratedValueDataType("-1"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseEnumeratedValueDataType("++1"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseEnumeratedValueDataType("0x"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseEnumeratedValueDataType("#"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseEnumeratedValueDataType("0b"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseEnumeratedValueDataType("x"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseEnumeratedValueDataType("1.5"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseEnumeratedValueDataType("0xGG"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseEnumeratedValueDataType("#12"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseEnumeratedValueDataType("0b12"));

		// Not part of the type: an upper case binary prefix, a scale suffix, and
		// don't-care digits outside binary values.
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseEnumeratedValueDataType("0B1"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseEnumeratedValueDataType("1k"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseEnumeratedValueDataType("0x1X"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseEnumeratedValueDataType("1x"));
	}

	@Test
	void testEnumeratedValueLargeValuesAreNeverNegative() throws SvdParserException {
		BigInteger max = BigInteger.ONE.shiftLeft(64).subtract(BigInteger.ONE);

		assertEquals(new UtilsSchemaType.MaskedValue(max, BigInteger.ZERO),
				UtilsSchemaType.parseEnumeratedValueDataType("0xFFFFFFFFFFFFFFFF"));
		assertEquals(new UtilsSchemaType.MaskedValue(max, BigInteger.ZERO),
				UtilsSchemaType.parseEnumeratedValueDataType("#" + "1".repeat(64)));
		assertEquals(new UtilsSchemaType.MaskedValue(BigInteger.ZERO, max),
				UtilsSchemaType.parseEnumeratedValueDataType("#" + "x".repeat(64)));
	}

	@Test
	void testEnumeratedValueOutOfRangeValues() {
		assertThrows(SvdParserException.class,
				() -> UtilsSchemaType.parseEnumeratedValueDataType("0x10000000000000000"));
		assertThrows(SvdParserException.class,
				() -> UtilsSchemaType.parseEnumeratedValueDataType("18446744073709551616"));

		// 65 binary digits, with the top one set or don't-care.
		assertThrows(SvdParserException.class,
				() -> UtilsSchemaType.parseEnumeratedValueDataType("#1" + "0".repeat(64)));
		assertThrows(SvdParserException.class,
				() -> UtilsSchemaType.parseEnumeratedValueDataType("#x" + "0".repeat(64)));
	}

	/**
	 * Enumerated value literals taken verbatim from files in the cmsis-svd-data
	 * collection (https://github.com/cmsis-svd/cmsis-svd-data). The comment on
	 * each line names a file the literal was found in.
	 */
	@Test
	void testEnumeratedValueRealWorldValues() throws SvdParserException {
		// Freescale/MK60D10.svd; also the literal reported in issue #101.
		assertEquals(masked(0b00, 0b01), UtilsSchemaType.parseEnumeratedValueDataType("#0x"));

		// NXP/MIMXRT1062.svd: only bit 0 is described.
		assertEquals(masked(0b0001, 0b1110), UtilsSchemaType.parseEnumeratedValueDataType("#xxx1"));

		// Freescale/MKV56F22.svd: only bit 2 is described.
		assertEquals(masked(0b0100, 0b1011), UtilsSchemaType.parseEnumeratedValueDataType("#x1xx"));

		// Freescale/MKW21Z4.svd: six don't-care bits, the most found in a literal.
		assertEquals(masked(0b1000000, 0b0111111), UtilsSchemaType.parseEnumeratedValueDataType("#1xxxxxx"));

		// Infineon/TLE985x.svd: "0b" prefix and upper case don't-care bits.
		assertEquals(masked(0b0100, 0b0011), UtilsSchemaType.parseEnumeratedValueDataType("0b01XX"));

		// Infineon/XMC4400.svd: "#" prefix and an upper case don't-care bit.
		assertEquals(masked(0b0000, 0b0001), UtilsSchemaType.parseEnumeratedValueDataType("#000X"));

		// Allwinner-Community/D1-H.svd: "0b" prefix and a lower case don't-care bit.
		assertEquals(masked(0b10, 0b01), UtilsSchemaType.parseEnumeratedValueDataType("0b1x"));

		// Freescale/MK66F18.svd: binary 2, not hexadecimal 16.
		assertEquals(masked(2, 0), UtilsSchemaType.parseEnumeratedValueDataType("#10"));

		// Infineon/XMC4800.svd: fully specified binary with the "0b" prefix.
		assertEquals(masked(0, 0), UtilsSchemaType.parseEnumeratedValueDataType("0b00"));

		// Atmel/ATSAMA5D34.svd: decimal with a leading zero.
		assertEquals(masked(0, 0), UtilsSchemaType.parseEnumeratedValueDataType("00"));

		// AlifSemi/AE512F80F55D5AS_HP.svd: the largest value found.
		assertEquals(masked(0xFFFFFFFFL, 0), UtilsSchemaType.parseEnumeratedValueDataType("0xFFFFFFFF"));
	}

	@Test
	void testBooleanValues() throws SvdParserException {
		assertTrue(UtilsSchemaType.parseBoolean("true"));
		assertFalse(UtilsSchemaType.parseBoolean("false"));

		// Written as numbers in files such as Nordic/nrf52.svd and
		// GigaDevice/GD32VF103.svd; Java's Boolean.parseBoolean would interpret "1"
		// as false.
		assertTrue(UtilsSchemaType.parseBoolean("1"));
		assertFalse(UtilsSchemaType.parseBoolean("0"));
	}

	@Test
	void testBooleanWhitespaceIsIgnored() throws SvdParserException {
		assertTrue(UtilsSchemaType.parseBoolean("  true  "));
		assertFalse(UtilsSchemaType.parseBoolean("\n0\t"));
	}

	@Test
	void testBooleanInvalidValues() {
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBoolean(null));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBoolean(""));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBoolean("  "));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBoolean("ture"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBoolean("yes"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBoolean("2"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBoolean("-1"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBoolean("true false"));

		// Not part of the type: upper case letters, and other ways of writing the
		// numbers one and zero.
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBoolean("True"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBoolean("TRUE"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBoolean("FALSE"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBoolean("01"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBoolean("+1"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBoolean("0x1"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBoolean("#1"));
	}

	@Test
	void testBitRangeValues() throws SvdParserException {
		assertEquals(new UtilsSchemaType.BitRange(7, 0), UtilsSchemaType.parseBitRangeType("[7:0]"));
		assertEquals(new UtilsSchemaType.BitRange(31, 16), UtilsSchemaType.parseBitRangeType("[31:16]"));
		assertEquals(new UtilsSchemaType.BitRange(5, 5), UtilsSchemaType.parseBitRangeType("[5:5]"));
		// A bit position has one or two digits, so it may have a leading zero.
		assertEquals(new UtilsSchemaType.BitRange(15, 8), UtilsSchemaType.parseBitRangeType("[15:08]"));
		// The type goes up to bit 69, and does not check the order of the bits.
		assertEquals(new UtilsSchemaType.BitRange(69, 64), UtilsSchemaType.parseBitRangeType("[69:64]"));
		assertEquals(new UtilsSchemaType.BitRange(0, 7), UtilsSchemaType.parseBitRangeType("[0:7]"));
	}

	@Test
	void testBitRangeWhitespaceIsIgnored() throws SvdParserException {
		assertEquals(new UtilsSchemaType.BitRange(7, 0), UtilsSchemaType.parseBitRangeType("  [7:0]\n"));
	}

	@Test
	void testBitRangeInvalidValues() {
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBitRangeType(null));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBitRangeType(""));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBitRangeType("7:0"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBitRangeType("[7:0"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBitRangeType("[7]"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBitRangeType("[7-0]"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBitRangeType("[:0]"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBitRangeType("[7:0][3:0]"));

		// Not part of the type: whitespace inside, other number formats, and bit
		// positions above 69.
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBitRangeType("[7 : 0]"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBitRangeType("[0x7:0x0]"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBitRangeType("[-1:0]"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBitRangeType("[70:0]"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBitRangeType("[100:99]"));
		assertThrows(SvdParserException.class, () -> UtilsSchemaType.parseBitRangeType("[007:0]"));
	}
}
