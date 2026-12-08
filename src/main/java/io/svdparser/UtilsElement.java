/*
 * SPDX-License-Identifier: Apache-2.0
 * SPDX-FileCopyrightText: Antonio Vázquez Blanco 2023-2026
 */
package io.svdparser;

import java.util.ArrayList;
import java.util.List;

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
