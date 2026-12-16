package com.bossinfo;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup(BossInfoConfig.GROUP)
public interface BossInfoConfig extends Config
{
	String GROUP = "bossinfo";
	String GEAR_TIER_KEY = "gearTier";

	@ConfigItem(
		keyName = "showNames",
		name = "Show boss names",
		description = "Show the name under each boss icon (three bosses per row instead of four)",
		position = 1
	)
	default boolean showNames()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showKillCounts",
		name = "Show kill counts in grid",
		description = "Show your kill count in the corner of each boss",
		position = 2
	)
	default boolean showKillCounts()
	{
		return true;
	}

	@ConfigItem(
		keyName = "killArrow",
		name = "Show kill arrow",
		description = "When a kill raises a kill count, a small yellow arrow rises beside it and fades",
		position = 3
	)
	default boolean killArrow()
	{
		return true;
	}

	@ConfigItem(
		keyName = "hiscoreLookup",
		name = "Look up hiscores",
		description = "Fill in kill counts from the official OSRS hiscores when you open the panel."
			+ " Kills below the hiscore threshold still come from your game messages.",
		position = 4
	)
	default boolean hiscoreLookup()
	{
		return true;
	}

	@ConfigItem(
		keyName = GEAR_TIER_KEY,
		name = "Gear tier",
		description = "Which tier of the wiki's gear options to show: the best listed (high), the last listed (low),"
			+ " or the middle one. Also changed from the panel. Setups where you picked your own items show your"
			+ " Custom gear instead.",
		position = 5
	)
	default GearTier gearTier()
	{
		return GearTier.MID;
	}
}
