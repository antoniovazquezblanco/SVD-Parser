/*
 * SPDX-License-Identifier: Apache-2.0
 * SPDX-FileCopyrightText: Antonio Vázquez Blanco 2023-2026
 */
package io.svdparser;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * Helpers to read the child elements of an XML element.
 */
final class UtilsElement {
	private UtilsElement() {
	}

	static List<Element> getFirstOrderChildElementsByTagName(Element parent, String name) {
		List<Element> nodeList = new ArrayList<>();
		for (Node child = parent.getFirstChild(); child != null; child = child.getNextSibling())
			if (child.getNodeType() == Node.ELEMENT_NODE && name.equals(child.getNodeName()))
				nodeList.add((Element) child);
		return nodeList;
	}

	static Element getSingleFirstOrderChildElementByTagName(Element parent, String name) throws SvdParserException {
		List<Element> elements = UtilsElement.getFirstOrderChildElementsByTagName(parent, name);
		if (elements.size() == 0)
			return null;
		if (elements.size() > 1)
			throw new SvdParserException(getElementPath(parent) + ": More than one " + name + " element");
		return elements.get(0);
	}

	/**
	 * Get a single first order child element that must be present.
	 *
	 * @param parent The parent element.
	 * @param name   The tag name of the child element.
	 * @return The child element.
	 * @throws SvdParserException if there is not exactly one such child element.
	 */
	static Element getRequiredSingleFirstOrderChildElementByTagName(Element parent, String name)
			throws SvdParserException {
		return requireSingleFirstOrderChildElement(parent, name,
				getSingleFirstOrderChildElementByTagName(parent, name));
	}

	/**
	 * Get the text of a single first order child element.
	 *
	 * @param parent The parent element.
	 * @param name   The tag name of the child element.
	 * @return The text of the child element, or null if there is none.
	 * @throws SvdParserException if there is more than one such child element.
	 */
	static String getSingleFirstOrderChildElementText(Element parent, String name) throws SvdParserException {
		Element element = getSingleFirstOrderChildElementByTagName(parent, name);
		return (element != null) ? element.getTextContent() : null;
	}

	/**
	 * Get the text of a single first order child element that must be present.
	 *
	 * @param parent The parent element.
	 * @param name   The tag name of the child element.
	 * @return The text of the child element.
	 * @throws SvdParserException if there is not exactly one such child element.
	 */
	static String getRequiredSingleFirstOrderChildElementText(Element parent, String name) throws SvdParserException {
		return requireSingleFirstOrderChildElement(parent, name, getSingleFirstOrderChildElementText(parent, name));
	}

	/**
	 * Get the value of a single first order child element of type boolean.
	 *
	 * @param parent The parent element.
	 * @param name   The tag name of the child element.
	 * @return The value of the child element, or null if there is none.
	 * @throws SvdParserException if there is more than one such child element, or
	 *                            its text is not a valid boolean.
	 */
	static Boolean getSingleFirstOrderChildElementBoolean(Element parent, String name) throws SvdParserException {
		return parseSingleFirstOrderChildElement(parent, name, UtilsSchemaType::parseBoolean);
	}

	/**
	 * Get the value of a single first order child element of type
	 * scaledNonNegativeInteger that has to fit in an int.
	 *
	 * @param parent The parent element.
	 * @param name   The tag name of the child element.
	 * @return The value of the child element, or null if there is none.
	 * @throws SvdParserException if there is more than one such child element, or
	 *                            its text is not a valid number of up to 31 bits.
	 */
	static Integer getSingleFirstOrderChildElementInt(Element parent, String name) throws SvdParserException {
		return parseSingleFirstOrderChildElement(parent, name,
				text -> parseScaledNonNegativeInteger(text, Integer.SIZE - 1).intValue());
	}

