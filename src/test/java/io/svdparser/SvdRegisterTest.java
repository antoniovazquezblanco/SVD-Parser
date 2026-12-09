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

class SvdRegisterTest {
	@Test
	void testDim() throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		// The same array of registers, with dim and dimIncrement written in decimal
		// and in hexadecimal.
		for (String file : new String[] { "04_dim.svd", "05_dim_hex.svd" }) {
			SvdDevice dev = SvdDevice.fromFile(new File("src/test/resources/" + file));
			List<SvdRegister> regs = dev.getPeripherals().get(0).getRegisters();

			assertEquals(4, regs.size());
			for (int i = 0; i < 4; i++) {
				assertEquals("DIMREG[" + i + "]", regs.get(i).getName());
				assertEquals(0x50 + 4 * i, regs.get(i).getOffset());
			}
		}
	}

	@Test
	void testRegisterWithoutDim() throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		List<SvdRegister> regs = registerOf("<name>CTRL</name><addressOffset>0x10</addressOffset>");

		assertEquals(1, regs.size());
		assertEquals("CTRL", regs.get(0).getName());
		assertEquals(0x10, regs.get(0).getOffset());
		// The size is inherited when the register has none.
		assertEquals(32, regs.get(0).getSize());
	}

	@Test
	void testMissingElementIsRejected() {
		SvdParserException e = assertThrows(SvdParserException.class,
				() -> registerOf("<addressOffset>0x10</addressOffset>"));
		assertEquals("/register: Missing name element", e.getMessage());

		e = assertThrows(SvdParserException.class, () -> registerOf("<name>CTRL</name>"));
		assertEquals("/register[CTRL]: Missing addressOffset element", e.getMessage());
	}

	// A register with the given child elements, in a parent with 32 bit registers.
	private static List<SvdRegister> registerOf(String children)
			throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		Element el = DocumentBuilderFactory.newInstance().newDocumentBuilder()
				.parse(new InputSource(new StringReader("<register>" + children + "</register>")))
				.getDocumentElement();
		return SvdRegister.fromElement(el, 32, null);
	}
}
