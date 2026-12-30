package unbbayes.gui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.text.MessageFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.Scrollable;
import javax.swing.SwingWorker;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.ExampleLibrary.Example;
import unbbayes.util.ResourceController;

/**
 * The start page of Core 5.0 (#2992, <i>Start page</i> in {@code docs/design/core-5.md}): new, open, what plug-ins make, the
 * recent files, two pages to learn from, and examples. It has the first tab of {@link WindowTabs}. Today's window has
 * {@link StartArea} instead.
 * <p>
 * The recent files are read again each time the page shows. Whether they still exist is found out in the background, because a
 * network drive that is away can take many seconds to answer.
 * <p>
 * A plug-in makes a page of its own from the same parts with
 * {@link #StartPage(List, List, File, UnBBayesFrame)}: its cards, its links and its examples, without recent files (#4747).
 */
public class StartPage extends JPanel {

	private static final long serialVersionUID = 1L;

	/** How many examples it offers: the first ones of the app's own list. */
	static final int EXAMPLES = 6;
	/** How many recent files it shows; <i>File &rsaquo; Open recent</i> has all. */
	static final int RECENT = 5;

	/** Sizes in pixels at 100%. */
	private static final int LEFT = 300, RIGHT = 780, BETWEEN = 44, MARGIN = 24, TOP = 36, GRID_GAP = 14;
	/** Three cards stand beside each other from this width on, two from the other; narrower, the examples go below. */
	private static final int THREE_COLUMNS = 600, TWO_COLUMNS = 360;
	/** How far a recent file's row goes beyond the column at each side, for its fill under the pointer. */
	private static final int ROW_SIDE = 8;

	/** A card of the <i>Start</i> column. */
	public static final class Choice {
		private final String icon, name, line;
		private final Consumer<JComponent> run;

		/**
		 * @param icon a Lucide icon that UnBBayes has, such as {@code folder-open}
		 * @param name what the card does
		 * @param line a sentence about it, which wraps; may be empty
		 * @param run  what a click does
		 */
		public Choice(String icon, String name, String line, Runnable run) {
			this(icon, name, line, card -> run.run());
		}

		/** For a card that shows something next to itself. */
		private Choice(String icon, String name, String line, Consumer<JComponent> run) {
			this.icon = icon;
			this.name = name;
			this.line = line;
			this.run = run;
		}
	}

	/** A link of the <i>Learn</i> list. */
	public static final class LearnLink {
		private final String text;
		private final Runnable run;

		public LearnLink(String text, Runnable run) {
			this.text = text;
			this.run = run;
		}
	}

	/** A file that was opened. */
	static final class Recent {
		private final File file;
		private final long openedAt;

		/** @param openedAt when, in milliseconds; 0 if it isn't known */
		Recent(File file, long openedAt) {
			this.file = file;
			this.openedAt = openedAt;
		}

		File getFile() {
			return file;
		}

		long getOpenedAt() {
			return openedAt;
		}
	}

	/** What the main window does for the page. */
	interface Actions {
		void newNetwork();

		void openFile();

		/** @return the menu of what plug-ins can create; its last entry leads to more plug-ins */
		JPopupMenu otherKinds();

		/** @return the recent files, the last one first */
		List<Recent> recentFiles();

		void openRecent(File file);

		void removeRecent(File file);

		void openExample(Example example);

		void allExamples();

		void gallery();

		void firstNetwork();

		void whatsNew();
	}

	private final transient Actions actions;
	private final transient List<Example> examples;
	/** The cards and the links of the left column. The first card is the main one. */
	private final transient List<Choice> choices;
	private final transient List<LearnLink> links;
	private final ResourceBundle words;
	private final Locale locale;
	private final Body body = new Body();
	private final JScrollPane scroll = new JScrollPane(body);
	/** Below the page, so it stays in sight; it is part of the page only while it has something to say (#4558). */
	private final StatusLine news;
	private transient SwingWorker<Set<File>, Void> check;

	/** @param examples the app's own examples; may be empty */
	StartPage(List<Example> examples, Actions actions, ResourceBundle words, Locale locale) {
		this(words.getString("startTab"), coreChoices(actions, words), Arrays.asList(
				new LearnLink(words.getString("startFirstNetwork"), actions::firstNetwork),
				new LearnLink(words.getString("startWhatsNew"), actions::whatsNew)), examples, actions, words, locale);
	}

