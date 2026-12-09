/*
 * SPDX-License-Identifier: Apache-2.0
 * SPDX-FileCopyrightText: Antonio Vázquez Blanco 2023-2026
 */
package io.svdparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.File;
import java.io.IOException;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.SAXException;

class SvdCpuTest {
	@Test
	void testCpu() throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		SvdCpu cpu = SvdDevice.fromFile(new File("src/test/resources/00_sample.svd")).getCpu();

		assertEquals("CM3", cpu.getName());
		assertEquals("r1p0", cpu.getRevision());
		assertEquals("little", cpu.getEndian());
		assertEquals(3, cpu.getNvicPrioBits());
	}

	@Test
	void testEmptyCpu() throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		// This file has a cpu element without any child element.
		SvdCpu cpu = SvdDevice.fromFile(new File("src/test/resources/02_register_no_description.svd")).getCpu();

		assertNull(cpu.getName());
		assertNull(cpu.getRevision());
		assertNull(cpu.getEndian());
		assertNull(cpu.isMpuPresent());
		assertNull(cpu.isFpuPresent());
		assertNull(cpu.getNvicPrioBits());
		assertNull(cpu.isVendorSystickConfig());
	}

	@Test
	void testInvalidValueIsRejected() throws ParserConfigurationException {
		Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
		Element el = doc.createElement("cpu");
		el.appendChild(doc.createElement("name")).setTextContent("CM3");
		el.appendChild(doc.createElement("nvicPrioBits")).setTextContent("three");

		SvdParserException e = assertThrows(SvdParserException.class, () -> SvdCpu.fromElement(el));
		assertEquals("/cpu[CM3]/nvicPrioBits: Invalid scaledNonNegativeInteger value: \"three\"", e.getMessage());
	}
}
