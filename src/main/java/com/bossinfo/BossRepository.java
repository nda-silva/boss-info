package com.bossinfo;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.hiscore.HiscoreSkill;
import net.runelite.client.hiscore.HiscoreSkillType;

/**
 * Bosses from the bundled bosses.json, merged with RuneLite's list of hiscore bosses so that a boss added to the
 * hiscores after this data was built still shows up (with its icon and kill count, without wiki info).
 */
@Slf4j
@Singleton
class BossRepository
{
	static final String RESOURCE = "bosses.json";

	private final Gson gson;

	@Getter
	private List<Boss> bosses = Collections.emptyList();
	private Map<String, Integer> itemIds = Collections.emptyMap();

	@Inject
	BossRepository(Gson gson)
	{
		this.gson = gson;
	}

	void load()
	{
		if (!bosses.isEmpty())
		{
			return;
		}

		DataFile file = null;
		try (InputStream in = BossRepository.class.getResourceAsStream(RESOURCE))
		{
			if (in == null)
			{
				throw new IOException("missing resource " + RESOURCE);
			}
			try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8))
			{
				file = gson.fromJson(reader, DataFile.class);
			}
		}
		catch (IOException | RuntimeException ex)
		{
			log.warn("Unable to load boss data", ex);
		}

		Map<String, Boss> byId = new LinkedHashMap<>();
		if (file != null && file.bosses != null)
		{
			for (Boss boss : file.bosses)
			{
				byId.put(boss.id, boss);
			}
			itemIds = file.items == null ? Collections.emptyMap() : file.items;
		}

		List<Boss> all = new ArrayList<>();
		for (HiscoreSkill skill : HiscoreSkill.values())
		{
			if (skill.getType() != HiscoreSkillType.BOSS)
			{
				continue;
			}
			Boss boss = byId.remove(skill.name());
			if (boss == null)
			{
				boss = Boss.placeholder(skill);
			}
			boss.skill = skill;
			all.add(boss);
		}
		// bosses this RuneLite version doesn't know yet
		all.addAll(byId.values());

		for (Boss boss : all)
		{
			boss.bossCategory = BossCategory.fromName(boss.category);
		}
		all.sort(Comparator.comparing(Boss::sortName));
		bosses = Collections.unmodifiableList(all);
		log.debug("Loaded {} bosses", bosses.size());
	}

	/**
	 * Item id of a recommended item, or -1 when the wiki has none for it.
	 */
	int itemId(String name)
	{
		Integer id = itemIds.get(name);
		return id == null ? -1 : id;
	}

	static class DataFile
	{
		String generated;
		String source;
		List<Boss> bosses;
		Map<String, Integer> items;
	}
}
