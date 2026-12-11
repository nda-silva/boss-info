package com.bossinfo;

import com.google.gson.Gson;
import java.awt.FontMetrics;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import javax.swing.JLabel;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.hiscore.HiscoreSkill;
import net.runelite.client.hiscore.HiscoreSkillType;
import net.runelite.client.ui.FontManager;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.Test;

public class BossDataTest
{
	private static BossRepository repository;

	@BeforeClass
	public static void load()
	{
		repository = new BossRepository(new Gson());
		repository.load();
	}

	private static Boss boss(String id)
	{
		for (Boss boss : repository.getBosses())
		{
			if (boss.id.equals(id))
			{
				return boss;
			}
		}
		throw new AssertionError("no boss " + id);
	}

	@Test
	public void everyHiscoreBossHasWikiData()
	{
		List<String> missing = new ArrayList<>();
		for (HiscoreSkill skill : HiscoreSkill.values())
		{
			if (skill.getType() == HiscoreSkillType.BOSS)
			{
				Boss boss = boss(skill.name());
				if (boss.description == null || boss.category == null)
				{
					missing.add(skill.name());
				}
			}
		}
		assertTrue("bosses without data: " + missing, missing.isEmpty());
	}

	@Test
	public void categoriesAreKnown()
	{
		for (Boss boss : repository.getBosses())
		{
			assertEquals(boss.id, boss.category, boss.bossCategory.name());
			assertFalse(boss.id, boss.bossCategory == BossCategory.ALL);
		}
	}

	@Test
	public void bossesAreSortedIgnoringThe()
	{
		List<Boss> bosses = repository.getBosses();
		for (int i = 1; i < bosses.size(); i++)
		{
			assertTrue(bosses.get(i - 1).sortName() + " > " + bosses.get(i).sortName(),
				bosses.get(i - 1).sortName().compareTo(bosses.get(i).sortName()) <= 0);
		}
	}

	@Test
	public void nearlyEveryRecommendedItemHasAnIcon()
	{
		int rows = 0;
		int missing = 0;
		for (Boss boss : repository.getBosses())
		{
			for (GearSetup setup : boss.setups)
			{
				assertFalse(boss.id + " / " + setup.name, setup.slots.isEmpty());
				for (List<String> slotRows : setup.slots.values())
				{
					for (String row : slotRows)
					{
						rows++;
						if (repository.itemId(GearSetup.items(row).get(0)) < 0)
						{
							missing++;
						}
					}
				}
			}
		}
		assertTrue("rows: " + rows, rows > 1000);
		assertTrue(missing + " of " + rows + " rows have no icon", missing * 100 < rows);
	}

	@Test
	public void vorkath()
	{
		Boss vorkath = boss("VORKATH");
		assertEquals(BossCategory.OTHER, vorkath.bossCategory);
		assertEquals("Ungael", vorkath.location);
		BossForm form = vorkath.forms.get(0);
		assertEquals(Integer.valueOf(732), form.combat);
		assertEquals("Fire", form.elementalWeakness);
		assertEquals("Stab, Ranged", form.defence.lowest());

		GearSetup ranged = vorkath.setups.get(0);
		GearSetup.Pick best = ranged.pick(GearSlot.WEAPON, GearTier.HIGH);
		GearSetup.Pick worst = ranged.pick(GearSlot.WEAPON, GearTier.LOW);
		assertNotNull(best);
		assertEquals(0, best.getRank());
		assertEquals(best.getOptions() - 1, worst.getRank());
		assertTrue(repository.itemId(worst.primary()) > 0);
	}

	@Test
	public void routes()
	{
		for (Boss boss : repository.getBosses())
		{
			assertNotNull(boss.id + " has no route", boss.route);
			assertFalse(boss.id, boss.route.name == null || boss.route.name.isEmpty());
			List<WorldPoint> points = boss.route.worldPoints();
			assertEquals(boss.id, boss.route.points.size(), points.size());
			assertTrue(boss.id, !points.isEmpty() && points.size() <= 4);
			for (WorldPoint point : points)
			{
				assertTrue(boss.id + " " + point, point.getPlane() >= 0 && point.getPlane() <= 3);
			}
		}
		// instanced: the route stops at the ice chunks before Vorkath
		assertEquals(new WorldPoint(2271, 4052, 0), boss("VORKATH").route.worldPoints().get(0));
		assertEquals(4, boss("ABYSSAL_SIRE").route.points.size());
		// the strange casket is upstairs in Watson's house
		assertEquals(1, boss("MIMIC").route.worldPoints().get(0).getPlane());
	}

