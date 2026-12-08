/*
 * SPDX-License-Identifier: Apache-2.0
 * SPDX-FileCopyrightText: Antonio Vázquez Blanco 2023-2026
 */
package io.svdparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.StringReader;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

class UtilsElementTest {
	private static final String DEVICE = """
			<device>
			  <name>DEVICE0</name>
			  <cpu>
			    <name>CM4</name>
			    <mpuPresent>true</mpuPresent>
			    <mpuPresent>false</mpuPresent>
			  </cpu>
			  <peripherals>
			    <peripheral>
			      <name>UART0</name>
			      <addressBlock>
			        <offset>0</offset>
			      </addressBlock>
			      <registers>
			        <register>
			          <name>CTRL</name>
			          <size>32</size>
			        </register>
			      </registers>
			    </peripheral>
			  </peripherals>
			</device>
			""";

	private static Element parse(String xml) throws ParserConfigurationException, SAXException, IOException {
		return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new InputSource(new StringReader(xml)))
				.getDocumentElement();
	}

	private static Element child(Element parent, String... names) {
		Element element = parent;
		for (String name : names)
			element = UtilsElement.getSingleFirstOrderChildElementByTagName(element, name);
		return element;
	}

	@Test
	void testSingleFirstOrderChildElement() throws ParserConfigurationException, SAXException, IOException {
		Element device = parse(DEVICE);

		assertEquals("cpu", UtilsElement.getSingleFirstOrderChildElementByTagName(device, "cpu").getNodeName());
		assertNull(UtilsElement.getSingleFirstOrderChildElementByTagName(device, "vendor"));

		// Only direct children are found.
		assertNull(UtilsElement.getSingleFirstOrderChildElementByTagName(device, "peripheral"));
		assertNull(UtilsElement.getSingleFirstOrderChildElementByTagName(device, "size"));
	}

	@Test
	void testMoreThanOneElement() throws ParserConfigurationException, SAXException, IOException {
		Element cpu = child(parse(DEVICE), "cpu");

		SvdParserException e = assertThrows(SvdParserException.class,
				() -> UtilsElement.getSingleFirstOrderChildElementByTagName(cpu, "mpuPresent"));
		assertEquals("/device/cpu[CM4]: More than one mpuPresent element", e.getMessage());
	}

	@Test
	void testElementPath() throws ParserConfigurationException, SAXException, IOException {
		Element device = parse(DEVICE);
		Element peripheral = child(device, "peripherals", "peripheral");
		Element register = child(peripheral, "registers", "register");

		// The device name is left out; other names are shown in brackets.
		assertEquals("/device", UtilsElement.getElementPath(device));
		assertEquals("/device/peripherals/peripheral[UART0]", UtilsElement.getElementPath(peripheral));
		assertEquals("/device/peripherals/peripheral[UART0]/registers/register[CTRL]",
				UtilsElement.getElementPath(register));
		assertEquals("/device/peripherals/peripheral[UART0]/registers/register[CTRL]/size",
				UtilsElement.getElementPath(child(register, "size")));

		// An element without a name shows only its tag.
		assertEquals("/device/peripherals/peripheral[UART0]/addressBlock/offset",
				UtilsElement.getElementPath(child(peripheral, "addressBlock", "offset")));
	}

	@Test
	void testElementPathOfDetachedElement() throws ParserConfigurationException, SAXException, IOException {
		// The path starts at the top element, whichever it is.
		Element register = parse("<register><name>CTRL</name><size>32</size></register>");

		assertEquals("/register[CTRL]/size", UtilsElement.getElementPath(child(register, "size")));
	}
}
