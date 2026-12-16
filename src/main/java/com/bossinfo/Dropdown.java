package com.bossinfo;

import java.awt.Component;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import javax.swing.JButton;
import javax.swing.JComboBox;

/**
 * A dropdown whose list doesn't open on the second click of a double click, as {@link Ui#onClick} keeps labels and
 * slots from acting on it: the first click may have moved the dropdown under the pointer, such as when closing a
 * slot's options makes the gear card shorter. The look and feel opens the list on any press of the dropdown or of its
 * arrow button, so while the list is closed neither gets the second press of a double click.
 */
class Dropdown<E> extends JComboBox<E>
{
	Dropdown()
	{
	}

	Dropdown(E[] items)
	{
		super(items);
	}

	@Override
	protected void processMouseEvent(MouseEvent e)
	{
		if (!isRepeatPress(e))
		{
			super.processMouseEvent(e);
		}
	}

	/**
	 * Installing the look and feel makes a new arrow button, also when it is installed again because the system font
	 * changed while the client runs. The arrow button's listeners get the guard here; the dropdown's own listeners
	 * are left as they are, so the look and feel can remove them when it is installed again.
	 */
	@Override
	public void updateUI()
	{
		super.updateUI();
		for (Component child : getComponents())
		{
			if (!(child instanceof JButton))
			{
				continue;
			}
			for (MouseListener listener : child.getMouseListeners())
			{
				child.removeMouseListener(listener);
				child.addMouseListener(new MouseListener()
				{
					@Override
					public void mousePressed(MouseEvent e)
					{
						if (!isRepeatPress(e))
						{
							listener.mousePressed(e);
						}
					}

					@Override
					public void mouseReleased(MouseEvent e)
					{
						listener.mouseReleased(e);
					}

					@Override
					public void mouseClicked(MouseEvent e)
					{
						listener.mouseClicked(e);
					}

					@Override
					public void mouseEntered(MouseEvent e)
					{
						listener.mouseEntered(e);
					}

					@Override
					public void mouseExited(MouseEvent e)
					{
						listener.mouseExited(e);
					}
				});
			}
		}
	}

	/**
	 * The second press of a double click, or a later one, while the list is closed.
	 */
	private boolean isRepeatPress(MouseEvent e)
	{
		return e.getID() == MouseEvent.MOUSE_PRESSED && e.getClickCount() > 1 && !isPopupVisible();
	}
}
