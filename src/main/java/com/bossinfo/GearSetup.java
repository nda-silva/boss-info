package com.bossinfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Value;

/**
 * One {@code {{Recommended equipment}}} table of a wiki strategy page.
 * Each slot lists rows from best to worst; a row is "A / B" for alternatives and "A + B" for items used together.
 */
class GearSetup
{
	String name;
	Map<String, List<String>> slots = new LinkedHashMap<>();

	List<String> rows(GearSlot slot)
	{
		List<String> rows = slots.get(slot.getKey());
		return rows == null ? Collections.emptyList() : rows;
	}

	/**
	 * The row the tier picks for a slot, or null when the setup leaves the slot out.
	 */
	Pick pick(GearSlot slot, GearTier tier)
	{
		List<String> rows = rows(slot);
		if (rows.isEmpty())
		{
			return null;
		}
		int index = tier.pick(rows.size());
		return new Pick(slot, rows.get(index), items(rows.get(index)), index, rows.size());
	}

	/**
	 * Item names of a row, in order: "A / B + C" gives [A, B, C].
	 */
	static List<String> items(String row)
	{
		List<String> items = new ArrayList<>();
		for (String alternative : row.split(" / "))
		{
			for (String item : alternative.split(" \\+ "))
			{
				String trimmed = item.trim();
				if (!trimmed.isEmpty())
				{
					items.add(trimmed);
				}
			}
		}
		return items;
	}

	@Value
	static class Pick
	{
		GearSlot slot;
		/**
		 * The row as the wiki lists it, such as "Masori mask (f) / Void ranger helm".
		 */
		String row;
		List<String> items;
		/**
		 * Position of the row in the slot, 0 being the best.
		 */
		int rank;
		int options;

		String primary()
		{
			return items.isEmpty() ? row : items.get(0);
		}
	}
}
