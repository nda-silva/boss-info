package com.bossinfo;

import java.util.Arrays;
import static com.bossinfo.GearTestData.boss;
import static com.bossinfo.GearTestData.magic;
import static com.bossinfo.GearTestData.melee;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class GearStateTest
{
	private final GearTestData.MemoryPrefs prefs = new GearTestData.MemoryPrefs(GearTier.HIGH);
	private final Boss boss = boss(melee(), magic());

	private static int option(GearState state, GearSlot slot, String text)
	{
		int index = GearSetup.indexOf(state.options(slot), text);
		assertTrue(text, index >= 0);
		return index;
	}

	private static String inUse(GearState state, GearSlot slot)
	{
		return state.options(slot).get(state.inUse(slot)).getText();
	}

	@Test
	public void opensOnTheTierSetting()
	{
		GearState state = new GearState(boss, prefs);
		assertEquals(0, state.style());
		assertEquals(TierChoice.HIGH, state.shown());
		assertEquals(Arrays.asList(TierChoice.LOW, TierChoice.MID, TierChoice.HIGH), state.choices());
		assertEquals("Slayer helmet (i)", inUse(state, GearSlot.HEAD));
	}

	@Test
	public void pickingAnotherOptionMakesCustomGear()
	{
		GearState state = new GearState(boss, prefs);
		state.browse(GearSlot.HEAD, GearState.MIDDLE_CELL);
		state.choose(option(state, GearSlot.HEAD, "Helm of Neitiznot"));

		assertEquals(TierChoice.CUSTOM, state.shown());
		assertEquals(GearTier.HIGH, state.custom().getBase());
		assertEquals("Helm of Neitiznot", inUse(state, GearSlot.HEAD));
		assertEquals("Helm of Neitiznot", state.listed(GearSlot.HEAD));
		assertEquals("Dual macuahuitl", inUse(state, GearSlot.WEAPON));
		assertEquals("Slayer helmet (i)", state.options(GearSlot.HEAD).get(state.tierOption(GearSlot.HEAD)).getText());
		// still open, to keep comparing
		assertEquals(GearSlot.HEAD, state.browsing());
		assertTrue(state.choices().contains(TierChoice.CUSTOM));
		assertEquals(0, prefs.tierSaves);

		// and it is what the boss opens with
		GearState reopened = new GearState(boss, prefs);
		assertEquals(TierChoice.CUSTOM, reopened.shown());
		assertEquals("Helm of Neitiznot", inUse(reopened, GearSlot.HEAD));
	}

	@Test
	public void pickingTheTiersOptionAgainRemovesCustomGear()
	{
		GearState state = new GearState(boss, prefs);
		state.browse(GearSlot.HEAD, GearState.MIDDLE_CELL);
		state.choose(option(state, GearSlot.HEAD, "Helm of Neitiznot"));
		state.choose(option(state, GearSlot.HEAD, "Slayer helmet (i)"));

		assertEquals(TierChoice.HIGH, state.shown());
		assertNull(state.custom());
		assertTrue(prefs.saved.isEmpty());
		assertFalse(state.choices().contains(TierChoice.CUSTOM));
		assertEquals(0, prefs.tierSaves);
	}

	@Test
	public void customGearLandsOnItsOwnTierWhenRemoved()
	{
		GearState state = new GearState(boss, prefs);
		state.chooseTier(TierChoice.LOW);
		state.browse(GearSlot.HEAD, GearState.MIDDLE_CELL);
		state.choose(option(state, GearSlot.HEAD, "Slayer helmet (i)"));
		// the setting changes elsewhere meanwhile
		prefs.tier = GearTier.MID;
		state.choose(option(state, GearSlot.HEAD, "Helm of Neitiznot"));
		assertEquals(TierChoice.LOW, state.shown());
		assertEquals(GearTier.MID, prefs.tier);

		// choosing the tier on screen makes it the setting
		state.chooseTier(TierChoice.LOW);
		assertEquals(GearTier.LOW, prefs.tier);
		assertEquals(TierChoice.LOW, state.shown());
	}

	@Test
	public void clickingTheOptionInUseClosesTheBrowser()
	{
		GearState state = new GearState(boss, prefs);
		state.browse(GearSlot.HEAD, GearState.MIDDLE_CELL);
		state.choose(state.inUse(GearSlot.HEAD));
		assertNull(state.browsing());
		assertEquals(0, prefs.customSaves);
	}

	@Test
	public void pickingOnATierKeepsTheOtherPicks()
	{
		GearState state = new GearState(boss, prefs);
		state.browse(GearSlot.HEAD, GearState.MIDDLE_CELL);
		state.choose(option(state, GearSlot.HEAD, "Helm of Neitiznot"));
		state.chooseTier(TierChoice.MID);
		assertEquals(TierChoice.MID, state.shown());
		assertTrue("Custom stays in the list", state.choices().contains(TierChoice.CUSTOM));

		state.browse(GearSlot.WEAPON, 1);
		state.choose(option(state, GearSlot.WEAPON, "Colossal blade"));
		assertEquals(TierChoice.CUSTOM, state.shown());
		CustomGear custom = state.custom();
		assertEquals("now on the tier it was made on", GearTier.MID, custom.getBase());
		assertEquals("Colossal blade", custom.pick(GearSlot.WEAPON));
		// Mid's own helmet is the Helm of Neitiznot: the pick stays, but changes nothing on Mid
		assertEquals("Helm of Neitiznot", custom.pick(GearSlot.HEAD));
		assertNull(state.picked(GearSlot.HEAD));
		assertEquals("Helm of Neitiznot / Blood Moon helm", state.listed(GearSlot.HEAD));
		assertEquals(1, state.changes());

		// on High the helmet is a change again
		state.chooseTier(TierChoice.HIGH);
		state.browse(GearSlot.SPECIAL, GearState.MIDDLE_CELL);
		state.choose(option(state, GearSlot.SPECIAL, "Dragon dagger"));
		assertEquals(GearTier.HIGH, state.custom().getBase());
		assertEquals("Helm of Neitiznot", state.picked(GearSlot.HEAD));
		assertEquals("Helm of Neitiznot", inUse(state, GearSlot.HEAD));
		assertEquals(3, state.changes());
		assertEquals("Helm of Neitiznot", inUse(new GearState(boss, prefs), GearSlot.HEAD));
	}

	@Test
	public void customGearGoesWhenItChangesNothing()
	{
		GearState state = new GearState(boss, prefs);
		state.browse(GearSlot.HEAD, GearState.MIDDLE_CELL);
		state.choose(option(state, GearSlot.HEAD, "Helm of Neitiznot"));
		state.chooseTier(TierChoice.MID);
		state.browse(GearSlot.WEAPON, 1);
		state.choose(option(state, GearSlot.WEAPON, "Colossal blade"));
		// back to Mid's own weapon: the helmet pick is all that is left, and Mid uses that helmet anyway
		state.choose(option(state, GearSlot.WEAPON, "Abyssal tentacle"));
		assertEquals(TierChoice.MID, state.shown());
		assertNull(state.custom());
		assertTrue(prefs.saved.isEmpty());
		assertEquals(0, state.changes());
	}

	@Test
	public void onlyChoosingATierSavesTheSetting()
	{
		GearState state = new GearState(boss, prefs);
		state.browse(GearSlot.WEAPON, 1);
		state.choose(option(state, GearSlot.WEAPON, "Colossal blade"));
		state.chooseStyle(1);
		state.chooseStyle(0);
		state.resetCustom();
		assertFalse(state.globalTierChanged(GearTier.HIGH));
		assertEquals(0, prefs.tierSaves);

		state.chooseTier(TierChoice.LOW);
		assertEquals(1, prefs.tierSaves);
		assertEquals(GearTier.LOW, prefs.tier);
		// the setting coming back changes nothing
		assertFalse(state.globalTierChanged(GearTier.LOW));
		state.chooseTier(TierChoice.LOW);
		assertEquals(1, prefs.tierSaves);
	}

	@Test
	public void theSettingDoesNotReplaceCustomGear()
	{
		GearState state = new GearState(boss, prefs);
		state.browse(GearSlot.WEAPON, 1);
		state.choose(option(state, GearSlot.WEAPON, "Colossal blade"));
		assertFalse(state.globalTierChanged(GearTier.LOW));
		assertEquals(TierChoice.CUSTOM, state.shown());

		state.chooseTier(TierChoice.MID);
		assertTrue(state.globalTierChanged(GearTier.LOW));
		assertEquals(TierChoice.LOW, state.shown());
	}

	@Test
	public void resetShowsTheTierSetting()
	{
		prefs.tier = GearTier.LOW;
		GearState state = new GearState(boss, prefs);
		state.chooseTier(TierChoice.HIGH);
		prefs.tier = GearTier.LOW;
		state.browse(GearSlot.HEAD, GearState.MIDDLE_CELL);
		state.choose(option(state, GearSlot.HEAD, "Helm of Neitiznot"));
		state.resetCustom();
		assertEquals(TierChoice.LOW, state.shown());
		assertNull(state.custom());
		assertTrue(prefs.saved.isEmpty());
	}

	@Test
	public void opensOnTheFirstStyleWithCustomGear()
	{
		GearState state = new GearState(boss, prefs);
		state.chooseStyle(1);
		state.browse(GearSlot.HEAD, GearState.MIDDLE_CELL);
		state.choose(option(state, GearSlot.HEAD, "Ahrim's hood"));

		GearState reopened = new GearState(boss, prefs);
		assertEquals(1, reopened.style());
		assertEquals(TierChoice.CUSTOM, reopened.shown());
		assertTrue(reopened.hasCustom(1));
		assertFalse(reopened.hasCustom(0));
	}

	@Test
	public void aStyleSwitchClosesTheBrowser()
	{
		GearState state = new GearState(boss, prefs);
		state.browse(GearSlot.WEAPON, 1);
		state.chooseStyle(1);
		assertNull(state.browsing());
	}

	@Test
	public void slotsWithOneOptionDoNotOpen()
	{
		GearState state = new GearState(boss, prefs);
		assertFalse(state.browsable(GearSlot.CAPE));
		assertFalse(state.browsable(GearSlot.SHIELD));
		state.browse(GearSlot.CAPE, 1);
		assertNull(state.browsing());
	}

	@Test
	public void shortListsShowWholeAroundTheSlot()
	{
		GearState state = new GearState(boss, prefs);
		// 3 helmets at High: the best in the middle, under the slot; worse ones to its left
		state.browse(GearSlot.HEAD, GearState.MIDDLE_CELL);
		int[] cells = state.cells();
		assertEquals("Slayer helmet (i)", state.options(GearSlot.HEAD).get(cells[2]).getText());
		assertEquals(-1, cells[3]);
		assertEquals(-1, cells[4]);
		assertEquals("Blood Moon helm", state.options(GearSlot.HEAD).get(cells[0]).getText());
		assertFalse(state.hasMore(-1));
		assertFalse(state.hasMore(1));

		// Low uses the last row's first helmet: it moves under the slot, the better one to its right
		state.chooseTier(TierChoice.LOW);
		assertEquals("Helm of Neitiznot", inUse(state, GearSlot.HEAD));
		assertArrayEquals(new int[]{-1, 2, 1, 0, -1}, state.cells());
	}

	@Test
	public void longListsFillEveryCellAndPage()
	{
		GearState state = new GearState(boss, prefs);
		// 9 weapons; the best is in use, so the window ends on it
		state.browse(GearSlot.WEAPON, 1);
		assertArrayEquals(new int[]{4, 3, 2, 1, 0}, state.cells());
		assertTrue(state.hasMore(-1));
		assertFalse(state.hasMore(1));

		state.page(-1);
		assertArrayEquals(new int[]{8, 7, 6, 5, 4}, state.cells());
		assertFalse(state.hasMore(-1));
		assertTrue(state.hasMore(1));

		// picking moves the frame, not the window
		state.choose(option(state, GearSlot.WEAPON, "Colossal blade"));
		assertArrayEquals(new int[]{8, 7, 6, 5, 4}, state.cells());
		assertEquals("Colossal blade", inUse(state, GearSlot.WEAPON));

		// at Mid, the option in use opens under the slot's column
		GearState mid = new GearState(boss(melee()), new GearTestData.MemoryPrefs(GearTier.MID));
		mid.browse(GearSlot.WEAPON, 1);
		assertEquals("Abyssal tentacle", mid.options(GearSlot.WEAPON).get(mid.cells()[1]).getText());
	}

	@Test
	public void aTierChangeKeepsTheBrowserOpenAroundTheNewOption()
	{
		GearState state = new GearState(boss, prefs);
		state.browse(GearSlot.WEAPON, 1);
		state.chooseTier(TierChoice.MID);
		assertEquals(GearSlot.WEAPON, state.browsing());
		assertEquals("Abyssal tentacle", state.options(GearSlot.WEAPON).get(state.cells()[1]).getText());
	}

	@Test
	public void customGearSavedElsewhereIsReadBeforeAPick()
	{
		GearState state = new GearState(boss, prefs);
		GearState other = new GearState(boss, prefs);
		state.browse(GearSlot.HEAD, GearState.MIDDLE_CELL);
		state.choose(option(state, GearSlot.HEAD, "Helm of Neitiznot"));
		other.browse(GearSlot.WEAPON, 1);
		other.choose(option(other, GearSlot.WEAPON, "Colossal blade"));
		CustomGear saved = prefs.loadCustom(boss, melee());
		assertNotNull(saved);
		assertEquals("Helm of Neitiznot", saved.pick(GearSlot.HEAD));
		assertEquals("Colossal blade", saved.pick(GearSlot.WEAPON));
	}
}
