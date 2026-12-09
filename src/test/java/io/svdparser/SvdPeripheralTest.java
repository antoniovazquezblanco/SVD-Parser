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
import java.util.ArrayList;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

class SvdPeripheralTest {
	@Test
	void testPeripheral() throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		SvdDevice dev = SvdDevice.fromFile(new File("src/test/resources/00_sample.svd"));
		List<SvdPeripheral> periphs = dev.getPeripherals();
		assertEquals(3, periphs.size());

		SvdPeripheral timer0 = periphs.get(0);
		assertEquals("TIMER0", timer0.getName());
		assertEquals("1.0", timer0.getVersion());
		assertEquals("32 Timer / Counter, counting up or down from different sources", timer0.getDescription());
		assertEquals("TIMER", timer0.getGroupName());
		assertEquals(0x40010000L, timer0.getBaseAddr());

		// The other timers derive from the first one and have their own name and base
		// address.
		SvdPeripheral timer1 = periphs.get(1);
		assertEquals("TIMER1", timer1.getName());
		assertEquals("1.0", timer1.getVersion());
		assertEquals("TIMER", timer1.getGroupName());
		assertEquals(0x40010100L, timer1.getBaseAddr());
	}

	@Test
	void testDim() throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		List<SvdPeripheral> periphs = peripheralOf("<dim>2</dim><dimIncrement>0x100</dimIncrement>"
				+ "<name>UART%s</name><baseAddress>0x40000000</baseAddress>");

		assertEquals(2, periphs.size());
		assertEquals("UART0", periphs.get(0).getName());
		assertEquals(0x40000000L, periphs.get(0).getBaseAddr());
		assertEquals("UART1", periphs.get(1).getName());
		assertEquals(0x40000100L, periphs.get(1).getBaseAddr());
	}

	@Test
	void testMissingElementIsRejected() {
		SvdParserException e = assertThrows(SvdParserException.class,
				() -> peripheralOf("<baseAddress>0x40000000</baseAddress>"));
		assertEquals("/peripheral: Missing name element", e.getMessage());

		e = assertThrows(SvdParserException.class, () -> peripheralOf("<name>UART0</name>"));
		assertEquals("/peripheral[UART0]: Missing baseAddress element", e.getMessage());
	}

	// The peripherals of a peripheral element with the given child elements.
	private static List<SvdPeripheral> peripheralOf(String children)
			throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		Element el = DocumentBuilderFactory.newInstance().newDocumentBuilder()
				.parse(new InputSource(new StringReader("<peripheral>" + children + "</peripheral>")))
				.getDocumentElement();
		return SvdPeripheral.fromElement(el, 32, null, new ArrayList<>());
	}
}
