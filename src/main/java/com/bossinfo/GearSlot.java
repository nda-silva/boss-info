package com.bossinfo;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.runelite.api.gameval.SpriteID;

/**
 * Gear slots as the wiki's {@code {{Recommended equipment}}} template names them.
 */
@Getter
@RequiredArgsConstructor
public enum GearSlot
{
	HEAD("head", "Head", SpriteID.Wornicons.HEAD),
	CAPE("cape", "Cape", SpriteID.Wornicons.CAPE),
	NECK("neck", "Neck", SpriteID.Wornicons.NECK),
	AMMO("ammo", "Ammo", SpriteID.Wornicons.AMMUNITION),
	WEAPON("weapon", "Weapon", SpriteID.Wornicons.WEAPON),
	BODY("body", "Body", SpriteID.Wornicons.TORSO),
	SHIELD("shield", "Shield", SpriteID.Wornicons.SHIELD),
	LEGS("legs", "Legs", SpriteID.Wornicons.LEGS),
	HANDS("hands", "Hands", SpriteID.Wornicons.HANDS),
	FEET("feet", "Feet", SpriteID.Wornicons.FEET),
	RING("ring", "Ring", SpriteID.Wornicons.RING),
	SPECIAL("special", "Special attack", SpriteID.Wornicons.WEAPON),
	TWO_HANDED("2h", "Two-handed", SpriteID.Wornicons.WEAPON);

	/**
	 * Layout of the in-game equipment screen, row by row; null cells are empty.
	 */
	static final GearSlot[][] EQUIPMENT_SCREEN = {
		{null, HEAD, null},
		{CAPE, NECK, AMMO},
		{WEAPON, BODY, SHIELD},
		{null, LEGS, null},
		{HANDS, FEET, RING},
	};

	private final String key;
	private final String label;
	private final int emptySprite;

	/**
	 * The slot with this template key, or null.
	 */
	static GearSlot byKey(String key)
	{
		for (GearSlot slot : values())
		{
			if (slot.key.equals(key))
			{
				return slot;
			}
		}
		return null;
	}
}
