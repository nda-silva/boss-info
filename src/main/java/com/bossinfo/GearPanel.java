package com.bossinfo;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.api.gameval.SpriteID;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * Recommended gear of a boss: a setup (style) and tier picker, the picked items laid out like the equipment
 * screen, and their names below.
 */
class GearPanel extends JPanel
{
	private static final int SLOT_SIZE = 36;
	// widths inside a 207px card: the names next to a 46px slot label, the special attack next to its slot
	private static final int TEXT_WIDTH = 150;
	private static final int ROW_TEXT_WIDTH = 160;

	private final BossRepository repository;
	private final IconSource icons;
	private final Consumer<GearTier> tierSaver;
	private final List<GearSetup> setups;

	private final JComboBox<String> setupBox = new JComboBox<>();
	private final JComboBox<GearTier> tierBox = new JComboBox<>(GearTier.values());
	private final JPanel picks = new JPanel();

	private BufferedImage slotBackground;

	GearPanel(Boss boss, BossRepository repository, IconSource icons, GearTier tier, Consumer<GearTier> tierSaver)
	{
		this.repository = repository;
		this.icons = icons;
		this.tierSaver = tierSaver;
		this.setups = boss.setups;

		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
		setAlignmentX(Ui.LEFT);

		for (GearSetup setup : setups)
		{
			setupBox.addItem(setup.name);
		}
		setupBox.setFocusable(false);
		setupBox.setToolTipText("The gear setups the wiki's strategy guide lists for this boss");
		setupBox.addActionListener(e -> refresh());
		add(labelled("Style", setupBox));
		add(Box.createVerticalStrut(4));

		tierBox.setSelectedItem(tier);
		tierBox.setFocusable(false);
		tierBox.setToolTipText("The wiki ranks the options of each slot from best to worst. High picks the best,"
			+ " low the last listed, mid the one in between.");
		tierBox.addActionListener(e ->
		{
			refresh();
			tierSaver.accept((GearTier) tierBox.getSelectedItem());
		});
		add(labelled("Tier", tierBox));
		add(Box.createVerticalStrut(8));

		picks.setLayout(new BoxLayout(picks, BoxLayout.Y_AXIS));
		picks.setOpaque(false);
		picks.setAlignmentX(Ui.LEFT);
		add(picks);

		icons.sprite(SpriteID.Miscgraphics.EQUIPMENT_SLOT_TILE, image ->
		{
			slotBackground = image;
			picks.repaint();
		});
		refresh();
	}

	/**
	 * Selects the tier without saving it again, for when it changes in the plugin settings.
	 */
	void setTier(GearTier tier)
	{
		if (tierBox.getSelectedItem() != tier)
		{
			tierBox.setSelectedItem(tier);
		}
	}

	private JPanel labelled(String text, JComponent component)
	{
		JLabel label = Ui.label(text, FontManager.getRunescapeSmallFont(), Ui.LABEL_COLOR);
		label.setPreferredSize(new Dimension(34, label.getPreferredSize().height));
		return Ui.row(label, component);
	}

