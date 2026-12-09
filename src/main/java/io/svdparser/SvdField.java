/*
 * SPDX-License-Identifier: Apache-2.0
 * SPDX-FileCopyrightText: Antonio Vázquez Blanco 2023-2026
 */
package io.svdparser;

import java.util.ArrayList;
import java.util.List;

import org.w3c.dom.Element;

/**
 * This class represents a field within a register.
 */
public class SvdField {
	// A field is limited to 64 bits, as no SVD quantity is wider than that.
	private static final int MAX_BIT = 63;

	private String mName;
	private String mDescription;
	private Integer mBitOffset;
	private Integer mBitWidth;
	private SvdAccess mAccess;
	private List<SvdEnumeratedValues> mEnumeratedValues;

	/**
	 * Create an SvdField from a DOM element.
	 *
	 * @param el            DOM element object.
	 * @param defaultAccess Default access rights inherited from the parent register.
	 * @return A SvdField object.
	 * @throws SvdParserException on SVD format errors.
	 */
	public static SvdField fromElement(Element el, SvdAccess defaultAccess) throws SvdParserException {
		// Element null check
		if (el == null)
			return null;

		// XML node name check
		if (!el.getNodeName().equals("field"))
			throw new SvdParserException("Cannot build an SvdField from a " + el.getNodeName() + " node!");

		// Get name
		String name = UtilsElement.getRequiredSingleFirstOrderChildElementText(el, "name");

		// Get description
		String description = UtilsElement.getSingleFirstOrderChildElementText(el, "description");

		// The bit position is given in exactly one of three styles: bitOffset and
		// bitWidth, lsb and msb, or bitRange.
		boolean offsetWidthStyle = UtilsElement.getSingleFirstOrderChildElementByTagName(el, "bitOffset") != null
				|| UtilsElement.getSingleFirstOrderChildElementByTagName(el, "bitWidth") != null;
		boolean lsbMsbStyle = UtilsElement.getSingleFirstOrderChildElementByTagName(el, "lsb") != null
				|| UtilsElement.getSingleFirstOrderChildElementByTagName(el, "msb") != null;
		UtilsSchemaType.BitRange bitRange = UtilsElement.getSingleFirstOrderChildElementBitRange(el, "bitRange");
		int styles = (offsetWidthStyle ? 1 : 0) + (lsbMsbStyle ? 1 : 0) + (bitRange != null ? 1 : 0);
		if (styles == 0)
			throw new SvdParserException(UtilsElement.getElementPath(el) + ": Missing bit position");
		if (styles > 1)
			throw new SvdParserException(UtilsElement.getElementPath(el) + ": More than one bit position style");

		// The first and last bit are kept as long so that their sum cannot overflow.
		long firstBit;
		long lastBit;
		if (offsetWidthStyle) {
			firstBit = UtilsElement.getRequiredSingleFirstOrderChildElementInt(el, "bitOffset");
			int width = UtilsElement.getRequiredSingleFirstOrderChildElementInt(el, "bitWidth");
			if (width == 0)
				throw new SvdParserException(
						UtilsElement.getElementPath(el) + "/bitWidth: The width of a field cannot be 0");
			lastBit = firstBit + width - 1;
		} else if (lsbMsbStyle) {
			firstBit = UtilsElement.getRequiredSingleFirstOrderChildElementInt(el, "lsb");
			lastBit = UtilsElement.getRequiredSingleFirstOrderChildElementInt(el, "msb");
		} else {
			firstBit = bitRange.lsb();
			lastBit = bitRange.msb();
		}
		if (lastBit < firstBit)
			throw new SvdParserException(UtilsElement.getElementPath(el) + ": msb is below lsb");
		if (lastBit > MAX_BIT)
			throw new SvdParserException(
					UtilsElement.getElementPath(el) + ": A field cannot go above bit " + MAX_BIT);
		int bitOffset = (int) firstBit;
		int bitWidth = (int) (lastBit - firstBit + 1);

		// Parse access
		SvdAccess access = defaultAccess;
		String accessText = UtilsElement.getSingleFirstOrderChildElementText(el, "access");
		if (accessText != null)
			access = SvdAccess.fromString(accessText);

		// Parse enumeratedValues (a field may have up to two blocks: one for read, one
		// for write)
		List<SvdEnumeratedValues> enumeratedValues = null;
		for (Element evsElement : UtilsElement.getFirstOrderChildElementsByTagName(el, "enumeratedValues")) {
			if (enumeratedValues == null)
				enumeratedValues = new ArrayList<>();
			enumeratedValues.add(SvdEnumeratedValues.fromElement(evsElement));
		}

		return new SvdField(name, description, bitOffset, bitWidth, access, enumeratedValues);
	}

