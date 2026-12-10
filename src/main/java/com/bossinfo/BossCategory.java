package com.bossinfo;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum BossCategory
{
	ALL("All bosses"),
	GOD_WARS("God Wars Dungeon"),
	WILDERNESS("Wilderness"),
	SLAYER("Slayer bosses"),
	RAIDS("Raids"),
	DESERT_TREASURE_II("Desert Treasure II"),
	MINIGAMES("Minigames & challenges"),
	SKILLING("Skilling bosses"),
	OTHER("Other bosses");

	private final String label;

	static BossCategory fromName(String name)
	{
		if (name != null)
		{
			for (BossCategory category : values())
			{
				if (category.name().equals(name))
				{
					return category;
				}
			}
		}
		return OTHER;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
