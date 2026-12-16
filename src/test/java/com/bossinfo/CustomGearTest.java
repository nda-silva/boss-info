package com.bossinfo;

import com.google.gson.Gson;
import static com.bossinfo.GearTestData.ITEM_IDS;
import static com.bossinfo.GearTestData.melee;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class CustomGearTest
{
	private static final Gson GSON = new Gson();

	private static CustomGear read(String json)
	{
		return CustomGear.fromStored(GSON.fromJson(json, CustomGear.Stored.class), melee(), ITEM_IDS, GearTier.MID);
	}

	@Test
	public void savesPicksByNameAndItemId()
	{
		CustomGear custom = new CustomGear(GearTier.HIGH).with(GearSlot.HEAD, "Helm of Neitiznot")
			.with(GearSlot.WEAPON, "Abyssal tentacle");
		String json = GSON.toJson(custom.toStored(ITEM_IDS));
		assertEquals("{\"v\":1,\"base\":\"HIGH\",\"picks\":{\"head\":{\"name\":\"Helm of Neitiznot\",\"id\":"
			+ ITEM_IDS.applyAsInt("Helm of Neitiznot") + "},\"weapon\":{\"name\":\"Abyssal tentacle\",\"id\":"
			+ ITEM_IDS.applyAsInt("Abyssal tentacle") + "}}}", json);

		CustomGear back = read(json);
		assertEquals(GearTier.HIGH, back.getBase());
		assertEquals(custom.getPicks(), back.getPicks());
	}

	@Test
	public void picksMatchIgnoringCaseOrElseByItemId()
	{
		int tentacle = ITEM_IDS.applyAsInt("Abyssal tentacle");
		CustomGear custom = read("{\"v\":1,\"base\":\"HIGH\",\"picks\":{"
			+ "\"head\":{\"name\":\"helm of neitiznot\"},"
			+ "\"weapon\":{\"name\":\"Abyssal tentacle (renamed on the wiki)\",\"id\":" + tentacle + "}}}");
		assertEquals("Helm of Neitiznot", custom.pick(GearSlot.HEAD));
		assertEquals("Abyssal tentacle", custom.pick(GearSlot.WEAPON));
	}

	@Test
	public void picksThatMatchNothingAreDropped()
	{
		CustomGear custom = read("{\"v\":1,\"base\":\"HIGH\",\"picks\":{"
			+ "\"head\":{\"name\":\"Helm of Neitiznot\"},"
			+ "\"weapon\":{\"name\":\"Gone from the wiki\",\"id\":123},"
			+ "\"shield\":{\"name\":\"Dragon defender\"},"
			+ "\"tail\":{\"name\":\"Helm of Neitiznot\"},"
			+ "\"cape\":{\"name\":\"  \"},"
			+ "\"neck\":null}}");
		assertEquals(1, custom.getPicks().size());
		assertEquals("Helm of Neitiznot", custom.pick(GearSlot.HEAD));
	}

	@Test
	public void customGearThatChangesNothingIsNone()
	{
		// High uses the Slayer helmet already, so the pick changes nothing
		assertNull(read("{\"v\":1,\"base\":\"HIGH\",\"picks\":{\"head\":{\"name\":\"Slayer helmet (i)\"}}}"));
		// but Low uses the Helm of Neitiznot, so the helmet is a change there
		CustomGear low = read("{\"v\":1,\"base\":\"LOW\",\"picks\":{\"head\":{\"name\":\"Slayer helmet (i)\"}}}");
		assertNotNull(low);
		assertEquals(GearTier.LOW, low.getBase());
	}

	@Test
	public void picksOfTheTiersOwnOptionAreKept()
	{
		// Mid uses the Helm of Neitiznot itself; the pick stays for when the gear moves to another tier
		CustomGear custom = read("{\"v\":1,\"base\":\"MID\",\"picks\":{\"head\":{\"name\":\"Helm of Neitiznot\"},"
			+ "\"weapon\":{\"name\":\"Colossal blade\"}}}");
		assertEquals("Helm of Neitiznot", custom.pick(GearSlot.HEAD));
		assertNull(custom.change(melee(), GearSlot.HEAD));
		assertEquals("Colossal blade", custom.change(melee(), GearSlot.WEAPON));
		assertEquals(1, custom.changes(melee()));
		assertEquals("Helm of Neitiznot", custom.rebased(GearTier.HIGH).change(melee(), GearSlot.HEAD));
		assertEquals(2, custom.rebased(GearTier.HIGH).changes(melee()));
	}

	@Test
	public void unreadableValuesAreNoCustomGear()
	{
		assertNull(read("{\"v\":1,\"base\":\"HIGH\"}"));
		assertNull(read("{\"v\":1,\"base\":\"HIGH\",\"picks\":null}"));
		assertNull(read("{\"v\":1,\"base\":\"HIGH\",\"picks\":{}}"));
		assertNull(read("{}"));
		assertNull(read("null"));
		assertNull(read(""));
		// a later version's format
		assertNull(read("{\"v\":2,\"base\":\"HIGH\",\"picks\":{\"head\":{\"name\":\"Helm of Neitiznot\"}}}"));
	}

	@Test
	public void anUnknownTierFallsBack()
	{
		CustomGear custom = read("{\"base\":\"ULTRA\",\"picks\":{\"head\":{\"name\":\"Slayer helmet (i)\"}}}");
		assertNotNull(custom);
		assertEquals(GearTier.MID, custom.getBase());
	}

	@Test(expected = com.google.gson.JsonSyntaxException.class)
	public void brokenJsonThrowsForTheStoreToCatch()
	{
		read("{\"v\":1,\"base\":");
	}

	@Test
	public void normalisingDropsWhatTheSetupDoesNotList()
	{
		CustomGear custom = new CustomGear(GearTier.MID)
			.with(GearSlot.HEAD, "Slayer helmet (i)")
			.with(GearSlot.WEAPON, "Abyssal tentacle")
			.with(GearSlot.SPECIAL, "Burning claws")
			.with(GearSlot.SHIELD, "Dragon defender");
		CustomGear normalised = custom.normalised(melee());
		assertEquals(3, normalised.getPicks().size());
		assertTrue(normalised.getPicks().containsKey(GearSlot.WEAPON));
		assertFalse(normalised.getPicks().containsKey(GearSlot.SHIELD));
		// Mid's weapon is the tentacle already
		assertEquals(2, normalised.changes(melee()));
		assertNull(normalised.change(melee(), GearSlot.WEAPON));

		assertNull(normalised.without(GearSlot.HEAD).pick(GearSlot.HEAD));
		assertEquals(2, normalised.without(GearSlot.HEAD).getPicks().size());
	}
}
