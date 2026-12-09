/*
 * SPDX-License-Identifier: Apache-2.0
 * SPDX-FileCopyrightText: Antonio Vázquez Blanco 2023-2026
 */
package io.svdparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.StringReader;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

class SvdAddressBlockTest {
	@Test
	void testAddressBlock() throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		SvdAddressBlock block = addressBlockOf("<offset>0x100</offset><size>0x400</size><usage>registers</usage>");

		assertEquals(0x100L, block.getOffset());
		assertEquals(0x400L, block.getSize());
		assertEquals("registers", block.getUsage());
	}

	@Test
	void testUsageWhitespaceIsIgnored()
			throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		SvdAddressBlock block = addressBlockOf("<offset>0</offset><size>0x400</size><usage> registers </usage>");

		assertEquals("registers", block.getUsage());
	}

	@Test
	void testMissingElementIsRejected() {
		SvdParserException e = assertThrows(SvdParserException.class,
				() -> addressBlockOf("<size>0x400</size><usage>registers</usage>"));
		assertEquals("/addressBlock: Missing offset element", e.getMessage());

		e = assertThrows(SvdParserException.class,
				() -> addressBlockOf("<offset>0x100</offset><usage>registers</usage>"));
		assertEquals("/addressBlock: Missing size element", e.getMessage());

		e = assertThrows(SvdParserException.class,
				() -> addressBlockOf("<offset>0x100</offset><size>0x400</size>"));
		assertEquals("/addressBlock: Missing usage element", e.getMessage());
	}

	// An address block with the given child elements.
	private static SvdAddressBlock addressBlockOf(String children)
			throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		Element el = DocumentBuilderFactory.newInstance().newDocumentBuilder()
				.parse(new InputSource(new StringReader("<addressBlock>" + children + "</addressBlock>")))
				.getDocumentElement();
		return SvdAddressBlock.fromElement(el);
	}
}
