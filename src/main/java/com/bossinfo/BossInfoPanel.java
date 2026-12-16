package com.bossinfo;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.util.function.Function;
import javax.swing.JPanel;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.PluginPanel;

/**
 * The side panel: the boss grid, the details of a boss after clicking it, and the feedback form.
 */
class BossInfoPanel extends PluginPanel
{
	private static final String LIST = "list";
	private static final String DETAIL = "detail";
	private static final String FEEDBACK = "feedback";

	private final CardLayout cards = new CardLayout();
	private final JPanel cardPanel = new JPanel(cards);
	private final BossListPanel listPanel;
	private final BossDetailPanel detailPanel;
	private final FeedbackPanel feedbackPanel;
	private final Runnable onOpen;
	private final Runnable onClose;

	private Function<Boss, KillCountInfo> killCounts;
	private boolean showingDetail;

	/**
	 * @param devTools whether to show the developer mode tools, such as the button that plays the kill arrow
	 */
	BossInfoPanel(BossRepository repository, BossInfoConfig config, IconSource icons,
		Function<Boss, KillCountInfo> killCounts, GearPrefs gearPrefs, Waypoints waypoints,
		Runnable onOpen, Runnable onClose, boolean devTools)
	{
		super(false);
		this.killCounts = killCounts;
		this.onOpen = onOpen;
		this.onClose = onClose;

		setLayout(new BorderLayout());
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		listPanel = new BossListPanel(repository.getBosses(), config, icons, this::showBoss,
			() -> showFeedback(null), devTools);
		detailPanel = new BossDetailPanel(repository, icons, gearPrefs, waypoints, this::showList,
			this::showFeedback, devTools);
		feedbackPanel = new FeedbackPanel(this::closeFeedback);

		cardPanel.setBackground(ColorScheme.DARK_GRAY_COLOR);
		cardPanel.add(listPanel, LIST);
		cardPanel.add(detailPanel, DETAIL);
		cardPanel.add(feedbackPanel, FEEDBACK);
		add(cardPanel, BorderLayout.CENTER);

		listPanel.refreshKillCounts(killCounts, false);
	}

	@Override
	public void onActivate()
	{
		onOpen.run();
	}

	@Override
	public void onDeactivate()
	{
		onClose.run();
	}

	void showBoss(Boss boss)
	{
		detailPanel.show(boss, killCounts);
		cards.show(cardPanel, DETAIL);
		showingDetail = true;
	}

	void showList()
	{
		cards.show(cardPanel, LIST);
		showingDetail = false;
	}

	/**
	 * The feedback form, about a boss or (null) the plugin; its Back button returns to where it was opened.
	 */
	void showFeedback(Boss boss)
	{
		feedbackPanel.open(boss);
		cards.show(cardPanel, FEEDBACK);
	}

	private void closeFeedback()
	{
		cards.show(cardPanel, showingDetail ? DETAIL : LIST);
	}

	/**
	 * Re-reads the kill counts, after a kill or a hiscore lookup.
	 *
	 * @param live whether a kill changed them: counts that went up show the yellow arrow
	 */
	void refreshKillCounts(boolean live)
	{
		listPanel.refreshKillCounts(killCounts, live);
		if (showingDetail)
		{
			detailPanel.refreshKillCount(killCounts, live);
		}
	}

	/**
	 * Applies changed grid settings (names, kill counts).
	 */
	void rebuildGrid()
	{
		listPanel.rebuildTiles();
	}

	void setTier(GearTier tier)
	{
		detailPanel.setTier(tier);
	}

	/**
	 * Shows the open boss again from the saved settings, as after a switch of RuneLite profile.
	 */
	void reloadBoss()
	{
		if (showingDetail && detailPanel.getBoss() != null)
		{
			detailPanel.show(detailPanel.getBoss(), killCounts);
		}
	}
}
