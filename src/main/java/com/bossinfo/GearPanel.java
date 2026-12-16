package com.bossinfo;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.Arrays;
import java.util.List;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.Icon;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * Recommended gear of a boss: a setup (style) and tier picker, the items in use laid out like the equipment screen,
 * and their names below. Clicking a slot opens a {@link SlotBrowser} on its row to pick another option, which
 * makes the setup's Custom gear.
 */
class GearPanel extends JPanel
{
	// widths inside a 207px card: the names next to a 46px slot label, the special attack next to its slot
	private static final int TEXT_WIDTH = 150;
	private static final int ROW_TEXT_WIDTH = 160;
	private static final int ROW_GAP = 4;

	private final GearState state;
	private final GearImages images;

	private final JComboBox<String> setupBox = new Dropdown<>();
	private final JComboBox<TierChoice> tierBox = new Dropdown<>();
	private final JPanel status = new JPanel(new BorderLayout(4, 0));
	private final JPanel picks = new JPanel();

	private SlotBrowser browser;
	// set while the dropdowns are changed to match the state, so their listeners don't take it as a choice
	private boolean syncing;
	private boolean[] customized = new boolean[0];

	GearPanel(Boss boss, BossRepository repository, IconSource icons, GearPrefs prefs)
	{
		state = new GearState(boss, prefs);
		images = new GearImages(icons, repository, this::repaint);

		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
		setAlignmentX(Ui.LEFT);

		for (GearSetup setup : state.setups())
		{
			setupBox.addItem(setup.name);
		}
		setupBox.setFocusable(false);
		setupBox.setToolTipText("<html>The gear setups the wiki's strategy guide lists for this boss."
			+ "<br>An orange dot marks the ones with your Custom gear.</html>");
		setupBox.setRenderer(new StyleRenderer());
		setupBox.addActionListener(e ->
		{
			if (!syncing)
			{
				state.chooseStyle(setupBox.getSelectedIndex());
				render();
			}
		});
		add(labelled("Style", setupBox));
		add(Box.createVerticalStrut(4));

		tierBox.setFocusable(false);
		tierBox.setToolTipText("<html>The wiki ranks the options of each slot from best to worst. High picks the best,"
			+ "<br>low the last listed, mid the one in between. Custom shows the items you picked.</html>");
		tierBox.addActionListener(e ->
		{
			if (!syncing)
			{
				state.chooseTier((TierChoice) tierBox.getSelectedItem());
				render();
			}
		});
		add(labelled("Tier", tierBox));
		add(Box.createVerticalStrut(4));

		status.setOpaque(false);
		int statusHeight = getFontMetrics(FontManager.getRunescapeSmallFont()).getHeight();
		status.setPreferredSize(new Dimension(0, statusHeight));
		status.setMinimumSize(new Dimension(0, statusHeight));
		status.setMaximumSize(new Dimension(Integer.MAX_VALUE, statusHeight));
		status.setAlignmentX(Ui.LEFT);
		add(status);
		add(Box.createVerticalStrut(6));

		picks.setLayout(new BoxLayout(picks, BoxLayout.Y_AXIS));
		picks.setOpaque(false);
		picks.setAlignmentX(Ui.LEFT);
		add(picks);

		render();
	}

	/**
	 * Shows the tier set in the plugin settings, unless Custom gear is shown. Never saves it again.
	 */
	void setTier(GearTier tier)
	{
		if (state.globalTierChanged(tier))
		{
			render();
		}
	}

	private JPanel labelled(String text, JComponent component)
	{
		JLabel label = Ui.label(text, FontManager.getRunescapeSmallFont(), Ui.LABEL_COLOR);
		label.setPreferredSize(new Dimension(34, label.getPreferredSize().height));
		return Ui.row(label, component);
	}

