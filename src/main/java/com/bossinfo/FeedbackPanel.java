package com.bossinfo;

import java.awt.BorderLayout;
import java.awt.Dimension;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import net.runelite.client.RuneLiteProperties;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.LinkBrowser;
import okhttp3.HttpUrl;

/**
 * Suggestions and feedback: the text becomes a new issue on the plugin's GitHub page, opened in the browser for the
 * player to check and submit. Nothing is sent from the client.
 */
class FeedbackPanel extends JPanel
{
	static final String ISSUES_URL = "https://github.com/nda-silva/boss-info/issues/new";
	static final int MAX_LENGTH = 1500;
	/**
	 * GitHub turns away longer links.
	 */
	static final int MAX_URL_LENGTH = 7500;
	static final String[] KINDS = {"Suggestion", "Bug", "Wrong boss info", "Other"};
	private static final int TEXT_WIDTH = 200;
	private static final int TITLE_LENGTH = 60;

	private final JComboBox<String> kind = new Dropdown<>(KINDS);
	private final JTextArea text = new JTextArea(8, 0);
	private final JLabel about = Ui.label("", FontManager.getRunescapeSmallFont(), Ui.LABEL_COLOR);
	private final JLabel counter = Ui.label("", FontManager.getRunescapeSmallFont(), Ui.LABEL_COLOR);
	private final JButton open = new JButton("Open on GitHub");
	private final JLabel status = Ui.wrapped("", FontManager.getRunescapeSmallFont(), ColorScheme.LIGHT_GRAY_COLOR,
		TEXT_WIDTH);

	private Boss boss;

