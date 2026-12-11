package com.bossinfo;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.ImageUtil;

/**
 * Everything about one boss: kill count, general info, weaknesses, stats and recommended gear.
 */
class BossDetailPanel extends JPanel
{
	// a card is 207px wide inside: the panel, minus its scrollbar, borders and the card's padding
	private static final int TEXT_WIDTH = 200;
	private static final int LABEL_WIDTH = 78;
	private static final int VALUE_WIDTH = 120;
	private static final int TITLE_WIDTH = 148;
	private static final int BRING_ICON_WIDTH = 36;
	private static final int BRING_ICON_HEIGHT = 32;
	private static final int BRING_GAP = 6;
	private static final Font KILLS_FONT = FontManager.getRunescapeBoldFont().deriveFont(24f);
	private static final String[][] LEVELS = {
		{"hitpoints", "Hitpoints"}, {"attack", "Attack"}, {"strength", "Strength"},
		{"defence", "Defence"}, {"magic", "Magic"}, {"ranged", "Ranged"},
	};
	private static final Map<String, BufferedImage> SKILL_ICONS = new HashMap<>();

	private final BossRepository repository;
	private final IconSource icons;
	private final BossInfoConfig config;
	private final Consumer<GearTier> tierSaver;
	private final Waypoints waypoints;
	private final Consumer<Boss> onFeedback;
	private final boolean devTools;

	private final JPanel content = new JPanel();
	private final JScrollPane scroll;
	private final JPanel killCard = Ui.card();
	private final JPanel formCards = new JPanel();
	// kept across rebuilds of the kill card, so a second refresh doesn't cut its animation short
	private final KillArrow.View killArrow = new KillArrow.View(KILLS_FONT, 2);

	private Boss boss;
	private int shownKills = -1;
	private GearPanel gearPanel;
	private Function<Boss, KillCountInfo> killCounts = b -> KillCountInfo.NONE;

	BossDetailPanel(BossRepository repository, IconSource icons, BossInfoConfig config, Consumer<GearTier> tierSaver,
		Waypoints waypoints, Runnable onBack, Consumer<Boss> onFeedback, boolean devTools)
	{
		this.repository = repository;
		this.icons = icons;
		this.config = config;
		this.tierSaver = tierSaver;
		this.waypoints = waypoints;
		this.onFeedback = onFeedback;
		this.devTools = devTools;

		setLayout(new BorderLayout());
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		JButton back = new JButton("All bosses", new ImageIcon(Ui.backArrow(ColorScheme.LIGHT_GRAY_COLOR)));
		back.setFocusable(false);
		back.setHorizontalAlignment(SwingConstants.LEFT);
		back.setToolTipText("Back to the boss list");
		back.addActionListener(e -> onBack.run());
		JPanel top = new JPanel(new BorderLayout());
		top.setBackground(ColorScheme.DARK_GRAY_COLOR);
		top.setBorder(new EmptyBorder(PluginPanel.BORDER_OFFSET, PluginPanel.BORDER_OFFSET, 4,
			PluginPanel.BORDER_OFFSET));
		top.add(back, BorderLayout.CENTER);
		add(top, BorderLayout.NORTH);

		content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
		content.setBackground(ColorScheme.DARK_GRAY_COLOR);
		content.setBorder(new EmptyBorder(2, PluginPanel.BORDER_OFFSET, PluginPanel.BORDER_OFFSET,
			PluginPanel.BORDER_OFFSET));
		scroll = Ui.verticalScroll(content);
		add(scroll, BorderLayout.CENTER);

		formCards.setLayout(new BoxLayout(formCards, BoxLayout.Y_AXIS));
		formCards.setOpaque(false);
		formCards.setAlignmentX(Ui.LEFT);
	}

	Boss getBoss()
	{
		return boss;
	}

	void show(Boss boss, Function<Boss, KillCountInfo> killCounts)
	{
		this.boss = boss;
		this.killCounts = killCounts;
		content.removeAll();

		content.add(titleCard());
		addGap();
		content.add(killCard);
		killArrow.stop();
		refreshKillCount(killCounts, false);
		addGap();
		content.add(aboutCard());
		if (!boss.bring.isEmpty() || boss.bringNote != null)
		{
			addGap();
			content.add(bringCard());
		}

		formCards.removeAll();
		if (!boss.forms.isEmpty())
		{
			addGap();
			content.add(formCards);
			showForm(boss.forms.get(0));
		}

		addGap();
		content.add(gearCard());
		addGap();
		content.add(linksCard());

		content.revalidate();
		content.repaint();
		scroll.getVerticalScrollBar().setValue(0);
	}

