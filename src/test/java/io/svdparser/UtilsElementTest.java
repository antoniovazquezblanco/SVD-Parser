/*
 * SPDX-License-Identifier: Apache-2.0
 * SPDX-FileCopyrightText: Antonio Vázquez Blanco 2023-2026
 */
package io.svdparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

	// A register named CTRL with one more child element.
	private static Element registerWith(String name, String text)
			throws ParserConfigurationException, SAXException, IOException {
		return parse("<register><name>CTRL</name><" + name + ">" + text + "</" + name + "></register>");
	}

	private static Integer intOf(String text) throws ParserConfigurationException, SAXException, IOException {
		return UtilsElement.getSingleFirstOrderChildElementInt(registerWith("size", text), "size");
	}

	private static Long longOf(String text) throws ParserConfigurationException, SAXException, IOException {
		return UtilsElement.getRequiredSingleFirstOrderChildElementLong(registerWith("size", text), "size");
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

	@Test
	void testText() throws ParserConfigurationException, SAXException, IOException {
		Element register = registerWith("description", " Control register ");

		assertEquals("CTRL", UtilsElement.getSingleFirstOrderChildElementText(register, "name"));
		// The text is returned as written.
		assertEquals(" Control register ", UtilsElement.getSingleFirstOrderChildElementText(register, "description"));
		assertNull(UtilsElement.getSingleFirstOrderChildElementText(register, "access"));

		assertEquals("CTRL", UtilsElement.getRequiredSingleFirstOrderChildElementText(register, "name"));
	}

	@Test
	void testBoolean() throws ParserConfigurationException, SAXException, IOException {
		Element cpu = parse(
				"<cpu><mpuPresent>1</mpuPresent><fpuPresent>false</fpuPresent><dspPresent>yes</dspPresent></cpu>");

		assertTrue(UtilsElement.getSingleFirstOrderChildElementBoolean(cpu, "mpuPresent"));
		assertFalse(UtilsElement.getSingleFirstOrderChildElementBoolean(cpu, "fpuPresent"));
		assertNull(UtilsElement.getSingleFirstOrderChildElementBoolean(cpu, "vtorPresent"));

		SvdParserException e = assertThrows(SvdParserException.class,
				() -> UtilsElement.getSingleFirstOrderChildElementBoolean(cpu, "dspPresent"));
		assertEquals("/cpu/dspPresent: Invalid boolean value: \"yes\"", e.getMessage());
	}

	@Test
	void testBitRange() throws ParserConfigurationException, SAXException, IOException {
		Element field = parse("<field><name>MODE</name><bitRange>[7:4]</bitRange><lsb>[7:4)</lsb></field>");

		assertEquals(new UtilsSchemaType.BitRange(7, 4),
				UtilsElement.getSingleFirstOrderChildElementBitRange(field, "bitRange"));
		assertNull(UtilsElement.getSingleFirstOrderChildElementBitRange(field, "msb"));

		SvdParserException e = assertThrows(SvdParserException.class,
				() -> UtilsElement.getSingleFirstOrderChildElementBitRange(field, "lsb"));
		assertEquals("/field[MODE]/lsb: Invalid bitRangeType value: \"[7:4)\"", e.getMessage());
	}

	@Test
	void testInt() throws ParserConfigurationException, SAXException, IOException {
		assertEquals(32, intOf("32"));
		assertEquals(32, intOf("0x20"));
		assertEquals(5, intOf("#101"));
		assertEquals(4096, intOf("4k"));
		// Fujitsu/S6E2CC.svd writes bit positions such as "09", which is decimal and
		// not octal.
		assertEquals(9, intOf("09"));

		Element register = registerWith("size", "32");
		assertNull(UtilsElement.getSingleFirstOrderChildElementInt(register, "dim"));
		assertEquals(32, UtilsElement.getRequiredSingleFirstOrderChildElementInt(register, "size"));

		SvdParserException e = assertThrows(SvdParserException.class, () -> intOf("abc"));
		assertEquals("/register[CTRL]/size: Invalid scaledNonNegativeInteger value: \"abc\"", e.getMessage());
	}

	@Test
	void testIntRange() throws ParserConfigurationException, SAXException, IOException {
		assertEquals(Integer.MAX_VALUE, intOf("0x7FFFFFFF"));

		SvdParserException e = assertThrows(SvdParserException.class, () -> intOf("0x80000000"));
		assertEquals("/register[CTRL]/size: Value does not fit in 31 bits: \"0x80000000\"", e.getMessage());
	}

	@Test
	void testLong() throws ParserConfigurationException, SAXException, IOException {
		assertEquals(0x40000000L, longOf("0x40000000"));
		// STMicro/STM32L15xxE.svd has this address offset, which does not fit in an
		// int.
		assertEquals(0xFFFFF800L, longOf("0xFFFFF800"));
		assertThrows(SvdParserException.class, () -> intOf("0xFFFFF800"));

		SvdParserException e = assertThrows(SvdParserException.class, () -> longOf("abc"));
		assertEquals("/register[CTRL]/size: Invalid scaledNonNegativeInteger value: \"abc\"", e.getMessage());
	}

	@Test
	void testLongRange() throws ParserConfigurationException, SAXException, IOException {
		assertEquals(Long.MAX_VALUE, longOf("0x7FFFFFFFFFFFFFFF"));

		SvdParserException e = assertThrows(SvdParserException.class, () -> longOf("0x8000000000000000"));
		assertEquals("/register[CTRL]/size: Value does not fit in 63 bits: \"0x8000000000000000\"", e.getMessage());

		// Wider than the parser itself accepts.
		e = assertThrows(SvdParserException.class, () -> longOf("0x10000000000000000"));
		assertEquals("/register[CTRL]/size: scaledNonNegativeInteger value out of range: \"0x10000000000000000\"",
				e.getMessage());
	}

	@Test
	void testRequiredElementIsMissing() throws ParserConfigurationException, SAXException, IOException {
		Element register = registerWith("size", "32");

		SvdParserException e = assertThrows(SvdParserException.class,
				() -> UtilsElement.getRequiredSingleFirstOrderChildElementText(register, "access"));
		assertEquals("/register[CTRL]: Missing access element", e.getMessage());

		assertEquals("size",
				UtilsElement.getRequiredSingleFirstOrderChildElementByTagName(register, "size").getNodeName());
		e = assertThrows(SvdParserException.class,
				() -> UtilsElement.getRequiredSingleFirstOrderChildElementByTagName(register, "fields"));
		assertEquals("/register[CTRL]: Missing fields element", e.getMessage());

		e = assertThrows(SvdParserException.class,
				() -> UtilsElement.getRequiredSingleFirstOrderChildElementInt(register, "addressOffset"));
		assertEquals("/register[CTRL]: Missing addressOffset element", e.getMessage());

		e = assertThrows(SvdParserException.class,
				() -> UtilsElement.getRequiredSingleFirstOrderChildElementLong(register, "addressOffset"));
		assertEquals("/register[CTRL]: Missing addressOffset element", e.getMessage());
	}

	@Test
	void testErrorsHaveThePathAndTheCause() throws ParserConfigurationException, SAXException, IOException {
		Element device = parse(DEVICE);
		Element register = child(device, "peripherals", "peripheral", "registers", "register");

		// The size of the register is not a boolean.
		SvdParserException e = assertThrows(SvdParserException.class,
				() -> UtilsElement.getSingleFirstOrderChildElementBoolean(register, "size"));
		assertEquals("/device/peripherals/peripheral[UART0]/registers/register[CTRL]/size"
				+ ": Invalid boolean value: \"32\"", e.getMessage());
		// The exception of the parser is kept as the cause.
		assertInstanceOf(SvdParserException.class, e.getCause());
		assertEquals("Invalid boolean value: \"32\"", e.getCause().getMessage());

		// A repeated element is reported in the same way.
		e = assertThrows(SvdParserException.class,
				() -> UtilsElement.getSingleFirstOrderChildElementBoolean(child(device, "cpu"), "mpuPresent"));
		assertEquals("/device/cpu[CM4]: More than one mpuPresent element", e.getMessage());
	}
}
