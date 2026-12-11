package com.bossinfo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.hiscore.HiscoreSkill;

/**
 * A boss as stored in bosses.json (see scripts/build_boss_data.py), plus the hiscore entry it belongs to.
 */
class Boss
{
	/**
	 * Name of the {@link HiscoreSkill} constant.
	 */
	String id;
	String name;
	/**
	 * Shorter name for the grid, when the full one doesn't fit a tile.
	 */
	String shortName;
	/**
	 * Abbreviations players search for, such as "cox" or "kbd".
	 */
	List<String> aliases = new ArrayList<>();
	String category;
	String wiki;
	String strategyPage;
	boolean members = true;
	String release;
	String location;
	/**
	 * Where "Path to here" leads; null when there is nowhere to go.
	 */
	Route route;
	/**
	 * Items to carry: what it takes to get in, such as keys, and what the fight calls for, such as antipoison.
	 */
	List<BringItem> bring = new ArrayList<>();
	/**
	 * Shown on the Bring card instead of items, e.g. when the activity hands out its own tools.
	 */
	String bringNote;
	String description;
	/**
	 * Shown instead of gear setups, e.g. for the Gauntlet where no gear can be brought in.
	 */
	String note;
	/**
	 * Kill count keys (lowercase boss names from the game's kill count messages) besides the derived ones.
	 */
	List<String> kcKeys = new ArrayList<>();
	/**
	 * Extra kill counts shown under the main one, such as awakened kills: label to kill count keys.
	 */
	Map<String, List<String>> kcExtra = new LinkedHashMap<>();
	List<BossForm> forms = new ArrayList<>();
	List<GearSetup> setups = new ArrayList<>();

	/**
	 * Null when this RuneLite version has no hiscore entry for the boss.
	 */
	transient HiscoreSkill skill;
	transient BossCategory bossCategory = BossCategory.OTHER;

	static Boss placeholder(HiscoreSkill skill)
	{
		Boss boss = new Boss();
		boss.id = skill.name();
		boss.name = skill.getName();
		boss.wiki = skill.getName();
		return boss;
	}

	String tileName()
	{
		return shortName != null ? shortName : name;
	}

	/**
	 * Name used for sorting, so "The Gauntlet" sorts with the Gs.
	 */
	String sortName()
	{
		String lower = name.toLowerCase(Locale.ROOT);
		return lower.startsWith("the ") ? lower.substring(4) : lower;
	}

	/**
	 * Keys the boss's kill count may be stored under: the game message names, lower case without colons.
	 */
	List<String> killCountKeys()
	{
		Set<String> keys = new LinkedHashSet<>();
		addKeys(keys, name);
		if (skill != null)
		{
			addKeys(keys, skill.getName());
		}
		for (String key : kcKeys)
		{
			addKeys(keys, key);
		}
		return new ArrayList<>(keys);
	}

	private static void addKeys(Set<String> keys, String name)
	{
		String key = name.toLowerCase(Locale.ROOT).replace(":", "").trim();
		keys.add(key);
		if (key.startsWith("the "))
		{
			keys.add(key.substring(4));
		}
	}

	/**
	 * Whether the boss matches the search box: its name, grid name or a form's name contains the text, or one of
	 * its abbreviations starts with it. Punctuation is ignored, so "vetion" finds Vet'ion.
	 */
	boolean matches(String search)
	{
		String text = normalize(search);
		if (text.isEmpty())
		{
			return true;
		}
		if (normalize(name).contains(text) || (shortName != null && normalize(shortName).contains(text)))
		{
			return true;
		}
		for (String alias : aliases)
		{
			if (normalize(alias).startsWith(text))
			{
				return true;
			}
		}
		for (BossForm form : forms)
		{
			if (form.name != null && normalize(form.name).contains(text))
			{
				return true;
			}
		}
		return false;
	}

	static String normalize(String text)
	{
		return text.toLowerCase(Locale.ROOT)
			.replaceAll("['’:,()]", "")
			.replace('-', ' ')
			.replaceAll("\\s+", " ")
			.trim();
	}

	/**
	 * An item to carry and what it is for.
	 */
	static class BringItem
	{
		String name;
		/**
		 * The item whose icon is shown, standing for the kind when any of several will do (a bronze axe for any axe).
		 */
		int item;
		String note;
	}

	/**
	 * A place to send a route plugin to: the boss itself, or the entrance or lobby when the fight is instanced.
	 */
	static class Route
	{
		String name;
		/**
		 * Game tiles as {x, y, plane}. With several, a route plugin goes to the one it reaches first.
		 */
		List<int[]> points = new ArrayList<>();

		List<WorldPoint> worldPoints()
		{
			List<WorldPoint> out = new ArrayList<>();
			for (int[] point : points)
			{
				if (point != null && point.length == 3)
				{
					out.add(new WorldPoint(point[0], point[1], point[2]));
				}
			}
			return out;
		}
	}
}
