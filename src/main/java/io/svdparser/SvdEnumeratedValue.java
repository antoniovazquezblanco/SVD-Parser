/*
 * SPDX-License-Identifier: Apache-2.0
 * SPDX-FileCopyrightText: Antonio Vázquez Blanco 2023-2026
 */
package io.svdparser;

import org.w3c.dom.Element;

/**
 * This class represents a single enumerated value within an enumeratedValues
 * container of a field. Each entry defines a symbolic name and description for
 * a specific numeric value that the field can hold.
 */
public class SvdEnumeratedValue {
	private String mName;
	private String mDescription;
	private Long mValue;
	private Long mDontCareMask;
	private Boolean mIsDefault;

	/**
	 * Create an SvdEnumeratedValue from a DOM element.
	 *
	 * @param el DOM element object.
	 * @return An SvdEnumeratedValue object.
	 * @throws SvdParserException on SVD format errors.
	 */
	public static SvdEnumeratedValue fromElement(Element el) throws SvdParserException {
		if (el == null)
			return null;

		if (!el.getNodeName().equals("enumeratedValue"))
			throw new SvdParserException("Cannot build an SvdEnumeratedValue from a " + el.getNodeName() + " node!");

		Element nameElement = UtilsElement.getSingleFirstOrderChildElementByTagName(el, "name");
		String name = nameElement.getTextContent();

		String description = null;
		Element descriptionElement = UtilsElement.getSingleFirstOrderChildElementByTagName(el, "description");
		if (descriptionElement != null)
			description = descriptionElement.getTextContent();

		Long value = null;
		Long dontCareMask = null;
		Element valueElement = UtilsElement.getSingleFirstOrderChildElementByTagName(el, "value");
		if (valueElement != null) {
			String text = valueElement.getTextContent();
			UtilsSchemaType.MaskedValue parsed = UtilsSchemaType.parseEnumeratedValueDataType(text);
			// A Long holds 63 bits before it turns negative.
			if (parsed.value().bitLength() >= Long.SIZE || parsed.dontCareMask().bitLength() >= Long.SIZE)
				throw new SvdParserException("Enumerated value does not fit in 63 bits: \"" + text + "\"");
			value = parsed.value().longValue();
			dontCareMask = parsed.dontCareMask().longValue();
		}

		Boolean isDefault = false;
		Element isDefaultElement = UtilsElement.getSingleFirstOrderChildElementByTagName(el, "isDefault");
		if (isDefaultElement != null)
			isDefault = UtilsSchemaType.parseBoolean(isDefaultElement.getTextContent());

		return new SvdEnumeratedValue(name, description, value, dontCareMask, isDefault);
	}

	private SvdEnumeratedValue(String name, String description, Long value, Long dontCareMask, Boolean isDefault) {
		mName = name;
		mDescription = description;
		mValue = value;
		mDontCareMask = dontCareMask;
		mIsDefault = isDefault;
	}

	/**
	 * Get the enumerated value name.
	 *
	 * @return The symbolic name for this enumerated value.
	 */
	public String getName() {
		return mName;
	}

	/**
	 * Get the enumerated value description.
	 *
	 * @return A human-readable description of this value.
	 */
	public String getDescription() {
		return mDescription;
	}

	/**
	 * Get the numeric value.
	 *
	 * @return The numeric value with any don't-care bit read as 0, or null if not
	 *         specified.
	 */
	public Long getValue() {
		return mValue;
	}

	/**
	 * Get the mask of the don't-care bits of the value. A value written as
	 * {@code #1x} has value 2 and mask 1.
	 *
	 * @return A mask with a bit set for every don't-care bit, zero if the value
	 *         has none, or null if no value is specified.
	 */
	public Long getDontCareMask() {
		return mDontCareMask;
	}

	/**
	 * Check whether this entry describes a field value, ignoring the don't-care
	 * bits.
	 *
	 * @param fieldValue The field value to check.
	 * @return True if the field value matches this entry. Always false if no
	 *         value is specified, as for the default entry.
	 */
	public boolean matches(long fieldValue) {
		if (mValue == null)
			return false;
		return (fieldValue & ~mDontCareMask) == mValue;
	}

	/**
	 * Check whether this is the default enumerated value.
	 *
	 * @return True if this entry is the default catch-all value.
	 */
	public Boolean isDefault() {
		return mIsDefault;
	}

	public String toString() {
		StringBuilder sb = new StringBuilder();
		sb.append("SvdEnumeratedValue{name=\"" + mName + "\"");
		if (mDescription != null)
			sb.append(", description=\"" + mDescription + "\"");
		if (mValue != null)
			sb.append(", value=0x" + Long.toHexString(mValue));
		if (mDontCareMask != null && mDontCareMask != 0)
			sb.append(", dontCareMask=0x" + Long.toHexString(mDontCareMask));
		if (Boolean.TRUE.equals(mIsDefault))
			sb.append(", isDefault=true");
		sb.append("}");
		return sb.toString();
	}
}
