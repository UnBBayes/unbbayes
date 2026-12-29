package unbbayes.gui.plugins;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.ContainerOrderFocusTraversalPolicy;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import javax.swing.AbstractAction;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.ScrollPaneConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.plugins.PluginListPanel.View;
import unbbayes.gui.plugins.PluginWords.Action;
import unbbayes.gui.plugins.PluginWords.Question;
import unbbayes.util.DocsLinks;
import unbbayes.util.extension.install.PluginEntry;
import unbbayes.util.extension.install.PluginEntry.State;
import unbbayes.util.extension.install.PluginShelf;
import unbbayes.util.extension.install.WaitingChange;

/**
 * The plug-in manager without its window, so that tests can use all of it: the two views and the search on top, the list, and the foot.
 * Everything that it knows comes from the {@link PluginShelf}, and every sentence from {@link PluginWords}.
 */
final class PluginManagerPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	/** What the window around it does. */
	interface Host {

		/** Asks something. The focus is on <i>Cancel</i>. @return whether the user wants it */
		boolean ask(Question question);

		void close();

		/**
		 * Closes UnBBayes, after the question about unsaved work, and starts it again if it can.
		 * @param before done after that question; null if there is nothing to do
		 */
		void restart(Step before);

		/** @return whether UnBBayes can start itself again */
		boolean canStartAgain();

		void openFolder(File folder);

		/** Shows a page in the browser. */
		void browse(URI page);
	}

	/** Something with files that is done just before the restart. */
	interface Step {

		void run() throws IOException;
	}

	private final transient PluginShelf shelf;
	private final transient PluginWords words;
	private final transient Host host;
	private final PluginListPanel list;
	private final PluginPagePanel page;
	/** back to the list; only shown on a page */
	private final JButton back = PluginLook.link("");
	private final JScrollPane scroll;
	private final JTextField search = new JTextField(18);
	private final JToggleButton installed;
	private final JToggleButton more;
	private final JButton cross;
	private final JButton folder;
	private final FlowText said = new FlowText();
	private final JButton later;
	private final JButton last = PluginLook.button("");
	private boolean waits;
	/** where the user was in the list; null while the list is shown */
	private transient PluginListPanel.Place left;
	private java.awt.Point leftAt;

	PluginManagerPanel(PluginShelf shelf, Locale language, Host host) {
		super(new BorderLayout());
		this.shelf = shelf;
		this.words = new PluginWords(language);
		this.host = host;
		words.setCanStartAgain(host.canStartAgain());
		setOpaque(false);
		list = new PluginListPanel(shelf, words, this::press, () -> {
			search.setText("");
			search.requestFocusInWindow();
		});
		list.addPropertyChangeListener(PluginListPanel.FOCUS_LOST, e -> (waits && last.isEnabled() ? last : search).requestFocusInWindow());
		page = new PluginPagePanel(shelf, words, this::press, host::openFolder);
		back.setName("back");
		back.setIcon(new PluginLook.Back());
		back.setIconTextGap(PluginSizes.px(5));
		back.putClientProperty("FlatLaf.style", back.getClientProperty("FlatLaf.style") + ";font:bold");
		back.setVisible(false);
		back.addActionListener(e -> goBack());
		installed = view(View.INSTALLED, "installed");
		more = view(View.MORE, "more");
		ButtonGroup views = new ButtonGroup();
		views.add(installed);
		views.add(more);
		cross = new JButton("\u00d7");
		cross.setName("cross");
		cross.putClientProperty("JButton.buttonType", "borderless");
		cross.putClientProperty("FlatLaf.style", "font:+6");
		cross.setMargin(new Insets(0, 4, 0, 4));
		cross.setToolTipText(words.get("close"));
		cross.getAccessibleContext().setAccessibleName(words.get("close"));
		cross.addActionListener(e -> host.close());
		folder = PluginLook.link(words.get("openFolder"));
		folder.setName("openFolder");
		folder.addActionListener(e -> host.openFolder(shelf.getFolder()));
		said.setName("said");
		later = PluginLook.button(words.get("later"));
		later.setName("later");
		later.addActionListener(e -> host.close());
		last.setName("last");
		last.addActionListener(e -> {
			if (waits) {
				host.restart(null);
			} else {
				host.close();
			}
		});
		scroll = new JScrollPane(list, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.putClientProperty("JScrollPane.smoothScrolling", true);
		add(new Head(), BorderLayout.NORTH);
		add(scroll, BorderLayout.CENTER);
		add(new Foot(), BorderLayout.SOUTH);
		prepareSearch();
		setFocusCycleRoot(true);
		setFocusTraversalPolicy(new Order());
		getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "escape");
		getActionMap().put("escape", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				escape();
			}
		});
		installed.setSelected(true);
		shelf.setListener(this::update);
		show(View.INSTALLED);
	}

	/** Shows the page of a plug-in in the place of the list. */
	void open(PluginEntry entry) {
		if (left == null) {
			leftAt = scroll.getViewport().getViewPosition();
			left = list.getPlace(entry);
		}
		page.open(entry);
		back.setText(words.get(list.getView() == View.INSTALLED ? "installed" : "more"));
		showList(false);
		scroll.setViewportView(page);
		scroll.getViewport().setViewPosition(new java.awt.Point());
		update();
		page.focusTitle();
	}

	/** Back to the same row, at the same place, with the same search. */
	private void goBack() {
		PluginListPanel.Place place = left;
		left = null;
		showList(true);
		scroll.setViewportView(list);
		update();
		scroll.validate();
		scroll.getViewport().setViewPosition(leftAt);
		if (!list.goBackTo(place)) {
			search.requestFocusInWindow();
		}
	}

	private void showList(boolean isList) {
		for (JComponent each : new JComponent[] { installed, more, search }) {
			each.setVisible(isList);
		}
		back.setVisible(!isList);
		back.getParent().revalidate();
		back.getParent().repaint();
	}

	/** A page goes back to the list. There, the search clears first, then the window closes; nothing happens while something is downloaded. */
	private void escape() {
		if (left != null) {
			goBack();
		} else if (!search.getText().isEmpty()) {
			search.setText("");
		} else if (shelf.getBatch().isEmpty()) {
			host.close();
		}
	}

	private JToggleButton view(View view, String key) {
		JToggleButton button = new JToggleButton(words.get(key)) {
			private static final long serialVersionUID = 1L;

			@Override
			protected void paintComponent(Graphics g) {
				if (isSelected()) {
					PluginLook.box(g, this, CanvasPalette.current().nodeFill(), CanvasPalette.current().outline(), 7);
				}
				setForeground(isSelected() ? CanvasPalette.current().text() : CanvasPalette.current().mutedText());
				super.paintComponent(g);
				if (isFocusOwner()) {
					PluginLook.box(g, this, null, CanvasPalette.current().accent(), 7);
				}
			}
		};
		button.setName("view." + view);
		button.setContentAreaFilled(false);
		button.setBorderPainted(false);
		button.setFocusPainted(false);
		button.setBorder(BorderFactory.createEmptyBorder()); // the head gives it its room
		button.addActionListener(e -> show(view));
		for (String key2 : new String[] { "LEFT", "RIGHT" }) { // the two are one stop for the Tab key
			button.getInputMap().put(KeyStroke.getKeyStroke(key2), "other");
		}
		button.getActionMap().put("other", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				JToggleButton other = button == installed ? more : installed;
				other.doClick(0);
				other.requestFocusInWindow();
			}
		});
		return button;
	}

	private void prepareSearch() {
		search.setName("search");
		search.putClientProperty("JTextField.placeholderText", words.get("search"));
		search.putClientProperty("JTextField.showClearButton", true);
		search.getAccessibleContext().setAccessibleName(words.get("search"));
		search.putClientProperty("JTextField.leadingIcon", PluginLook.icon("search", 16, CanvasPalette::mutedText));
		search.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				look();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				look();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				look();
			}
		});
	}

	private void look() {
		list.setSearch(search.getText());
		scroll.getViewport().setViewPosition(new java.awt.Point());
	}

	/** Shows one of the two views, from its top. */
	void show(View view) {
		installed.setSelected(view == View.INSTALLED);
		more.setSelected(view == View.MORE);
		for (JToggleButton each : new JToggleButton[] { installed, more }) {
			each.setFocusable(each.isSelected());
			each.setFont(PluginSizes.font(13, each.isSelected() ? Font.BOLD : Font.PLAIN));
		}
		list.setView(view);
		scroll.getViewport().setViewPosition(new java.awt.Point());
		update();
	}

	JTextField getSearch() {
		return search;
	}

	/** Shows what is so now. */
	void update() {
		list.update();
		if (left != null) {
			page.update();
		}
		// then the box has the button for the restart, and says why
		boolean hasBox = left == null && shelf.getBlocked() == PluginShelf.Blocked.UNFINISHED || shelf.getBlocked() == PluginShelf.Blocked.UNREADABLE;
		String waiting = shelf.getBatch().isEmpty() && !hasBox ? words.waiting(shelf) : null;
		waits = waiting != null;
		said.clear();
		if (waits) {
			boolean hasToWait = shelf.isAnotherOpen();
			said.add(waiting + (hasToWait ? " " + words.get("closeOther") : host.canStartAgain() ? "" : " " + words.get("startAgain")), 13, false,
					CanvasPalette::text, 0);
			if (hasToWait && last.isFocusOwner()) {
				later.requestFocusInWindow();
			}
			last.setEnabled(!hasToWait); // the next start couldn't change anything either
			last.setToolTipText(hasToWait ? words.get("closeOther") : null);
			last.setText(words.get(host.canStartAgain() ? "restart" : "quit"));
			PluginLook.main(last);
		} else {
			said.add(left == null ? words.foot(shelf) : words.footOfPage(shelf), 12, false, CanvasPalette::mutedText, 0);
			last.setText(words.get("close"));
			last.setEnabled(true);
			last.setToolTipText(null);
			PluginLook.plain(last);
		}
		later.setVisible(waits);
		if (waits && folder.isFocusOwner()) {
			(last.isEnabled() ? last : later).requestFocusInWindow();
		}
		folder.setVisible(!waits); // the strip needs the room
		last.getParent().revalidate();
		last.getParent().repaint();
	}

	/** Does what a button says. */
	private void press(Action action, PluginEntry entry) {
		switch (action) {
		case UPDATE:
		case INSTALL:
		case REPLACE:
		case TRY_AGAIN: // something that it stops can have come since
			Question question = words.ask(entry);
			if (question == null || host.ask(question)) {
				if (action == Action.TRY_AGAIN) {
					shelf.getAgain(Collections.singletonList(entry));
				} else {
					shelf.get(Collections.singletonList(entry));
				}
			}
			break;
		case UPDATE_ALL:
			shelf.getAll();
			break;
		case REMOVE:
			Question others = words.ask(shelf.getRemovedWith(entry));
			if (others == null || host.ask(others)) {
				shelf.remove(entry);
			}
			break;
		case UNDO:
			shelf.undo(entry);
			break;
		case CANCEL:
			shelf.cancel();
			break;
		case CHECK_AGAIN:
			shelf.check();
			break;
		case TRY_ALL_AGAIN:
			List<PluginEntry> again = new ArrayList<PluginEntry>(shelf.getFailed());
			if (again.isEmpty()) { // then the box is about the last start
				shelf.in(State.NOT_CHANGED).stream().filter(each -> each.getNotChanged() == WaitingChange.Failure.NOT_READY).forEach(again::add);
			}
			shelf.getAgain(again);
			break;
		case GIVE_UP:
			shelf.giveUp(Collections.singletonList(entry));
			break;
		case GIVE_UP_ALL:
			shelf.giveUp(shelf.in(State.NOT_CHANGED));
			break;
		case TELL_US:
			host.browse(PluginReport.getAddress(PluginWords.getWrong(shelf), shelf.getUnBBayes()));
			break;
		case RESTART:
			host.restart(null);
			break;
		case PUT_ASIDE:
			host.restart(shelf::putAside);
			break;
		case RETRY:
			shelf.retry();
			break;
		case DOWNLOAD_PAGE:
			host.browse(DocsLinks.downloads(words.getLanguage()));
			break;
		case DETAILS:
			open(entry);
			break;
		case GO_BACK:
			shelf.remove(entry);
			break;
		case TUTORIAL:
			host.browse(DocsLinks.page(entry.getPage().getTutorial(words.getLanguage())));
			break;
		case HOW_TO:
			host.browse(DocsLinks.page(entry.getPage().getHowTo(words.getLanguage())));
			break;
		case ALL_CHANGES:
			host.browse(shelf.getFacts(entry).getAllChanges());
			break;
		case SHOW_FOLDER:
			host.openFolder(shelf.getFacts(entry).getFolder());
			break;
		case SHOW_KEPT:
			host.openFolder(new File(shelf.getLastChange(entry).kept()));
			break;
		case OPEN_FOLDER:
			host.openFolder(shelf.getFolder());
			break;
		default:
			throw new IllegalArgumentException(String.valueOf(action));
		}
	}

	@Override
	protected void paintComponent(Graphics g) {
		PluginLook.box(g, this, CanvasPalette.current().nodeFill(), null, 14);
	}

	/** The outline comes last, over the list. */
	@Override
	protected void paintChildren(Graphics g) {
		super.paintChildren(g);
		PluginLook.box(g, this, null, CanvasPalette.current().outline(), 14);
	}

	@Override
	public Insets getInsets() {
		return new Insets(1, 1, 1, 1);
	}

	/** The title, the two views and the search. */
	private final class Head extends JComponent {

		private static final long serialVersionUID = 1L;

		private final FlowText title = new FlowText().add(words.get("title"), 17, true, CanvasPalette::text, 0);

		private Head() {
			add(title);
			add(installed);
			add(more);
			add(search);
			add(back);
			add(cross);
		}

		@Override
		public Dimension getPreferredSize() {
			return new Dimension(PluginSizes.px(400), PluginSizes.px(90));
		}

		@Override
		public void doLayout() {
			int left = PluginSizes.px(21);
			Dimension size = title.getPreferredSize();
			title.setBounds(left, PluginSizes.px(14), size.width, size.height);
			int x = left + PluginSizes.px(3);
			for (JToggleButton each : new JToggleButton[] { installed, more }) {
				int width = each.getFontMetrics(PluginSizes.font(13, Font.BOLD)).stringWidth(each.getText()) + PluginSizes.px(27);
				each.setBounds(x, PluginSizes.px(49), width, PluginSizes.px(25));
				x += width;
			}
			int right = getWidth() - PluginSizes.px(21);
			int height = search.getPreferredSize().height;
			int width = Math.min(PluginSizes.px(216), right - x - PluginSizes.px(16));
			PluginLook.placeRight(cross, right + PluginSizes.px(8), PluginSizes.px(26));
			search.setBounds(right - width, PluginSizes.px(61) - height / 2, width, height);
			Dimension link = back.getPreferredSize();
			back.setBounds(left - back.getInsets().left, PluginSizes.px(61) - link.height / 2, link.width, link.height);
		}

		@Override
		protected void paintComponent(Graphics g) {
			CanvasPalette palette = CanvasPalette.current();
			int gap = PluginSizes.px(3);
			if (left == null) {
				PluginLook.box(g, installed.getX() - gap, installed.getY() - gap, installed.getWidth() + more.getWidth() + 2 * gap, installed.getHeight() + 2 * gap,
						palette.canvas(), palette.nodeBorder(), 10);
			}
			g.setColor(palette.divider());
			g.fillRect(0, getHeight() - 1, getWidth(), 1);
		}
	}

	/** What waits for the restart, and the way out. */
	private final class Foot extends JComponent {

		private static final long serialVersionUID = 1L;

		private Foot() {
			add(folder);
			add(said);
			add(later);
			add(last);
		}

		/** @return whether the folder's link has to go above the rest, because the text is large */
		private boolean isNarrow(int width) {
			return 2 * PluginSizes.px(21) + getLinkSize().width + getSaidWidth() + getButtonsWidth() + PluginSizes.px(20) > width;
		}

		/** @return nothing while changes wait, because the link isn't there then */
		private Dimension getLinkSize() {
			return waits ? new Dimension() : folder.getPreferredSize();
		}

		private int getSaidWidth() {
			return said.getPreferredSize().width + (waits ? PluginSizes.px(24) : 0);
		}

		private int getButtonsWidth() {
			return PluginSizes.px(16) + last.getPreferredSize().width + (waits ? later.getPreferredSize().width + PluginSizes.px(8) : 0);
		}

		@Override
		public Dimension getPreferredSize() {
			int width = getWidth() == 0 ? PluginSizes.px(960) : getWidth();
			if (!isNarrow(width)) {
				return new Dimension(width, PluginSizes.px(48));
			}
			int room = width - 2 * PluginSizes.px(21) - getButtonsWidth() - (waits ? PluginSizes.px(24) : 0);
			return new Dimension(width, Math.max(PluginSizes.px(48),
					PluginSizes.px(20) + getLinkSize().height + Math.max(last.getPreferredSize().height, said.getHeightFor(room))));
		}

		@Override
		public void doLayout() {
			int left = PluginSizes.px(21);
			int right = getWidth() - left;
			boolean isNarrow = isNarrow(getWidth());
			Dimension link = getLinkSize();
			int middle = getHeight() / 2;
			folder.setBounds(left, middle - link.height / 2, link.width, link.height);
			if (isNarrow && !waits) {
				folder.setLocation(left, PluginSizes.px(8));
				middle = (folder.getY() + link.height + getHeight()) / 2;
			}
			PluginLook.placeRight(last, right, middle);
			int x = last.getX();
			if (waits) {
				PluginLook.placeRight(later, x - PluginSizes.px(8), middle);
				x = later.getX();
			}
			x -= PluginSizes.px(16);
			int width = isNarrow ? x - left - (waits ? PluginSizes.px(24) : 0) : said.getPreferredSize().width;
			int height = said.getHeightFor(width);
			said.setBounds(x - width, middle - height / 2, width, height);
		}

		@Override
		protected void paintComponent(Graphics g) {
			g.setColor(CanvasPalette.current().divider());
			g.fillRect(0, 0, getWidth(), 1);
			if (waits) {
				int size = PluginSizes.px(16);
				PluginLook.icon("info", 16, CanvasPalette::accent).paintIcon(this, g, said.getX() - PluginSizes.px(24), said.getY() + (said.getHeight() - size) / 2);
			}
		}
	}

	/** Goes through what can be used, in the order of the design: the views, the search, the box, the cards, one row, and the foot. */
	private final class Order extends ContainerOrderFocusTraversalPolicy {

		private static final long serialVersionUID = 1L;

		@Override
		protected boolean accept(Component each) {
			return (each instanceof AbstractButton || each instanceof JTextComponent || each instanceof PluginTile) && super.accept(each);
		}

		@Override
		public Component getDefaultComponent(Container root) {
			return left == null ? search : back;
		}

		/** After the foot comes the cross, although it stands on top. */
		@Override
		public Component getComponentAfter(Container root, Component from) {
			if (from == search || from == back) {
				Component next = super.getComponentAfter(root, cross);
				return next == null ? cross : next;
			}
			if (from.getParent() instanceof PluginTile && !((PluginTile) from.getParent()).canPress()) {
				return from.getParent(); // the button goes away or off: its row keeps the focus
			}
			return from == last ? cross : from == cross ? getFirstComponent(root) : super.getComponentAfter(root, from);
		}

		@Override
		public Component getComponentBefore(Container root, Component from) {
			if (from == cross) {
				return last;
			}
			Component before = super.getComponentBefore(root, from);
			return before == cross ? left == null ? search : back : before == last ? cross : before;
		}
	}
}