	private SvdField(String name, String description, Integer bitOffset, Integer bitWidth, SvdAccess access,
			List<SvdEnumeratedValues> enumeratedValues) {
		mName = name;
		mDescription = description;
		mBitOffset = bitOffset;
		mBitWidth = bitWidth;
		mAccess = access;
		mEnumeratedValues = enumeratedValues;
	}

	/**
	 * Get the field name.
	 *
	 * @return The field name.
	 */
	public String getName() {
		return mName;
	}

	/**
	 * Get the field description.
	 *
	 * @return The field description.
	 */
	public String getDescription() {
		return mDescription;
	}

	/**
	 * Get the bit offset of the field.
	 *
	 * @return The bit offset.
	 */
	public Integer getBitOffset() {
		return mBitOffset;
	}

	/**
	 * Get the bit width of the field.
	 *
	 * @return The bit width, which is 1 or more.
	 */
	public Integer getBitWidth() {
		return mBitWidth;
	}

	/**
	 * Get the least significant bit position of the field.
	 *
	 * @return The LSB position.
	 */
	public Integer getLsb() {
		return mBitOffset;
	}

	/**
	 * Get the most significant bit position of the field.
	 *
	 * @return The MSB position.
	 */
	public Integer getMsb() {
		return mBitOffset + mBitWidth - 1;
	}

	/**
	 * Get the bit range string of the field.
	 *
	 * @return The bit range string (e.g., "[7:0]").
	 */
	public String getBitRange() {
		int msb = getMsb();
		int lsb = getLsb();
		return "[" + msb + ":" + lsb + "]";
	}

	/**
	 * Get the access permission for this field.
	 *
	 * @return The {@link SvdAccess} value, or null if not specified.
	 */
	public SvdAccess getAccess() {
		return mAccess;
	}

	/**
	 * Get the enumerated values groups for this field.
	 *
	 * @return A list of {@link SvdEnumeratedValues} groups, or {@code null} if none
	 *         are defined. A field with no separate read/write semantics has one
	 *         group with usage {@link SvdEnumeratedValuesUsage#READ_WRITE}; a field
	 *         with split semantics has two groups, one with
	 *         {@link SvdEnumeratedValuesUsage#READ} and one with
	 *         {@link SvdEnumeratedValuesUsage#WRITE}.
	 */
	public List<SvdEnumeratedValues> getEnumeratedValues() {
		return mEnumeratedValues;
	}

	public String toString() {
		StringBuilder sb = new StringBuilder();
		sb.append("SvdField{name=\"" + mName + "\"");
		if (mDescription != null)
			sb.append(", description=\"" + mDescription + "\"");
		if (mBitOffset != null) {
			sb.append(", bitOffset=" + mBitOffset);
			if (mBitWidth != null)
				sb.append(", bitWidth=" + mBitWidth);
		}
		if (mAccess != null)
			sb.append(", access=\"" + mAccess.getSvdValue() + "\"");
		if (mEnumeratedValues != null && !mEnumeratedValues.isEmpty()) {
			sb.append(", enumeratedValues=[");
			for (SvdEnumeratedValues evs : mEnumeratedValues)
				sb.append(evs.toString() + ",");
			sb.append("]");
		}
		sb.append("}");
		return sb.toString();
	}
}
