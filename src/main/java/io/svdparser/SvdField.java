/*
 * SPDX-License-Identifier: Apache-2.0
 * SPDX-FileCopyrightText: Antonio Vázquez Blanco 2023-2026
 */
package io.svdparser;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.w3c.dom.Element;

/**
 * This class represents a field within a register.
 */
public class SvdField {
	private static final Pattern BIT_RANGE_PATTERN = Pattern.compile("\\[(\\d+):(\\d+)\\]");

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

		// Bit positioning can be specified in three ways: bitRangeLsbMsbStyle,
		// bitRangeOffsetWidthStyle, bitRangePattern
		Integer bitOffset = null;
		Integer bitWidth = null;

		// Try to parse bitRangeOffsetWidthStyle
		Integer offset = UtilsElement.getSingleFirstOrderChildElementInt(el, "bitOffset");
		Integer width = UtilsElement.getSingleFirstOrderChildElementInt(el, "bitWidth");
		if (offset != null && width != null) {
			bitOffset = offset;
			bitWidth = width;
		}

		// Try to parse bitRangeLsbMsbStyle
		if (bitOffset == null || bitWidth == null) {
			Integer lsb = UtilsElement.getSingleFirstOrderChildElementInt(el, "lsb");
			Integer msb = UtilsElement.getSingleFirstOrderChildElementInt(el, "msb");
			if (lsb != null && msb != null) {
				bitOffset = lsb;
				bitWidth = msb - lsb + 1;
			}
		}

		// Try to parse bitRangePattern
		if (bitOffset == null || bitWidth == null) {
			String bitRange = UtilsElement.getSingleFirstOrderChildElementText(el, "bitRange");
			if (bitRange != null) {
				Matcher matcher = BIT_RANGE_PATTERN.matcher(bitRange);
				if (matcher.matches()) {
					int msb = Integer.parseInt(matcher.group(1));
					int lsb = Integer.parseInt(matcher.group(2));
					bitOffset = lsb;
					bitWidth = msb - lsb + 1;
				}
			}
		}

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
	 * @return The bit offset, or null if not specified.
	 */
	public Integer getBitOffset() {
		return mBitOffset;
	}

	/**
	 * Get the bit width of the field.
	 *
	 * @return The bit width, or null if not specified.
	 */
	public Integer getBitWidth() {
		return mBitWidth;
	}

	/**
	 * Get the least significant bit position of the field.
	 *
	 * @return The LSB position, or null if not specified.
	 */
	public Integer getLsb() {
		return mBitOffset;
	}

	/**
	 * Get the most significant bit position of the field.
	 *
	 * @return The MSB position, or null if not specified.
	 */
	public Integer getMsb() {
		if (mBitOffset == null || mBitWidth == null)
			return null;
		return mBitOffset + mBitWidth - 1;
	}

	/**
	 * Get the bit range string of the field.
	 *
	 * @return The bit range string (e.g., "[7:0]"), or null if not specified.
	 */
	public String getBitRange() {
		if (mBitOffset == null || mBitWidth == null)
			return null;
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
