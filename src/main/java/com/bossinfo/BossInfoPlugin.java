package com.bossinfo;

import com.google.inject.Provides;
import java.awt.image.BufferedImage;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.inject.Inject;
import javax.inject.Named;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Player;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.hiscore.HiscoreClient;
import net.runelite.client.hiscore.HiscoreEndpoint;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.Text;

@Slf4j
@PluginDescriptor(
	name = "Boss Info",
	description = "Every boss in a side panel: your kill count, stats, weaknesses and the wiki's gear setups",
	tags = {"boss", "bosses", "pvm", "kill count", "kc", "weakness", "gear", "setup", "wiki"}
)
public class BossInfoPlugin extends Plugin
{
	/**
	 * Boss Info's version: keep it the same as in runelite-plugin.properties, which the Plugin Hub shows.
	 * Sent with feedback, so a report says which version it came from.
	 */
	static final String VERSION = "0.3.0";

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private BossInfoConfig config;

	@Inject
	private BossRepository repository;

	@Inject
	private KillCounts killCounts;

	@Inject
	private GameIconSource iconSource;

	@Inject
	private ConfigGearPrefs gearPrefs;

	@Inject
	private HiscoreClient hiscoreClient;

	@Inject
	private BossRoutes routes;

	// set when the client runs with --developer-mode, as from ./gradlew run
	@Inject
	@Named("developerMode")
	private boolean developerMode;

	private BossInfoPanel panel;
	private NavigationButton navButton;
	// set on the Swing thread, read on the client thread
	private volatile boolean panelOpen;
	private final AtomicBoolean refreshQueued = new AtomicBoolean();
	// whether a queued refresh includes a kill, so counts that went up get the yellow arrow
	private final AtomicBoolean liveRefresh = new AtomicBoolean();

	@Provides
	BossInfoConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(BossInfoConfig.class);
	}

	@Override
	protected void startUp()
	{
		repository.load();
		panel = new BossInfoPanel(repository, config, iconSource, killCounts::info, gearPrefs, routes,
			this::onPanelOpened, () -> panelOpen = false, developerMode);

		BufferedImage icon = ImageUtil.loadImageResource(getClass(), "panel_icon.png");
		navButton = NavigationButton.builder()
			.tooltip("Boss Info")
			.icon(icon)
			.priority(7)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navButton);
	}

	@Override
	protected void shutDown()
	{
		clientToolbar.removeNavigation(navButton);
		navButton = null;
		panel = null;
		panelOpen = false;
		killCounts.clearHiscores();
		// the world map marker, and the route in a route plugin when it is still ours
		routes.clear();
	}

	@Subscribe
	public void onPluginMessage(PluginMessage event)
	{
		routes.onPluginMessage(event);
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		ChatMessageType type = event.getType();
		if (type != ChatMessageType.GAMEMESSAGE && type != ChatMessageType.SPAM
			&& type != ChatMessageType.FRIENDSCHATNOTIFICATION && type != ChatMessageType.TRADE)
		{
			return;
		}

		if (killCounts.recordKillCountMessage(event.getMessage()))
		{
			queueRefresh(true);
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		String group = event.getGroup();
		if (KillCounts.RUNELITE_KC_GROUP.equals(group) || KillCounts.RUNELITE_PB_GROUP.equals(group))
		{
			// Chat Commands saving a kill count from the same message
			queueRefresh(KillCounts.RUNELITE_KC_GROUP.equals(group));
			return;
		}
		if (!BossInfoConfig.GROUP.equals(group) || panel == null)
		{
			return;
		}

		String key = event.getKey();
		if (key.startsWith(KillCounts.KC_KEY_PREFIX))
		{
			queueRefresh(true);
		}
		else if (key.equals("showNames") || key.equals("showKillCounts"))
		{
			SwingUtilities.invokeLater(() ->
			{
				if (panel != null)
				{
					panel.rebuildGrid();
				}
			});
		}
		else if (key.equals(BossInfoConfig.GEAR_TIER_KEY))
		{
			GearTier tier = config.gearTier();
			SwingUtilities.invokeLater(() ->
			{
				if (panel != null)
				{
					panel.setTier(tier);
				}
			});
		}
		else if (key.equals("hiscoreLookup"))
		{
			killCounts.clearHiscores();
			queueRefresh(false);
			if (panelOpen)
			{
				lookUpHiscores();
			}
		}
	}

	/**
	 * Another RuneLite profile has other settings, Custom gear included.
	 */
	@Subscribe
	public void onProfileChanged(ProfileChanged event)
	{
		reloadBoss();
	}

	/**
	 * The plugin's Reset button: the settings go back to their defaults, and Custom gear goes too. Kill counts stay.
	 */
	@Override
	public void resetConfiguration()
	{
		gearPrefs.removeAllCustom();
		reloadBoss();
	}

	private void reloadBoss()
	{
		SwingUtilities.invokeLater(() ->
		{
			if (panel != null)
			{
				panel.reloadBoss();
			}
		});
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		killCounts.clearHiscores();
		queueRefresh(false);
		if (panelOpen)
		{
			lookUpHiscores();
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGGED_IN && panelOpen)
		{
			lookUpHiscores();
		}
	}

	private void onPanelOpened()
	{
		panelOpen = true;
		queueRefresh(false);
		lookUpHiscores();
	}

	/**
	 * Looks up the logged in player's hiscores, at most every 15 minutes.
	 */
	private void lookUpHiscores()
	{
		if (!config.hiscoreLookup())
		{
			return;
		}

		clientThread.invoke(() ->
		{
			if (client.getGameState() != GameState.LOGGED_IN)
			{
				return true;
			}
			Player player = client.getLocalPlayer();
			if (player == null || player.getName() == null)
			{
				// just logged in, try again next tick
				return false;
			}

			String name = Text.sanitize(player.getName());
			HiscoreEndpoint endpoint = HiscoreEndpoint.fromWorldTypes(client.getWorldType());
			if (!killCounts.needsHiscoreLookup(name, endpoint))
			{
				return true;
			}

			killCounts.hiscoreLookupStarted(name, endpoint);
			hiscoreClient.lookupAsync(name, endpoint).whenComplete((result, error) ->
			{
				if (error != null || result == null)
				{
					log.debug("Hiscore lookup for {} failed", name, error);
					killCounts.hiscoreLookupFailed();
					return;
				}
				killCounts.setHiscores(name, endpoint, result);
				queueRefresh(false);
			});
			return true;
		});
	}

	/**
	 * Refreshes the panel's kill counts once, however many changes arrive at the same time.
	 *
	 * @param live whether the change is a kill just made, rather than hiscores or another account's counts
	 */
	private void queueRefresh(boolean live)
	{
		if (panel == null)
		{
			return;
		}
		if (live)
		{
			liveRefresh.set(true);
		}
		if (!refreshQueued.compareAndSet(false, true))
		{
			return;
		}
		SwingUtilities.invokeLater(() ->
		{
			refreshQueued.set(false);
			boolean animate = liveRefresh.getAndSet(false) && config.killArrow();
			if (panel != null)
			{
				panel.refreshKillCounts(animate);
			}
		});
	}
}
