/*
 * SPDX-License-Identifier: Apache-2.0
 * SPDX-FileCopyrightText: Antonio Vázquez Blanco 2023-2026
 */
package io.svdparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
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

class SvdEnumeratedValuesTest {
	@Test
	void testEnumeratedValues() throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		SvdDevice dev = SvdDevice.fromFile(new File("src/test/resources/08_enumerated_values.svd"));
		SvdField field = dev.getPeripherals().get(0).getRegisters().get(0).getFields().get(0);

		List<SvdEnumeratedValues> groups = field.getEnumeratedValues();
		assertNotNull(groups);
		assertEquals(1, groups.size());

		SvdEnumeratedValues group = groups.get(0);
		assertEquals(SvdEnumeratedValuesUsage.READ_WRITE, group.getUsage());

		List<SvdEnumeratedValue> evs = group.getValues();
		assertNotNull(evs);
		assertEquals(4, evs.size());
		assertEquals("IDLE", evs.get(0).getName());
		assertEquals(0L, evs.get(0).getValue());
		assertEquals("RUN", evs.get(1).getName());
		assertEquals(1L, evs.get(1).getValue());
	}

	@Test
	void testEnumeratedValuesUsage() throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		SvdDevice dev = SvdDevice.fromFile(new File("src/test/resources/18_enumerated_values_usage.svd"));
		SvdField field = dev.getPeripherals().get(0).getRegisters().get(0).getFields().get(0);

		List<SvdEnumeratedValues> groups = field.getEnumeratedValues();
		assertNotNull(groups);
		assertEquals(2, groups.size());

		SvdEnumeratedValues readGroup = groups.get(0);
		assertEquals(SvdEnumeratedValuesUsage.READ, readGroup.getUsage());
		assertEquals(2, readGroup.getValues().size());
		assertEquals("Disabled", readGroup.getValues().get(0).getName());
		assertEquals(0L, readGroup.getValues().get(0).getValue());
		assertEquals("Enabled", readGroup.getValues().get(1).getName());
		assertEquals(1L, readGroup.getValues().get(1).getValue());

		SvdEnumeratedValues writeGroup = groups.get(1);
		assertEquals(SvdEnumeratedValuesUsage.WRITE, writeGroup.getUsage());
		assertEquals(1, writeGroup.getValues().size());
		assertEquals("Set", writeGroup.getValues().get(0).getName());
		assertEquals(1L, writeGroup.getValues().get(0).getValue());
	}

	@Test
	void testEnumeratedValuesUsageWhitespaceIsIgnored() throws SvdParserException {
		assertEquals(SvdEnumeratedValuesUsage.READ, SvdEnumeratedValuesUsage.fromString(" read "));
		assertThrows(SvdParserException.class, () -> SvdEnumeratedValuesUsage.fromString("re ad"));
	}

	@Test
	void testEnumeratedValuesName() throws ParserConfigurationException, SvdParserException {
		Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
		Element el = doc.createElement("enumeratedValues");

		// The name of a group is optional.
		assertNull(SvdEnumeratedValues.fromElement(el).getName());

		el.appendChild(doc.createElement("name")).setTextContent("TimerEnable");
		assertEquals("TimerEnable", SvdEnumeratedValues.fromElement(el).getName());
	}

	@Test
	void testEnumeratedValueFormats()
			throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		SvdDevice dev = SvdDevice.fromFile(new File("src/test/resources/19_enumerated_value_formats.svd"));
		SvdField field = dev.getPeripherals().get(0).getRegisters().get(0).getFields().get(0);

		List<SvdEnumeratedValue> evs = field.getEnumeratedValues().get(0).getValues();
		assertEquals(5, evs.size());
		assertEquals(12L, evs.get(0).getValue());
		assertEquals(3L, evs.get(1).getValue());
		// A leading zero does not make the value octal.
		assertEquals(10L, evs.get(2).getValue());
		// A hash marks a binary value, not a hexadecimal one.
		assertEquals(5L, evs.get(3).getValue());
		assertEquals(6L, evs.get(4).getValue());

		for (SvdEnumeratedValue ev : evs) {
			assertEquals(0L, ev.getDontCareMask());
			assertTrue(ev.matches(ev.getValue()));
			assertFalse(ev.matches(ev.getValue() + 1));
		}
	}

	@Test
	void testEnumeratedValueDontCareBits()
			throws SAXException, IOException, ParserConfigurationException, SvdParserException {
		SvdDevice dev = SvdDevice.fromFile(new File("src/test/resources/19_enumerated_value_formats.svd"));
		SvdField field = dev.getPeripherals().get(0).getRegisters().get(0).getFields().get(1);

		List<SvdEnumeratedValue> evs = field.getEnumeratedValues().get(0).getValues();
		assertEquals(4, evs.size());

		// #0000
		SvdEnumeratedValue off = evs.get(0);
		assertEquals(0L, off.getValue());
		assertEquals(0L, off.getDontCareMask());
		for (long value = 0; value < 16; value++)
			assertEquals(value == 0, off.matches(value));

		// #01xx
		SvdEnumeratedValue low = evs.get(1);
		assertEquals(0b0100L, low.getValue());
		assertEquals(0b0011L, low.getDontCareMask());
		for (long value = 0; value < 16; value++)
			assertEquals(value >= 4 && value <= 7, low.matches(value));
		assertEquals("SvdEnumeratedValue{name=\"Low\", description=\"Values 4 to 7\", value=0x4, dontCareMask=0x3}",
				low.toString());

		// 0b1X0X
		SvdEnumeratedValue high = evs.get(2);
		assertEquals(0b1000L, high.getValue());
		assertEquals(0b0101L, high.getDontCareMask());
		for (long value = 0; value < 16; value++)
			assertEquals(value == 8 || value == 9 || value == 12 || value == 13, high.matches(value));

		// The default entry has no value, so it has no mask and matches nothing.
		SvdEnumeratedValue reserved = evs.get(3);
		assertTrue(reserved.isDefault());
		assertNull(reserved.getValue());
		assertNull(reserved.getDontCareMask());
		for (long value = 0; value < 16; value++)
			assertFalse(reserved.matches(value));
	}

	@Test
	void testEnumeratedValueRange() throws ParserConfigurationException, SvdParserException {
		// The getters return a Long, so the limit is 63 bits.
		assertEquals(Long.MAX_VALUE, enumeratedValueOf("0x7FFFFFFFFFFFFFFF").getValue());
		assertEquals(Long.MAX_VALUE, enumeratedValueOf("#" + "x".repeat(63)).getDontCareMask());

		assertThrows(SvdParserException.class, () -> enumeratedValueOf("0x8000000000000000"));
		assertThrows(SvdParserException.class, () -> enumeratedValueOf("#" + "x".repeat(64)));
	}

	@Test
	void testEnumeratedValueWithoutNameIsRejected() throws ParserConfigurationException {
		Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
		Element el = doc.createElement("enumeratedValue");
		el.appendChild(doc.createElement("value")).setTextContent("1");

		SvdParserException e = assertThrows(SvdParserException.class, () -> SvdEnumeratedValue.fromElement(el));
		assertEquals("/enumeratedValue: Missing name element", e.getMessage());
	}

	private static SvdEnumeratedValue enumeratedValueOf(String value)
			throws ParserConfigurationException, SvdParserException {
		Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
		Element el = doc.createElement("enumeratedValue");
		el.appendChild(doc.createElement("name")).setTextContent("NAME");
		el.appendChild(doc.createElement("value")).setTextContent(value);
		return SvdEnumeratedValue.fromElement(el);
	}
}