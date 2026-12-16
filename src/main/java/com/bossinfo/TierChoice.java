package com.bossinfo;

/**
 * What a gear card shows: one of the wiki's tiers, or the player's Custom gear. Custom is no {@link GearTier}, so
 * the tier setting never holds it.
 */
enum TierChoice
{
	LOW(GearTier.LOW),
	MID(GearTier.MID),
	HIGH(GearTier.HIGH),
	CUSTOM(null);

	/**
	 * The tier shown, null for Custom.
	 */
	final GearTier tier;

	TierChoice(GearTier tier)
	{
		this.tier = tier;
	}

	static TierChoice of(GearTier tier)
	{
		for (TierChoice choice : values())
		{
			if (choice.tier == tier)
			{
				return choice;
			}
		}
		return MID;
	}

	@Override
	public String toString()
	{
		return tier != null ? tier.toString() : "Custom";
	}
}
