package unbbayes.gui.plugins;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.plugins.PluginWords.Action;
import unbbayes.gui.plugins.PluginWords.Notice;
import unbbayes.util.extension.install.PluginEntry;
import unbbayes.util.extension.install.PluginPage.Theme;
import unbbayes.util.extension.install.PluginShelf;
import unbbayes.util.extension.install.PluginShelf.Connection;

/**
 * What scrolls in the plug-in manager: the box on top, the cards that need attention, and the plug-ins by theme in two columns, or in one
 * when the text is large. The columns are fixed for each view, so that nothing changes its place.
 */
final class PluginListPanel extends JPanel implements Scrollable {

	private static final long serialVersionUID = 1L;

	/** Which plug-ins are shown. */
	enum View {
		INSTALLED, MORE
	}

	/** A heading with its rows, in one of the two columns. */
	private static final class Section {

		private final FlowText heading;
		private final List<PluginTile> tiles;

		private Section(FlowText heading, List<PluginTile> tiles) {
			this.heading = heading;
			this.tiles = tiles;
		}
	}

	private final transient PluginShelf shelf;
	private final transient PluginWords words;
	private final transient BiConsumer<Action, PluginEntry> press;
	private final transient Runnable clearSearch;
	private final boolean large;

	private View view = View.INSTALLED;
	/** in lower case; empty while nothing is looked for */
	private String search = "";
	private String typed = "";

	private final Map<PluginEntry, PluginTile> rows = new HashMap<PluginEntry, PluginTile>();
	private final Map<PluginEntry, PluginTile> cards = new HashMap<PluginEntry, PluginTile>();
	private final PluginNotice top;
	private final FlowText nothing = new FlowText();
	private final JButton clear;
	private final Map<View, FlowText> foundIn = new EnumMap<View, FlowText>(View.class);
	private final Map<Theme, FlowText> themes = new EnumMap<Theme, FlowText>(Theme.class);
	private final FlowText byHand;
	private final FlowText attention;

	/** what is shown now, from the top; null or empty if there is none */
	private boolean hasNotice;
	private transient List<PluginTile> shownCards = Collections.emptyList();
	/** above each other; each has the sections of the left and of the right column */
	private transient List<List<List<Section>>> shownRows = Collections.emptyList();
	private boolean isEmpty;
	/** what stays in its place when something comes above it */
	private transient java.util.function.Supplier<PluginTile> anchors = this::getAnchor;
	/** the one row that the Tab key reaches */
	private transient PluginTile current;

