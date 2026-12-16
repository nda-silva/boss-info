package com.bossinfo;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class UiTest
{
	@Test
	public void itemsOpenByIdSoNotesStayOutOfThePageName()
	{
		assertEquals("https://oldschool.runescape.wiki/w/Special:Lookup?type=item&id=11865"
				+ "&name=Slayer%20helmet%20%28i%29%20%28on%20kalphite%20task%20only%29",
			Ui.wikiItemUrl("Slayer helmet (i) (on kalphite task only)", 11865));
	}

	@Test
	public void pagesOpenByName()
	{
		assertEquals("https://oldschool.runescape.wiki/w/Chaos_Fanatic/Strategies", Ui.wikiUrl("Chaos Fanatic/Strategies"));
	}
}
