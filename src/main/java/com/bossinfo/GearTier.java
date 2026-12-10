package com.bossinfo;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * The wiki lists the options of each gear slot from best to worst. A tier picks one of them per slot.
 */
@Getter
@RequiredArgsConstructor
public enum GearTier
{
	LOW("Low level"),
	MID("Mid level"),
	HIGH("High level");

	private final String label;

	/**
	 * Index of the option to use for a slot that lists {@code options} options, best first.
	 */
	int pick(int options)
	{
		if (options <= 1)
		{
			return 0;
		}

		switch (this)
		{
			case HIGH:
				return 0;
			case LOW:
				return options - 1;
			default:
				return options / 2;
		}
	}

	@Override
	public String toString()
	{
		return label;
	}
}