	/**
	 * Redraws the card from the state, after any change.
	 */
	private void render()
	{
		syncDropdowns();
		renderStatus();

		picks.removeAll();
		if (state.browsing() == null)
		{
			browser = null;
		}
		for (int r = 0; r < GearSlot.EQUIPMENT_SCREEN.length; r++)
		{
			GearSlot[] row = GearSlot.EQUIPMENT_SCREEN[r];
			if (r > 0)
			{
				picks.add(Box.createVerticalStrut(ROW_GAP));
			}
			picks.add(state.browsing() != null && Arrays.asList(row).contains(state.browsing())
				? browserView() : slotRow(row));
		}
		picks.add(Box.createVerticalStrut(6));

		for (GearSlot slot : new GearSlot[]{GearSlot.SPECIAL, GearSlot.TWO_HANDED})
		{
			if (state.options(slot).isEmpty())
			{
				continue;
			}
			if (state.browsing() == slot)
			{
				picks.add(Ui.label(slot.getLabel(), FontManager.getRunescapeSmallFont(), Ui.LABEL_COLOR));
				picks.add(Box.createVerticalStrut(2));
				picks.add(browserView());
			}
			else
			{
				JPanel row = new JPanel(new BorderLayout(6, 0));
				row.setOpaque(false);
				row.add(slotView(slot, GearState.MIDDLE_CELL), BorderLayout.WEST);
				JPanel text = new JPanel();
				text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
				text.setOpaque(false);
				text.add(Ui.label(slot.getLabel(), FontManager.getRunescapeSmallFont(),
					state.picked(slot) != null ? ColorScheme.BRAND_ORANGE : Ui.LABEL_COLOR));
				text.add(itemLink(state.listed(slot), ROW_TEXT_WIDTH));
				row.add(text, BorderLayout.CENTER);
				picks.add(Ui.fillWidth(row));
			}
			picks.add(Box.createVerticalStrut(4));
		}

		// the names, for reading without hovering every slot
		for (GearSlot[] row : GearSlot.EQUIPMENT_SCREEN)
		{
			for (GearSlot slot : row)
			{
				String listed = slot == null ? null : state.listed(slot);
				if (listed == null)
				{
					continue;
				}
				JLabel name = itemLink(listed, TEXT_WIDTH);
				JLabel label = Ui.label(slot.getLabel(), FontManager.getRunescapeSmallFont(),
					state.picked(slot) != null ? ColorScheme.BRAND_ORANGE : Ui.LABEL_COLOR);
				label.setPreferredSize(new Dimension(46, label.getPreferredSize().height));
				label.setVerticalAlignment(JLabel.TOP);
				JPanel line = Ui.row(label, name);
				line.setBorder(new EmptyBorder(1, 0, 1, 0));
				picks.add(line);
			}
		}

		picks.revalidate();
		picks.repaint();
	}

	/**
	 * A slot's item names, opening the first item on the wiki.
	 */
	private JLabel itemLink(String listed, int width)
	{
		String item = new GearSetup.Option(listed, 0).primary();
		int itemId = images.itemId(item);
		JLabel name = Ui.wrapped(listed, FontManager.getRunescapeSmallFont(), Ui.VALUE_COLOR, width);
		name.setToolTipText("Open " + item + " on the wiki");
		Ui.onClick(name, () -> Ui.openWikiItem(item, itemId));
		return name;
	}

	private void syncDropdowns()
	{
		syncing = true;
		try
		{
			customized = new boolean[state.setups().size()];
			for (int i = 0; i < customized.length; i++)
			{
				customized[i] = state.hasCustom(i);
			}
			if (setupBox.getSelectedIndex() != state.style())
			{
				setupBox.setSelectedIndex(state.style());
			}
			setupBox.repaint();

			List<TierChoice> choices = state.choices();
			DefaultComboBoxModel<TierChoice> model = new DefaultComboBoxModel<>(choices.toArray(new TierChoice[0]));
			model.setSelectedItem(state.shown());
			tierBox.setModel(model);
		}
		finally
		{
			syncing = false;
		}
	}

	/**
	 * The line under the dropdowns: what Custom gear changes, with its Reset, or else how to change items, inviting
	 * a custom setup while the style has none.
	 */
	private void renderStatus()
	{
		status.removeAll();
		CustomGear custom = state.custom();
		if (state.shown() == TierChoice.CUSTOM && custom != null)
		{
			int changes = state.changes();
			status.add(Ui.label("Custom: " + custom.getBase() + " + " + changes + (changes == 1 ? " change" : " changes"),
				FontManager.getRunescapeSmallFont(), Ui.VALUE_COLOR), BorderLayout.WEST);
			JLabel reset = Ui.label("Reset", FontManager.getRunescapeSmallFont(), ColorScheme.BRAND_ORANGE);
			reset.setToolTipText("Remove your Custom gear for this style");
			Ui.onClick(reset, () -> confirmReset(reset));
			status.add(reset, BorderLayout.EAST);
		}
		else if (anyBrowsable() && custom == null)
		{
			// nothing else on the card says that its slots open
			JLabel hint = Ui.label("Try creating a custom setup: click a slot", FontManager.getRunescapeSmallFont(),
				ColorScheme.BRAND_ORANGE);
			hint.setToolTipText("<html>Click a gear slot to see its other options,"
				+ "<br>then pick one to save it as this style's Custom gear.</html>");
			status.add(hint, BorderLayout.WEST);
		}
		else if (anyBrowsable())
		{
			status.add(Ui.label("Click a slot to see other options", FontManager.getRunescapeSmallFont(),
				Ui.LABEL_COLOR), BorderLayout.WEST);
		}
		status.revalidate();
		status.repaint();
	}

