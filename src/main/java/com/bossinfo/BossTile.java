package com.bossinfo;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JPanel;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * A box in the boss grid: the boss's icon, optionally its name, and the kill count in the corner like an item
 * stack in the inventory.
 */
class BossTile extends JPanel
{
	static final int ICON_SIZE = 32;
	private static final int ICON_AREA = ICON_SIZE + 4;
	private static final int PADDING = 4;
	private static final int NAME_LINES = 2;

	final Boss boss;
	private final String name;
	private BufferedImage icon;
	private String killCount = "";
	private int kills = -1;
	private final KillArrow arrow = new KillArrow(this);

	BossTile(Boss boss, boolean showName, IconSource icons, Consumer<Boss> onSelect)
	{
		this.boss = boss;
		this.name = showName ? boss.tileName() : null;
		setBackground(ColorScheme.DARKER_GRAY_COLOR);
		setToolTipText(boss.name);

		icons.bossIcon(boss, image ->
		{
			icon = Ui.fit(image, ICON_SIZE, ICON_SIZE);
			repaint();
		});

		addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseEntered(MouseEvent e)
			{
				setBackground(ColorScheme.DARKER_GRAY_HOVER_COLOR);
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				setBackground(ColorScheme.DARKER_GRAY_COLOR);
			}

			@Override
			public void mouseReleased(MouseEvent e)
			{
				if (e.getButton() == MouseEvent.BUTTON1 && contains(e.getPoint()))
				{
					onSelect.accept(boss);
				}
			}
		});
	}

	/**
	 * @param animate whether a rise is a kill just made, shown with the yellow arrow; not when kills come from the
	 *                hiscores or another account
	 */
	void setKillCount(int kills, boolean show, boolean animate)
	{
		if (animate && show && kills > Math.max(this.kills, 0))
		{
			arrow.start();
		}
		this.kills = kills;
		killCount = show && kills > 0 ? Ui.shortNumber(kills) : "";
		setToolTipText(kills > 0 ? boss.name + " - " + Ui.number(kills) + " kills" : boss.name);
		repaint();
	}

	/**
	 * Plays the kill arrow without a kill, for the developer mode test button; only on a tile showing a count.
	 */
	void testArrow()
	{
		if (!killCount.isEmpty())
		{
			arrow.start();
		}
	}

	@Override
	public Dimension getPreferredSize()
	{
		// every tile reserves two lines for the name, so the grid rows line up
		int height = PADDING + ICON_AREA + PADDING;
		if (name != null)
		{
			height += NAME_LINES * getFontMetrics(FontManager.getRunescapeSmallFont()).getHeight();
		}
		return new Dimension(ICON_AREA + 2 * PADDING, height);
	}

	@Override
	protected void paintComponent(Graphics graphics)
	{
		super.paintComponent(graphics);
		Graphics2D g = (Graphics2D) graphics;
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
		g.setFont(FontManager.getRunescapeSmallFont());
		FontMetrics metrics = g.getFontMetrics();

		if (icon != null)
		{
			int x = (getWidth() - icon.getWidth()) / 2;
			int y = PADDING + (ICON_AREA - icon.getHeight()) / 2;
			g.drawImage(icon, x, y, null);
		}

		if (name != null)
		{
			g.setColor(ColorScheme.LIGHT_GRAY_COLOR);
			int y = PADDING + ICON_AREA + metrics.getAscent();
			// no side margin: the font's own spacing keeps "Archaeologist" off the edges of a 72px tile
			for (String line : wrap(name, metrics, getWidth(), NAME_LINES))
			{
				g.drawString(line, (getWidth() - metrics.stringWidth(line)) / 2, y);
				y += metrics.getHeight();
			}
		}

		if (!killCount.isEmpty())
		{
			int x = 3;
			int y = 3 + metrics.getAscent();
			g.setColor(Color.BLACK);
			g.drawString(killCount, x + 1, y + 1);
			g.setColor(Ui.KC_COLOR);
			g.drawString(killCount, x, y);
			arrow.paint(g, x + metrics.stringWidth(killCount) + 2, y, 1, true);
		}
	}

	/**
	 * Word-wraps text into at most {@code maxLines} lines of the given width, cutting what doesn't fit with "...".
	 */
	static List<String> wrap(String text, FontMetrics metrics, int width, int maxLines)
	{
		List<String> lines = new ArrayList<>();
		String line = "";
		for (String word : text.split(" "))
		{
			if (word.isEmpty())
			{
				continue;
			}
			String longer = line.isEmpty() ? word : line + " " + word;
			if (!line.isEmpty() && metrics.stringWidth(longer) > width)
			{
				lines.add(line);
				line = word;
			}
			else
			{
				line = longer;
			}
		}
		if (!line.isEmpty())
		{
			lines.add(line);
		}

		if (lines.size() > maxLines)
		{
			List<String> kept = new ArrayList<>(lines.subList(0, maxLines - 1));
			kept.add(String.join(" ", lines.subList(maxLines - 1, lines.size())));
			lines = kept;
		}
		lines.replaceAll(l -> ellipsize(l, metrics, width));
		return lines;
	}

	private static String ellipsize(String text, FontMetrics metrics, int width)
	{
		if (metrics.stringWidth(text) <= width)
		{
			return text;
		}
		int end = text.length();
		while (end > 1 && metrics.stringWidth(text.substring(0, end).trim() + "...") > width)
		{
			end--;
		}
		return text.substring(0, end).trim() + "...";
	}
}
