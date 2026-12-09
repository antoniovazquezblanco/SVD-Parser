/*
 * SPDX-License-Identifier: Apache-2.0
 * SPDX-FileCopyrightText: Antonio Vázquez Blanco 2023-2026
 */
package io.svdparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.SAXException;

class SvdDeviceTest {
	@Test
	void testDevice() throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		SvdDevice dev = SvdDevice.fromFile(new File("src/test/resources/00_sample.svd"));

		assertEquals("ARM Ltd.", dev.getVendor());
		assertEquals("ARM", dev.getVendorID());
		assertEquals("ARM_Example", dev.getName());
		assertEquals("ARMCM3", dev.getSeries());
		assertEquals("1.2", dev.getVersion());
		// The text is returned as written, with the space at its end.
		assertEquals("ARM 32-bit Cortex-M3 Microcontroller based device, CPU clock up to 80MHz, etc. ",
				dev.getDescription());
		assertTrue(dev.getLicenseText().contains("ARM Limited (ARM) is supplying this software"));
		assertEquals(8, dev.getAddressUnitBits());
		assertEquals(32, dev.getWidth());
	}

	@Test
	void testDeviceWithoutInfo() throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		// This file gives no vendor, name, series, version or description.
		SvdDevice dev = SvdDevice.fromFile(new File("src/test/resources/02_register_no_description.svd"));

		assertNull(dev.getVendor());
		assertNull(dev.getVendorID());
		assertNull(dev.getName());
		assertNull(dev.getSeries());
		assertNull(dev.getVersion());
		assertNull(dev.getDescription());
		assertNull(dev.getLicenseText());
		assertEquals(32, dev.getAddressUnitBits());
		assertEquals(32, dev.getWidth());
	}

	@Test
	void testDeviceWithoutPeripheralsIsRejected() throws ParserConfigurationException {
		Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
		Element el = doc.createElement("device");
		el.appendChild(doc.createElement("name")).setTextContent("DEVICE0");

		SvdParserException e = assertThrows(SvdParserException.class, () -> SvdDevice.fromElement(el));
		assertEquals("/device: Missing peripherals element", e.getMessage());
	}

	@Test
	void testInvalidValueIsRejected() throws ParserConfigurationException {
		Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
		Element el = doc.createElement("device");
		el.appendChild(doc.createElement("name")).setTextContent("DEVICE0");
		el.appendChild(doc.createElement("width")).setTextContent("wide");

		SvdParserException e = assertThrows(SvdParserException.class, () -> SvdDevice.fromElement(el));
		assertEquals("/device/width: Invalid scaledNonNegativeInteger value: \"wide\"", e.getMessage());
	}
}
