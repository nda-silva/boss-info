package com.bossinfo;

/**
 * Where gear cards read and save the player's choices.
 */
interface GearPrefs
{
	/**
	 * The tier of the plugin settings, shown wherever there is no Custom gear.
	 */
	GearTier globalTier();

	/**
	 * Saves a tier the player chose in a gear card as the setting.
	 */
	void saveGlobalTier(GearTier tier);

	/**
	 * The player's Custom gear for a setup, or null when there is none.
	 */
	CustomGear loadCustom(Boss boss, GearSetup setup);

	/**
	 * Saves Custom gear for a setup; null or empty removes it.
	 */
	void saveCustom(Boss boss, GearSetup setup, CustomGear custom);
}
