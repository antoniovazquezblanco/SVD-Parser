/*
 * SPDX-License-Identifier: Apache-2.0
 * SPDX-FileCopyrightText: Antonio Vázquez Blanco 2023-2026
 */
package io.svdparser;

import java.util.ArrayList;
import java.util.List;

import org.w3c.dom.Element;

/**
 * This class represents a device peripheral.
 */
public class SvdPeripheral {
	private String mName;
	private String mVersion;
	private String mDescription;
	private String mGroupName;
	private Long mBaseAddr;
	private List<SvdAddressBlock> mAddressBlocks;
	private List<SvdInterrupt> mInterrupts;
	private List<SvdRegister> mRegisters;

	/**
	 * Create an SvdPeripheral from a DOM element.
	 *
	 * @param el            DOM element object.
	 * @param defaultSize   Default register size inherited from the device.
	 * @param defaultAccess Default access mode inherited from the device.
	 * @param otherPeriphs  Peripherals to search for peripheral derivation.
	 * @return A list of SvdPeripheral objects.
	 * @throws SvdParserException on SVD format errors.
	 */
	public static ArrayList<SvdPeripheral> fromElement(Element el, int defaultSize, SvdAccess defaultAccess,
			List<SvdPeripheral> otherPeriphs) throws SvdParserException {
		// Element null check
		if (el == null)
			return null;

		// XML node name check
		if (!el.getNodeName().equals("peripheral"))
			throw new SvdParserException("Cannot build an SvdPeripheral from a " + el.getNodeName() + " node!");

		// Get a name. The name is parsed first to be able to provide better error msg
		// on derivedFrom parsing...
		Element nameElement = UtilsElement.getSingleFirstOrderChildElementByTagName(el, "name");
		String name = nameElement.getTextContent();

		// Check if the peripheral derives from any other...
		SvdPeripheral derivedFrom = null;
		String derivedFromName = el.getAttribute("derivedFrom");
		if (derivedFromName != null && !derivedFromName.equals("")) {
			derivedFrom = getPeripheralFromName(otherPeriphs, derivedFromName);
			if (derivedFrom == null)
				throw new SvdParserException(
						"Cannot find peripheral " + derivedFromName + " to derive " + name + " from...");
		}

		// Parse dim elements
		Element dimElement = UtilsElement.getSingleFirstOrderChildElementByTagName(el, "dim");
		Integer dim = (dimElement != null) ? Integer.decode(dimElement.getTextContent()) : 1;
		Element dimIncrementElement = UtilsElement.getSingleFirstOrderChildElementByTagName(el, "dimIncrement");
		Integer dimIncrement = (dimIncrementElement != null) ? Integer.decode(dimIncrementElement.getTextContent()) : 0;

		// Get version
		String version = null;
		Element versionElement = UtilsElement.getSingleFirstOrderChildElementByTagName(el, "version");
		if (versionElement != null)
			version = versionElement.getTextContent();

		// Get description
		String description = null;
		Element descriptionElement = UtilsElement.getSingleFirstOrderChildElementByTagName(el, "description");
		if (descriptionElement != null)
			description = descriptionElement.getTextContent();

		// Get group name
		String groupName = null;
		Element groupNameElement = UtilsElement.getSingleFirstOrderChildElementByTagName(el, "groupName");
		if (groupNameElement != null)
			groupName = groupNameElement.getTextContent();

		// Get the base addr
		Element baseAddrElement = UtilsElement.getSingleFirstOrderChildElementByTagName(el, "baseAddress");
		Long baseAddr = Long.decode(baseAddrElement.getTextContent());

		// Try to parse a size element
		Element sizeElement = UtilsElement.getSingleFirstOrderChildElementByTagName(el, "size");
		if (sizeElement != null)
			defaultSize = Integer.decode(sizeElement.getTextContent());

		// Peripheral-level access overrides the device default
		Element accessElement = UtilsElement.getSingleFirstOrderChildElementByTagName(el, "access");
		if (accessElement != null)
			defaultAccess = SvdAccess.fromString(accessElement.getTextContent());

		// Parse address blocks
		List<SvdAddressBlock> addressBlocks = new ArrayList<>();
		for (Element e : UtilsElement.getFirstOrderChildElementsByTagName(el, "addressBlock"))
			addressBlocks.add(SvdAddressBlock.fromElement(e));

		// Parse interrupts
		List<SvdInterrupt> interrupts = new ArrayList<>();
		for (Element e : UtilsElement.getFirstOrderChildElementsByTagName(el, "interrupt"))
			interrupts.add(SvdInterrupt.fromElement(e));

		// Parse registers and clusters
		Element registersElement = UtilsElement.getSingleFirstOrderChildElementByTagName(el, "registers");
		List<SvdRegister> registers = SvdRegisters.fromElement(registersElement, defaultSize, defaultAccess);

		ArrayList<SvdPeripheral> periph = new ArrayList<SvdPeripheral>();
		for (Integer i = 0; i < dim; i++) {
			Integer addrIncrement = i * dimIncrement;
			String periphName = name.formatted(String.valueOf(i));
			periph.add(new SvdPeripheral(derivedFrom, periphName, version, description, groupName,
					baseAddr + addrIncrement, addressBlocks, interrupts, registers));
		}
		return periph;
	}

