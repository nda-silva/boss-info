package com.bossinfo;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import org.junit.Assume;
import org.junit.Test;

public class VersionTest
{
	/**
	 * The Plugin Hub shows the version in runelite-plugin.properties; the plugin's own copy goes with feedback, so
	 * the two have to be bumped together.
	 */
	@Test
	public void matchesPluginProperties() throws Exception
	{
		Path file = Paths.get("runelite-plugin.properties");
		Assume.assumeTrue("needs the project folder as the working directory", Files.exists(file));
		Properties properties = new Properties();
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8))
		{
			properties.load(reader);
		}
		assertEquals(properties.getProperty("version"), BossInfoPlugin.VERSION);
		// the Plugin Hub shows the commit instead of a version ending in SNAPSHOT
		assertFalse(BossInfoPlugin.VERSION.endsWith("SNAPSHOT"));
	}
}
