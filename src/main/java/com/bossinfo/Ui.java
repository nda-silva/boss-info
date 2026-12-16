package com.bossinfo;

import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.text.NumberFormat;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.util.LinkBrowser;
import okhttp3.HttpUrl;

/**
 * Small Swing helpers shared by the panel classes.
 */
final class Ui
{
	static final String WIKI_URL = "https://oldschool.runescape.wiki/w/";

	static final Color LABEL_COLOR = ColorScheme.LIGHT_GRAY_COLOR.darker();
	static final Color VALUE_COLOR = Color.WHITE;
	static final Color GOOD_COLOR = new Color(0x4ac84a);
	static final Color KC_COLOR = new Color(0xffff00);
	static final int CARD_PADDING = 8;
	static final float LEFT = java.awt.Component.LEFT_ALIGNMENT;

	private Ui()
	{
	}

	static JLabel label(String text, Font font, Color color)
	{
		JLabel label = new JLabel(text);
		label.setFont(font);
		label.setForeground(color);
		return label;
	}

	/**
	 * A label whose text wraps at the given width.
	 */
	static JLabel wrapped(String text, Font font, Color color, int width)
	{
		return label(html(text, width), font, color);
	}

	static String html(String text, int width)
	{
		// Swing's HTML renderer draws a CSS pixel 1.3 screen pixels wide, so convert to get the real width
		return "<html><div style='width:" + Math.round(width / 1.3f) + "px'>" + escape(text) + "</div></html>";
	}

