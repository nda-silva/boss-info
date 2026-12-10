package com.bossinfo;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.hiscore.HiscoreEndpoint;
import net.runelite.client.hiscore.HiscoreResult;
import net.runelite.client.hiscore.HiscoreSkill;
import net.runelite.client.hiscore.Skill;
import net.runelite.client.util.Text;

/**
 * Kill counts of the logged in account, from three places, taking the highest:
 * <ul>
 * <li>the kill counts RuneLite's Chat Commands plugin saves from game messages (config group "killcount"),</li>
 * <li>the kill counts this plugin saves from the same messages, for when Chat Commands is off,</li>
 * <li>the official hiscores, which only list a boss past a minimum kill count.</li>
 * </ul>
 */
@Singleton
class KillCounts
{
	static final String RUNELITE_KC_GROUP = "killcount";
	static final String RUNELITE_PB_GROUP = "personalbest";
	static final String KC_KEY_PREFIX = "kc_";

	private static final long HISCORE_REFRESH_MILLIS = TimeUnit.MINUTES.toMillis(15);

	/**
	 * The pattern RuneLite's Chat Commands plugin reads kill counts with, e.g.
	 * "Your Vorkath kill count is: 12." or "Your completed Theatre of Blood count is: 5.".
	 */
	static final Pattern KILL_COUNT_PATTERN = Pattern.compile("Your (?<pre>completion count for |subdued |completed )?"
		+ "(?:<col=[0-9a-f]{6}>)?(?<boss>.+?)(?:</col>)? "
		+ "(?<post>(?:(?:kill|harvest|lap|completion|success|Total Ticket) )?(?:count )?)is: ?"
		+ "(?:<col=[0-9a-f]{6}>|@.+?@)(?<kc>[0-9,]+)</col>");

	private final ConfigManager configManager;
	private final Map<HiscoreSkill, Skill> hiscores = new ConcurrentHashMap<>();
	private volatile String hiscoreOwner;
	private volatile long hiscoreLookupTime;

	@Inject
	KillCounts(ConfigManager configManager)
	{
		this.configManager = configManager;
	}

	KillCountInfo info(Boss boss)
	{
		List<String> keys = boss.killCountKeys();
		int kills = stored(keys);
		int rank = -1;
		if (boss.skill != null)
		{
			Skill hiscore = hiscores.get(boss.skill);
			if (hiscore != null)
			{
				kills = Math.max(kills, hiscore.getLevel());
				rank = hiscore.getRank();
			}
		}

		Map<String, Integer> extras = new LinkedHashMap<>();
		for (Map.Entry<String, List<String>> extra : boss.kcExtra.entrySet())
		{
			int count = stored(extra.getValue());
			if (count > 0)
			{
				extras.put(extra.getKey(), count);
			}
		}

		return new KillCountInfo(kills, rank, personalBest(keys), extras);
	}

	private int stored(List<String> keys)
	{
		int best = -1;
		for (String key : keys)
		{
			best = Math.max(best, readInt(RUNELITE_KC_GROUP, key));
			best = Math.max(best, readInt(BossInfoConfig.GROUP, KC_KEY_PREFIX + key));
		}
		return best;
	}

	private double personalBest(List<String> keys)
	{
		double best = 0;
		for (String key : keys)
		{
			for (String candidate : new String[]{key, key + " solo"})
			{
				Double seconds = configManager.getRSProfileConfiguration(RUNELITE_PB_GROUP, candidate, double.class);
				if (seconds != null && seconds > 0 && (best == 0 || seconds < best))
				{
					best = seconds;
				}
			}
			if (best > 0)
			{
				break;
			}
		}
		return best;
	}

	private int readInt(String group, String key)
	{
		Integer value = configManager.getRSProfileConfiguration(group, key, int.class);
		return value == null ? -1 : value;
	}

	/**
	 * Saves the kill count of a game message such as "Your Vorkath kill count is: 12.".
	 *
	 * @return whether the message was a kill count message
	 */
	boolean recordKillCountMessage(String message)
	{
		Matcher matcher = KILL_COUNT_PATTERN.matcher(message);
		if (!matcher.find())
		{
			return false;
		}
		String pre = matcher.group("pre");
		String post = matcher.group("post");
		if ((pre == null || pre.isEmpty()) && (post == null || post.isEmpty()))
		{
			return false;
		}

		int kills;
		try
		{
			kills = Integer.parseInt(matcher.group("kc").replace(",", ""));
		}
		catch (NumberFormatException ex)
		{
			return false;
		}
		String boss = Text.removeTags(matcher.group("boss"));
		configManager.setRSProfileConfiguration(BossInfoConfig.GROUP, KC_KEY_PREFIX + key(boss), kills);
		return true;
	}

	/**
	 * The key a boss name from a kill count message is saved under, the same way Chat Commands saves it.
	 */
	static String key(String messageBossName)
	{
		String name = messageBossName.trim();
		if (name.equalsIgnoreCase("Barrows chest"))
		{
			name = "Barrows Chests";
		}
		// the config service doesn't support keys with colons in them
		return name.replace(":", "").toLowerCase(Locale.ROOT);
	}

	/**
	 * Whether the hiscores of this player should be (re)loaded.
	 */
	boolean needsHiscoreLookup(String player, HiscoreEndpoint endpoint)
	{
		return !Objects.equals(hiscoreOwner, owner(player, endpoint))
			|| System.currentTimeMillis() - hiscoreLookupTime > HISCORE_REFRESH_MILLIS;
	}

	void hiscoreLookupStarted(String player, HiscoreEndpoint endpoint)
	{
		String owner = owner(player, endpoint);
		if (!owner.equals(hiscoreOwner))
		{
			hiscores.clear();
		}
		hiscoreOwner = owner;
		hiscoreLookupTime = System.currentTimeMillis();
	}

	void setHiscores(String player, HiscoreEndpoint endpoint, HiscoreResult result)
	{
		if (!owner(player, endpoint).equals(hiscoreOwner))
		{
			// the account changed while the lookup was running
			return;
		}
		hiscores.clear();
		for (Map.Entry<HiscoreSkill, Skill> entry : result.getSkills().entrySet())
		{
			if (entry.getValue() != null && entry.getValue().getLevel() > 0)
			{
				hiscores.put(entry.getKey(), entry.getValue());
			}
		}
	}

	void hiscoreLookupFailed()
	{
		// try again next time the panel opens
		hiscoreLookupTime = 0;
	}

	void clearHiscores()
	{
		hiscores.clear();
		hiscoreOwner = null;
		hiscoreLookupTime = 0;
	}

	private static String owner(String player, HiscoreEndpoint endpoint)
	{
		return player.toLowerCase(Locale.ROOT) + "|" + endpoint.name();
	}
}