	private void refresh()
	{
		picks.removeAll();
		int index = setupBox.getSelectedIndex();
		if (index < 0 || index >= setups.size())
		{
			return;
		}
		GearSetup setup = setups.get(index);
		GearTier tier = (GearTier) tierBox.getSelectedItem();

		JPanel equipment = new JPanel(new GridLayout(GearSlot.EQUIPMENT_SCREEN.length, 3, 4, 4));
		equipment.setOpaque(false);
		for (GearSlot[] row : GearSlot.EQUIPMENT_SCREEN)
		{
			for (GearSlot slot : row)
			{
				if (slot == null)
				{
					JPanel blank = new JPanel();
					blank.setOpaque(false);
					equipment.add(blank);
				}
				else
				{
					equipment.add(new SlotView(slot, setup.pick(slot, tier)));
				}
			}
		}
		JPanel centered = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
		centered.setOpaque(false);
		centered.add(equipment);
		picks.add(Ui.fillWidth(centered));
		picks.add(Box.createVerticalStrut(6));

		for (GearSlot slot : new GearSlot[]{GearSlot.SPECIAL, GearSlot.TWO_HANDED})
		{
			GearSetup.Pick pick = setup.pick(slot, tier);
			if (pick != null)
			{
				JPanel row = new JPanel(new BorderLayout(6, 0));
				row.setOpaque(false);
				row.add(new SlotView(slot, pick), BorderLayout.WEST);
				JPanel text = new JPanel();
				text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
				text.setOpaque(false);
				text.add(Ui.label(slot.getLabel(), FontManager.getRunescapeSmallFont(), Ui.LABEL_COLOR));
				text.add(Ui.wrapped(pick.getRow(), FontManager.getRunescapeSmallFont(), Ui.VALUE_COLOR,
					ROW_TEXT_WIDTH));
				row.add(text, BorderLayout.CENTER);
				picks.add(Ui.fillWidth(row));
				picks.add(Box.createVerticalStrut(4));
			}
		}

		// the names, for reading without hovering every slot
		for (GearSlot[] row : GearSlot.EQUIPMENT_SCREEN)
		{
			for (GearSlot slot : row)
			{
				GearSetup.Pick pick = slot == null ? null : setup.pick(slot, tier);
				if (pick == null)
				{
					continue;
				}
				JLabel name = Ui.wrapped(pick.getRow(), FontManager.getRunescapeSmallFont(), Ui.VALUE_COLOR,
					TEXT_WIDTH);
				name.setToolTipText("Open " + pick.primary() + " on the wiki");
				Ui.onClick(name, () -> Ui.openWiki(pick.primary()));
				JLabel label = Ui.label(slot.getLabel(), FontManager.getRunescapeSmallFont(), Ui.LABEL_COLOR);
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
	 * One equipment slot: the slot frame and the picked item, or the slot's silhouette when the setup leaves it
	 * empty.
	 */
	private class SlotView extends JComponent
	{
		private final GearSetup.Pick pick;
		private Image image;
		private boolean silhouette;

		SlotView(GearSlot slot, GearSetup.Pick pick)
		{
			this.pick = pick;
			setPreferredSize(new Dimension(SLOT_SIZE, SLOT_SIZE));
			setMinimumSize(getPreferredSize());
			setMaximumSize(getPreferredSize());

			int itemId = pick == null ? -1 : repository.itemId(pick.primary());
			if (itemId >= 0)
			{
				icons.itemIcon(itemId, loaded ->
				{
					image = loaded;
					repaint();
				});
			}
			else if (pick == null)
			{
				silhouette = true;
				icons.sprite(slot.getEmptySprite(), loaded ->
				{
					image = Ui.dimmed(loaded);
					repaint();
				});
			}

			if (pick == null)
			{
				setToolTipText(slot.getLabel() + ": nothing listed");
				return;
			}

			StringBuilder tip = new StringBuilder("<html><b>").append(slot.getLabel()).append("</b><br>")
				.append(Ui.escape(pick.getRow()).replace(" / ", "<br>or ").replace(" + ", "<br>and "));
			if (pick.getOptions() > 1)
			{
				tip.append("<br><font color='#a0a0a0'>Option ").append(pick.getRank() + 1).append(" of ")
					.append(pick.getOptions()).append(" (best first)</font>");
			}
			tip.append("<br><font color='#a0a0a0'>Click to open the wiki</font></html>");
			setToolTipText(tip.toString());
			Ui.onClick(this, () -> Ui.openWiki(pick.primary()));
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			if (slotBackground != null)
			{
				g.drawImage(slotBackground, 0, 0, SLOT_SIZE, SLOT_SIZE, null);
			}
			else
			{
				g.setColor(ColorScheme.DARK_GRAY_COLOR);
				g.fillRect(0, 0, SLOT_SIZE, SLOT_SIZE);
				g.setColor(ColorScheme.MEDIUM_GRAY_COLOR);
				g.drawRect(0, 0, SLOT_SIZE - 1, SLOT_SIZE - 1);
			}

			if (image != null)
			{
				int w = image.getWidth(null);
				int h = image.getHeight(null);
				g.drawImage(image, (SLOT_SIZE - w) / 2, (SLOT_SIZE - h) / 2, null);
			}
			else if (pick != null && !silhouette)
			{
				// an item the wiki has no id for
				g.setFont(FontManager.getRunescapeBoldFont());
				g.setColor(Color.LIGHT_GRAY);
				g.drawString("?", SLOT_SIZE / 2 - 3, SLOT_SIZE / 2 + 5);
			}
		}
	}
}
