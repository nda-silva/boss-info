package com.bossinfo;

import java.util.Collections;
import java.util.Map;
import lombok.Value;

/**
 * What the player has done against a boss.
 */
@Value
class KillCountInfo
{
	static final KillCountInfo NONE = new KillCountInfo(-1, -1, 0, Collections.emptyMap());

	/**
	 * Kill count, -1 when unknown.
	 */
	int kills;
	/**
	 * Hiscore rank, -1 when not ranked or not looked up.
	 */
	int rank;
	/**
	 * Personal best in seconds, 0 when none is known.
	 */
	double personalBest;
	/**
	 * Extra kill counts such as awakened kills, by label. Only counts above zero.
	 */
	Map<String, Integer> extras;
}
