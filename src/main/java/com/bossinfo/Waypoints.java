package com.bossinfo;

/**
 * "Path to here" on the boss screen: {@link BossRoutes} in the client.
 */
interface Waypoints
{
	/**
	 * Shows the way to the boss's {@link Boss#route}; returns the line to show under the button.
	 */
	String show(Boss boss);

	/**
	 * Takes back the route or marker shown last.
	 */
	void clear();
}
