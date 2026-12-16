package com.bossinfo;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import static com.bossinfo.GearTestData.rows;
import static com.bossinfo.GearTestData.setup;
import static com.bossinfo.GearTestData.texts;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class GearOptionsTest
{
	@Test
	public void alternativesAreOptionsOfTheSameRank()
	{
		GearSetup melee = GearTestData.melee();
		List<GearSetup.Option> options = melee.options(GearSlot.WEAPON);
		assertEquals(Arrays.asList("Dual macuahuitl", "Zamorakian hasta", "Sarachnis cudgel", "Zombie axe",
			"Abyssal tentacle", "Saradomin sword", "Colossal blade", "Dragon mace", "Glacial temotli"), texts(options));
		assertEquals(0, options.get(0).getRank());
		assertEquals(1, options.get(1).getRank());
		assertEquals(1, options.get(3).getRank());
		assertEquals(4, options.get(8).getRank());
	}

	@Test
	public void itemsUsedTogetherAreOneOption()
	{
		GearSetup setup = setup("Mixed", "mixed",
			GearSlot.WEAPON, rows("Toxic blowpipe + Kodai wand / Nightmare staff + Twisted bow", "Elder maul"));
		List<GearSetup.Option> options = setup.options(GearSlot.WEAPON);
		assertEquals(Arrays.asList("Toxic blowpipe + Kodai wand / Nightmare staff + Twisted bow", "Elder maul"),
			texts(options));
		assertTrue(options.get(0).isCombo());
		assertEquals("Toxic blowpipe", options.get(0).primary());
		assertFalse(options.get(1).isCombo());
	}

	@Test
	public void repeatedOptionsKeepTheBestRank()
	{
		GearSetup setup = setup("Mage", "mage",
			GearSlot.SHIELD, rows("Tome of Fire", "Arcane spirit shield", "Tome of Fire / Mage's book"));
		assertEquals(Arrays.asList("Tome of Fire", "Arcane spirit shield", "Mage's book"),
			texts(setup.options(GearSlot.SHIELD)));
		// low picks the last row, whose first option is listed higher up already
		assertEquals(0, setup.tierOption(GearSlot.SHIELD, GearTier.LOW, setup.options(GearSlot.SHIELD)));
	}

	@Test
	public void eachTierUsesTheFirstOptionOfItsRow()
	{
		GearSetup melee = GearTestData.melee();
		List<GearSetup.Option> options = melee.options(GearSlot.WEAPON);
		assertEquals("Dual macuahuitl", options.get(melee.tierOption(GearSlot.WEAPON, GearTier.HIGH, options)).getText());
		assertEquals("Abyssal tentacle", options.get(melee.tierOption(GearSlot.WEAPON, GearTier.MID, options)).getText());
		assertEquals("Dragon mace", options.get(melee.tierOption(GearSlot.WEAPON, GearTier.LOW, options)).getText());
		assertEquals(-1, melee.tierOption(GearSlot.SHIELD, GearTier.HIGH, melee.options(GearSlot.SHIELD)));
		assertTrue(melee.options(GearSlot.SHIELD).isEmpty());
	}

	/**
	 * Custom gear is saved under these keys, so they must be there, simple, and unique within their boss.
	 */
	@Test
	public void everySetupHasAStorageKey()
	{
		BossRepository repository = new BossRepository(new Gson());
		repository.load();
		for (Boss boss : repository.getBosses())
		{
			Set<String> keys = new HashSet<>();
			for (GearSetup setup : boss.setups)
			{
				assertTrue(boss.id + " " + setup.name + ": " + setup.key,
					setup.key != null && setup.key.matches("[a-z0-9]+(-[a-z0-9]+)*"));
				assertTrue(boss.id + " has two setups with the key " + setup.key, keys.add(setup.key));
			}
		}
		Boss sarachnis = repository.getBosses().stream().filter(b -> b.id.equals("SARACHNIS")).findFirst().get();
		assertEquals("custom_SARACHNIS_melee-low-level", ConfigGearPrefs.key(sarachnis, sarachnis.setups.get(0)));
	}

	/**
	 * Every option the panel offers is something to wear: the data builder keeps notes such as "(on task)" with
	 * their item, so they don't become options of their own.
	 */
	@Test
	public void everyOptionInTheDataHasAnItem()
	{
		BossRepository repository = new BossRepository(new Gson());
		repository.load();
		Set<String> allowed = new HashSet<>(Arrays.asList(
			// a spell, no item
			"Blood spells",
			// "Any [[arrow]] (if using Venator bow)"
			"arrow"));
		List<String> missing = new ArrayList<>();
		int options = 0;
		for (Boss boss : repository.getBosses())
		{
			for (GearSetup setup : boss.setups)
			{
				for (GearSlot slot : GearSlot.values())
				{
					for (GearSetup.Option option : setup.options(slot))
					{
						options++;
						// "Ring of shadows / (uncharged)" would offer "(uncharged)" on its own, and
						// "Rada's blessing 3 / 2" a "2"
						assertFalse(boss.id + " " + setup.name + " " + slot.getKey() + ": " + option.getText(),
							option.getText().startsWith("(") || option.primary().matches("\\d+"));
						if (repository.itemId(option.primary()) < 0 && !allowed.contains(option.primary()))
						{
							missing.add(boss.id + " " + setup.name + " " + slot.getKey() + ": " + option.getText());
						}
					}
				}
			}
		}
		assertTrue("options: " + options, options > 5000);
		// a few wiki pages have no item id to find (damaged books, a scarf variant)
		assertTrue(missing.size() + " options have no item: " + missing, missing.size() <= 12);
		Collections.sort(missing);
		for (String line : missing)
		{
			assertFalse(line, line.toLowerCase().endsWith("task"));
		}
	}
}