	private static SvdPeripheral getPeripheralFromName(List<SvdPeripheral> periphs, String name) {
		if (periphs == null)
			return null;
		for (SvdPeripheral p : periphs)
			if (p.getName().equals(name))
				return p;
		return null;
	}

	private SvdPeripheral(SvdPeripheral derivedFrom, String name, String version, String description, String groupName,
			Long baseAddr, List<SvdAddressBlock> addressBlocks, List<SvdInterrupt> interrupts,
			List<SvdRegister> registers) {
		mName = name;
		mVersion = version;
		mDescription = description;
		mGroupName = groupName;
		mBaseAddr = baseAddr;
		mAddressBlocks = new ArrayList<SvdAddressBlock>();
		mInterrupts = new ArrayList<SvdInterrupt>();
		mRegisters = new ArrayList<SvdRegister>();
		if (derivedFrom != null) {
			mVersion = (mVersion != null) ? mVersion : derivedFrom.getVersion();
			mDescription = (mDescription != null) ? mDescription : derivedFrom.getDescription();
			mGroupName = (mGroupName != null) ? mGroupName : derivedFrom.getGroupName();
			mAddressBlocks.addAll(derivedFrom.getAddressBlocks());
			mInterrupts.addAll(derivedFrom.getInterrupts());
			mRegisters.addAll(derivedFrom.getRegisters());
		}
		mAddressBlocks.addAll(addressBlocks);
		mInterrupts.addAll(interrupts);
		mRegisters.addAll(registers);
	}

	/**
	 * Get the peripheral name.
	 * 
	 * @return A string representing a peripheral name.
	 */
	public String getName() {
		return mName;
	}

	/**
	 * Get the peripheral version.
	 *
	 * @return The peripheral version.
	 */
	public String getVersion() {
		return mVersion;
	}

	/**
	 * Get the peripheral description.
	 *
	 * @return The peripheral description.
	 */
	public String getDescription() {
		return mDescription;
	}

	/**
	 * Get the peripheral group name.
	 *
	 * @return The peripheral group name.
	 */
	public String getGroupName() {
		return mGroupName;
	}

	/**
	 * Get the peripheral base address.
	 *
	 * @return The base address of the peripheral.
	 */
	public Long getBaseAddr() {
		return mBaseAddr;
	}

	/**
	 * Get a list of address blocks that the peripheral contains.
	 *
	 * @return A list of SvdAddressBlock objects.
	 */
	public List<SvdAddressBlock> getAddressBlocks() {
		return mAddressBlocks;
	}

	/**
	 * Get the list of interrupts associated with this peripheral.
	 *
	 * @return A list of SvdInterrupt objects, empty if none are defined.
	 */
	public List<SvdInterrupt> getInterrupts() {
		return mInterrupts;
	}

	/**
	 * Get a list of registers that the peripheral contains.
	 *
	 * @return A list of SvdRegister objects.
	 */
	public List<SvdRegister> getRegisters() {
		return mRegisters;
	}

	public String toString() {
		StringBuilder sb = new StringBuilder();
		sb.append("SvdPeripheral{");
		sb.append("name=\"" + mName + "\"");
		if (mVersion != null)
			sb.append(", version=\"" + mVersion + "\"");
		if (mDescription != null)
			sb.append(", description=\"" + mDescription + "\"");
		if (mGroupName != null)
			sb.append(", groupName=\"" + mGroupName + "\"");
		sb.append(", baseAddr=0x" + Long.toHexString(mBaseAddr));
		if (mInterrupts != null && !mInterrupts.isEmpty()) {
			sb.append(", interrupts=[");
			for (SvdInterrupt irq : mInterrupts)
				sb.append(irq.toString() + ",");
			sb.append("]");
		}
		sb.append(", regs=[");
		for (SvdRegister r : mRegisters)
			sb.append(r.toString() + ",");
		sb.append("]");
		sb.append("}");
		return sb.toString();
	}
}