	private boolean anyBrowsable()
	{
		for (GearSlot slot : GearSlot.values())
		{
			if (state.browsable(slot))
			{
				return true;
			}
		}
		return false;
	}

	private void confirmReset(Component parent)
	{
		int answer = JOptionPane.showOptionDialog(parent,
			"Remove your Custom gear for " + state.setup().name + "?", "Boss Info",
			JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE, null, new String[]{"Yes", "No"}, "No");
		// the dialog waits on the Swing thread, so check nothing else replaced the card meanwhile
		if (answer == 0 && state.shown() == TierChoice.CUSTOM && isDisplayable())
		{
			state.resetCustom();
			render();
		}
	}

	private JComponent browserView()
	{
		if (browser == null)
		{
			browser = new SlotBrowser(state, images, this::render);
		}
		browser.update();
		return browser;
	}

	/**
	 * A row of the equipment screen, its slots in the columns the browser's middle cells line up with.
	 */
	private JPanel slotRow(GearSlot[] row)
	{
		JPanel panel = new JPanel(new FlowLayout(FlowLayout.CENTER, ROW_GAP, 0));
		panel.setOpaque(false);
		for (int column = 0; column < row.length; column++)
		{
			panel.add(row[column] == null
				? Box.createRigidArea(new Dimension(SlotView.SIZE, SlotView.SIZE))
				: slotView(row[column], GearState.COLUMN_CELLS[column]));
		}
		return Ui.fillWidth(panel);
	}

	/**
	 * @param anchorCell the browser cell under the slot, where the option in use opens
	 */
	private SlotView slotView(GearSlot slot, int anchorCell)
	{
		SlotView view = new SlotView(images, false);
		List<GearSetup.Option> options = state.options(slot);
		int inUse = state.inUse(slot);
		GearSetup.Option option = inUse >= 0 ? options.get(inUse) : null;
		view.show(slot, option);
		view.setChanged(state.picked(slot) != null);
		if (option == null)
		{
			view.setToolTipText(slot.getLabel() + ": nothing listed");
			return view;
		}

		String listed = state.listed(slot);
		StringBuilder tip = new StringBuilder("<html><b>").append(slot.getLabel()).append("</b><br>")
			.append(Ui.escape(listed).replace(" / ", "<br>or ").replace(" + ", "<br>and "));
		int rows = state.setup().rows(slot).size();
		if (rows > 1)
		{
			tip.append("<br><font color='#a0a0a0'>Rank ").append(option.getRank() + 1).append(" of ").append(rows)
				.append(" (best first)</font>");
		}
		if (state.picked(slot) != null)
		{
			int tierOption = state.tierOption(slot);
			tip.append("<br><font color='#a0a0a0'>Your pick; ").append(state.tier()).append(" uses ")
				.append(Ui.escape(tierOption >= 0 ? options.get(tierOption).getText() : "nothing")).append("</font>");
		}
		if (state.browsable(slot))
		{
			tip.append("<br><font color='#a0a0a0'>Click to see other options</font>");
			view.setClickable(true);
			Ui.onClick(view, () ->
			{
				state.browse(slot, anchorCell);
				render();
			});
		}
		view.setToolTipText(tip.append("</html>").toString());
		return view;
	}

	/**
	 * Marks the styles with Custom gear with an orange dot.
	 */
	private class StyleRenderer extends DefaultListCellRenderer
	{
		@Override
		public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
			boolean focused)
		{
			super.getListCellRendererComponent(list, value, index, selected, focused);
			int style = index >= 0 ? index : setupBox.getSelectedIndex();
			setIcon(style >= 0 && style < customized.length && customized[style] ? CUSTOM_DOT : null);
			return this;
		}
	}

	private static final Icon CUSTOM_DOT = new Icon()
	{
		@Override
		public void paintIcon(Component c, Graphics g, int x, int y)
		{
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(ColorScheme.BRAND_ORANGE);
			g2.fillOval(x, y + 1, 6, 6);
			g2.dispose();
		}

		@Override
		public int getIconWidth()
		{
			return 6;
		}

		@Override
		public int getIconHeight()
		{
			return 8;
		}
	};
}
