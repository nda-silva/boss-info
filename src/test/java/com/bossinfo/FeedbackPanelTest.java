package com.bossinfo;

import javax.swing.text.PlainDocument;
import okhttp3.HttpUrl;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class FeedbackPanelTest
{
	@Test
	public void issueUrl()
	{
		Boss boss = new Boss();
		boss.name = "Vorkath";
		HttpUrl url = HttpUrl.get(FeedbackPanel.issueUrl("Wrong boss info", "  Max hit is wrong\nIt should be 75  ",
			boss, "1.12.0"));
		assertEquals("github.com", url.host());
		assertEquals("/nda-silva/boss-info/issues/new", url.encodedPath());
		assertEquals("[Wrong boss info] Vorkath: Max hit is wrong", url.queryParameter("title"));
		assertEquals("Max hit is wrong\nIt should be 75\n\n---\nBoss: Vorkath\n"
			+ "Sent from the Boss Info plugin " + BossInfoPlugin.VERSION + " (RuneLite 1.12.0)", url.queryParameter("body"));

		String title = HttpUrl.get(FeedbackPanel.issueUrl("Suggestion", "a".repeat(100), null, null))
			.queryParameter("title");
		assertEquals("[Suggestion] " + "a".repeat(57) + "...", title);

		// a full text with accents fits whole
		String accented = "ação é ".repeat(FeedbackPanel.MAX_LENGTH / 7);
		String full = FeedbackPanel.issueUrl("Other", accented, boss, "1.12.0");
		assertTrue(full.length() <= FeedbackPanel.MAX_URL_LENGTH);
		assertEquals(accented.trim(), HttpUrl.get(full).queryParameter("body").split("\n\n---\n")[0]);

		// a full text of emoji does not: it is cut to fit, keeping the details below it and no half emoji
		String dragons = "🐉".repeat(FeedbackPanel.MAX_LENGTH / 2);
		String cut = FeedbackPanel.issueUrl("Other", dragons, boss, "1.12.0");
		assertTrue(cut.length() + " characters", cut.length() <= FeedbackPanel.MAX_URL_LENGTH);
		String body = HttpUrl.get(cut).queryParameter("body");
		assertTrue(body, body.endsWith(" [...]\n\n---\nBoss: Vorkath\nSent from the Boss Info plugin "
			+ BossInfoPlugin.VERSION + " (RuneLite 1.12.0)"));
		assertTrue(body.startsWith("🐉🐉"));
		assertFalse(body.contains("?"));
		String dragonTitle = HttpUrl.get(cut).queryParameter("title");
		assertTrue(dragonTitle, dragonTitle.startsWith("[Other] Vorkath: 🐉") && dragonTitle.endsWith("..."));
		assertFalse(dragonTitle.contains("?"));
		assertEquals("ab", FeedbackPanel.cut("ab🐉", 3));
		assertEquals("ab🐉", FeedbackPanel.cut("ab🐉", 4));
	}

	@Test
	public void lengthLimit() throws Exception
	{
		PlainDocument document = new PlainDocument();
		document.setDocumentFilter(new FeedbackPanel.LengthLimit(10));
		document.insertString(0, "hello", null);
		document.insertString(5, " world, too long", null);
		assertEquals("hello worl", document.getText(0, document.getLength()));
		// a replacement may only take the room of what it replaces
		document.replace(0, 5, "HELLO!!", null);
		assertEquals("HELLO worl", document.getText(0, document.getLength()));
	}
}
