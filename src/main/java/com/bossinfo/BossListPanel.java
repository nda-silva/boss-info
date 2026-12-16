package com.bossinfo;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.IconTextField;

/**
 * The boss grid with the search box and category filter above it.
 */
class BossListPanel extends JPanel
{
	private static final int GAP = 3;

	private final List<Boss> bosses;
	private final BossInfoConfig config;
	private final IconSource icons;
	private final Consumer<Boss> onSelect;

	private final IconTextField search = new IconTextField();
	private final JComboBox<BossCategory> category = new Dropdown<>(BossCategory.values());
	private final JPanel grid = new JPanel();
	private final JLabel empty = Ui.centered(Ui.label("No bosses match your search.",
		FontManager.getRunescapeSmallFont(), ColorScheme.LIGHT_GRAY_COLOR));
	private final List<BossTile> tiles = new ArrayList<>();

	private Function<Boss, KillCountInfo> killCounts = boss -> KillCountInfo.NONE;

	BossListPanel(List<Boss> bosses, BossInfoConfig config, IconSource icons, Consumer<Boss> onSelect,
		Runnable onFeedback, boolean devTools)
	{
		this.bosses = bosses;
		this.config = config;
		this.icons = icons;
		this.onSelect = onSelect;

		setLayout(new BorderLayout());
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		JPanel filters = new JPanel();
		filters.setLayout(new BoxLayout(filters, BoxLayout.Y_AXIS));
		filters.setBackground(ColorScheme.DARK_GRAY_COLOR);
		filters.setBorder(new EmptyBorder(PluginPanel.BORDER_OFFSET, PluginPanel.BORDER_OFFSET, 4,
			PluginPanel.BORDER_OFFSET));

		filters.add(Ui.fillWidth(betaNotice(onFeedback)));
		filters.add(Box.createVerticalStrut(6));

		search.setIcon(IconTextField.Icon.SEARCH);
		search.setPreferredSize(new Dimension(PluginPanel.PANEL_WIDTH - 2 * PluginPanel.BORDER_OFFSET, 30));
		search.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		search.setHoverBackgroundColor(ColorScheme.DARKER_GRAY_HOVER_COLOR);
		search.setToolTipText("Search bosses by name");
		search.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override
			public void insertUpdate(DocumentEvent e)
			{
				filter();
			}

			@Override
			public void removeUpdate(DocumentEvent e)
			{
				filter();
			}

			@Override
			public void changedUpdate(DocumentEvent e)
			{
				filter();
			}
		});
		search.addClearListener(this::filter);
		filters.add(Ui.fillWidth(search));
		filters.add(Box.createVerticalStrut(4));

		category.setFocusable(false);
		category.setToolTipText("Show one kind of boss");
		category.addActionListener(e -> filter());
		filters.add(Ui.fillWidth(category));
		if (devTools)
		{
			filters.add(Box.createVerticalStrut(4));
			filters.add(Ui.fillWidth(testKillButton(() -> tiles.forEach(BossTile::testArrow))));
		}
		add(filters, BorderLayout.NORTH);

		JPanel content = new JPanel(new BorderLayout());
		content.setBackground(ColorScheme.DARK_GRAY_COLOR);
		content.setBorder(new EmptyBorder(2, PluginPanel.BORDER_OFFSET, PluginPanel.BORDER_OFFSET,
			PluginPanel.BORDER_OFFSET));
		grid.setBackground(ColorScheme.DARK_GRAY_COLOR);
		content.add(grid, BorderLayout.NORTH);
		empty.setBorder(new EmptyBorder(12, 0, 0, 0));
		empty.setVisible(false);
		content.add(empty, BorderLayout.CENTER);

		JButton feedback = new JButton("Suggestions & feedback");
		feedback.setFocusable(false);
		feedback.setToolTipText("Suggest an idea, a missing boss or report wrong info");
		feedback.addActionListener(Ui.singleClick(onFeedback));
		JPanel footer = new JPanel(new BorderLayout());
		footer.setOpaque(false);
		footer.setBorder(new EmptyBorder(10, 0, 0, 0));
		footer.add(feedback, BorderLayout.CENTER);
		content.add(footer, BorderLayout.SOUTH);

		add(Ui.verticalScroll(content), BorderLayout.CENTER);

		rebuildTiles();
	}

	/**
	 * Developer mode only: plays the kill arrow without a kill, to check how it looks.
	 */
	static JButton testKillButton(Runnable play)
	{
		JButton button = new JButton("Test kill animation");
		button.setFocusable(false);
		button.setToolTipText("Developer mode only: plays the arrow shown when a kill count goes up");
		button.addActionListener(Ui.singleClick(play));
		return button;
	}

	/**
	 * A line at the top saying the plugin is a beta; clicking it opens the feedback form.
	 */
	private static JPanel betaNotice(Runnable onFeedback)
	{
		JLabel text = Ui.label("Any feedback is welcome!", FontManager.getRunescapeSmallFont(),
			ColorScheme.LIGHT_GRAY_COLOR);
		JPanel notice = new JPanel(new BorderLayout(6, 0));
		notice.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		notice.setBorder(new EmptyBorder(4, 5, 4, 5));
		notice.add(Ui.pill("BETA", ColorScheme.BRAND_ORANGE, ColorScheme.DARKER_GRAY_COLOR), BorderLayout.WEST);
		notice.add(text, BorderLayout.CENTER);
		notice.setToolTipText("Boss Info " + BossInfoPlugin.VERSION
			+ " is in beta, so some info may be missing or wrong. Click to send feedback.");
		Ui.onClick(notice, onFeedback);
		notice.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseEntered(MouseEvent e)
			{
				notice.setBackground(ColorScheme.DARKER_GRAY_HOVER_COLOR);
				text.setForeground(Color.WHITE);
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				notice.setBackground(ColorScheme.DARKER_GRAY_COLOR);
				text.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			}
		});
		return notice;
	}

	/**
	 * Recreates the tiles, for when the grid settings change.
	 */
	void rebuildTiles()
	{
		tiles.clear();
		boolean showNames = config.showNames();
		for (Boss boss : bosses)
		{
			tiles.add(new BossTile(boss, showNames, icons, onSelect));
		}
		grid.setLayout(new GridLayout(0, showNames ? 3 : 4, GAP, GAP));
		refreshKillCounts(killCounts, false);
		filter();
	}

	/**
	 * @param live whether the counts changed because of a kill, so a count that went up shows the yellow arrow
	 */
	void refreshKillCounts(Function<Boss, KillCountInfo> killCounts, boolean live)
	{
		this.killCounts = killCounts;
		boolean show = config.showKillCounts();
		for (BossTile tile : tiles)
		{
			tile.setKillCount(killCounts.apply(tile.boss).getKills(), show, live);
		}
	}

	private void filter()
	{
		String text = search.getText() == null ? "" : search.getText().trim();
		BossCategory selected = (BossCategory) category.getSelectedItem();

		grid.removeAll();
		int shown = 0;
		for (BossTile tile : tiles)
		{
			Boss boss = tile.boss;
			boolean inCategory = selected == null || selected == BossCategory.ALL || boss.bossCategory == selected;
			if (inCategory && boss.matches(text))
			{
				grid.add(tile);
				shown++;
			}
		}
		empty.setVisible(shown == 0);
		grid.revalidate();
		grid.repaint();
	}
}