	/**
	 * A plug-in's page, laid out as the start page is: its cards and links at the left, and its examples in pictures at the
	 * right, under <i>All examples…</i>, which shows every list. Without examples it offers the online gallery.
	 *
	 * @param name     the page's name for a screen reader, such as the title of its window
	 * @param choices  the cards, the main one first
	 * @param links    pages to learn from
	 * @param examples the plug-in's examples folder; its {@code examples.json} says what is shown, the first six of them
	 * @param frame    the window that opens them
	 */
	public StartPage(String name, List<Choice> choices, List<LearnLink> links, File examples, UnBBayesFrame frame) {
		this(name, choices, links, ExampleLibrary.read(examples, Collections.<String> emptyList(),
				ResourceController.newInstance().getDefaultLocale()), pluginActions(frame),
				ResourceController.newInstance().getBundle(unbbayes.gui.resources.GuiResources.class.getName()),
				ResourceController.newInstance().getDefaultLocale());
	}

	private StartPage(String name, List<Choice> choices, List<LearnLink> links, List<Example> examples, Actions actions,
			ResourceBundle words, Locale locale) {
		super(new java.awt.BorderLayout());
		this.choices = choices;
		this.links = links;
		this.examples = examples.subList(0, Math.min(EXAMPLES, examples.size()));
		this.actions = actions;
		this.words = words;
		this.locale = locale;
		setFocusable(true); // the keys come here when the tab is chosen, and Tab goes on to the first card
		getAccessibleContext().setAccessibleName(name);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.getVerticalScrollBar().setUnitIncrement(16);
		add(scroll);
		news = new StatusLine(words);
		news.setName("startNews"); // the same in every language, for tests and picture scenarios
		setNews(null, null, null);
		add(news, java.awt.BorderLayout.SOUTH);
		refresh();
	}

	private static List<Choice> coreChoices(Actions actions, ResourceBundle words) {
		return Arrays.asList(
				new Choice("file-plus", words.getString("startNewNetwork"), words.getString("startNewNetworkLine"),
						actions::newNetwork),
				new Choice("folder-open", words.getString("startOpenFile"), words.getString("startOpenFileLine"),
						actions::openFile),
				new Choice("puzzle", words.getString("startOtherKinds"), words.getString("startOtherKindsLine"),
						(Consumer<JComponent>) card -> actions.otherKinds().show(card, 0, card.getHeight())));
	}

	/** What a plug-in's page asks of the window: its cards and links do the rest, and it has no recent files. */
	private static Actions pluginActions(UnBBayesFrame frame) {
		return new Actions() {
			public void newNetwork() {
			}

			public void openFile() {
			}

			public JPopupMenu otherKinds() {
				return new JPopupMenu();
			}

			public List<Recent> recentFiles() {
				return Collections.emptyList();
			}

			public void openRecent(File file) {
			}

			public void removeRecent(File file) {
			}

			public void openExample(Example example) {
				frame.openExample(example);
			}

			public void allExamples() {
				frame.showExamples();
			}

			public void gallery() {
				frame.showGallery();
			}

			public void firstNetwork() {
			}

			public void whatsNew() {
			}
		};
	}

	/** Gives the keys to the main card, as for a page that has just opened. */
	public void focusFirst() {
		if (!body.start.isEmpty()) {
			body.start.get(0).requestFocusInWindow();
		}
	}

	/**
	 * Says something in the line at the bottom of the page, with a link for what there is to do about it (#4558). The line says <i>Ready</i> again
	 * when the link is used.
	 *
	 * @param message the text; null or empty for <i>Ready</i>
	 * @param label   what the link says
	 * @param run     what it does, on the interface thread
	 */
	void setNews(String message, String label, Runnable run) {
		boolean has = message != null && !message.isEmpty();
		if (has) {
			news.setText(message, label, () -> {
				setNews(null, null, null);
				run.run();
			});
		} else {
			news.setText(words.getString("statusReadyLabel"));
		}
		revalidate();
		repaint();
	}

