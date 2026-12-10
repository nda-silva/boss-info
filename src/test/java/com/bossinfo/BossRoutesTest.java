package com.bossinfo;

import static com.bossinfo.BossRoutes.GPS;
import static com.bossinfo.BossRoutes.SHORTEST_PATH;
import static com.bossinfo.BossRoutes.WORLD_MAP;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.events.PluginMessage;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class BossRoutesTest
{
	private static Set<String> on(String... names)
	{
		return new HashSet<>(Arrays.asList(names));
	}

	@Test
	public void routePlugin()
	{
		assertNull(BossRoutes.routePlugin(on(), null, null));
		// Reimagined World Map's defaults: its own planner, following other plugins' directions
		assertEquals(WORLD_MAP, BossRoutes.routePlugin(on(WORLD_MAP), null, null));
		assertEquals(WORLD_MAP, BossRoutes.routePlugin(on(WORLD_MAP), "OWN", "true"));
		// not following them: only Shortest Path would plan the route
		assertNull(BossRoutes.routePlugin(on(WORLD_MAP), "OWN", "false"));
		assertEquals(SHORTEST_PATH, BossRoutes.routePlugin(on(WORLD_MAP, SHORTEST_PATH), "OWN", "false"));
		// Shortest Path as its planner: it hands the route over, when Shortest Path is on
		assertNull(BossRoutes.routePlugin(on(WORLD_MAP), "SHORTEST_PATH", null));
		assertEquals(WORLD_MAP, BossRoutes.routePlugin(on(WORLD_MAP, SHORTEST_PATH), "SHORTEST_PATH", null));
		assertEquals(SHORTEST_PATH, BossRoutes.routePlugin(on(SHORTEST_PATH), null, null));
		assertEquals(GPS, BossRoutes.routePlugin(on(GPS), null, null));
	}

	@Test
	public void pathMessage()
	{
		WorldPoint ice = new WorldPoint(2271, 4052, 0);
		PluginMessage single = BossRoutes.pathMessage(Collections.singletonList(ice));
		assertEquals("shortestpath", single.getNamespace());
		assertEquals("path", single.getName());
		assertEquals(ice, single.getData().get("target"));

		List<WorldPoint> several = Arrays.asList(ice, new WorldPoint(3108, 4785, 0));
		Object target = BossRoutes.pathMessage(several).getData().get("target");
		assertTrue(target instanceof Collection);
		assertEquals(several, new ArrayList<>((Collection<?>) target));
	}
}
