package com.bossinfo;

import java.awt.image.BufferedImage;
import java.util.function.Consumer;

/**
 * Loads game images for the panel. Callbacks run on the Swing thread, possibly much later: the images come from
 * the game cache, which is only available once the client reaches the login screen.
 */
interface IconSource
{
	/**
	 * The boss's hiscore icon. Never calls back when the boss has none.
	 */
	void bossIcon(Boss boss, Consumer<BufferedImage> callback);

	void sprite(int spriteId, Consumer<BufferedImage> callback);

	void itemIcon(int itemId, Consumer<BufferedImage> callback);
}