	/** @param press what the buttons do; the plug-in is null for the box on top */
	PluginListPanel(PluginShelf shelf, PluginWords words, BiConsumer<Action, PluginEntry> press, Runnable clearSearch) {
		super(null);
		this.shelf = shelf;
		this.words = words;
		this.press = press;
		this.clearSearch = clearSearch;
		this.large = isLarge();
		setName("pluginList");
		top = new PluginNotice(large, action -> press.accept(action, null));
		clear = PluginLook.button(words.get("clearSearch"));
		clear.setName("clearSearch");
		clear.addActionListener(e -> clearSearch.run());
		for (Theme each : Theme.values()) {
			themes.put(each, heading(words.get(each.name())));
		}
		foundIn.put(View.INSTALLED, new FlowText());
		foundIn.put(View.MORE, new FlowText());
		byHand = heading(words.get("byHandTheme"));
		attention = heading(words.get("attention"));
		for (String key : new String[] { "UP", "DOWN", "HOME", "END" }) {
			getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(key), key);
			getActionMap().put(key, new AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(ActionEvent e) {
					move(key);
				}
			});
		}
	}

	/** @return whether the text is so large that there is one column, with the buttons below the text */
	static boolean isLarge() {
		return PluginSizes.scale() >= 1.5f;
	}

	private static FlowText heading(String text) {
		return new FlowText().add(text, 14, true, CanvasPalette::text, 0);
	}

	void setView(View view) {
		this.view = view;
		update();
	}

	View getView() {
		return view;
	}

	/** @param search what is looked for in both views; empty to show the themes */
	void setSearch(String search) {
		this.typed = search.trim();
		this.search = typed.toLowerCase(words.getLanguage());
		update();
	}

	/** Shows what is so now. */
	void update() {
		PluginTile anchor = anchors.get();
		int before = anchor == null ? 0 : anchor.getY();
		List<Component> next = new ArrayList<Component>();
		List<PluginEntry> all = new ArrayList<PluginEntry>(shelf.getEntries());
		all.sort(new PluginOrder(words.getLanguage()));
		Notice notice = search.isEmpty() ? getNotice(all) : null;
		hasNotice = notice != null;
		if (hasNotice) {
			top.show(notice);
			next.add(top);
		}
		shownCards = Collections.emptyList();
		shownRows = new ArrayList<List<List<Section>>>();
		isEmpty = false;
		if (!search.isEmpty()) {
			find(all);
		} else if (view == View.INSTALLED) {
			shownCards = all.stream().filter(PluginEntry::isInstalled).filter(each -> each.getProblem() != null)
					.sorted((a, b) -> Boolean.compare(a.isByHand(), b.isByHand())).map(each -> getTile(cards, each)).collect(Collectors.toList());
			// one that was just removed stays once, to say so
			Predicate<PluginEntry> inUse = each -> each.isInstalled() && each.getProblem() == null
					|| !each.isInstalled() && shelf.getLastChange(each) != null && shelf.getLastChange(each).isRemoved();
			show(sections(all, inUse, false, Theme.LEARN, Theme.MODELS), sections(all, inUse, true, Theme.CALCULATE, Theme.TOOLS));
			// before the list is there, a plug-in in the program's folder may still be missing here
			isEmpty = shownRows.isEmpty() && shownCards.isEmpty() && shelf.getConnection() != Connection.CHECKING;
			if (isEmpty) {
				say(words.get("haveNone"));
			}
		} else {
			show(sections(all, each -> !each.isInstalled(), false, Theme.LEARN, Theme.CALCULATE, Theme.TOOLS),
					sections(all, each -> !each.isInstalled(), false, Theme.MODELS));
			isEmpty = shownRows.isEmpty() && shelf.getConnection() == Connection.READY;
			if (isEmpty) {
				say(words.get("haveAll"));
			}
		}
		addAll(next);
		boolean allExperimental = isAllExperimental(all);
		for (Component each : next) {
			if (each instanceof PluginTile) {
				PluginTile tile = (PluginTile) each;
				tile.update(words, shelf, tile.getEntry().isInstalled() || !search.isEmpty() || !allExperimental);
			}
		}
		replace(next);
		chooseCurrent();
		revalidate();
		repaint();
		if (anchor != null && anchor.getParent() == this) { // what the user points at stays under the pointer when a box comes
			JViewport port = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, this);
			if (port != null && port.getWidth() > 0) {
				port.validate();
				int moved = anchor.getY() - before;
				if (moved != 0) {
					Point place = port.getViewPosition();
					place.y = Math.max(0, Math.min(place.y + moved, getHeight() - port.getHeight()));
					port.setViewPosition(place);
				}
			}
		}
	}

	/** For tests, which have no pointer: what stays in its place. */
	void setAnchor(java.util.function.Supplier<PluginTile> anchors) {
		this.anchors = anchors;
	}

	/** @return the row or card under the pointer, or else the one with the focus; null if there is none */
	private PluginTile getAnchor() {
		Point pointer = isShowing() ? getMousePosition(true) : null;
		if (pointer != null) {
			for (Component each : getComponents()) {
				if (each instanceof PluginTile && each.getBounds().contains(pointer)) {
					return (PluginTile) each;
				}
			}
		}
		Component focused = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
		return focused == null ? null : focused instanceof PluginTile ? (PluginTile) focused
				: (PluginTile) SwingUtilities.getAncestorOfClass(PluginTile.class, focused);
	}

	private static boolean isAllExperimental(List<PluginEntry> all) {
		return all.stream().filter(each -> !each.isInstalled() && each.getPage() != null).noneMatch(each -> each.getPage().isSupported());
	}

	/** @return the box on top; under More plug-ins, what is said about experimental ones comes after everything else */
	private Notice getNotice(List<PluginEntry> all) {
		Notice notice = words.notice(shelf);
		boolean isAboutUpdates = notice != null && notice.button != null && notice.button.action == Action.UPDATE_ALL;
		if (view == View.INSTALLED || notice != null && !isAboutUpdates) {
			return notice;
		}
		// one that was removed and was never published has no page
		List<PluginEntry> more = all.stream().filter(each -> !each.isInstalled() && each.getPage() != null).collect(Collectors.toList());
		if (more.stream().allMatch(each -> each.getPage().isSupported())) {
			return null;
		}
		return isAllExperimental(all) ? new Notice(Notice.Kind.QUIET, words.get("allExperimental"), words.get("allExperimentalText"), null)
				: new Notice(Notice.Kind.QUIET, null, words.get("someExperimental"), null);
	}

	private void show(List<Section> left, List<Section> right) {
		if (!left.isEmpty() || !right.isEmpty()) {
			shownRows.add(Arrays.asList(left, right));
		}
	}

	private List<Section> sections(List<PluginEntry> all, Predicate<PluginEntry> which, boolean withByHand, Theme... shown) {
		List<Section> sections = new ArrayList<Section>();
		for (Theme theme : shown) {
			add(sections, themes.get(theme), all.stream().filter(which).filter(each -> !each.isByHand())
					.filter(each -> (each.getPage() == null ? Theme.TOOLS : each.getPage().getTheme()) == theme).collect(Collectors.toList()));
		}
		if (withByHand) {
			add(sections, byHand, all.stream().filter(which).filter(PluginEntry::isByHand).collect(Collectors.toList()));
		}
		return sections;
	}

	private void add(List<Section> sections, FlowText heading, List<PluginEntry> entries) {
		if (!entries.isEmpty()) {
			sections.add(new Section(heading, entries.stream().map(each -> getTile(rows, each)).collect(Collectors.toList())));
		}
	}

	private PluginTile getTile(Map<PluginEntry, PluginTile> tiles, PluginEntry entry) {
		return tiles.computeIfAbsent(entry, each -> {
			PluginTile tile = new PluginTile(each, tiles == cards, large, press);
			tile.addFocusListener(new FocusAdapter() {
				@Override
				public void focusGained(FocusEvent e) {
					scrollRectToVisible(tile.getBounds());
				}
			});
			tile.getButton().addFocusListener(new FocusAdapter() {
				@Override
				public void focusGained(FocusEvent e) {
					scrollRectToVisible(tile.getBounds());
				}
			});
			return tile;
		});
	}

	/** The matches of the open view first, and then those of the other one. */
	private void find(List<PluginEntry> all) {
		List<PluginEntry> found = all.stream().filter(this::matches).collect(Collectors.toList());
		for (View each : view == View.INSTALLED ? new View[] { View.INSTALLED, View.MORE } : new View[] { View.MORE, View.INSTALLED }) {
			List<PluginEntry> here = found.stream().filter(entry -> entry.isInstalled() == (each == View.INSTALLED)).collect(Collectors.toList());
			if (!here.isEmpty()) {
				FlowText heading = foundIn.get(each);
				heading.clear();
				heading.add(words.get(each == View.INSTALLED ? "installed" : "more"), 14, true, CanvasPalette::text, 0)
						.add(String.valueOf(here.size()), 13, false, CanvasPalette::mutedText, 10);
				int half = large ? here.size() : (here.size() + 1) / 2;
				List<Section> left = new ArrayList<Section>();
				List<Section> right = new ArrayList<Section>();
				add(left, heading, here.subList(0, half));
				add(right, null, here.subList(half, here.size()));
				show(left, right);
			}
		}
		isEmpty = found.isEmpty();
		if (isEmpty) {
			say(words.get("noMatch", typed));
		}
	}

	private void say(String text) {
		nothing.clear();
		nothing.add(text, 13, false, CanvasPalette::text, 0);
	}

	private boolean matches(PluginEntry entry) {
		Locale language = words.getLanguage();
		return (entry.getName(language) + "\n" + words.describe(entry) + "\n" + entry.getId()).toLowerCase(language).contains(search);
	}

	/** Lists the parts in the order in which the Tab key and a screen reader go through them. */
	private void addAll(List<Component> next) {
		if (!shownCards.isEmpty()) {
			next.add(attention);
			next.addAll(shownCards);
		}
		for (List<List<Section>> each : shownRows) {
			for (List<Section> column : each) {
				for (Section section : column) {
					if (section.heading != null) {
						next.add(section.heading);
					}
					next.addAll(section.tiles);
				}
			}
		}
		if (isEmpty) {
			next.add(nothing);
			if (!search.isEmpty()) {
				next.add(clear);
			}
		}
	}

	/** Changes only what is different, so that the focus stays. */
	private void replace(List<Component> next) {
		if (next.equals(Arrays.asList(getComponents()))) {
			return;
		}
		Set<Component> wanted = new HashSet<Component>(next);
		boolean lost = false;
		for (Component each : getComponents()) {
			if (!wanted.contains(each)) {
				Component focused = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
				lost |= focused != null && SwingUtilities.isDescendingFrom(focused, each);
				remove(each);
			}
		}
		for (int i = 0; i < next.size(); i++) {
			if (next.get(i).getParent() != this) {
				add(next.get(i), i);
			} else if (getComponent(i) != next.get(i)) {
				setComponentZOrder(next.get(i), i);
			}
		}
		if (lost) {
			firePropertyChange(FOCUS_LOST, false, true);
		}
	}

	/** Fired when the part with the focus went away, such as the box on top. */
	static final String FOCUS_LOST = "pluginFocusLost";

	/** Where somebody was before a page was opened. */
	static final class Place {

		private final PluginEntry entry;
		/** what comes below it under the same heading */
		private final List<PluginEntry> next = new ArrayList<PluginEntry>();
		private FlowText heading;

		private Place(PluginEntry entry) {
			this.entry = entry;
		}
	}

	/** @return the place of this one, to come back to */
	Place getPlace(PluginEntry entry) {
		Place place = new Place(entry);
		if (shownCards.stream().anyMatch(each -> each.getEntry() == entry)) {
			place.heading = attention;
			shownCards.stream().map(PluginTile::getEntry).dropWhile(each -> each != entry).skip(1).forEach(place.next::add);
		}
		shownRows.stream().flatMap(List::stream).flatMap(List::stream).filter(each -> each.tiles.stream().anyMatch(tile -> tile.getEntry() == entry)).forEach(each -> {
			place.heading = each.heading;
			each.tiles.stream().map(PluginTile::getEntry).dropWhile(one -> one != entry).skip(1).forEach(place.next::add);
		});
		return place;
	}

	/**
	 * Gives the focus back to the row that was left, or else to the next one that stood below it, or else to its heading.
	 * @return false if nothing of that is shown any more
	 */
	boolean goBackTo(Place place) {
		List<PluginEntry> wanted = new ArrayList<PluginEntry>(place.next);
		wanted.add(0, place.entry);
		for (PluginEntry each : wanted) {
			for (Map<PluginEntry, PluginTile> tiles : Arrays.asList(cards, rows)) {
				PluginTile tile = tiles.get(each);
				if (tile != null && tile.getParent() == this) {
					if (tiles == rows) {
						select(tile);
					} else {
						tile.requestFocusInWindow();
					}
					scrollRectToVisible(tile.getBounds());
					return true;
				}
			}
		}
		if (place.heading == null || place.heading.getParent() != this) {
			return false;
		}
		place.heading.setFocusable(true);
		scrollRectToVisible(place.heading.getBounds());
		place.heading.requestFocusInWindow();
		return true;
	}

	private List<PluginTile> getRows() {
		return Arrays.stream(getComponents()).filter(each -> rows.containsValue(each)).map(each -> (PluginTile) each).collect(Collectors.toList());
	}

	/** The rows are one stop for the Tab key: only one of them, and its button, can get the focus. */
	private void chooseCurrent() {
		List<PluginTile> all = getRows();
		if (!all.contains(current)) {
			current = all.isEmpty() ? null : all.get(0);
		}
		for (PluginTile each : all) {
			each.setFocusable(each == current);
			each.getButton().setFocusable(each == current);
		}
		for (PluginTile each : shownCards) {
			each.setFocusable(true); // it opens the page, and its button does something else
			each.getButton().setFocusable(true);
		}
	}

	/** Moves the focus between the rows: down the left column, and then down the right one. */
	private void move(String key) {
		List<PluginTile> all = getRows();
		if (all.isEmpty()) {
			return;
		}
		Component focused = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
		if (current == null || focused != current && focused != current.getButton()) {
			return;
		}
		int place = all.indexOf(current);
		switch (key) {
		case "UP":
			place--;
			break;
		case "DOWN":
			place++;
			break;
		case "HOME":
			place = 0;
			break;
		default:
			place = all.size() - 1;
		}
		if (place >= 0 && place < all.size()) {
			select(all.get(place));
		}
	}

	/** Makes it the row that the Tab key reaches, and gives it the focus. */
	private void select(PluginTile row) {
		current = row;
		row.setFocusable(true);
		row.requestFocusInWindow();
		chooseCurrent();
	}

	/** @return the height of everything; with <code>apply</code> it also puts everything in its place */
	private int place(int width, boolean apply) {
		int left = PluginSizes.px(22);
		int inner = width - 2 * left;
		int y = PluginSizes.px(16);
		if (hasNotice) {
			y = put(top, left, y, inner, apply) + PluginSizes.px(16);
		}
		if (!shownCards.isEmpty()) {
			int icon = PluginSizes.px(24);
			y = put(attention, left + icon, y, inner - icon, apply) + PluginSizes.px(8);
			int gap = PluginSizes.px(12);
			int columns = large ? 1 : 2;
			int one = (inner - gap * (columns - 1)) / columns;
			for (int i = 0; i < shownCards.size(); i += columns) {
				List<PluginTile> pair = shownCards.subList(i, Math.min(i + columns, shownCards.size()));
				int height = pair.stream().mapToInt(each -> each.getHeightFor(one)).max().getAsInt();
				for (int j = 0; j < pair.size() && apply; j++) {
					pair.get(j).setBounds(left + j * (one + gap), y, one, height);
				}
				y += height + gap;
			}
			y += PluginSizes.px(8);
		}
		for (List<List<Section>> each : shownRows) {
			if (large) {
				y = put(each.get(1), left, put(each.get(0), left, y, inner, apply, false), inner, apply, false);
			} else {
				int gap = PluginSizes.px(30);
				int one = (inner - gap) / 2;
				boolean isSplit = !each.get(1).isEmpty() && each.get(1).get(0).heading == null;
				y = Math.max(put(each.get(0), left, y, one, apply, false), put(each.get(1), left + one + gap, y, one, apply, isSplit));
			}
		}
		if (isEmpty) {
			y = put(nothing, left, y + PluginSizes.px(8), inner, apply) + PluginSizes.px(12);
			if (!search.isEmpty()) {
				Dimension size = clear.getPreferredSize();
				if (apply) {
					clear.setBounds(left, y, size.width, size.height);
				}
				y += size.height + PluginSizes.px(12);
			}
		}
		return y;
	}

	/** Puts the sections of one column. @return where the next thing begins */
	private int put(List<Section> sections, int x, int y, int width, boolean apply, boolean belowHeading) {
		for (Section section : sections) {
			if (section.heading != null) {
				y = put(section.heading, x, y, width, apply);
			} else if (belowHeading) { // beside the first half of the matches, whose heading stands on the left
				y += foundIn.get(view).getHeightFor(width);
			}
			y += PluginSizes.px(9);
			for (PluginTile each : section.tiles) {
				y = put(each, x, y, width, apply) + PluginSizes.px(11);
			}
			y += PluginSizes.px(7);
		}
		return y;
	}

	private static <T extends JComponent & PluginLook.Flowing> int put(T part, int x, int y, int width, boolean apply) {
		int height = part.getHeightFor(width);
		if (apply) {
			part.setBounds(x, y, width, height);
		}
		return y + height;
	}

	@Override
	public void doLayout() {
		place(getWidth(), true);
	}

	@Override
	public Dimension getPreferredSize() {
		int width = getParent() instanceof JViewport && getParent().getWidth() > 0 ? getParent().getWidth() : PluginSizes.px(960);
		return new Dimension(width, place(width, false));
	}

	@Override
	protected void paintComponent(Graphics g) {
		g.setColor(CanvasPalette.current().canvas());
		g.fillRect(0, 0, getWidth(), getHeight());
		if (!shownCards.isEmpty()) {
			int size = PluginSizes.px(16);
			PluginLook.icon("triangle-alert", 16, CanvasPalette::warning).paintIcon(this, g, PluginSizes.px(22), attention.getY() + (attention.getHeight() - size) / 2);
		}
	}

	@Override
	public Dimension getPreferredScrollableViewportSize() {
		return getPreferredSize();
	}

	@Override
	public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
		return PluginSizes.px(16);
	}

	@Override
	public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
		return orientation == SwingConstants.VERTICAL ? visible.height - PluginSizes.px(43) : visible.width;
	}

	@Override
	public boolean getScrollableTracksViewportWidth() {
		return true;
	}

	@Override
	public boolean getScrollableTracksViewportHeight() {
		return getParent() instanceof JViewport && getParent().getHeight() > getPreferredSize().height;
	}

	@Override
	public AccessibleContext getAccessibleContext() {
		if (accessibleContext == null) {
			accessibleContext = new AccessibleJPanel() {
				private static final long serialVersionUID = 1L;

				@Override
				public AccessibleRole getAccessibleRole() {
					return AccessibleRole.LIST;
				}
			};
		}
		return accessibleContext;
	}
}
