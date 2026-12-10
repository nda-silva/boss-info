package com.bossinfo;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Point;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.overlay.worldmap.WorldMapPoint;
import net.runelite.client.ui.overlay.worldmap.WorldMapPointManager;

/**
 * "Path to here": the route goes to a route plugin in Shortest Path's plugin messages, which Reimagined World Map,
 * Shortest Path and GPS all plan. Planning a walk needs their collision maps and transport tables, so with none of
 * them on, the spot is marked on the world map instead.
 */
@Slf4j
@Singleton
class BossRoutes implements Waypoints
{
	static final String NAMESPACE = "shortestpath";
	static final String PATH = "path";
	static final String CLEAR = "clear";
	static final String TARGET = "target";

	static final String WORLD_MAP = "Reimagined World Map";
	static final String SHORTEST_PATH = "Shortest Path";
	static final String GPS = "GPS";
	private static final List<String> ROUTE_PLUGINS = Arrays.asList(WORLD_MAP, SHORTEST_PATH, GPS);
	// Reimagined World Map's settings: its route planner, and whether it follows other plugins' directions
	private static final String WORLD_MAP_GROUP = "hdmapreforged";
	private static final String WORLD_MAP_PLANNER = "routePlanner";
	private static final String WORLD_MAP_FOLLOWS = "routeFollowPlugins";

	private static final int MARKER_SIZE = 24;

	private final Client client;
	private final ClientThread clientThread;
	private final EventBus eventBus;
	private final PluginManager pluginManager;
	private final ConfigManager configManager;
	private final WorldMapPointManager worldMapPointManager;
	private final IconSource icons;

	/**
	 * The path message sent last, until another plugin sends its own or clears it.
	 */
	private volatile PluginMessage sent;
	private volatile WorldMapPoint marker;

	@Inject
	BossRoutes(Client client, ClientThread clientThread, EventBus eventBus, PluginManager pluginManager,
		ConfigManager configManager, WorldMapPointManager worldMapPointManager, GameIconSource icons)
	{
		this.client = client;
		this.clientThread = clientThread;
		this.eventBus = eventBus;
		this.pluginManager = pluginManager;
		this.configManager = configManager;
		this.worldMapPointManager = worldMapPointManager;
		this.icons = icons;
	}

	/**
	 * Swing thread.
	 */
	@Override
	public String show(Boss boss)
	{
		List<WorldPoint> points = boss.route == null ? new ArrayList<>() : boss.route.worldPoints();
		if (points.isEmpty())
		{
			return "There is no place to go for this boss.";
		}

		String planner = routePlugin();
		if (planner == null)
		{
			sent = null;
			mark(boss, points.get(0));
			return boss.route.name + " is marked on your world map. Turn on Reimagined World Map or Shortest "
				+ "Path for a full route.";
		}
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return "Log in first: the route starts where you stand.";
		}

		removeMarker();
		PluginMessage message = pathMessage(points);
		sent = message;
		clientThread.invoke(() -> eventBus.post(message));
		log.debug("Route to {} sent to {}", boss.route.name, planner);
		return "Route to " + boss.route.name + " sent to " + planner + ".";
	}

	/**
	 * Also on shutdown. Clears only our own route: another plugin's directions sent since are left alone.
	 */
	@Override
	public void clear()
	{
		removeMarker();
		if (sent != null)
		{
			sent = null;
			PluginMessage message = new PluginMessage(NAMESPACE, CLEAR);
			clientThread.invoke(() -> eventBus.post(message));
		}
	}

	/**
	 * Another plugin's directions (Quest Helper, clues) replace ours in the route plugin.
	 */
	void onPluginMessage(PluginMessage message)
	{
		if (NAMESPACE.equals(message.getNamespace()) && message != sent
			&& (PATH.equals(message.getName()) || CLEAR.equals(message.getName())))
		{
			sent = null;
		}
	}

	/**
	 * The route plugin that will plan a path message, or null when none would.
	 */
	String routePlugin()
	{
		Set<String> on = new HashSet<>();
		for (Plugin plugin : pluginManager.getPlugins())
		{
			String name = plugin.getName();
			if (ROUTE_PLUGINS.contains(name) && pluginManager.isPluginActive(plugin))
			{
				on.add(name);
			}
		}
		return routePlugin(on, configManager.getConfiguration(WORLD_MAP_GROUP, WORLD_MAP_PLANNER),
			configManager.getConfiguration(WORLD_MAP_GROUP, WORLD_MAP_FOLLOWS));
	}

	/**
	 * Which of the plugins that are on plans the route. Reimagined World Map plans other plugins' directions with its
	 * own planner when it follows them (its default), or hands them to Shortest Path when that is its planner.
	 */
	static String routePlugin(Set<String> on, String worldMapPlanner, String worldMapFollows)
	{
		String shortestPath = on.contains(SHORTEST_PATH) ? SHORTEST_PATH : on.contains(GPS) ? GPS : null;
		if (on.contains(WORLD_MAP))
		{
			boolean ownPlanner = !"SHORTEST_PATH".equals(worldMapPlanner);
			boolean follows = !"false".equals(worldMapFollows);
			if (ownPlanner ? follows : shortestPath != null)
			{
				return WORLD_MAP;
			}
		}
		return shortestPath;
	}

	/**
	 * A Shortest Path "path" message: one target, or several of which the first reached is taken.
	 */
	static PluginMessage pathMessage(List<WorldPoint> points)
	{
		Map<String, Object> data = new HashMap<>();
		data.put(TARGET, points.size() == 1 ? points.get(0) : new ArrayList<>(points));
		return new PluginMessage(NAMESPACE, PATH, data);
	}

	private void mark(Boss boss, WorldPoint point)
	{
		BufferedImage pin = Ui.pin(ColorScheme.BRAND_ORANGE, 16);
		WorldMapPoint mapPoint = WorldMapPoint.builder()
			.worldPoint(point)
			.image(pin)
			// the pin's tip on the spot
			.imagePoint(new Point(pin.getWidth() / 2, pin.getHeight() - 1))
			.name(boss.name)
			.tooltip(boss.name + ": " + boss.route.name)
			.snapToEdge(true)
			.jumpOnClick(true)
			.build();
		removeMarker();
		marker = mapPoint;
		worldMapPointManager.add(mapPoint);
		// the boss's own icon, centred on the spot, once its sprite is loaded; bosses without one keep the pin
		icons.bossIcon(boss, image ->
		{
			mapPoint.setImage(Ui.fit(image, MARKER_SIZE, MARKER_SIZE));
			mapPoint.setImagePoint(null);
		});
	}

	private void removeMarker()
	{
		WorldMapPoint old = marker;
		marker = null;
		if (old != null)
		{
			worldMapPointManager.remove(old);
		}
	}
}
