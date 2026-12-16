package com.bossinfo;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Objects;
import javax.swing.JComponent;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * One square of a gear card: an equipment slot with the option in use, or a cell of the slot browser with an option
 * to choose. Slots sit on the game's slot tile; browser cells sit on plain dark squares, except the option in use,
 * which keeps the tile and gets an orange frame.
 */
class SlotView extends JComponent
{
	static final int SIZE = 36;
	private static final Color PICKED = ColorScheme.BRAND_ORANGE;
	private static final Color HOVER = ColorScheme.LIGHT_GRAY_COLOR;
	private static final Color CELL = ColorScheme.DARK_GRAY_COLOR;

	private final GearImages images;
	private final boolean cell;

	private GearSlot slot;
	private GearSetup.Option option;
	private Image image;
	private boolean noIcon;
	private boolean inUse;
	private boolean tierOption;
	private boolean changed;
	private boolean clickable;
	private boolean hovered;

	/**
	 * @param cell whether this is a browser cell rather than an equipment slot
	 */
	SlotView(GearImages images, boolean cell)
	{
		this.images = images;
		this.cell = cell;
		setPreferredSize(new Dimension(SIZE, SIZE));
		setMinimumSize(getPreferredSize());
		setMaximumSize(getPreferredSize());
		addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseEntered(MouseEvent e)
			{
				setHovered(true);
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				setHovered(false);
			}
		});
	}

	/**
	 * Shows an option, or for a null option an empty slot (its silhouette) or an empty browser cell (nothing).
	 */
	void show(GearSlot slot, GearSetup.Option option)
	{
		if (this.slot == slot && Objects.equals(this.option, option))
		{
			return;
		}
		this.slot = slot;
		this.option = option;
		image = null;
		noIcon = false;

		if (option != null)
		{
			int itemId = images.itemId(option.primary());
			if (itemId < 0)
			{
				// an item the wiki has no id for
				noIcon = true;
			}
			else
			{
				images.itemIcon(itemId, loaded ->
				{
					if (option.equals(this.option))
					{
						image = loaded;
						repaint();
					}
				});
			}
		}
		else if (!cell && slot != null)
		{
			images.silhouette(slot, loaded ->
			{
				if (this.option == null && this.slot == slot)
				{
					image = loaded;
					repaint();
				}
			});
		}
		repaint();
	}

	/**
	 * The option in use: in a browser cell it keeps the slot tile and gets the orange frame.
	 */
	void setInUse(boolean inUse)
	{
		this.inUse = inUse;
		repaint();
	}

	/**
	 * The tier's own option, when a pick replaces it: a small dot marks the way back.
	 */
	void setTierOption(boolean tierOption)
	{
		this.tierOption = tierOption;
		repaint();
	}

	/**
	 * Shows the player picked this slot's option: an orange corner.
	 */
	void setChanged(boolean changed)
	{
		this.changed = changed;
		repaint();
	}

	/**
	 * Whether clicking does something: the hand cursor, and a frame while hovered.
	 */
	void setClickable(boolean clickable)
	{
		this.clickable = clickable;
		setCursor(clickable ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : null);
		repaint();
	}

	private void setHovered(boolean hovered)
	{
		this.hovered = hovered;
		repaint();
	}

	@Override
	protected void paintComponent(Graphics g)
	{
		if (cell && option == null)
		{
			return;
		}
		Graphics2D g2 = (Graphics2D) g.create();
		boolean onTile = !cell || inUse;
		if (onTile && images.tile() != null)
		{
			g2.drawImage(images.tile(), 0, 0, SIZE, SIZE, null);
		}
		else
		{
			g2.setColor(onTile ? ColorScheme.DARK_GRAY_COLOR : CELL);
			g2.fillRect(0, 0, SIZE, SIZE);
			g2.setColor(ColorScheme.MEDIUM_GRAY_COLOR);
			g2.drawRect(0, 0, SIZE - 1, SIZE - 1);
		}

		if (image != null)
		{
			int w = image.getWidth(null);
			int h = image.getHeight(null);
			g2.drawImage(image, (SIZE - w) / 2, (SIZE - h) / 2, null);
		}
		else if (noIcon)
		{
			g2.setFont(FontManager.getRunescapeBoldFont());
			g2.setColor(Color.LIGHT_GRAY);
			g2.drawString("?", SIZE / 2 - 3, SIZE / 2 + 5);
		}

		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		if (option != null && option.isCombo())
		{
			// items used together: the icon shows the first
			g2.setFont(FontManager.getRunescapeSmallFont());
			g2.setColor(Color.BLACK);
			g2.drawString("+", SIZE - 8, SIZE - 2);
			g2.setColor(Color.WHITE);
			g2.drawString("+", SIZE - 9, SIZE - 3);
		}
		if (changed)
		{
			g2.setColor(PICKED);
			g2.fill(new Polygon(new int[]{SIZE - 9, SIZE, SIZE}, new int[]{0, 0, 9}, 3));
		}
		if (tierOption)
		{
			g2.setColor(Color.BLACK);
			g2.fillOval(2, 2, 7, 7);
			g2.setColor(HOVER);
			g2.fillOval(3, 3, 5, 5);
		}
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
		if (cell && inUse)
		{
			g2.setColor(PICKED);
			g2.drawRect(0, 0, SIZE - 1, SIZE - 1);
			g2.drawRect(1, 1, SIZE - 3, SIZE - 3);
		}
		else if (hovered && (clickable || cell))
		{
			g2.setColor(HOVER);
			g2.drawRect(0, 0, SIZE - 1, SIZE - 1);
		}
		g2.dispose();
	}
}