	/**
	 * @param live whether a kill changed the count: when it went up, the yellow arrow rises beside it
	 */
	void refreshKillCount(Function<Boss, KillCountInfo> killCounts, boolean live)
	{
		this.killCounts = killCounts;
		if (boss == null)
		{
			return;
		}

		KillCountInfo info = killCounts.apply(boss);
		if (live && info.getKills() > Math.max(shownKills, 0))
		{
			killArrow.start();
		}
		shownKills = info.getKills();
		killCard.removeAll();
		killCard.add(Ui.heading("Kill count"));

		JLabel kills = Ui.label(info.getKills() >= 0 ? Ui.number(info.getKills()) : "0", KILLS_FONT, Ui.KC_COLOR);
		JPanel count = new JPanel(new BorderLayout(4, 0));
		count.setOpaque(false);
		count.add(kills, BorderLayout.WEST);
		count.add(killArrow, BorderLayout.CENTER);
		killCard.add(Ui.fillWidth(count));

		List<String> lines = new ArrayList<>();
		for (Map.Entry<String, Integer> extra : info.getExtras().entrySet())
		{
			lines.add(extra.getKey() + ": " + Ui.number(extra.getValue()));
		}
		if (info.getRank() > 0)
		{
			lines.add("Hiscores rank: " + Ui.number(info.getRank()));
		}
		if (info.getPersonalBest() > 0)
		{
			lines.add("Personal best: " + Ui.time(info.getPersonalBest()));
		}
		for (String line : lines)
		{
			killCard.add(Ui.label(line, FontManager.getRunescapeSmallFont(), ColorScheme.LIGHT_GRAY_COLOR));
		}
		if (info.getKills() <= 0)
		{
			killCard.add(Box.createVerticalStrut(2));
			killCard.add(Ui.wrapped("Kills are counted from your kill count messages and the hiscores.",
				FontManager.getRunescapeSmallFont(), Ui.LABEL_COLOR, TEXT_WIDTH));
		}
		if (devTools)
		{
			killCard.add(Box.createVerticalStrut(6));
			killCard.add(Ui.fillWidth(BossListPanel.testKillButton(killArrow::start)));
		}
		killCard.revalidate();
		killCard.repaint();
	}

	void setTier(GearTier tier)
	{
		if (gearPanel != null)
		{
			gearPanel.setTier(tier);
		}
	}

	private void addGap()
	{
		content.add(Box.createVerticalStrut(6));
	}

	private JPanel titleCard()
	{
		JPanel card = Ui.card();
		card.setLayout(new BorderLayout(8, 0));

		JLabel icon = new JLabel();
		icon.setPreferredSize(new Dimension(48, 48));
		icon.setHorizontalAlignment(SwingConstants.CENTER);
		icons.bossIcon(boss, image -> icon.setIcon(new ImageIcon(Ui.fit(image, 48, 48))));
		card.add(icon, BorderLayout.WEST);

		JPanel text = new JPanel();
		text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
		text.setOpaque(false);
		text.add(Ui.wrapped(boss.name, FontManager.getRunescapeBoldFont(), Color.WHITE, TITLE_WIDTH));
		String subtitle = boss.bossCategory.getLabel() + (boss.members ? "" : " - Free-to-play");
		text.add(Ui.wrapped(subtitle, FontManager.getRunescapeSmallFont(), ColorScheme.LIGHT_GRAY_COLOR, TITLE_WIDTH));
		Integer combat = boss.forms.isEmpty() ? null : boss.forms.get(0).combat;
		if (combat != null)
		{
			text.add(Ui.label("Combat level " + Ui.number(combat), FontManager.getRunescapeSmallFont(),
				ColorScheme.LIGHT_GRAY_COLOR));
		}
		card.add(text, BorderLayout.CENTER);
		return Ui.fillWidth(card);
	}

	private JPanel aboutCard()
	{
		JPanel card = Ui.card();
		card.add(Ui.heading("About"));
		if (boss.description != null)
		{
			JLabel description = Ui.wrapped(boss.description, FontManager.getRunescapeSmallFont(),
				ColorScheme.LIGHT_GRAY_COLOR, TEXT_WIDTH);
			description.setAlignmentX(Ui.LEFT);
			card.add(description);
			card.add(Box.createVerticalStrut(6));
		}
		addInfo(card, "Location", boss.location);
		addInfo(card, "Released", boss.release);
		if (boss.description == null && boss.location == null)
		{
			card.add(Ui.wrapped("No wiki info is bundled for this boss yet. Open the wiki below.",
				FontManager.getRunescapeSmallFont(), ColorScheme.LIGHT_GRAY_COLOR, TEXT_WIDTH));
		}
		addRoute(card);
		return card;
	}

