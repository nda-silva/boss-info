package com.bossinfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Value;

/**
 * One {@code {{Recommended equipment}}} table of a wiki strategy page.
 * Each slot lists rows from best to worst; a row is "A / B" for alternatives and "A + B" for items used together.
 */
class GearSetup
{
	String name;
	/**
	 * Players' Custom gear for the setup is saved under this key. The data builder keeps it when the wiki renames
	 * the setup, so it never changes once published.
	 */
	String key;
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
	 * The options of a slot to choose from, best first and each once. The alternatives of a row ("A / B") are
	 * options of the same rank; a row with items used together ("A + B", "A + B / C") is a single option, since
	 * the wiki doesn't say which of its parts go together. Empty when the setup leaves the slot out.
	 */
	List<Option> options(GearSlot slot)
	{
		List<Option> options = new ArrayList<>();
		Set<String> seen = new HashSet<>();
		List<String> rows = rows(slot);
		for (int rank = 0; rank < rows.size(); rank++)
		{
			for (String text : rowOptions(rows.get(rank)))
			{
				// a later copy of an option is the same choice; the best one stands for it
				if (seen.add(text))
				{
					options.add(new Option(text, rank));
				}
			}
		}
		return options;
	}

	/**
	 * Index in {@code options} of the option a tier uses for a slot: the first of the row it picks. -1 when the setup
	 * leaves the slot out.
	 */
	int tierOption(GearSlot slot, GearTier tier, List<Option> options)
	{
		List<String> rows = rows(slot);
		if (rows.isEmpty())
		{
			return -1;
		}
		List<String> row = rowOptions(rows.get(tier.pick(rows.size())));
		return row.isEmpty() ? -1 : indexOf(options, row.get(0));
	}

	static int indexOf(List<Option> options, String text)
	{
		for (int i = 0; i < options.size(); i++)
		{
			if (options.get(i).getText().equals(text))
			{
				return i;
			}
		}
		return -1;
	}

	private static List<String> rowOptions(String row)
	{
		List<String> options = new ArrayList<>();
		if (row.contains(" + "))
		{
			options.add(row.trim());
			return options;
		}
		for (String alternative : row.split(" / "))
		{
			String trimmed = alternative.trim();
			if (!trimmed.isEmpty())
			{
				options.add(trimmed);
			}
		}
		return options;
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

	/**
	 * Something to wear in a slot: an item, or items used together.
	 */
	@Value
	static class Option
	{
		/**
		 * As the wiki lists it, such as "Helm of Neitiznot" or "Elder maul + Crimson kisten".
		 */
		String text;
		/**
		 * Position of its row in the slot, 0 being the best; the alternatives of a row share it.
		 */
		int rank;

		/**
		 * The item whose icon and wiki page stand for the option.
		 */
		String primary()
		{
			List<String> items = items(text);
			return items.isEmpty() ? text : items.get(0);
		}

		boolean isCombo()
		{
			return text.contains(" + ");
		}
	}
}