	/** Coming to the front, it looks for the recent files again. */
	@Override
	public void setVisible(boolean visible) {
		boolean comes = visible && !isVisible();
		super.setVisible(visible);
		if (comes) {
			refresh();
		}
	}

	/** Makes the page again with the recent files of now, and looks in the background which of them are gone. */
	final void refresh() {
		body.fill();
		if (check != null) {
			check.cancel(false);
		}
		List<File> files = new ArrayList<File>();
		for (RecentRow row : body.recent) {
			files.add(row.file);
		}
		if (files.isEmpty()) {
			return;
		}
		check = new SwingWorker<Set<File>, Void>() {
			@Override
			protected Set<File> doInBackground() {
				Set<File> gone = new HashSet<File>();
				for (File file : files) {
					if (!file.exists()) {
						gone.add(file);
					}
				}
				return gone;
			}

			@Override
			protected void done() {
				if (isCancelled()) {
					return;
				}
				try {
					body.showGone(get());
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				} catch (ExecutionException e) {
					unbbayes.util.Debug.println(StartPage.class, "Could not look for the recent files", e);
				}
			}
		};
		check.execute();
	}

	/**
	 * @return the day as the page writes it: <i>Today</i>, <i>Yesterday</i>, <i>Dec 18</i>, with the year if it is another one;
	 *         empty if it isn't known
	 */
	static String day(long time, LocalDate today, ZoneId zone, ResourceBundle words, Locale locale) {
		if (time <= 0) {
			return "";
		}
		LocalDate day = Instant.ofEpochMilli(time).atZone(zone).toLocalDate();
		if (!day.isBefore(today)) {
			return words.getString("startToday"); // also after the computer's clock was set back
		}
		if (day.equals(today.minusDays(1))) {
			return words.getString("startYesterday");
		}
		String pattern = words.getString(day.getYear() == today.getYear() ? "startDay" : "startDayAndYear");
		return DateTimeFormatter.ofPattern(pattern, locale).format(day).replace(".", ""); // Java writes "18 dez."
	}

	/** @return the text in lines that fit the width; a word that is wider has a line of its own */
	static List<String> wrap(FontMetrics metrics, String text, int width) {
		List<String> lines = new ArrayList<String>();
		String line = "";
		for (String word : text.trim().split("\\s+")) {
			String longer = line.isEmpty() ? word : line + " " + word;
			if (!line.isEmpty() && metrics.stringWidth(longer) > width) {
				lines.add(line);
				line = word;
			} else {
				line = longer;
			}
		}
		lines.add(line);
		return lines;
	}

	/** @return the text, cut in the middle if it is wider: versions of a file often differ only at the end */
	static String cut(FontMetrics metrics, String text, int width) {
		String cut = text;
		for (int keep = text.length() - 1; keep > 1 && metrics.stringWidth(cut) > width; keep--) {
			int end = keep / 2;
			cut = text.substring(0, keep - end) + "\u2026" + text.substring(text.length() - end);
		}
		return cut;
	}

	private static int scaled(int pixels) {
		return UIScale.scale(pixels);
	}

	/** Everything on the page, in one row of parts so that the arrows go through all of them. */
	private class Body extends PartRow implements LayoutManager, Scrollable {

		private static final long serialVersionUID = 1L;

		private final List<Card> start = new ArrayList<Card>();
		private final List<RecentRow> recent = new ArrayList<RecentRow>();
		private final List<Link> learn = new ArrayList<Link>();
		private final List<Card> cards = new ArrayList<Card>();
		private Heading startHeading, recentHeading, learnHeading, examplesHeading;
		private JLabel none;
		private Link all;

		Body() {
			super(null);
			setLayout(this);
			onArrow(KeyEvent.VK_UP, -1);
			onArrow(KeyEvent.VK_DOWN, 1);
		}

