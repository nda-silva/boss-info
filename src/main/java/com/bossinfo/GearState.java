package com.bossinfo;

import java.util.ArrayList;
import java.util.List;

/**
 * What a boss's gear card shows, and the rules for changing it, apart from Swing so they can be tested: the setup
 * (style), the tier or the player's Custom gear, and the slot browser.
 * <p>
 * Only a tier the player chooses saves the tier setting. Opening a boss, switching styles, picking items, Reset,
 * and Custom gear appearing or going away never do.
 */
class GearState
{
	/**
	 * Cells of the slot browser.
	 */
	static final int CELLS = 5;
	/**
	 * Options a page of the browser moves by, keeping one in view.
	 */
	static final int PAGE = CELLS - 1;
	/**
	 * Browser cells under the equipment screen's left, middle and right columns.
	 */
	static final int[] COLUMN_CELLS = {1, 2, 3};
	/**
	 * Browser cell the option in use opens in for slots outside the equipment screen (special attack, two-handed).
	 */
	static final int MIDDLE_CELL = 2;

	private final Boss boss;
	private final List<GearSetup> setups;
	private final GearPrefs prefs;

	private int style;
	private TierChoice shown;
	// the shown style's Custom gear, as last read or saved; null when it has none
	private CustomGear custom;

	// the slot browser: the slot, or null when it is closed
	private GearSlot browsing;
	private int anchor;
	// position (worst option = 0) shown in the first cell; negative leaves the first cells empty
	private int first;

	/**
	 * Opens on the first style with Custom gear, showing it; otherwise on the first style at the tier setting.
	 */
	GearState(Boss boss, GearPrefs prefs)
	{
		this.boss = boss;
		this.setups = boss.setups;
		this.prefs = prefs;
		int open = 0;
		for (int i = 0; i < setups.size(); i++)
		{
			if (prefs.loadCustom(boss, setups.get(i)) != null)
			{
				open = i;
				break;
			}
		}
		showStyle(open);
	}

	private void showStyle(int index)
	{
		style = index;
		browsing = null;
		custom = prefs.loadCustom(boss, setup());
		shown = custom != null ? TierChoice.CUSTOM : TierChoice.of(prefs.globalTier());
	}

	List<GearSetup> setups()
	{
		return setups;
	}

	int style()
	{
		return style;
	}

	GearSetup setup()
	{
		return setups.get(style);
	}

	TierChoice shown()
	{
		return shown;
	}

	/**
	 * The shown style's Custom gear, or null.
	 */
	CustomGear custom()
	{
		return custom;
	}

	/**
	 * The dropdown's choices: the tiers, and Custom when the shown style has Custom gear.
	 */
	List<TierChoice> choices()
	{
		List<TierChoice> choices = new ArrayList<>();
		choices.add(TierChoice.LOW);
		choices.add(TierChoice.MID);
		choices.add(TierChoice.HIGH);
		if (custom != null)
		{
			choices.add(TierChoice.CUSTOM);
		}
		return choices;
	}

	/**
	 * Whether a style has Custom gear, read from the saved settings.
	 */
	boolean hasCustom(int styleIndex)
	{
		return styleIndex == style ? custom != null : prefs.loadCustom(boss, setups.get(styleIndex)) != null;
	}

	/**
	 * The tier the shown gear follows: the tier shown, or the one Custom gear builds on.
	 */
	GearTier tier()
	{
		return shown == TierChoice.CUSTOM ? custom.getBase() : shown.tier;
	}

	List<GearSetup.Option> options(GearSlot slot)
	{
		return setup().options(slot);
	}

	/**
	 * Index in {@link #options} of the option in use in a slot, or -1 when the setup leaves the slot out.
	 */
	int inUse(GearSlot slot)
	{
		List<GearSetup.Option> options = options(slot);
		String pick = picked(slot);
		if (pick != null)
		{
			int index = GearSetup.indexOf(options, pick);
			if (index >= 0)
			{
				return index;
			}
		}
		return setup().tierOption(slot, tier(), options);
	}

	/**
	 * Index of the tier's own option in a slot: what the slot goes back to without a pick.
	 */
	int tierOption(GearSlot slot)
	{
		return setup().tierOption(slot, tier(), options(slot));
	}

	/**
	 * The option the player picked for a slot, shown instead of the tier's, or null.
	 */
	String picked(GearSlot slot)
	{
		return shown == TierChoice.CUSTOM ? custom.change(setup(), slot) : null;
	}

	/**
	 * How many slots the shown Custom gear changes; 0 when a tier is shown.
	 */
	int changes()
	{
		return shown == TierChoice.CUSTOM ? custom.changes(setup()) : 0;
	}

	/**
	 * What to list for a slot: the picked option, or else the row of the tier with its alternatives ("A / B").
	 * Null when the setup leaves the slot out.
	 */
	String listed(GearSlot slot)
	{
		String pick = picked(slot);
		if (pick != null)
		{
			return pick;
		}
		GearSetup.Pick row = setup().pick(slot, tier());
		return row == null ? null : row.getRow();
	}

