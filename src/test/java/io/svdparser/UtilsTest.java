/*
 * SPDX-License-Identifier: Apache-2.0
 * SPDX-FileCopyrightText: Antonio Vázquez Blanco 2023-2026
 */
package io.svdparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class UtilsTest {

	@Test
	void testDecimalValues() throws SvdParserException {
		assertEquals(0L, Utils.parseScaledNonNegativeInteger("0"));
		assertEquals(42L, Utils.parseScaledNonNegativeInteger("42"));
		assertEquals(42L, Utils.parseScaledNonNegativeInteger("+42"));

		// SVD decimals are decimal even when they have a leading zero; Java's
		// Long.decode would interpret this as octal.
		assertEquals(10L, Utils.parseScaledNonNegativeInteger("010"));
	}

	@Test
	void testHexadecimalValues() throws SvdParserException {
		assertEquals(42L, Utils.parseScaledNonNegativeInteger("0x2A"));
		assertEquals(42L, Utils.parseScaledNonNegativeInteger("0X2a"));
		assertEquals(42L, Utils.parseScaledNonNegativeInteger("+0x2A"));
	}

	@Test
	void testBinaryValues() throws SvdParserException {
		assertEquals(42L, Utils.parseScaledNonNegativeInteger("#101010"));
		assertEquals(42L, Utils.parseScaledNonNegativeInteger("+#101010"));
	}

	@Test
	void testScaledValues() throws SvdParserException {
		assertEquals(1L << 10, Utils.parseScaledNonNegativeInteger("1k"));
		assertEquals(1L << 10, Utils.parseScaledNonNegativeInteger("1K"));
		assertEquals(2L << 20, Utils.parseScaledNonNegativeInteger("2m"));
		assertEquals(3L << 30, Utils.parseScaledNonNegativeInteger("3G"));
		assertEquals(1L << 40, Utils.parseScaledNonNegativeInteger("1T"));

		assertEquals(1L << 11, Utils.parseScaledNonNegativeInteger("#10k"));
		assertEquals(16L << 10, Utils.parseScaledNonNegativeInteger("0x10k"));
	}

	@Test
	void testWhitespaceIsIgnored() throws SvdParserException {
		assertEquals(42L, Utils.parseScaledNonNegativeInteger("  42  "));
		assertEquals(42L, Utils.parseScaledNonNegativeInteger("\n#101010\t"));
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
	void testOutOfRangeValues() {
		assertThrows(SvdParserException.class,
				() -> Utils.parseScaledNonNegativeInteger("0x10000000000000000"));
		assertThrows(SvdParserException.class,
				() -> Utils.parseScaledNonNegativeInteger("0xFFFFFFFFFFFFFFFFT"));
	}
}
