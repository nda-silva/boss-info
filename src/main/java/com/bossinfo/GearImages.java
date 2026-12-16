package com.bossinfo;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.runelite.api.gameval.SpriteID;

/**
 * The images of one gear card. Icons are kept once loaded, so redrawing the card after a pick shows them at once
 * instead of waiting a frame for each.
 */
class GearImages
{
	private final IconSource icons;
	private final BossRepository repository;
	private final Map<Integer, BufferedImage> items = new HashMap<>();
	private final Map<GearSlot, Image> silhouettes = new HashMap<>();
	private BufferedImage tile;

	/**
	 * @param onTile called when the equipment slot tile has loaded, to repaint the card
	 */
	GearImages(IconSource icons, BossRepository repository, Runnable onTile)
	{
		this.icons = icons;
		this.repository = repository;
		icons.sprite(SpriteID.Miscgraphics.EQUIPMENT_SLOT_TILE, image ->
		{
			tile = image;
			onTile.run();
		});
	}

	/**
	 * The equipment slot tile, or null until it has loaded.
	 */
	BufferedImage tile()
	{
		return tile;
	}

	int itemId(String name)
	{
		return repository.itemId(name);
	}

	/**
	 * Calls back on the Swing thread: at once when the icon has loaded before, or else once it has.
	 */
	void itemIcon(int itemId, Consumer<BufferedImage> callback)
	{
		BufferedImage image = items.get(itemId);
		if (image != null)
		{
			callback.accept(image);
			return;
		}
		icons.itemIcon(itemId, loaded ->
		{
			items.put(itemId, loaded);
			callback.accept(loaded);
		});
	}

	/**
	 * The slot's dimmed silhouette, for slots the setup leaves empty.
	 */
	void silhouette(GearSlot slot, Consumer<Image> callback)
	{
		Image image = silhouettes.get(slot);
		if (image != null)
		{
			callback.accept(image);
			return;
		}
		icons.sprite(slot.getEmptySprite(), loaded ->
		{
			Image dimmed = Ui.dimmed(loaded);
			silhouettes.put(slot, dimmed);
			callback.accept(dimmed);
		});
	}
}