	/**
	 * "Path to here" and its Clear button, with a line saying where it leads or what was done.
	 */
	private void addRoute(JPanel card)
	{
		Boss.Route route = boss.route;
		if (route == null || route.points.isEmpty())
		{
			return;
		}
		String idle = "To: " + route.name;
		JLabel status = Ui.wrapped(idle, FontManager.getRunescapeSmallFont(), ColorScheme.LIGHT_GRAY_COLOR, TEXT_WIDTH);
		status.setAlignmentX(Ui.LEFT);

		JButton path = new JButton("Path to here", new ImageIcon(Ui.pin(ColorScheme.BRAND_ORANGE, 10)));
		path.setFocusable(false);
		path.setToolTipText(Ui.html("Show the way to " + route.name + ": a route in Reimagined World Map or Shortest "
			+ "Path when one is on, otherwise a marker on your world map.", 220));
		path.addActionListener(e -> status.setText(Ui.html(waypoints.show(boss), TEXT_WIDTH)));

		JButton clear = new JButton("Clear");
		clear.setFocusable(false);
		clear.setToolTipText("Remove the route or marker made here");
		clear.addActionListener(e ->
		{
			waypoints.clear();
			status.setText(Ui.html(idle, TEXT_WIDTH));
		});

		JPanel buttons = new JPanel(new BorderLayout(4, 0));
		buttons.setOpaque(false);
		buttons.add(path, BorderLayout.CENTER);
		buttons.add(clear, BorderLayout.EAST);

		card.add(Box.createVerticalStrut(6));
		card.add(Ui.fillWidth(buttons));
		card.add(Box.createVerticalStrut(3));
		card.add(status);
	}

	/**
	 * What to carry: keys, tools and cures, each with its icon and what it is for.
	 */
	private JPanel bringCard()
	{
		JPanel card = Ui.card();
		card.add(Ui.heading("Bring"));
		if (boss.bring.isEmpty())
		{
			card.add(Ui.wrapped(boss.bringNote, FontManager.getRunescapeSmallFont(), ColorScheme.LIGHT_GRAY_COLOR,
				TEXT_WIDTH));
			return card;
		}
		for (int i = 0; i < boss.bring.size(); i++)
		{
			if (i > 0)
			{
				card.add(Box.createVerticalStrut(4));
			}
			card.add(bringRow(boss.bring.get(i)));
		}
		return card;
	}

	private JPanel bringRow(Boss.BringItem item)
	{
		JLabel icon = new JLabel();
		icon.setPreferredSize(new Dimension(BRING_ICON_WIDTH, BRING_ICON_HEIGHT));
		icon.setHorizontalAlignment(SwingConstants.CENTER);
		icon.setVerticalAlignment(SwingConstants.TOP);
		if (item.item > 0)
		{
			icons.itemIcon(item.item, image -> icon.setIcon(new ImageIcon(Ui.fit(image, BRING_ICON_WIDTH,
				BRING_ICON_HEIGHT))));
		}

		int width = TEXT_WIDTH - BRING_ICON_WIDTH - BRING_GAP;
		JPanel text = new JPanel();
		text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
		text.setOpaque(false);
		text.add(Ui.wrapped(item.name, FontManager.getRunescapeSmallFont(), Ui.VALUE_COLOR, width));
		if (item.note != null)
		{
			text.add(Ui.wrapped(item.note, FontManager.getRunescapeSmallFont(), ColorScheme.LIGHT_GRAY_COLOR, width));
		}

		JPanel row = new JPanel(new BorderLayout(BRING_GAP, 0));
		row.setOpaque(false);
		row.add(icon, BorderLayout.WEST);
		row.add(text, BorderLayout.CENTER);
		return Ui.fillWidth(row);
	}

