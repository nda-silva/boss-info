package com.bossinfo;

import com.google.gson.Gson;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.config.ConfigManager;

/**
 * Keeps gear choices in the plugin's config: the tier setting, and each setup's Custom gear as JSON under a hidden
 * key. Saved with the RuneLite profile rather than the game account, like the tier, so it works logged out too.
 */
@Slf4j
@Singleton
class ConfigGearPrefs implements GearPrefs
{
	static final String CUSTOM_KEY_PREFIX = "custom_";

	private final ConfigManager configManager;
	private final BossInfoConfig config;
	private final BossRepository repository;
	private final Gson gson;

	@Inject
	ConfigGearPrefs(ConfigManager configManager, BossInfoConfig config, BossRepository repository, Gson gson)
	{
		this.configManager = configManager;
		this.config = config;
		this.repository = repository;
		this.gson = gson;
	}

	/**
	 * Such as "custom_SARACHNIS_melee-low-level". Saved gear is lost if this ever changes.
	 */
	static String key(Boss boss, GearSetup setup)
	{
		return CUSTOM_KEY_PREFIX + boss.id + "_" + setup.key;
	}

	@Override
	public GearTier globalTier()
	{
		return config.gearTier();
	}

	@Override
	public void saveGlobalTier(GearTier tier)
	{
		if (tier != null && tier != config.gearTier())
		{
			configManager.setConfiguration(BossInfoConfig.GROUP, BossInfoConfig.GEAR_TIER_KEY, tier);
		}
	}

	@Override
	public CustomGear loadCustom(Boss boss, GearSetup setup)
	{
		if (setup.key == null)
		{
			return null;
		}
		String json = configManager.getConfiguration(BossInfoConfig.GROUP, key(boss, setup));
		if (json == null)
		{
			return null;
		}
		try
		{
			return CustomGear.fromStored(gson.fromJson(json, CustomGear.Stored.class), setup, repository::itemId,
				globalTier());
		}
		catch (RuntimeException e)
		{
			log.debug("Ignoring unreadable Custom gear {}: {}", key(boss, setup), json, e);
			return null;
		}
	}

	@Override
	public void saveCustom(Boss boss, GearSetup setup, CustomGear custom)
	{
		if (setup.key == null)
		{
			return;
		}
		if (custom == null || custom.isEmpty())
		{
			configManager.unsetConfiguration(BossInfoConfig.GROUP, key(boss, setup));
		}
		else
		{
			configManager.setConfiguration(BossInfoConfig.GROUP, key(boss, setup),
				gson.toJson(custom.toStored(repository::itemId)));
		}
	}

	/**
	 * Removes all Custom gear, for the plugin's Reset button. Kill counts stay.
	 */
	void removeAllCustom()
	{
		String prefix = BossInfoConfig.GROUP + "." + CUSTOM_KEY_PREFIX;
		for (String key : configManager.getConfigurationKeys(prefix))
		{
			configManager.unsetConfiguration(BossInfoConfig.GROUP, key.substring(BossInfoConfig.GROUP.length() + 1));
		}
	}
}
