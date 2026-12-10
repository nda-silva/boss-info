package com.bossinfo;

import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.swing.SwingUtilities;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.util.AsyncBufferedImage;

@Singleton
class GameIconSource implements IconSource
{
	private final SpriteManager spriteManager;
	private final ItemManager itemManager;

	@Inject
	GameIconSource(SpriteManager spriteManager, ItemManager itemManager)
	{
		this.spriteManager = spriteManager;
		this.itemManager = itemManager;
	}

	@Override
	public void bossIcon(Boss boss, Consumer<BufferedImage> callback)
	{
		if (boss.skill != null && boss.skill.getSpriteId() >= 0)
		{
			sprite(boss.skill.getSpriteId(), callback);
		}
	}

	@Override
	public void sprite(int spriteId, Consumer<BufferedImage> callback)
	{
		spriteManager.getSpriteAsync(spriteId, 0, image ->
		{
			if (image != null)
			{
				SwingUtilities.invokeLater(() -> callback.accept(image));
			}
		});
	}

	@Override
	public void itemIcon(int itemId, Consumer<BufferedImage> callback)
	{
		AsyncBufferedImage image = itemManager.getImage(itemId);
		image.onLoaded(() -> SwingUtilities.invokeLater(() -> callback.accept(image)));
	}
}