	/**
	 * Combat info, weakness and levels of one form; rebuilt when another form is picked.
	 */
	private void showForm(BossForm form)
	{
		formCards.removeAll();

		JPanel combat = Ui.card();
		combat.add(Ui.heading("Combat"));
		if (boss.forms.size() > 1)
		{
			JComboBox<String> forms = new JComboBox<>();
			for (BossForm f : boss.forms)
			{
				forms.addItem(f.name);
			}
			forms.setSelectedItem(form.name);
			forms.setFocusable(false);
			forms.setToolTipText("Stats differ between the forms or phases of this boss");
			forms.addActionListener(e ->
			{
				int index = forms.getSelectedIndex();
				if (index >= 0)
				{
					showForm(boss.forms.get(index));
				}
			});
			JLabel label = Ui.label("Form", FontManager.getRunescapeSmallFont(), Ui.LABEL_COLOR);
			label.setPreferredSize(new Dimension(34, label.getPreferredSize().height));
			combat.add(Ui.row(label, forms));
			combat.add(Box.createVerticalStrut(6));
		}
		addInfo(combat, "Combat level", form.combat == null ? null : Ui.number(form.combat));
		addInfo(combat, "Hitpoints", form.hitpoints == null ? null : Ui.number(form.hitpoints));
		addInfo(combat, "Max hit", form.maxHit);
		addInfo(combat, "Attack styles", form.attackStyles);
		if (form.attackSpeed != null && form.attackSpeed > 0)
		{
			addInfo(combat, "Attack speed", form.attackSpeed + " ticks (" + String.format("%.1f", form.attackSpeed * 0.6)
				+ "s)");
		}
		addInfo(combat, "Aggressive", form.aggressive);
		addInfo(combat, "Size", form.size == null ? null : form.size + "x" + form.size);
		addInfo(combat, "Attributes", form.attributes);
		if (form.slayerLevel != null && form.slayerLevel > 1)
		{
			addInfo(combat, "Slayer level", Integer.toString(form.slayerLevel));
		}
		addInfo(combat, "Slayer task", form.slayerCategories);
		formCards.add(combat);

		JPanel weakness = Ui.card();
		weakness.add(Ui.heading("Weakness"));
		if (form.elementalWeakness != null)
		{
			String text = form.elementalWeakness
				+ (form.elementalWeaknessPercent != null ? " (" + form.elementalWeaknessPercent + "%)" : "");
			JLabel value = Ui.wrapped(text, FontManager.getRunescapeSmallFont(),
				Ui.elementColor(form.elementalWeakness), VALUE_WIDTH);
			weakness.add(Ui.row(infoLabel("Elemental"), value));
		}
		else
		{
			addInfo(weakness, "Elemental", "None");
		}
		String lowest = form.defence == null ? null : form.defence.lowest();
		if (lowest != null)
		{
			boolean uniform = form.defence.uniform();
			String text = uniform
				? "Same against every style (" + signed(form.defence.lowestValue()) + ")"
				: lowest + " (" + signed(form.defence.lowestValue()) + ")";
			JLabel value = Ui.wrapped(text, FontManager.getRunescapeSmallFont(),
				uniform ? Ui.VALUE_COLOR : Ui.GOOD_COLOR, VALUE_WIDTH);
			weakness.add(Ui.row(infoLabel("Lowest defence"), value));
			weakness.add(Box.createVerticalStrut(6));
			weakness.add(defenceTable(form.defence, uniform));
		}
		if (!form.immunities.isEmpty())
		{
			weakness.add(Box.createVerticalStrut(6));
			addInfo(weakness, "Immune to", String.join(", ", form.immunities));
		}
		formCards.add(Box.createVerticalStrut(6));
		formCards.add(weakness);

		if (form.stats != null || form.hitpoints != null)
		{
			JPanel levels = Ui.card();
			levels.add(Ui.heading("Combat levels"));
			levels.add(levelsTable(form));
			formCards.add(Box.createVerticalStrut(6));
			formCards.add(levels);
		}

		formCards.revalidate();
		formCards.repaint();
	}

	private JPanel gearCard()
	{
		JPanel card = Ui.card();
		card.add(Ui.heading("Recommended gear"));
		gearPanel = null;
		if (!boss.setups.isEmpty())
		{
			gearPanel = new GearPanel(boss, repository, icons, config.gearTier(), tierSaver);
			card.add(gearPanel);
		}
		else
		{
			String note = boss.note != null ? boss.note : "The wiki has no gear setups for this boss.";
			card.add(Ui.wrapped(note, FontManager.getRunescapeSmallFont(), ColorScheme.LIGHT_GRAY_COLOR, TEXT_WIDTH));
		}
		return card;
	}

	private JPanel linksCard()
	{
		JPanel links = new JPanel(new GridLayout(1, 0, 4, 0));
		links.setOpaque(false);
		links.add(linkButton("Wiki page", boss.wiki));
		if (boss.strategyPage != null)
		{
			links.add(linkButton("Strategies", boss.strategyPage));
		}

		JButton feedback = new JButton("Send feedback");
		feedback.setFocusable(false);
		feedback.setToolTipText("Suggest an idea or report wrong info about " + boss.name);
		feedback.addActionListener(e -> onFeedback.accept(boss));

		JPanel card = new JPanel();
		card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
		card.setOpaque(false);
		card.add(Ui.fillWidth(links));
		card.add(Box.createVerticalStrut(4));
		card.add(Ui.fillWidth(feedback));
		return Ui.fillWidth(card);
	}

