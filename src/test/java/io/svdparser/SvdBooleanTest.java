/*
 * SPDX-License-Identifier: Apache-2.0
 * SPDX-FileCopyrightText: Antonio Vázquez Blanco 2023-2026
 */
package io.svdparser;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.SAXException;

class SvdBooleanTest {
	@Test
	void testWordValues() throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		SvdDevice dev = SvdDevice.fromFile(new File("src/test/resources/00_sample.svd"));

		SvdCpu cpu = dev.getCpu();
		assertTrue(cpu.isMpuPresent());
		assertFalse(cpu.isFpuPresent());
		assertFalse(cpu.isVendorSystickConfig());
	}

	@Test
	void testNumberValues() throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		SvdDevice dev = SvdDevice.fromFile(new File("src/test/resources/20_boolean_values.svd"));

		// A boolean written as 1 is true.
		SvdCpu cpu = dev.getCpu();
		assertTrue(cpu.isMpuPresent());
		assertTrue(cpu.isFpuPresent());
		assertTrue(cpu.isVendorSystickConfig());

		SvdField field = dev.getPeripherals().get(0).getRegisters().get(0).getFields().get(0);
		List<SvdEnumeratedValue> evs = field.getEnumeratedValues().get(0).getValues();
		assertFalse(evs.get(0).isDefault());
		assertTrue(evs.get(1).isDefault());
	}

	@Test
	void testInvalidValueIsRejected() throws ParserConfigurationException {
		Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
		Element el = doc.createElement("cpu");
		el.appendChild(doc.createElement("mpuPresent")).setTextContent("yes");

		assertThrows(SvdParserException.class, () -> SvdCpu.fromElement(el));
	}
}