	/**
	 * Whether clicking the slot opens the browser: it needs something to choose from.
	 */
	boolean browsable(GearSlot slot)
	{
		return options(slot).size() > 1;
	}

	void chooseStyle(int index)
	{
		if (index != style && index >= 0 && index < setups.size())
		{
			showStyle(index);
		}
	}

	/**
	 * The player chose a tier or Custom in the dropdown. A tier becomes the setting, the tier already shown too:
	 * Custom gear that went away leaves its own tier on screen, which need not be the setting.
	 */
	void chooseTier(TierChoice choice)
	{
		if (choice == null || choice == shown && (choice == TierChoice.CUSTOM || choice.tier == prefs.globalTier()))
		{
			return;
		}
		if (choice == TierChoice.CUSTOM)
		{
			CustomGear saved = prefs.loadCustom(boss, setup());
			if (saved == null)
			{
				return;
			}
			custom = saved;
			shown = TierChoice.CUSTOM;
		}
		else
		{
			shown = choice;
			prefs.saveGlobalTier(choice.tier);
		}
		placeBrowser();
	}

	/**
	 * The tier setting changed, in the settings or by {@link #chooseTier}. Custom gear stays on screen.
	 *
	 * @return whether what is shown changed
	 */
	boolean globalTierChanged(GearTier tier)
	{
		if (tier == null || shown == TierChoice.CUSTOM || shown.tier == tier)
		{
			return false;
		}
		shown = TierChoice.of(tier);
		placeBrowser();
		return true;
	}

	/**
	 * Picks an option for the browsed slot. The option in use closes the browser instead. Any other option goes
	 * into the style's Custom gear, which is shown from then on: created when there is none, and otherwise moved
	 * onto the tier shown, keeping all its picks. Picking the tier's own option takes the slot's pick away, and
	 * Custom gear that changes nothing goes away. The browser stays where it is.
	 */
	void choose(int option)
	{
		if (browsing == null)
		{
			return;
		}
		GearSlot slot = browsing;
		List<GearSetup.Option> options = options(slot);
		if (option < 0 || option >= options.size())
		{
			return;
		}
		if (option == inUse(slot))
		{
			browsing = null;
			return;
		}

		// read again rather than trust what was read when the card opened
		CustomGear saved = prefs.loadCustom(boss, setup());
		GearTier base = tier();
		if (shown == TierChoice.CUSTOM && saved != null)
		{
			base = saved.getBase();
		}
		CustomGear current = saved != null ? saved.rebased(base) : new CustomGear(base);
		CustomGear next = (option == setup().tierOption(slot, base, options)
			? current.without(slot)
			: current.with(slot, options.get(option).getText())).normalised(setup());

		if (next.changes(setup()) == 0)
		{
			prefs.saveCustom(boss, setup(), null);
			custom = null;
			shown = TierChoice.of(base);
		}
		else
		{
			prefs.saveCustom(boss, setup(), next);
			custom = next;
			shown = TierChoice.CUSTOM;
		}
	}

	/**
	 * Removes the shown style's Custom gear and shows the tier setting.
	 */
	void resetCustom()
	{
		prefs.saveCustom(boss, setup(), null);
		custom = null;
		shown = TierChoice.of(prefs.globalTier());
		placeBrowser();
	}

	// --- the slot browser

	GearSlot browsing()
	{
		return browsing;
	}

	/**
	 * Opens the browser on a slot, with the option in use in the given cell where the options allow: short lists
	 * show whole, long ones fill every cell.
	 */
	void browse(GearSlot slot, int anchorCell)
	{
		if (!browsable(slot))
		{
			return;
		}
		browsing = slot;
		anchor = anchorCell;
		placeBrowser();
	}

	void closeBrowser()
	{
		browsing = null;
	}

	private void placeBrowser()
	{
		if (browsing == null)
		{
			return;
		}
		int count = options(browsing).size();
		int position = count - 1 - inUse(browsing);
		first = clamp(position - anchor, Math.min(0, count - CELLS), Math.max(0, count - CELLS));
	}

	/**
	 * The options in the browser's cells, worst on the left: indexes into {@link #options}, -1 for empty cells.
	 */
	int[] cells()
	{
		int[] cells = new int[CELLS];
		int count = browsing == null ? 0 : options(browsing).size();
		for (int cell = 0; cell < CELLS; cell++)
		{
			int position = first + cell;
			cells[cell] = position >= 0 && position < count ? count - 1 - position : -1;
		}
		return cells;
	}

	/**
	 * Whether worse (-1) or better (1) options are out of view.
	 */
	boolean hasMore(int direction)
	{
		int count = browsing == null ? 0 : options(browsing).size();
		return count > CELLS && (direction < 0 ? first > 0 : first < count - CELLS);
	}

	/**
	 * Shows worse (-1) or better (1) options.
	 */
	void page(int direction)
	{
		if (hasMore(direction))
		{
			int count = options(browsing).size();
			first = clamp(first + Integer.signum(direction) * PAGE, 0, count - CELLS);
		}
	}

	private static int clamp(int value, int min, int max)
	{
		return Math.max(min, Math.min(max, value));
	}
}
