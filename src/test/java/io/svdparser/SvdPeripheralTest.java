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
	void testDerivedPeripheralInherits()
			throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		SvdPeripheral inherit = derivedFromPeripheral("INHERIT");

		// A derived peripheral that only has a name and a base address gets everything
		// else from the peripheral it derives from.
		assertEquals(0x40020000L, inherit.getBaseAddr());
		assertEquals("Peripheral the others derive from", inherit.getDescription());
		assertEquals(1, inherit.getAddressBlocks().size());
		assertEquals(0x10L, inherit.getAddressBlocks().get(0).getSize());
		assertEquals(List.of("BASE_IRQ"), interruptNames(inherit));
		assertEquals(List.of("CH_CONFIG", "CTRL", "STATUS"), registerNames(inherit));
	}

	@Test
	void testDerivedPeripheralOverridesAddressBlocks()
			throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		SvdPeripheral periph = derivedFromPeripheral("OWN_BLOCK");

		// Its own address block replaces the inherited one.
		assertEquals(1, periph.getAddressBlocks().size());
		assertEquals(0x20L, periph.getAddressBlocks().get(0).getSize());

		// The rest is still inherited.
		assertEquals(List.of("BASE_IRQ"), interruptNames(periph));
		assertEquals(List.of("CH_CONFIG", "CTRL", "STATUS"), registerNames(periph));
	}

	@Test
	void testDerivedPeripheralOverridesInterrupts()
			throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		SvdPeripheral periph = derivedFromPeripheral("OWN_IRQ");

		// Its own interrupt replaces the inherited one.
		assertEquals(List.of("OWN_IRQ"), interruptNames(periph));
		assertEquals(2, periph.getInterrupts().get(0).getValue());

		// The rest is still inherited.
		assertEquals(1, periph.getAddressBlocks().size());
		assertEquals(0x10L, periph.getAddressBlocks().get(0).getSize());
		assertEquals(List.of("CH_CONFIG", "CTRL", "STATUS"), registerNames(periph));
	}

	@Test
	void testDerivedPeripheralOverridesRegistersByName()
			throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		SvdPeripheral periph = derivedFromPeripheral("OWN_REGS");
		List<SvdRegister> regs = periph.getRegisters();

		// A register of its own replaces the inherited register of the same name,
		// in the same place. The other inherited registers are kept, and its new
		// registers come after them.
		assertEquals(List.of("CH_CONFIG", "CTRL", "STATUS", "EXTRA"), registerNames(periph));

		// A register in a cluster is matched by its name with the cluster prefix.
		assertEquals("Redefined channel configuration", regs.get(0).getDescription());
		assertEquals(16, regs.get(0).getSize());
		assertEquals("Redefined control register", regs.get(1).getDescription());
		assertEquals(8, regs.get(1).getSize());
		assertEquals("Status register", regs.get(2).getDescription());
		assertEquals(32, regs.get(2).getSize());
		assertEquals(0xC, regs.get(3).getOffset());

		// The peripheral it derives from is not changed.
		SvdPeripheral base = derivedFromPeripheral("BASE");
		assertEquals(List.of("CH_CONFIG", "CTRL", "STATUS"), registerNames(base));
		assertEquals("Control register", base.getRegisters().get(1).getDescription());
	}

	@Test
	void testDerivedPeripheralWithDim()
			throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		SvdPeripheral first = derivedFromPeripheral("ARRAY0");
		SvdPeripheral second = derivedFromPeripheral("ARRAY1");

		assertEquals(0x40060000L, first.getBaseAddr());
		assertEquals(0x40061000L, second.getBaseAddr());

		// Every peripheral of the array inherits and overrides in the same way.
		for (SvdPeripheral periph : List.of(first, second)) {
			assertEquals(1, periph.getAddressBlocks().size());
			assertEquals(List.of("ARRAY_IRQ"), interruptNames(periph));
			assertEquals(List.of("CH_CONFIG", "CTRL", "STATUS"), registerNames(periph));
		}
	}

	// The peripheral of the given name in the derivedFrom test file.
	private static SvdPeripheral derivedFromPeripheral(String name)
			throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		SvdDevice dev = SvdDevice.fromFile(new File("src/test/resources/22_derived_from.svd"));
		for (SvdPeripheral periph : dev.getPeripherals())
			if (periph.getName().equals(name))
				return periph;
		throw new IllegalArgumentException(name);
	}

	private static List<String> interruptNames(SvdPeripheral periph) {
		List<String> names = new ArrayList<>();
		for (SvdInterrupt interrupt : periph.getInterrupts())
			names.add(interrupt.getName());
		return names;
	}

	private static List<String> registerNames(SvdPeripheral periph) {
		List<String> names = new ArrayList<>();
		for (SvdRegister register : periph.getRegisters())
			names.add(register.getName());
		return names;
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
