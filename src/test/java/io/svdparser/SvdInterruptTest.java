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

class SvdInterruptTest {
	@Test
	void testInterrupts() throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		SvdDevice dev = SvdDevice.fromFile(new File("src/test/resources/09_interrupt.svd"));

		// The second peripheral has two interrupts.
		List<SvdInterrupt> interrupts = dev.getPeripherals().get(1).getInterrupts();
		assertEquals(2, interrupts.size());

		assertEquals("UART0_RX", interrupts.get(0).getName());
		assertEquals("UART 0 receive interrupt", interrupts.get(0).getDescription());
		assertEquals(28, interrupts.get(0).getValue());

		assertEquals("UART0_TX", interrupts.get(1).getName());
		assertEquals("UART 0 transmit interrupt", interrupts.get(1).getDescription());
		assertEquals(29, interrupts.get(1).getValue());
	}

	@Test
	void testValueFormats() throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		assertEquals(16, valueOf("16"));
		// STMicro/STM32L552.svd writes values such as "011" and "018", which are
		// decimal and not octal.
		assertEquals(11, valueOf("011"));
		assertEquals(18, valueOf("018"));
		// TexasInstruments/CC13x0.svd writes them in hexadecimal.
		assertEquals(4, valueOf("0x4"));
	}

	@Test
	void testInvalidValueIsRejected() {
		// An interrupt number is never negative.
		SvdParserException e = assertThrows(SvdParserException.class, () -> valueOf("-1"));
		assertEquals("/interrupt[IRQ]/value: Invalid scaledNonNegativeInteger value: \"-1\"", e.getMessage());

		e = assertThrows(SvdParserException.class, () -> valueOf("sixteen"));
		assertEquals("/interrupt[IRQ]/value: Invalid scaledNonNegativeInteger value: \"sixteen\"", e.getMessage());
	}

	@Test
	void testMissingElementIsRejected() {
		SvdParserException e = assertThrows(SvdParserException.class, () -> interruptOf("<value>28</value>"));
		assertEquals("/interrupt: Missing name element", e.getMessage());

		e = assertThrows(SvdParserException.class, () -> interruptOf("<name>UART0_RX</name>"));
		assertEquals("/interrupt[UART0_RX]: Missing value element", e.getMessage());
	}

	// The value of an interrupt whose value element has the given text.
	private static Integer valueOf(String text)
			throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		return interruptOf("<name>IRQ</name><value>" + text + "</value>").getValue();
	}

	// An interrupt with the given child elements.
	private static SvdInterrupt interruptOf(String children)
			throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		Element el = DocumentBuilderFactory.newInstance().newDocumentBuilder()
				.parse(new InputSource(new StringReader("<interrupt>" + children + "</interrupt>")))
				.getDocumentElement();
		return SvdInterrupt.fromElement(el);
	}
}
