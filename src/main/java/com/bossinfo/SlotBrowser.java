package com.bossinfo;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * The options of one slot side by side, in place of the slot's row: worse ones on the left, better ones on the
 * right, the one in use framed. Below, the name of the option under the mouse (or in use) and the controls.
 * Clicking an option picks it; clicking the framed one closes the browser.
 */
class SlotBrowser extends JPanel
{
	private static final int GAP = 4;
	private static final Color LINK = Color.WHITE;

	private final GearState state;
	private final Runnable onChange;
	private final SlotView[] cells = new SlotView[GearState.CELLS];
	private final RankBars bars = new RankBars();
	private final JLabel name = new JLabel();
	private final JLabel lower = control("< Lower", SwingConstants.LEFT);
	private final JLabel close = control("Close", SwingConstants.CENTER);
	private final JLabel higher = control("Higher >", SwingConstants.RIGHT);

	private GearSlot slot;
	private int[] shown = new int[GearState.CELLS];
	private int hover = -1;

	/**
	 * @param onChange redraws the card after a pick, or after the browser closed
	 */
	SlotBrowser(GearState state, GearImages images, Runnable onChange)
	{
		this.state = state;
		this.onChange = onChange;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
		setAlignmentX(Ui.LEFT);

		// as in the equipment rows, so the middle cells sit exactly under the slot columns
		JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, GAP, 0));
		row.setOpaque(false);
		for (int c = 0; c < cells.length; c++)
		{
			int index = c;
			SlotView cell = new SlotView(images, true);
			cell.addMouseListener(new MouseAdapter()
			{
				@Override
				public void mouseEntered(MouseEvent e)
				{
					hover = index;
					updateName();
				}

				@Override
				public void mouseExited(MouseEvent e)
				{
					if (hover == index)
					{
						hover = -1;
						updateName();
					}
				}

				@Override
				public void mouseReleased(MouseEvent e)
				{
					// the second click of a double click would land on whatever the first one put there
					if (e.getButton() == MouseEvent.BUTTON1 && e.getClickCount() == 1 && cell.contains(e.getPoint())
						&& shown[index] >= 0)
					{
						state.choose(shown[index]);
						onChange.run();
					}
				}
			});
			cells[c] = cell;
			row.add(cell);
		}
		add(Ui.fillWidth(row));
		add(Ui.fillWidth(bars));

		name.setFont(FontManager.getRunescapeSmallFont());
		name.setForeground(Ui.VALUE_COLOR);
		name.setHorizontalAlignment(SwingConstants.CENTER);
		add(fixedLine(name));

		JPanel controls = new JPanel(new BorderLayout());
		controls.setOpaque(false);
		controls.add(lower, BorderLayout.WEST);
		controls.add(close, BorderLayout.CENTER);
		controls.add(higher, BorderLayout.EAST);
		add(fixedLine(controls));

		onEveryClick(lower, () -> page(-1));
		onEveryClick(higher, () -> page(1));
		Ui.onClick(close, () ->
		{
			state.closeBrowser();
			onChange.run();
		});
		close.setForeground(LINK);
		close.setToolTipText("Close the options (or click the framed one)");
	}

	/**
	 * Shows the state's browser: called after every change.
	 */
	void update()
	{
		if (state.browsing() != slot)
		{
			slot = state.browsing();
			hover = -1;
		}
		if (slot == null)
		{
			return;
		}
		List<GearSetup.Option> options = state.options(slot);
		int inUse = state.inUse(slot);
		int tierOption = state.tierOption(slot);
		shown = state.cells();
		for (int c = 0; c < cells.length; c++)
		{
			int option = shown[c];
			cells[c].show(slot, option >= 0 ? options.get(option) : null);
			cells[c].setInUse(option >= 0 && option == inUse);
			cells[c].setTierOption(option >= 0 && option == tierOption && option != inUse);
			cells[c].setCursor(option >= 0 ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : null);
		}
		bars.repaint();

		link(lower, state.hasMore(-1), "Show worse options");
		link(higher, state.hasMore(1), "Show better options");
		updateName();
	}

	private void page(int direction)
	{
		if (state.hasMore(direction))
		{
			state.page(direction);
			update();
		}
	}

	private void updateName()
	{
		if (slot == null)
		{
			return;
		}
		List<GearSetup.Option> options = state.options(slot);
		int option = hover >= 0 && shown[hover] >= 0 ? shown[hover] : state.inUse(slot);
		if (option < 0)
		{
			name.setText("");
			name.setToolTipText(null);
			return;
		}
		String text = options.get(option).getText();
		if (option == state.tierOption(slot) && option != state.inUse(slot))
		{
			text += " (" + state.tier() + ")";
		}
		name.setText(text);
		name.setToolTipText(text);
	}

	private static void link(JLabel label, boolean enabled, String tip)
	{
		label.setForeground(enabled ? LINK : Ui.LABEL_COLOR);
		label.setCursor(enabled ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : null);
		label.setToolTipText(enabled ? tip : null);
	}

	private static JLabel control(String text, int alignment)
	{
		JLabel label = new JLabel(text, alignment);
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(Ui.LABEL_COLOR);
		return label;
	}

	/**
	 * A line as wide as the card, of the font's height whatever its text: long names end in "...", and nothing
	 * below moves as the mouse goes over the options.
	 */
	private static JComponent fixedLine(JComponent content)
	{
		int height = content.getFontMetrics(FontManager.getRunescapeSmallFont()).getHeight();
		JPanel line = new JPanel(new BorderLayout());
		line.setOpaque(false);
		line.add(content, BorderLayout.CENTER);
		line.setAlignmentX(Ui.LEFT);
		line.setMinimumSize(new Dimension(0, height));
		line.setPreferredSize(new Dimension(0, height));
		line.setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
		return line;
	}

	/**
	 * Acts on every left click, so a quick second click on a pager pages again: paging picks nothing, and the pagers
	 * stay where they are.
	 */
	private static void onEveryClick(JComponent component, Runnable action)
	{
		component.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseReleased(MouseEvent e)
			{
				if (e.getButton() == MouseEvent.BUTTON1 && component.contains(e.getPoint()))
				{
					action.run();
				}
			}
		});
	}

	/**
	 * Lines under the cells joining options of the same rank: the wiki lists them as alternatives ("A / B"), so
	 * neither is better.
	 */
	private class RankBars extends JComponent
	{
		RankBars()
		{
			setPreferredSize(new Dimension(0, 5));
			setMinimumSize(getPreferredSize());
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			if (slot == null)
			{
				return;
			}
			List<GearSetup.Option> options = state.options(slot);
			g.setColor(ColorScheme.MEDIUM_GRAY_COLOR.brighter());
			for (int c = 0; c + 1 < cells.length; c++)
			{
				int a = shown[c];
				int b = shown[c + 1];
				if (a >= 0 && b >= 0 && options.get(a).getRank() == options.get(b).getRank())
				{
					int x1 = cells[c].getX() + SlotView.SIZE / 2;
					int x2 = cells[c + 1].getX() + SlotView.SIZE / 2;
					g.fillRect(x1, 1, x2 - x1, 2);
					g.fillRect(x1, 0, 1, 3);
					g.fillRect(x2, 0, 1, 3);
				}
			}
		}
	}
}