		private void onArrow(int key, int step) {
			String name = "startPage" + step;
			getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(key, 0), name);
			getActionMap().put(name, new AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(ActionEvent e) {
					PartButton next = neighbour(step);
					if (next != null) {
						next.requestFocusInWindow();
					}
				}
			});
		}

		private void fill() {
			removeAll();
			start.clear();
			recent.clear();
			learn.clear();
			cards.clear();
			startHeading = heading("startHeading");
			for (Choice choice : choices) {
				Card card = put(new Card(choice.icon, choice.name, "", choice.line, start.isEmpty(), null));
				card.addActionListener(e -> choice.run.accept(card));
				start.add(card);
			}
			List<Recent> files = actions.recentFiles();
			recentHeading = files.isEmpty() ? null : heading("startRecent");
			for (Recent file : files.subList(0, Math.min(RECENT, files.size()))) {
				RecentRow row = put(new RecentRow(file));
				put(row.remove);
				recent.add(row);
			}
			learnHeading = links.isEmpty() ? null : heading("startLearn");
			for (LearnLink link : links) {
				learn.add(put(new Link(link.text, AccessibleRole.HYPERLINK, link.run)));
			}
			examplesHeading = heading("startTryExample");
			none = null;
			if (examples.isEmpty()) {
				none = new Words(words.getString("exampleNoneTitle"), Font.PLAIN, 12.5f);
				add(none);
				all = put(new Link(words.getString("fileOpenFromGallery"), AccessibleRole.PUSH_BUTTON, actions::gallery));
			} else {
				all = put(new Link(words.getString("startAll"), AccessibleRole.PUSH_BUTTON, actions::allExamples));
				for (Example example : examples) {
					String nodes = !example.getSize().isEmpty() ? example.getSize() : example.getNodes() <= 0 ? ""
							: MessageFormat.format(words.getString("startNodes"), example.getNodes());
					Card card = put(new Card(null, example.getName(), nodes, example.getDescription(), false,
							() -> actions.openExample(example)));
					card.picture = example.getPicture();
					cards.add(card);
				}
			}
			revalidate();
			repaint();
		}

		private Heading heading(String key) {
			Heading heading = new Heading(words.getString(key));
			add(heading);
			return heading;
		}

		private <T extends PartButton> T put(T part) {
			add(part);
			part.addFocusListener(new FocusAdapter() {
				@Override
				public void focusGained(FocusEvent e) {
					Rectangle bounds = part.getBounds();
					bounds.grow(scaled(ROOM), scaled(ROOM)); // with its outline
					scrollRectToVisible(bounds);
				}
			});
			return part;
		}

		private void showGone(Set<File> gone) {
			for (RecentRow row : recent) {
				row.setGone(gone.contains(row.file));
			}
			revalidate();
			repaint();
		}

		@Override
		protected void paintComponent(Graphics g) {
			g.setColor(CanvasPalette.current().canvas());
			g.fillRect(0, 0, getWidth(), getHeight());
		}

		/** Puts everything in its place for this width, or only measures. @return the height */
		private int arrange(int width, boolean place) {
			int room = width - 2 * scaled(MARGIN);
			int right = Math.min(scaled(RIGHT), room - scaled(LEFT) - scaled(BETWEEN));
			boolean beside = right >= scaled(TWO_COLUMNS);
			int left = beside ? scaled(LEFT) : Math.min(room, scaled(RIGHT));
			right = beside ? right : left;
			int x = Math.max(scaled(MARGIN), (width - left - (beside ? scaled(BETWEEN) + right : 0)) / 2);
			int end = left(x, left, scaled(TOP), place);
			int other = right(beside ? x + left + scaled(BETWEEN) : x, right, beside ? scaled(TOP) : end + scaled(28), place);
			return Math.max(end, other) + scaled(MARGIN);
		}

		private int left(int x, int width, int y, boolean place) {
			y = put(startHeading, x, y, width, place) + scaled(12);
			for (Card card : start) {
				int height = card.heightFor(width);
				put(card, x, y, width, height, place);
				y += height + scaled(8);
			}
			y += scaled(20);
			if (recentHeading != null) {
				y = put(recentHeading, x, y, width, place) + scaled(8);
				for (RecentRow row : recent) {
					int side = scaled(ROW_SIDE), height = row.getPreferredSize().height;
					int link = row.gone ? row.remove.getPreferredSize().width : 0;
					put(row, x - side, y, width + 2 * side - link, height, place);
					put(row.remove, x + width + scaled(Link.SIDE) - link, y, link, height, place); // ends where the days end
					y += height;
				}
				y += scaled(28);
			}
			if (learnHeading != null) {
				y = put(learnHeading, x, y, width, place) + scaled(4);
			}
			for (Link link : learn) {
				y = put(link, x - scaled(Link.SIDE), y, width + scaled(Link.SIDE), place);
			}
			return y;
		}

		private int right(int x, int width, int y, boolean place) {
			Dimension link = all.getPreferredSize();
			int height = Math.max(link.height, examplesHeading.getPreferredSize().height);
			int below = put(examplesHeading, x, y, width, place) + scaled(12);
			if (none != null) {
				below = put(none, x, below, width, place) + scaled(4);
				return put(all, x - scaled(Link.SIDE), below, width, place);
			}
			put(all, x + width + scaled(Link.SIDE) - link.width, below - scaled(12) - (height + link.height) / 2
					+ (height - examplesHeading.getPreferredSize().height) / 2, link.width, link.height, place);
			int columns = width >= scaled(THREE_COLUMNS) ? 3 : width >= scaled(TWO_COLUMNS) ? 2 : 1;
			int gap = scaled(GRID_GAP), wide = (width - (columns - 1) * gap) / columns;
			for (int first = 0; first < cards.size(); first += columns) {
				List<Card> line = cards.subList(first, Math.min(cards.size(), first + columns));
				int high = 0;
				boolean pictures = line.stream().anyMatch(card -> card.picture != null);
				for (Card card : line) {
					card.pictureRoom = pictures; // so that the names of a row stand in one line
					high = Math.max(high, card.heightFor(wide));
				}
				for (int i = 0; i < line.size(); i++) {
					put(line.get(i), x + i * (wide + gap), below, wide, high, place);
				}
				below += high + gap;
			}
			return below - gap;
		}

		/** @return where it ends */
		private int put(Component part, int x, int y, int width, boolean place) {
			Dimension size = part.getPreferredSize();
			put(part, x, y, Math.min(width, size.width), size.height, place);
			return y + size.height;
		}

		private void put(Component part, int x, int y, int width, int height, boolean place) {
			if (place) {
				part.setBounds(x, y, width, height);
			}
		}

		@Override
		public void layoutContainer(Container parent) {
			arrange(getWidth(), true);
		}

		@Override
		public Dimension preferredLayoutSize(Container parent) {
			int width = scroll == null || scroll.getViewport().getWidth() == 0
					? scaled(LEFT + BETWEEN + RIGHT + 2 * MARGIN) : scroll.getViewport().getWidth();
			return new Dimension(width, arrange(width, false));
		}

		@Override
		public Dimension minimumLayoutSize(Container parent) {
			return new Dimension(0, 0);
		}

		@Override
		public void addLayoutComponent(String name, Component c) {
			// the lists are enough
		}

		@Override
		public void removeLayoutComponent(Component c) {
			// the lists are enough
		}

		@Override
		public Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
			return scaled(16);
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
			return visible.height;
		}

		@Override
		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight() {
			return getParent() != null && getParent().getHeight() > getPreferredSize().height;
		}
	}

	/** Words in the palette's colours, also after a change of theme. */
	private static class Words extends JLabel {

		private static final long serialVersionUID = 1L;

		private final int style;
		private final float size;

		Words(String text, int style, float size) {
			super(text);
			this.style = style;
			this.size = size;
			updateUI();
		}

		@Override
		public void updateUI() {
			super.updateUI();
			if (size > 0) { // 0 while the constructor above calls this
				setFont(PartButton.font(style, size));
				setForeground(CanvasPalette.current().text());
			}
		}
	}

	private static class Heading extends Words {

		private static final long serialVersionUID = 1L;

		Heading(String text) {
			super(text, Font.BOLD, 13.5f);
		}
	}

	/** A box with a shape, a name, something at its right end and a line about it, which wraps. */
	private static class Card extends PartButton {

		private static final long serialVersionUID = 1L;

		private static final int SIDE = 14, ABOVE = 11, LINE_GAP = 2, SHAPE_GAP = 12;
		/** How high the small picture is at 100%, and the room below it. */
		private static final int PICTURE_HEIGHT = 185, PICTURE_GAP = 9;

		private transient ExamplePicture picture;
		/** Whether the card keeps room for a picture above its name: its row has one. */
		private boolean pictureRoom;

		private final String name, count, line;
		private final boolean main;

		Card(String shape, String name, String count, String line, boolean main, Runnable action) {
			super(name, shape == null ? null : SvgIcons.lucide(shape), 12.5f, SIDE, ABOVE, AccessibleRole.PUSH_BUTTON);
			this.name = name;
			this.count = count;
			this.line = line;
			this.main = main;
			setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			getAccessibleContext().setAccessibleName(name);
			getAccessibleContext().setAccessibleDescription(count.isEmpty() ? line : line + " " + count);
			if (action != null) {
				addActionListener(e -> action.run());
			}
		}

		private FontMetrics nameMetrics() {
			return getFontMetrics(font(Font.BOLD, 12.5f));
		}

		private FontMetrics lineMetrics() {
			return getFontMetrics(font(Font.PLAIN, 11.5f));
		}

		private int textAt() {
			Icon shape = getIcon();
			return scaled(SIDE) + (shape == null ? 0 : shape.getIconWidth() + scaled(SHAPE_GAP));
		}

		private List<String> nameLines(int width) {
			int beside = count.isEmpty() ? 0 : lineMetrics().stringWidth(count) + scaled(8);
			return wrap(nameMetrics(), name, width - textAt() - scaled(SIDE) - beside);
		}

		private List<String> lines(int width) {
			return line.isEmpty() ? new ArrayList<String>() : wrap(lineMetrics(), line, width - textAt() - scaled(SIDE));
		}

		private int textTop() {
			return scaled(ABOVE) + (pictureRoom ? scaled(PICTURE_HEIGHT) + scaled(PICTURE_GAP) : 0);
		}

		int heightFor(int width) {
			return textTop() - scaled(ABOVE) + 2 * scaled(ABOVE) + scaled(LINE_GAP) + nameLines(width).size() * nameMetrics().getHeight()
					+ lines(width).size() * lineMetrics().getHeight();
		}

		@Override
		void paintState(Graphics2D g, CanvasPalette palette) {
			paintBox(g, isHovered() ? palette.selectionFill() : palette.nodeFill(),
					main ? palette.accent() : palette.controlOutline(), 9);
		}

		@Override
		Color wordColor(CanvasPalette palette) {
			return palette.text();
		}

		/** The box; the words follow in {@link #paintAfter}, because they are more than one line. */
		@Override
		String shownWord() {
			return null;
		}

		@Override
		public Icon getIcon() {
			return painting ? null : super.getIcon();
		}

		private boolean painting;

		@Override
		protected void paintComponent(Graphics g) {
			painting = true; // the shape stands at the left, not in the middle
			try {
				super.paintComponent(g);
			} finally {
				painting = false;
			}
		}

		private void paintPicture(Graphics2D g, CanvasPalette palette) {
			int side = scaled(SIDE); // the name starts where the picture does
			java.awt.geom.Rectangle2D area = new java.awt.geom.Rectangle2D.Double(side, scaled(ABOVE), getWidth() - 2 * side,
					scaled(PICTURE_HEIGHT));
			Graphics2D to = (Graphics2D) g.create();
			to.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
			to.setColor(palette.canvas());
			to.fill(new java.awt.geom.RoundRectangle2D.Double(area.getX(), area.getY(), area.getWidth(), area.getHeight(),
					scaled(10), scaled(10)));
			if (picture != null) {
				picture.paint(to, area, palette);
			}
			to.dispose();
		}

		@Override
		void paintAfter(Graphics2D g, CanvasPalette palette) {
			painting = false;
			if (getIcon() != null) {
				getIcon().paintIcon(this, g, scaled(SIDE), (getHeight() - getIcon().getIconHeight()) / 2);
			}
			if (pictureRoom) {
				paintPicture(g, palette);
			}
			int x = textAt(), y = textTop();
			FontMetrics names = nameMetrics(), texts = lineMetrics();
			g.setColor(palette.text());
			g.setFont(names.getFont());
			int first = y + names.getAscent();
			for (String part : nameLines(getWidth())) {
				com.formdev.flatlaf.ui.FlatUIUtils.drawString(this, g, part, x, y + names.getAscent());
				y += names.getHeight();
			}
			y += scaled(LINE_GAP);
			g.setColor(palette.mutedText());
			g.setFont(texts.getFont());
			com.formdev.flatlaf.ui.FlatUIUtils.drawString(this, g, count,
					getWidth() - scaled(SIDE) - texts.stringWidth(count), first);
			for (String part : lines(getWidth())) {
				com.formdev.flatlaf.ui.FlatUIUtils.drawString(this, g, part, x, y + texts.getAscent());
				y += texts.getHeight();
			}
		}
	}

	/** Words in the link's colour. */
	static class Link extends PartButton {

		private static final long serialVersionUID = 1L;

		static final int SIDE = 6;

		Link(String word, AccessibleRole role, Runnable action) {
			super(word, null, 12.5f, SIDE, 4, role);
			setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			addActionListener(e -> action.run());
		}

		/** Never bold, so it needs no room for that, which would move it away from the edge. */
		@Override
		public Dimension getPreferredSize() {
			return new Dimension(drawnMetrics().stringWidth(getText()) + 2 * scaled(SIDE),
					super.getPreferredSize().height);
		}

		@Override
		void paintState(Graphics2D g, CanvasPalette palette) {
			if (isHovered()) {
				g.setColor(palette.accent());
				int width = drawnMetrics().stringWidth(getText());
				g.fillRect((getWidth() - width) / 2, getHeight() - scaled(4), width, Math.max(1, scaled(1)));
			}
		}

		@Override
		Color wordColor(CanvasPalette palette) {
			return palette.accent();
		}
	}

	/** A recent file: its name, and the day at the right end. One that is gone is off, with a link that removes it. */
	private class RecentRow extends PartButton {

		private static final long serialVersionUID = 1L;

		private final File file;
		private final String day;
		private final Link remove;
		private boolean gone;

		RecentRow(Recent recent) {
			super(recent.getFile().getName(), SvgIcons.lucide("folder"), 12.5f, ROW_SIDE, 5, AccessibleRole.PUSH_BUTTON);
			file = recent.getFile();
			day = day(recent.getOpenedAt(), LocalDate.now(), ZoneId.systemDefault(), words, locale);
			setToolTipText(file.getAbsolutePath()); // all of it, because a long name is cut in the middle
			addActionListener(e -> actions.openRecent(file));
			remove = new Link(words.getString("startRemove"), AccessibleRole.PUSH_BUTTON, () -> {
				actions.removeRecent(file);
				StartPage.this.requestFocusInWindow(); // the link that had it goes away
				refresh();
			});
			remove.getAccessibleContext().setAccessibleName(
					MessageFormat.format(words.getString("startRemoveName"), file.getName()));
			setGone(false);
		}

		private void setGone(boolean value) {
			gone = value;
			setEnabled(!value);
			remove.setVisible(value);
			getAccessibleContext().setAccessibleName(value
					? MessageFormat.format(words.getString("startGone"), file.getName())
					: day.isEmpty() ? file.getName() : file.getName() + ", " + day);
		}

		private int dayWidth() {
			return day.isEmpty() || gone ? 0 : getFontMetrics(font(Font.PLAIN, 11.5f)).stringWidth(day) + scaled(10);
		}

		@Override
		String shownWord() {
			int room = getWidth() - 2 * scaled(ROW_SIDE) - getIcon().getIconWidth() - scaled(gap()) - dayWidth();
			return getWidth() == 0 ? getText() : cut(drawnMetrics(), getText(), room);
		}

		@Override
		int gap() {
			return 8;
		}

		@Override
		void paintState(Graphics2D g, CanvasPalette palette) {
			if (isHovered()) {
				paintBox(g, palette.selectionFill(), null, 6);
			}
		}

		@Override
		void paintAfter(Graphics2D g, CanvasPalette palette) {
			if (dayWidth() > 0) {
				g.setFont(font(Font.PLAIN, 11.5f));
				g.setColor(palette.mutedText());
				FontMetrics metrics = g.getFontMetrics();
				com.formdev.flatlaf.ui.FlatUIUtils.drawString(this, g, day,
						getWidth() - scaled(ROW_SIDE) - metrics.stringWidth(day),
						(getHeight() - metrics.getHeight()) / 2 + metrics.getAscent());
			}
		}

		@Override
		Color wordColor(CanvasPalette palette) {
			return palette.text();
		}
	}
}
