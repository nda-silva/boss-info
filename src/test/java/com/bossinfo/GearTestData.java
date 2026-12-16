package com.bossinfo;

import com.google.gson.Gson;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

/**
 * Small setups and an in-memory {@link GearPrefs} for the gear tests.
 */
final class GearTestData
{
	static final Gson GSON = new Gson();

	/**
	 * Item ids for the names used here: every name has one, except "Mystery item".
	 */
	static final ToIntFunction<String> ITEM_IDS = name -> name.equals("Mystery item") ? -1 : Math.abs(name.hashCode());

	private GearTestData()
	{
	}

	static GearSetup setup(String name, String key, Object... slotsAndRows)
	{
		GearSetup setup = new GearSetup();
		setup.name = name;
		setup.key = key;
		setup.slots = new LinkedHashMap<>();
		for (int i = 0; i < slotsAndRows.length; i += 2)
		{
			setup.slots.put(((GearSlot) slotsAndRows[i]).getKey(), Arrays.asList((String[]) slotsAndRows[i + 1]));
		}
		return setup;
	}

	static String[] rows(String... rows)
	{
		return rows;
	}

	/**
	 * Melee, like Sarachnis "Melee (Low level)": a head with 3 options, a weapon with 9.
	 */
	static GearSetup melee()
	{
		return setup("Melee (Low level)", "melee-low-level",
			GearSlot.HEAD, rows("Slayer helmet (i)", "Helm of Neitiznot / Blood Moon helm"),
			GearSlot.WEAPON, rows("Dual macuahuitl", "Zamorakian hasta / Sarachnis cudgel / Zombie axe",
				"Abyssal tentacle / Saradomin sword", "Colossal blade", "Dragon mace / Glacial temotli"),
			GearSlot.CAPE, rows("Fire cape"),
			GearSlot.SPECIAL, rows("Burning claws", "Dragon dagger + Elder maul", "Dragon dagger"));
	}

	static GearSetup magic()
	{
		return setup("Magic", "magic",
			GearSlot.HEAD, rows("Ancestral hat", "Ahrim's hood"),
			GearSlot.WEAPON, rows("Tumeken's shadow", "Sanguinesti staff", "Trident of the swamp"));
	}

	static Boss boss(GearSetup... setups)
	{
		Boss boss = new Boss();
		boss.id = "SARACHNIS";
		boss.name = "Sarachnis";
		boss.setups = Arrays.asList(setups);
		return boss;
	}

	/**
	 * Saves Custom gear as the JSON the plugin writes, and counts saves of the tier setting.
	 */
	static class MemoryPrefs implements GearPrefs
	{
		final Map<String, String> saved = new HashMap<>();
		GearTier tier;
		int tierSaves;
		int customSaves;

		MemoryPrefs(GearTier tier)
		{
			this.tier = tier;
		}

		@Override
		public GearTier globalTier()
		{
			return tier;
		}

		@Override
		public void saveGlobalTier(GearTier tier)
		{
			tierSaves++;
			this.tier = tier;
		}

		@Override
		public CustomGear loadCustom(Boss boss, GearSetup setup)
		{
			String json = saved.get(ConfigGearPrefs.key(boss, setup));
			return json == null ? null
				: CustomGear.fromStored(GSON.fromJson(json, CustomGear.Stored.class), setup, ITEM_IDS, tier);
		}

		@Override
		public void saveCustom(Boss boss, GearSetup setup, CustomGear custom)
		{
			customSaves++;
			String key = ConfigGearPrefs.key(boss, setup);
			if (custom == null || custom.isEmpty())
			{
				saved.remove(key);
			}
			else
			{
				saved.put(key, GSON.toJson(custom.toStored(ITEM_IDS)));
			}
		}
	}

	static List<String> texts(List<GearSetup.Option> options)
	{
		String[] texts = new String[options.size()];
		for (int i = 0; i < texts.length; i++)
		{
			texts[i] = options.get(i).getText();
		}
		return Arrays.asList(texts);
	}
}