	private JButton linkButton(String text, String page)
	{
		JButton button = new JButton(text);
		button.setFocusable(false);
		button.setToolTipText("Open " + page + " on the OSRS Wiki");
		button.addActionListener(e -> Ui.openWiki(page));
		return button;
	}

	private JLabel infoLabel(String text)
	{
		JLabel label = Ui.label(text, FontManager.getRunescapeSmallFont(), Ui.LABEL_COLOR);
		label.setPreferredSize(new Dimension(LABEL_WIDTH, label.getPreferredSize().height));
		label.setVerticalAlignment(SwingConstants.TOP);
		return label;
	}

	private void addInfo(JPanel card, String label, String value)
	{
		if (value == null || value.isEmpty())
		{
			return;
		}
		JPanel row = Ui.row(infoLabel(label),
			Ui.wrapped(value, FontManager.getRunescapeSmallFont(), Ui.VALUE_COLOR, VALUE_WIDTH));
		row.setBorder(new EmptyBorder(1, 0, 1, 0));
		card.add(Ui.fillWidth(row));
	}

	private static String signed(Integer value)
	{
		return value == null ? "?" : (value >= 0 ? "+" + value : Integer.toString(value));
	}

	/**
	 * Defence bonuses against each attack type; the lowest ones in green.
	 */
	private JComponent defenceTable(BossForm.Defence defence, boolean uniform)
	{
		Integer lowest = defence.lowestValue();
		// columns as wide as their text, sharing what is left: seven equal columns would cut "Heavy"
		JPanel table = new JPanel(new GridBagLayout());
		table.setOpaque(false);
		GridBagConstraints c = new GridBagConstraints();
		c.weightx = 1;
		c.anchor = GridBagConstraints.CENTER;
		c.gridx = 0;
		for (Map.Entry<String, Integer> entry : defence.byType().entrySet())
		{
			String type = entry.getKey().equals("Standard") ? "Std" : entry.getKey();
			Integer value = entry.getValue();
			Color color = !uniform && value != null && value.equals(lowest) ? Ui.GOOD_COLOR : Ui.VALUE_COLOR;
			c.gridy = 0;
			c.insets = new Insets(0, 0, 2, 0);
			table.add(Ui.label(type, FontManager.getRunescapeSmallFont(), Ui.LABEL_COLOR), c);
			c.gridy = 1;
			c.insets = new Insets(0, 0, 0, 0);
			table.add(Ui.label(signed(value), FontManager.getRunescapeSmallFont(), color), c);
			c.gridx++;
		}
		table.setToolTipText("<html>Defence bonuses against each attack type.<br>"
			+ "Light, Std (standard) and Heavy are the three kinds of ranged attack.</html>");
		return Ui.fillWidth(table);
	}

	private JComponent levelsTable(BossForm form)
	{
		Integer[] values = {
			form.hitpoints,
			form.stats == null ? null : form.stats.attack,
			form.stats == null ? null : form.stats.strength,
			form.stats == null ? null : form.stats.defence,
			form.stats == null ? null : form.stats.magic,
			form.stats == null ? null : form.stats.ranged,
		};
		JPanel table = new JPanel(new GridLayout(2, LEVELS.length, 1, 2));
		table.setOpaque(false);
		for (String[] level : LEVELS)
		{
			JLabel icon = new JLabel();
			icon.setHorizontalAlignment(SwingConstants.CENTER);
			icon.setToolTipText(level[1]);
			BufferedImage image = skillIcon(level[0]);
			if (image != null)
			{
				icon.setIcon(new ImageIcon(image));
			}
			else
			{
				icon.setText(level[1].substring(0, 3));
			}
			table.add(icon);
		}
		for (int i = 0; i < values.length; i++)
		{
			JLabel value = Ui.centered(Ui.label(values[i] == null ? "-" : Ui.number(values[i]),
				FontManager.getRunescapeSmallFont(), Ui.VALUE_COLOR));
			value.setToolTipText(LEVELS[i][1]);
			table.add(value);
		}
		return Ui.fillWidth(table);
	}

	private static BufferedImage skillIcon(String skill)
	{
		return SKILL_ICONS.computeIfAbsent(skill, s ->
		{
			try
			{
				// RuneLite's own skill icons, from the client jar
				return ImageUtil.loadImageResource(BossDetailPanel.class, "/skill_icons_small/" + s + ".png");
			}
			catch (RuntimeException ex)
			{
				return null;
			}
		});
	}
}