	@Test
	public void bring()
	{
		int withItems = 0;
		for (Boss boss : repository.getBosses())
		{
			assertFalse(boss.id + " has both items and a note", !boss.bring.isEmpty() && boss.bringNote != null);
			if (boss.bringNote != null)
			{
				assertShortNote(boss.id, boss.bringNote);
			}
			for (Boss.BringItem item : boss.bring)
			{
				assertFalse(boss.id, item.name == null || item.name.isEmpty());
				assertTrue(boss.id + " / " + item.name, item.item > 0);
				assertShortNote(boss.id + " / " + item.name, item.note);
			}
			withItems += boss.bring.isEmpty() ? 0 : 1;
		}
		assertTrue("bosses with items: " + withItems, withItems > 30);

		List<Boss.BringItem> bryophyta = boss("BRYOPHYTA").bring;
		assertEquals("Mossy key", bryophyta.get(0).name);
		assertEquals(22374, bryophyta.get(0).item);
		List<Integer> items = new ArrayList<>();
		for (Boss.BringItem item : bryophyta)
		{
			items.add(item.item);
		}
		// bronze axe, antipoison(4), brass key, knife
		assertTrue(items.toString(), items.containsAll(List.of(1351, 2446, 983, 946)));
		assertTrue(boss("WINTERTODT").bring.isEmpty());
		assertNotNull(boss("WINTERTODT").bringNote);
	}

	private static void assertShortNote(String what, String note)
	{
		assertTrue(what + ": " + note, note != null && !note.isEmpty() && note.length() <= 60 && !note.endsWith("."));
	}

	@Test
	public void formsComeFromTheirOwnInfobox()
	{
		// the Great Olm page has an infobox per part, and Duke Sucellus one per version
		List<BossForm> olm = boss("CHAMBERS_OF_XERIC").forms;
		assertEquals("Great Olm (Head)", olm.get(0).name);
		assertEquals(Integer.valueOf(1043), olm.get(0).combat);
		assertEquals("Magic, Ranged", olm.get(0).attackStyles);
		assertEquals("Great Olm (Left claw)", olm.get(1).name);
		assertEquals(Integer.valueOf(750), olm.get(1).combat);

		List<BossForm> duke = boss("DUKE_SUCELLUS").forms;
		assertEquals(Integer.valueOf(758), duke.get(0).combat);
		assertEquals(Integer.valueOf(1099), duke.get(1).combat);
	}

	@Test
	public void uniformDefence()
	{
		assertTrue(boss("THE_GAUNTLET").forms.get(0).defence.uniform());
		assertFalse(boss("VORKATH").forms.get(0).defence.uniform());
	}

	@Test
	public void search()
	{
		assertTrue(boss("VETION").matches("vetion"));
		assertTrue(boss("TZTOK_JAD").matches("tztok jad"));
		assertTrue(boss("KING_BLACK_DRAGON").matches("KBD"));
		assertTrue(boss("CHAMBERS_OF_XERIC_CHALLENGE_MODE").matches("cox"));
		assertTrue(boss("CHAMBERS_OF_XERIC").matches("olm"));
		assertTrue(boss("THE_CORRUPTED_GAUNTLET").matches("cg"));
		assertTrue(boss("VORKATH").matches(" "));
		assertFalse(boss("VORKATH").matches("kbd"));
		// abbreviations match from their start only
		assertFalse(boss("KING_BLACK_DRAGON").matches("bd"));
	}

	@Test
	public void tileNamesFitTwoLines()
	{
		FontMetrics metrics = new JLabel().getFontMetrics(FontManager.getRunescapeSmallFont());
		// a tile is 72px wide: three columns in the panel, minus its borders, scrollbar and gaps
		for (Boss boss : repository.getBosses())
		{
			List<String> lines = BossTile.wrap(boss.tileName(), metrics, 72, 2);
			assertFalse(boss.tileName() + " -> " + lines, lines.get(lines.size() - 1).endsWith("..."));
		}

		List<String> cut = BossTile.wrap("Chambers of Xeric: Challenge Mode", metrics, 72, 2);
		assertEquals(2, cut.size());
		assertEquals("Chambers of", cut.get(0));
		assertTrue(cut.get(1), cut.get(1).endsWith("..."));
	}