	static String escape(String text)
	{
		return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	/**
	 * A dark rounded "card", the background RuneLite panels use for grouped content.
	 */
	static JPanel card()
	{
		JPanel card = new JPanel()
		{
			@Override
			public Dimension getMaximumSize()
			{
				// as wide as the column it is in, as tall as its content
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
		card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		card.setBorder(new EmptyBorder(CARD_PADDING, CARD_PADDING, CARD_PADDING, CARD_PADDING));
		card.setAlignmentX(LEFT);
		return card;
	}

	static JLabel heading(String text)
	{
		JLabel label = label(text, FontManager.getRunescapeBoldFont(), ColorScheme.BRAND_ORANGE);
		label.setBorder(new EmptyBorder(0, 0, 4, 0));
		label.setAlignmentX(LEFT);
		return label;
	}

	/**
	 * Stretches a component across a BoxLayout column without letting it grow taller.
	 */
	static <T extends JComponent> T fillWidth(T component)
	{
		component.setAlignmentX(LEFT);
		component.setMaximumSize(new Dimension(Integer.MAX_VALUE, component.getPreferredSize().height));
		return component;
	}

	static JPanel row(JComponent left, JComponent right)
	{
		JPanel row = new JPanel(new BorderLayout(6, 0));
		row.setOpaque(false);
		row.add(left, BorderLayout.WEST);
		row.add(right, BorderLayout.CENTER);
		return fillWidth(row);
	}

	/**
	 * Acts on a left click, but not on the second click of a double click: the first click may have moved this
	 * under the pointer, such as when closing a slot's options makes the gear card shorter.
	 */
	static void onClick(JComponent component, Runnable action)
	{
		component.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		component.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseReleased(MouseEvent e)
			{
				if (e.getButton() == MouseEvent.BUTTON1 && e.getClickCount() == 1 && component.contains(e.getPoint()))
				{
					action.run();
				}
			}
		});
	}

	/**
	 * A button's action, skipped for the second click of a double click, as in {@link #onClick}.
	 */
	static ActionListener singleClick(Runnable action)
	{
		return e ->
		{
			AWTEvent current = EventQueue.getCurrentEvent();
			if (!(current instanceof MouseEvent) || ((MouseEvent) current).getClickCount() <= 1)
			{
				action.run();
			}
		};
	}

	static void openWiki(String page)
	{
		if (page == null || page.isEmpty())
		{
			return;
		}
		LinkBrowser.browse(wikiUrl(page));
	}

	static String wikiUrl(String page)
	{
		return HttpUrl.get(WIKI_URL).newBuilder()
			.addPathSegments(page.replace(' ', '_'))
			.build()
			.toString();
	}

	static void openWikiItem(String name, int itemId)
	{
		if (itemId < 0)
		{
			openWiki(name);
			return;
		}
		LinkBrowser.browse(wikiItemUrl(name, itemId));
	}

	/**
	 * An item's page, found by its id as RuneLite's wiki plugin does: a name such as "Slayer helmet (i) (on kalphite
	 * task only)" is no page title.
	 */
	static String wikiItemUrl(String name, int itemId)
	{
		return HttpUrl.get(WIKI_URL).newBuilder()
			.addPathSegment("Special:Lookup")
			.addQueryParameter("type", "item")
			.addQueryParameter("id", String.valueOf(itemId))
			.addQueryParameter("name", name)
			.build()
			.toString();
	}

	static String number(int value)
	{
		return NumberFormat.getIntegerInstance(Locale.US).format(value);
	}

	/**
	 * Kill counts on the boss grid: "1,234", or "123K" past 100,000 so they fit on a tile.
	 */
	static String shortNumber(int value)
	{
		return value < 100_000 ? number(value) : (value / 1000) + "K";
	}

	/**
	 * Seconds as the game shows times: "1:23.40", "12:05" or "1:02:03".
	 */
	static String time(double seconds)
	{
		long centis = Math.round(seconds * 100);
		long hours = centis / 360_000;
		long minutes = centis / 6000 % 60;
		long secs = centis / 100 % 60;
		long rest = centis % 100;

		StringBuilder sb = new StringBuilder();
		if (hours > 0)
		{
			sb.append(hours).append(':').append(String.format("%02d", minutes));
		}
		else
		{
			sb.append(minutes);
		}
		sb.append(':').append(String.format("%02d", secs));
		if (rest != 0)
		{
			sb.append('.').append(String.format("%02d", rest));
		}
		return sb.toString();
	}

	static Color elementColor(String element)
	{
		switch (element.toLowerCase(Locale.ROOT))
		{
			case "fire":
				return new Color(0xff6a33);
			case "water":
				return new Color(0x4aa3ff);
			case "earth":
				return new Color(0x6fbf4a);
			case "air":
				return new Color(0xd8d8d8);
			default:
				return VALUE_COLOR;
		}
	}

	/**
	 * Fits an icon in a box: shrinks big ones, doubles small pixel art so it stays crisp.
	 */
	static BufferedImage fit(BufferedImage image, int maxWidth, int maxHeight)
	{
		int w = image.getWidth();
		int h = image.getHeight();
		if (w <= 0 || h <= 0)
		{
			return image;
		}

		double scale;
		if (w > maxWidth || h > maxHeight)
		{
			scale = Math.min((double) maxWidth / w, (double) maxHeight / h);
		}
		else if (w * 2 <= maxWidth && h * 2 <= maxHeight)
		{
			scale = 2;
		}
		else
		{
			return image;
		}

		int nw = Math.max(1, (int) Math.round(w * scale));
		int nh = Math.max(1, (int) Math.round(h * scale));
		BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, scale >= 1
			? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
			: RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		g.drawImage(image, 0, 0, nw, nh, null);
		g.dispose();
		return out;
	}

	/**
	 * A small left-pointing arrow for the back button.
	 */
	static BufferedImage backArrow(Color color)
	{
		BufferedImage image = new BufferedImage(8, 11, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(color);
		g.fill(new Polygon(new int[]{7, 1, 7}, new int[]{0, 5, 10}, 3));
		g.dispose();
		return image;
	}

	/**
	 * A short tag such as "BETA": the text on a rounded background.
	 */
	static JLabel pill(String text, Color background, Color foreground)
	{
		JLabel pill = new JLabel(text)
		{
			@Override
			protected void paintComponent(Graphics g)
			{
				Graphics2D g2 = (Graphics2D) g.create();
				g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g2.setColor(background);
				g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
				g2.dispose();
				super.paintComponent(g);
			}
		};
		pill.setFont(FontManager.getRunescapeSmallFont());
		pill.setForeground(foreground);
		pill.setBorder(new EmptyBorder(1, 5, 1, 5));
		pill.setHorizontalAlignment(SwingConstants.CENTER);
		return pill;
	}

	/**
	 * A map pin: a ring on a point, {@code width} wide and 1.4 times as tall.
	 */
	static BufferedImage pin(Color color, int width)
	{
		int height = Math.round(width * 1.4f);
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(color);
		Area shape = new Area(new Ellipse2D.Double(0, 0, width, width));
		shape.add(new Area(new Polygon(new int[]{Math.round(width * 0.15f), width / 2, Math.round(width * 0.85f)},
			new int[]{Math.round(width * 0.7f), height, Math.round(width * 0.7f)}, 3)));
		double hole = width * 0.38;
		shape.subtract(new Area(new Ellipse2D.Double((width - hole) / 2, (width - hole) / 2, hole, hole)));
		g.fill(shape);
		g.dispose();
		return image;
	}

	static Image dimmed(BufferedImage image)
	{
		BufferedImage out = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, 0.45f));
		g.drawImage(image, 0, 0, null);
		g.dispose();
		return out;
	}

	/**
	 * A vertical scroll pane whose content always matches its width, as plugin panels expect.
	 */
	static JScrollPane verticalScroll(JComponent content)
	{
		WidthTrackingPanel holder = new WidthTrackingPanel();
		holder.add(content, BorderLayout.NORTH);

		JScrollPane scroll = new JScrollPane(holder);
		scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getVerticalScrollBar().setUnitIncrement(16);
		scroll.getViewport().setBackground(ColorScheme.DARK_GRAY_COLOR);
		return scroll;
	}

	static JLabel centered(JLabel label)
	{
		label.setHorizontalAlignment(SwingConstants.CENTER);
		return label;
	}

	private static final class WidthTrackingPanel extends JPanel implements Scrollable
	{
		WidthTrackingPanel()
		{
			super(new BorderLayout());
			setBackground(ColorScheme.DARK_GRAY_COLOR);
		}

		@Override
		public Dimension getPreferredScrollableViewportSize()
		{
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction)
		{
			return 16;
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction)
		{
			return Math.max(16, visibleRect.height - 32);
		}

		@Override
		public boolean getScrollableTracksViewportWidth()
		{
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight()
		{
			return false;
		}
	}
}
