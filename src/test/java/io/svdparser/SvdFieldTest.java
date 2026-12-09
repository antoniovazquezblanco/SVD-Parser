/*
 * SPDX-License-Identifier: Apache-2.0
 * SPDX-FileCopyrightText: Antonio Vázquez Blanco 2023-2026
 */
package io.svdparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

class SvdFieldTest {
	@Test
	void testBitPositionStyles() throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		SvdDevice dev = SvdDevice.fromFile(new File("src/test/resources/21_field_bit_positions.svd"));
		List<SvdField> fields = dev.getPeripherals().get(0).getRegisters().get(0).getFields();
		assertEquals(5, fields.size());

		// bitOffset and bitWidth
		assertBitPosition(fields.get(0), "OFFSET_WIDTH", 0, 4);
		// TexasInstruments/MSP432P4011.svd writes them in hexadecimal.
		assertBitPosition(fields.get(1), "OFFSET_WIDTH_HEX", 4, 2);
		// lsb and msb
		assertBitPosition(fields.get(2), "LSB_MSB", 6, 2);
		// Fujitsu/S6E2CC.svd writes them as "08" and "09", which are decimal and not
		// octal.
		assertBitPosition(fields.get(3), "LSB_MSB_LEADING_ZERO", 8, 2);
		// bitRange
		assertBitPosition(fields.get(4), "BIT_RANGE", 10, 6);
	}

	@Test
	void testBitPositionGetters() throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		SvdField field = fieldOf("<name>MODE</name><bitOffset>4</bitOffset><bitWidth>3</bitWidth>");

		// Every style can be read back, whichever the file uses.
		assertEquals(4, field.getBitOffset());
		assertEquals(3, field.getBitWidth());
		assertEquals(4, field.getLsb());
		assertEquals(6, field.getMsb());
		assertEquals("[6:4]", field.getBitRange());
	}

	@Test
	void testMissingNameIsRejected() {
		SvdParserException e = assertThrows(SvdParserException.class,
				() -> fieldOf("<bitOffset>0</bitOffset><bitWidth>1</bitWidth>"));
		assertEquals("/field: Missing name element", e.getMessage());
	}

	@Test
	void testInvalidNumberIsRejected() {
		SvdParserException e = assertThrows(SvdParserException.class,
				() -> fieldOf("<name>MODE</name><bitOffset>abc</bitOffset><bitWidth>1</bitWidth>"));
		assertEquals("/field[MODE]/bitOffset: Invalid scaledNonNegativeInteger value: \"abc\"", e.getMessage());

		// A bit position cannot be negative.
		e = assertThrows(SvdParserException.class, () -> fieldOf("<name>MODE</name><lsb>-1</lsb><msb>0</msb>"));
		assertEquals("/field[MODE]/lsb: Invalid scaledNonNegativeInteger value: \"-1\"", e.getMessage());
	}

	private static void assertBitPosition(SvdField field, String name, int bitOffset, int bitWidth) {
		assertEquals(name, field.getName());
		assertEquals(bitOffset, field.getBitOffset());
		assertEquals(bitWidth, field.getBitWidth());
	}

	// A field with the given child elements.
	private static SvdField fieldOf(String children)
			throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		Element el = DocumentBuilderFactory.newInstance().newDocumentBuilder()
				.parse(new InputSource(new StringReader("<field>" + children + "</field>"))).getDocumentElement();
		return SvdField.fromElement(el, null);
	}
}