	FeedbackPanel(Runnable onBack)
	{
		setLayout(new BorderLayout());
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		JButton back = new JButton("Back", new ImageIcon(Ui.backArrow(ColorScheme.LIGHT_GRAY_COLOR)));
		back.setFocusable(false);
		back.setHorizontalAlignment(SwingConstants.LEFT);
		back.addActionListener(Ui.singleClick(onBack));
		JPanel top = new JPanel(new BorderLayout());
		top.setBackground(ColorScheme.DARK_GRAY_COLOR);
		top.setBorder(new EmptyBorder(PluginPanel.BORDER_OFFSET, PluginPanel.BORDER_OFFSET, 4,
			PluginPanel.BORDER_OFFSET));
		top.add(back, BorderLayout.CENTER);
		add(top, BorderLayout.NORTH);

		JPanel card = Ui.card();
		card.add(Ui.heading("Suggestions & feedback"));
		card.add(Ui.wrapped("Boss Info is in beta, so any feedback is welcome. Have an idea, a missing boss or wrong "
			+ "info? Write it here and open it as an issue on "
			+ "the plugin's GitHub page. Your browser shows it to check before you submit; nothing is sent from the "
			+ "game. Posting needs a free GitHub account.", FontManager.getRunescapeSmallFont(),
			ColorScheme.LIGHT_GRAY_COLOR, TEXT_WIDTH));
		card.add(Box.createVerticalStrut(8));

		JLabel kindLabel = Ui.label("Kind", FontManager.getRunescapeSmallFont(), Ui.LABEL_COLOR);
		kindLabel.setPreferredSize(new Dimension(34, kindLabel.getPreferredSize().height));
		kind.setFocusable(false);
		card.add(Ui.row(kindLabel, kind));
		card.add(Box.createVerticalStrut(4));
		about.setAlignmentX(Ui.LEFT);
		card.add(about);
		card.add(Box.createVerticalStrut(4));

		text.setLineWrap(true);
		text.setWrapStyleWord(true);
		text.setBackground(ColorScheme.DARK_GRAY_COLOR);
		text.setForeground(Ui.VALUE_COLOR);
		text.setCaretColor(Ui.VALUE_COLOR);
		text.setBorder(new EmptyBorder(4, 4, 4, 4));
		((AbstractDocument) text.getDocument()).setDocumentFilter(new LengthLimit(MAX_LENGTH));
		text.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override
			public void insertUpdate(DocumentEvent e)
			{
				changed();
			}

			@Override
			public void removeUpdate(DocumentEvent e)
			{
				changed();
			}

			@Override
			public void changedUpdate(DocumentEvent e)
			{
				changed();
			}
		});
		JScrollPane textScroll = new JScrollPane(text);
		textScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		textScroll.setBorder(new EmptyBorder(0, 0, 0, 0));
		textScroll.setPreferredSize(new Dimension(TEXT_WIDTH, 150));
		card.add(Ui.fillWidth(textScroll));
		card.add(Box.createVerticalStrut(2));
		counter.setAlignmentX(Ui.LEFT);
		card.add(counter);
		card.add(Box.createVerticalStrut(6));

		open.setFocusable(false);
		open.setToolTipText("Opens a new GitHub issue with your text in the browser");
		open.addActionListener(Ui.singleClick(this::openIssue));
		card.add(Ui.fillWidth(open));
		card.add(Box.createVerticalStrut(4));
		status.setAlignmentX(Ui.LEFT);
		card.add(status);

		JPanel content = new JPanel();
		content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
		content.setBackground(ColorScheme.DARK_GRAY_COLOR);
		content.setBorder(new EmptyBorder(2, PluginPanel.BORDER_OFFSET, PluginPanel.BORDER_OFFSET,
			PluginPanel.BORDER_OFFSET));
		content.add(card);
		add(Ui.verticalScroll(content), BorderLayout.CENTER);
		changed();
	}

	/**
	 * Shows the form, about a boss or (null) the plugin. A draft stays until it is opened on GitHub.
	 */
	void open(Boss boss)
	{
		this.boss = boss;
		about.setText(boss == null ? "About the plugin" : "About " + boss.name);
		status.setText("");
	}

	private void changed()
	{
		counter.setText(text.getDocument().getLength() + " / " + MAX_LENGTH);
		open.setEnabled(!text.getText().trim().isEmpty());
	}

	private void openIssue()
	{
		String body = text.getText().trim();
		if (body.isEmpty())
		{
			return;
		}
		LinkBrowser.browse(issueUrl((String) kind.getSelectedItem(), body, boss, RuneLiteProperties.getVersion()));
		status.setText(Ui.html("Opened in your browser: check it there and press \"Submit new issue\".",
			TEXT_WIDTH));
	}

	/**
	 * A new-issue link with the title and text filled in. The title is the kind, the boss and the first line.
	 * Text too long for a link GitHub opens is cut: outside English, a letter takes up to 12 characters in a link.
	 */
	static String issueUrl(String kind, String text, Boss boss, String runeliteVersion)
	{
		String body = text.trim();
		String firstLine = body.split("\\R", 2)[0].trim();
		if (firstLine.length() > TITLE_LENGTH)
		{
			firstLine = cut(firstLine, TITLE_LENGTH - 3).trim() + "...";
		}
		String title = "[" + (kind == null ? KINDS[0] : kind) + "] " + (boss != null ? boss.name + ": " : "")
			+ firstLine;

		StringBuilder footer = new StringBuilder("\n\n---\n");
		if (boss != null)
		{
			footer.append("Boss: ").append(boss.name).append('\n');
		}
		footer.append("Sent from the Boss Info plugin ").append(BossInfoPlugin.VERSION);
		if (runeliteVersion != null)
		{
			footer.append(" (RuneLite ").append(runeliteVersion).append(')');
		}

		String url = link(title, body + footer);
		while (url.length() > MAX_URL_LENGTH && !body.isEmpty())
		{
			body = cut(body, body.length() * 9 / 10).trim();
			url = link(title, body + " [...]" + footer);
		}
		return url;
	}

	/**
	 * The text's first {@code length} characters, or one fewer rather than half an emoji.
	 */
	static String cut(String text, int length)
	{
		if (text.length() <= length)
		{
			return text;
		}
		int end = Math.max(0, length);
		if (end > 0 && Character.isHighSurrogate(text.charAt(end - 1)))
		{
			end--;
		}
		return text.substring(0, end);
	}

	private static String link(String title, String body)
	{
		return HttpUrl.get(ISSUES_URL).newBuilder()
			.addQueryParameter("title", title)
			.addQueryParameter("body", body)
			.build()
			.toString();
	}

	/**
	 * Cuts typed or pasted text at a length, so the issue link stays short enough for browsers.
	 */
	static final class LengthLimit extends DocumentFilter
	{
		private final int max;

		LengthLimit(int max)
		{
			this.max = max;
		}

		@Override
		public void insertString(FilterBypass fb, int offset, String string, AttributeSet attr)
			throws BadLocationException
		{
			replace(fb, offset, 0, string, attr);
		}

		@Override
		public void replace(FilterBypass fb, int offset, int length, String string, AttributeSet attrs)
			throws BadLocationException
		{
			int room = max - fb.getDocument().getLength() + length;
			if (string != null)
			{
				string = cut(string, room);
			}
			super.replace(fb, offset, length, string, attrs);
		}
	}
}