	/**
	 * Get the value of a single first order child element of type
	 * scaledNonNegativeInteger that must be present and has to fit in an int.
	 *
	 * @param parent The parent element.
	 * @param name   The tag name of the child element.
	 * @return The value of the child element.
	 * @throws SvdParserException if there is not exactly one such child element,
	 *                            or its text is not a valid number of up to 31
	 *                            bits.
	 */
	static Integer getRequiredSingleFirstOrderChildElementInt(Element parent, String name) throws SvdParserException {
		return requireSingleFirstOrderChildElement(parent, name, getSingleFirstOrderChildElementInt(parent, name));
	}

	/**
	 * Get the value of a single first order child element of type
	 * scaledNonNegativeInteger that must be present and has to fit in a long.
	 *
	 * @param parent The parent element.
	 * @param name   The tag name of the child element.
	 * @return The value of the child element.
	 * @throws SvdParserException if there is not exactly one such child element,
	 *                            or its text is not a valid number of up to 63
	 *                            bits.
	 */
	static Long getRequiredSingleFirstOrderChildElementLong(Element parent, String name) throws SvdParserException {
		return requireSingleFirstOrderChildElement(parent, name, parseSingleFirstOrderChildElement(parent, name,
				text -> parseScaledNonNegativeInteger(text, Long.SIZE - 1).longValue()));
	}

	/**
	 * Get the value of a single first order child element of type bitRangeType.
	 *
	 * @param parent The parent element.
	 * @param name   The tag name of the child element.
	 * @return The value of the child element, or null if there is none.
	 * @throws SvdParserException if there is more than one such child element, or
	 *                            its text is not a valid bit range.
	 */
	static UtilsSchemaType.BitRange getSingleFirstOrderChildElementBitRange(Element parent, String name)
			throws SvdParserException {
		return parseSingleFirstOrderChildElement(parent, name, UtilsSchemaType::parseBitRangeType);
	}

	// Parse the text of a single first order child element, or return null if
	// there is none. A parsing error is reported with the path of the element.
	private static <T> T parseSingleFirstOrderChildElement(Element parent, String name, Function<String, T> parser)
			throws SvdParserException {
		Element element = getSingleFirstOrderChildElementByTagName(parent, name);
		if (element == null)
			return null;
		try {
			return parser.apply(element.getTextContent());
		} catch (SvdParserException e) {
			throw new SvdParserException(getElementPath(element) + ": " + e.getMessage(), e);
		}
	}

	private static <T> T requireSingleFirstOrderChildElement(Element parent, String name, T value)
			throws SvdParserException {
		if (value == null)
			throw new SvdParserException(getElementPath(parent) + ": Missing " + name + " element");
		return value;
	}

	// The type sets no upper limit, so the caller says how many bits it can hold.
	private static BigInteger parseScaledNonNegativeInteger(String text, int maxBits) throws SvdParserException {
		BigInteger value = UtilsSchemaType.parseScaledNonNegativeInteger(text);
		if (value.bitLength() > maxBits)
			throw new SvdParserException("Value does not fit in " + maxBits + " bits: \"" + text + "\"");
		return value;
	}

	/**
	 * Get the path of an element in its document, to tell where an error is. An
	 * element that has a name shows it in brackets, as in
	 * {@code /device/peripherals/peripheral[UART0]/registers/register[CTRL]/size}.
	 *
	 * @param element The element to locate.
	 * @return The path of the element.
	 */
	static String getElementPath(Element element) {
		StringBuilder path = new StringBuilder();
		Node node = element;
		while (node != null && node.getNodeType() == Node.ELEMENT_NODE) {
			String step = "/" + node.getNodeName();
			// The device is the root of every path, so its name is left out.
			List<Element> names = getFirstOrderChildElementsByTagName((Element) node, "name");
			if (!names.isEmpty() && !node.getNodeName().equals("device"))
				step += "[" + names.get(0).getTextContent().trim() + "]";
			path.insert(0, step);
			node = node.getParentNode();
		}
		return path.toString();
	}
}
