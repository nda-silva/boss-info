package com.bossinfo;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import javax.swing.JComponent;
import javax.swing.Timer;

/**
 * The little yellow arrow that rises beside a kill count when it goes up, then fades away.
 */
class KillArrow
{
	static final int DURATION_MILLIS = 1500;
	private static final int FRAME_MILLIS = 30;
	private static final String[] SHAPE = {
		"..#..",
		".###.",
		"#####",
		"..#..",
		"..#..",
	};
	static final int WIDTH = SHAPE[0].length();
	static final int HEIGHT = SHAPE.length;
	// how far it rises, in arrow pixels
	private static final int RISE = 5;

	private final JComponent owner;
	private Timer timer;
	private long start;

	KillArrow(JComponent owner)
	{
		this.owner = owner;
	}

	void start()
	{
		start = System.currentTimeMillis();
		if (timer == null)
		{
			timer = new Timer(FRAME_MILLIS, e ->
			{
				if (!running())
				{
					timer.stop();
				}
				owner.repaint();
			});
		}
		timer.restart();
		owner.repaint();
	}

	void stop()
	{
		if (timer != null)
		{
			timer.stop();
		}
		start = 0;
		owner.repaint();
	}

	boolean running()
	{
		return start > 0 && System.currentTimeMillis() - start < DURATION_MILLIS;
	}

	/**
	 * Paints the arrow while it runs, rising from its bottom left corner at (x, bottom), {@code pixel} screen pixels
	 * to each of its pixels.
	 */
	void paint(Graphics2D g, int x, int bottom, int pixel, boolean shadow)
	{
		if (!running())
		{
			return;
		}
		double progress = (System.currentTimeMillis() - start) / (double) DURATION_MILLIS;
		double eased = 1 - (1 - progress) * (1 - progress);
		int y = bottom - HEIGHT * pixel - (int) Math.round(RISE * pixel * eased);
		// fully visible for the first half, then fading out
		float alpha = progress < 0.5 ? 1f : (float) Math.max(0, 1 - (progress - 0.5) * 2);

		Composite composite = g.getComposite();
		g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
		if (shadow)
		{
			fill(g, x + 1, y + 1, pixel, Color.BLACK);
		}
		fill(g, x, y, pixel, Ui.KC_COLOR);
		g.setComposite(composite);
	}

	private static void fill(Graphics2D g, int x, int y, int pixel, Color color)
	{
		g.setColor(color);
		for (int row = 0; row < SHAPE.length; row++)
		{
			for (int col = 0; col < SHAPE[row].length(); col++)
			{
				if (SHAPE[row].charAt(col) == '#')
				{
					g.fillRect(x + col * pixel, y + row * pixel, pixel, pixel);
				}
			}
		}
	}

	/**
	 * The arrow on its own, to sit right of a label showing a kill count in {@code font}: it rises from the label's
	 * baseline.
	 */
	static class View extends JComponent
	{
		private final KillArrow arrow = new KillArrow(this);
		private final Font font;
		private final int pixel;

		View(Font font, int pixel)
		{
			this.font = font;
			this.pixel = pixel;
			setOpaque(false);
			setPreferredSize(new Dimension(WIDTH * pixel, 0));
		}

		void start()
		{
			arrow.start();
		}

		void stop()
		{
			arrow.stop();
		}

		@Override
		protected void paintComponent(Graphics graphics)
		{
			FontMetrics metrics = getFontMetrics(font);
			// where a JLabel as tall as this view puts its baseline
			int baseline = (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent();
			arrow.paint((Graphics2D) graphics, 0, baseline, pixel, false);
		}
	}
}
