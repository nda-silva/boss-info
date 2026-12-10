package com.bossinfo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * One form of a boss (a version of its wiki infobox): Zulrah's Magma form, Vorkath, Dusk's second form...
 */
class BossForm
{
	String name;
	Integer combat;
	Integer hitpoints;
	String maxHit;
	String attackStyles;
	Integer attackSpeed;
	String aggressive;
	Integer size;
	String attributes;
	Integer slayerLevel;
	String slayerCategories;
	Levels stats;
	Defence defence;
	String elementalWeakness;
	Integer elementalWeaknessPercent;
	List<String> immunities = new ArrayList<>();

	static class Levels
	{
		Integer attack;
		Integer strength;
		Integer defence;
		Integer magic;
		Integer ranged;
	}

	static class Defence
	{
		Integer stab;
		Integer slash;
		Integer crush;
		Integer magic;
		Integer light;
		Integer standard;
		Integer heavy;

		/**
		 * Defence bonuses by attack type, in wiki order; null values are unknown.
		 */
		Map<String, Integer> byType()
		{
			Map<String, Integer> map = new LinkedHashMap<>();
			map.put("Stab", stab);
			map.put("Slash", slash);
			map.put("Crush", crush);
			map.put("Magic", magic);
			map.put("Light", light);
			map.put("Standard", standard);
			map.put("Heavy", heavy);
			return map;
		}

		/**
		 * The attack types with the lowest defence bonus, such as "Stab" or "Light, Standard, Heavy ranged".
		 * Null when the bonuses are unknown.
		 */
		String lowest()
		{
			Integer min = null;
			for (Integer value : byType().values())
			{
				if (value != null && (min == null || value < min))
				{
					min = value;
				}
			}
			if (min == null)
			{
				return null;
			}

			List<String> melee = new ArrayList<>();
			List<String> ranged = new ArrayList<>();
			for (Map.Entry<String, Integer> entry : byType().entrySet())
			{
				if (!min.equals(entry.getValue()))
				{
					continue;
				}
				switch (entry.getKey())
				{
					case "Light":
					case "Standard":
					case "Heavy":
						ranged.add(entry.getKey().toLowerCase());
						break;
					default:
						melee.add(entry.getKey());
				}
			}

			List<String> parts = new ArrayList<>(melee);
			if (ranged.size() == 3)
			{
				parts.add("Ranged");
			}
			else if (!ranged.isEmpty())
			{
				parts.add("Ranged (" + String.join(", ", ranged) + ")");
			}
			return String.join(", ", parts);
		}

		/**
		 * Whether every known bonus is the same, so no attack type does better than another.
		 */
		boolean uniform()
		{
			long known = byType().values().stream().filter(Objects::nonNull).count();
			long distinct = byType().values().stream().filter(Objects::nonNull).distinct().count();
			return known > 1 && distinct == 1;
		}

		Integer lowestValue()
		{
			Integer min = null;
			for (Integer value : byType().values())
			{
				if (value != null && (min == null || value < min))
				{
					min = value;
				}
			}
			return min;
		}
	}
}