	@Test
	public void htmlWidthsArePixels()
	{
		// Swing draws CSS pixels 1.3 times wider
		assertTrue(Ui.html("text", 130).contains("width:100px"));
	}

	@Test
	public void gearTiers()
	{
		assertEquals(0, GearTier.HIGH.pick(5));
		assertEquals(2, GearTier.MID.pick(5));
		assertEquals(4, GearTier.LOW.pick(5));
		assertEquals(1, GearTier.MID.pick(2));
		assertEquals(0, GearTier.LOW.pick(1));
		assertEquals(0, GearTier.MID.pick(0));
	}

	@Test
	public void rowItems()
	{
		assertEquals(List.of("Ruby bolts (e)", "Diamond bolts (e)"), GearSetup.items("Ruby bolts (e) + Diamond bolts (e)"));
		assertEquals(List.of("Masori mask (f)", "Void ranger helm"), GearSetup.items("Masori mask (f) / Void ranger helm"));
	}

	@Test
	public void killCountKeys()
	{
		assertTrue(boss("THE_LEVIATHAN").killCountKeys().contains("leviathan"));
		assertTrue(boss("KREEARRA").killCountKeys().contains("kree'arra"));
		assertTrue(boss("THEATRE_OF_BLOOD_HARD_MODE").killCountKeys().contains("theatre of blood hard mode"));
		assertTrue(boss("BARROWS_CHESTS").killCountKeys().contains("barrows chests"));
		assertTrue(boss("LUNAR_CHESTS").killCountKeys().contains("lunar chest"));
		assertTrue(boss("THE_CORRUPTED_GAUNTLET").killCountKeys().contains("corrupted gauntlet"));
		// since June 2025 the game counts these two when their chest is opened
		assertTrue(boss("BRYOPHYTA").killCountKeys().contains(KillCounts.key("Bryophyta chests opened")));
		assertTrue(boss("OBOR").killCountKeys().contains(KillCounts.key("Obor chests opened")));

		assertEquals("barrows chests", KillCounts.key("Barrows chest"));
		assertEquals("theatre of blood hard mode", KillCounts.key("Theatre of Blood: Hard Mode"));
	}

	@Test
	public void killCountMessages()
	{
		assertKillCount("Your Kree'arra kill count is: <col=ff0000>4</col>.", "Kree'arra", "4");
		assertKillCount("Your completed Theatre of Blood count is: <col=ff0000>1,073</col>.", "Theatre of Blood", "1,073");
		assertKillCount("Your subdued Wintertodt count is: <col=ff0000>4</col>.", "Wintertodt", "4");
		assertKillCount("Your Gauntlet completion count is: <col=ff0000>12</col>.", "Gauntlet", "12");
		assertKillCount("Your Barrows chest count is: <col=ff0000>277</col>.", "Barrows chest", "277");
		assertKillCount("Your Bryophyta chests opened count is: <col=ff0000>2</col>.", "Bryophyta chests opened", "2");
		assertNull(match("Your reward is: <col=ff0000>5</col>."));
	}

	private static void assertKillCount(String message, String boss, String kills)
	{
		Matcher matcher = match(message);
		assertNotNull(message, matcher);
		assertEquals(boss, matcher.group("boss"));
		assertEquals(kills, matcher.group("kc"));
	}

	private static Matcher match(String message)
	{
		Matcher matcher = KillCounts.KILL_COUNT_PATTERN.matcher(message);
		if (!matcher.find())
		{
			return null;
		}
		String pre = matcher.group("pre");
		String post = matcher.group("post");
		return (pre == null || pre.isEmpty()) && (post == null || post.isEmpty()) ? null : matcher;
	}

	@Test
	public void times()
	{
		assertEquals("1:23.40", Ui.time(83.4));
		assertEquals("12:05", Ui.time(725));
		assertEquals("1:02:03", Ui.time(3723));
	}
}
