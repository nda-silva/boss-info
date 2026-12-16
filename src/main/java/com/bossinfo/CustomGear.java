package com.bossinfo;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

/**
 * A player's own gear for one setup: a tier, and the options they picked in some slots. Slots without a pick follow
 * the tier, so they change with the wiki. A pick of the tier's own option is kept, as when the gear moves to a tier
 * that uses the picked item: it changes nothing there, but shows again on a tier that uses something else. Immutable.
 */
final class CustomGear
{
	private final GearTier base;
	private final Map<GearSlot, String> picks;

	CustomGear(GearTier base)
	{
		this(base, Collections.emptyMap());
	}

	CustomGear(GearTier base, Map<GearSlot, String> picks)
	{
		this.base = base;
		Map<GearSlot, String> copy = new EnumMap<>(GearSlot.class);
		copy.putAll(picks);
		this.picks = Collections.unmodifiableMap(copy);
	}

	GearTier getBase()
	{
		return base;
	}

	/**
	 * The picked options by slot, as the wiki lists them.
	 */
	Map<GearSlot, String> getPicks()
	{
		return picks;
	}

	boolean isEmpty()
	{
		return picks.isEmpty();
	}

	/**
	 * The option picked for a slot, or null when the slot follows the tier.
	 */
	String pick(GearSlot slot)
	{
		return picks.get(slot);
	}

	/**
	 * The option picked for a slot when it is not the tier's own, so it changes what the slot shows; or null.
	 */
	String change(GearSetup setup, GearSlot slot)
	{
		String pick = picks.get(slot);
		if (pick == null)
		{
			return null;
		}
		List<GearSetup.Option> options = setup.options(slot);
		int index = GearSetup.indexOf(options, pick);
		return index >= 0 && index != setup.tierOption(slot, base, options) ? pick : null;
	}

	/**
	 * How many slots the picks change.
	 */
	int changes(GearSetup setup)
	{
		int changes = 0;
		for (GearSlot slot : picks.keySet())
		{
			if (change(setup, slot) != null)
			{
				changes++;
			}
		}
		return changes;
	}

	CustomGear with(GearSlot slot, String option)
	{
		Map<GearSlot, String> next = new EnumMap<>(GearSlot.class);
		next.putAll(picks);
		next.put(slot, option);
		return new CustomGear(base, next);
	}

	/**
	 * Takes a slot's pick away: the slot follows the tier again.
	 */
	CustomGear without(GearSlot slot)
	{
		Map<GearSlot, String> next = new EnumMap<>(GearSlot.class);
		next.putAll(picks);
		next.remove(slot);
		return new CustomGear(base, next);
	}

	CustomGear rebased(GearTier tier)
	{
		return new CustomGear(tier, picks);
	}

	/**
	 * Drops the picks the setup doesn't list (any more).
	 */
	CustomGear normalised(GearSetup setup)
	{
		Map<GearSlot, String> kept = new EnumMap<>(GearSlot.class);
		for (Map.Entry<GearSlot, String> pick : picks.entrySet())
		{
			if (GearSetup.indexOf(setup.options(pick.getKey()), pick.getValue()) >= 0)
			{
				kept.put(pick.getKey(), pick.getValue());
			}
		}
		return new CustomGear(base, kept);
	}

	/**
	 * The form it is saved in: each pick by name, and by its item's id when it has one, so a pick survives the wiki
	 * renaming the item's link.
	 */
	Stored toStored(ToIntFunction<String> itemIds)
	{
		Stored stored = new Stored();
		stored.v = Stored.VERSION;
		stored.base = base.name();
		stored.picks = new LinkedHashMap<>();
		for (Map.Entry<GearSlot, String> pick : picks.entrySet())
		{
			Stored.Pick out = new Stored.Pick();
			out.name = pick.getValue();
			int id = itemIds.applyAsInt(new GearSetup.Option(pick.getValue(), 0).primary());
			out.id = id >= 0 ? id : null;
			stored.picks.put(pick.getKey().getKey(), out);
		}
		return stored;
	}

	/**
	 * Saved Custom gear for a setup, matched against what the setup lists now. A pick matches an option by name,
	 * ignoring case, or else by item id when exactly one option has that item. Picks that match nothing are dropped.
	 *
	 * @param fallback the tier to build on when the saved one is unknown
	 * @return null when nothing is saved, or the picks change nothing (any more)
	 */
	static CustomGear fromStored(Stored stored, GearSetup setup, ToIntFunction<String> itemIds, GearTier fallback)
	{
		if (stored == null || stored.picks == null || stored.v > Stored.VERSION)
		{
			return null;
		}

		GearTier base = fallback;
		for (GearTier tier : GearTier.values())
		{
			if (tier.name().equals(stored.base))
			{
				base = tier;
			}
		}

		Map<GearSlot, String> picks = new EnumMap<>(GearSlot.class);
		for (Map.Entry<String, Stored.Pick> entry : stored.picks.entrySet())
		{
			GearSlot slot = GearSlot.byKey(entry.getKey());
			Stored.Pick pick = entry.getValue();
			if (slot == null || pick == null || pick.name == null || pick.name.trim().isEmpty())
			{
				continue;
			}
			String option = match(setup.options(slot), pick, itemIds);
			if (option != null)
			{
				picks.put(slot, option);
			}
		}

		CustomGear custom = new CustomGear(base, picks).normalised(setup);
		return custom.changes(setup) == 0 ? null : custom;
	}

	private static String match(List<GearSetup.Option> options, Stored.Pick pick, ToIntFunction<String> itemIds)
	{
		String name = pick.name.trim();
		for (GearSetup.Option option : options)
		{
			if (option.getText().equalsIgnoreCase(name))
			{
				return option.getText();
			}
		}

		if (pick.id == null || pick.id < 0)
		{
			return null;
		}
		String found = null;
		for (GearSetup.Option option : options)
		{
			if (itemIds.applyAsInt(option.primary()) == pick.id)
			{
				if (found != null)
				{
					// two options with that item, such as "Ring of shadows" and "Ring of shadows (uncharged)"
					return null;
				}
				found = option.getText();
			}
		}
		return found;
	}

	/**
	 * Custom gear as saved with Gson, kept apart from {@link CustomGear} so what is read can be checked first.
	 */
	static class Stored
	{
		static final int VERSION = 1;

		int v;
		String base;
		/**
		 * By slot key, such as "head".
		 */
		Map<String, Pick> picks;

		static class Pick
		{
			String name;
			Integer id;
		}
	}
}
