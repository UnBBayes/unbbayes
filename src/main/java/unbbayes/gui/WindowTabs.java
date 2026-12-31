package unbbayes.gui;

import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.ContainerAdapter;
import java.awt.event.ContainerEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.beans.PropertyVetoException;
import java.io.File;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;

import javax.accessibility.Accessible;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.LayoutFocusTraversalPolicy;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.AbstractBorder;
import javax.swing.border.Border;
import javax.swing.plaf.basic.BasicInternalFrameUI;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.util.Debug;

/**
 * The windows inside the main window as tabs (Core 5.0, #2982; decision D1 of {@code docs/design/core-5.md}). The desktop
 * and its frames stay as they are, so no plug-in has to change: each frame fills the desktop, without its title bar, and
 * the row above the desktop is drawn from the frames.
 * <ul>
 * <li>A tab is a frame, whatever its class. The tabs keep the order in which they were opened.</li>
 * <li>A frame gets a tab only if it is still there and visible when the event that added it has ended, because some
 * plug-ins add a frame and remove it at once. Dialogs that Swing puts inside the desktop are left alone, and while one
 * is open, the tabs don't change the shown frame and don't close one.</li>
 * <li>When a plug-in moves or resizes its frame, or the theme changes, the frame fills the desktop again.</li>
 * <li>A tab closes by the frame's own close action, so what can refuse a close still does.</li>
 * <li>The frames can also stand {@linkplain Arrangement#TILE next to each other} or
 * {@linkplain Arrangement#CASCADE one behind the other}. The row of tabs stays.</li>
 * </ul>
 * The {@linkplain #setStart(JComponent, String) start page} has the first tab, which can't be closed. It is no frame (D2): it
 * lies over the desktop, and while it shows, no frame is selected.
 * <p>
 * Only the {@linkplain WindowStyle#NEW new window} makes one. Use it on the interface thread, like every Swing component.
 */
class WindowTabs extends JPanel {

	private static final long serialVersionUID = 1L;

	/** Where the frames are. */
	enum Arrangement {
		/** Each frame fills the desktop, and one shows. */
		TABS,
		/** All frames next to each other, in the order of the tabs, each with its name and ×. */
		TILE,
		/** As {@link #TILE}, but up to three frames stand one below the other. */
		TILE_DOWN,
		/** Frames with the theme's title bar, which the user moves and resizes. */
		CASCADE
	}

	/** The property of {@link #getArrangement()}, for listeners. */
	static final String ARRANGEMENT_PROPERTY = "arrangement";
	/** The property of {@link #canTile()}, for listeners. */
	static final String CAN_TILE_PROPERTY = "canTile";

	/** How long after the last key or click the shown window is checked for unsaved changes, in milliseconds. */
	private static final int CHECK_AFTER = 400;
	/** The check may take at most one part in this many of the time, so that a large network doesn't slow the typing. */
	private static final int CHECK_SHARE = 20;
	/** The longest name on a tab; the tooltip has all of it. */
	private static final int LONGEST_NAME = 40;
	/** The longest folder after a name; the tooltip has all of it. */
	private static final int LONGEST_FOLDER = 24;
	/** Up to this many tiles stand in one row or one below the other; more make a grid. */
	private static final int TILES_IN_A_ROW = 3;
	/** More than two tiles stand beside each other only if each is at least this wide, in pixels at 100%. */
	private static final int NARROWEST_TILE = 480;
	/** How far each window of a cascade is from the one behind it, in pixels at 100%: its title bar stays readable. */
	private static final int CASCADE_STEP = 30;
	/** How much of a window's title bar stays inside the desktop, in pixels at 100%. */
	private static final int REACHABLE = 100;
	/** The space at each side of a name, in pixels at 100%. */
	private static final int SIDE = 14;

	private final MDIDesktopPane desktop;
	private final Function<JInternalFrame, String> nameOf;
	private final Function<JInternalFrame, File> fileOf;
	private final Function<JInternalFrame, Boolean> hasUnsavedChanges;
	/** Says a sentence in a frame's status line, where it has one. */
	BiConsumer<JInternalFrame, String> tell = (frame, sentence) -> {
		if (frame instanceof NetworkWindow) {
			((NetworkWindow) frame).setStatus(sentence);
		}
	};
	private final ResourceBundle words;
	private final List<Tab> tabs = new ArrayList<Tab>();
	private final Row row = new Row();
	private final More more;
	private boolean syncWaits;
	/**
	 * The frames of the desktop in the order in which they were added to it. New tabs stand in this order: the desktop itself
	 * lists its frames from front to back, which says nothing about which was opened first (#4887).
	 */
	private final List<JInternalFrame> added = new ArrayList<JInternalFrame>();
	private Arrangement arrangement = Arrangement.TABS;
	private boolean canTile;
	/** The start page and its tab, or null; see {@link #setStart(JComponent, String)}. */
	private JComponent startPage;
	private StartTab startTab;
	private Sides sides;
	private boolean startShown;
	/** The frame that took the start page away in the event of now, or a dialog that did and is still open. */
	private JInternalFrame leftFor;
	/** The frames are being moved, which can select one without anybody wanting to see it. */
	private boolean moving;

	private final FrameListener frameListener = new FrameListener();
	private final Timer check = new Timer(CHECK_AFTER, e -> checkShown());
	private final KeyEventDispatcher keys = this::pressed;
	private final AWTEventListener input = event -> {
		if (event.getID() == KeyEvent.KEY_RELEASED || event.getID() == MouseEvent.MOUSE_RELEASED) {
			check.restart();
		}
	};

	/**
	 * @param desktop           the desktop with the frames; it goes below the tabs
	 * @param nameOf            the name of a frame's tab
	 * @param fileOf            a frame's file, whose folder is added to the name when two tabs have the same; or null
	 * @param hasUnsavedChanges whether closing a frame would lose changes; null if that can't be told now
	 * @param words             the texts, from {@code GuiResources}
	 */
	WindowTabs(MDIDesktopPane desktop, Function<JInternalFrame, String> nameOf,
			Function<JInternalFrame, File> fileOf, Function<JInternalFrame, Boolean> hasUnsavedChanges, ResourceBundle words) {
		super(new BorderLayout());
		this.desktop = desktop;
		this.nameOf = nameOf;
		this.fileOf = fileOf;
		this.hasUnsavedChanges = hasUnsavedChanges;
		this.words = words;
		more = new More(words.getString("textTabsMore"));
		check.setRepeats(false);
		row.add(more);
		row.getAccessibleContext().setAccessibleName(words.getString("windowTabs"));
		add(row, BorderLayout.NORTH);
		add(desktop, BorderLayout.CENTER);
		desktop.addContainerListener(new ContainerAdapter() {
			@Override
			public void componentAdded(ContainerEvent e) {
				if (e.getChild() instanceof JInternalFrame) {
					listenTo((JInternalFrame) e.getChild());
					arrived((JInternalFrame) e.getChild());
				}
				syncLater();
			}

			@Override
			public void componentRemoved(ContainerEvent e) {
				syncLater();
			}
		});
		JInternalFrame[] there = desktop.getAllFrames();
		for (int i = there.length - 1; i >= 0; i--) { // of the frames already there, only the order from back to front is known
			listenTo(there[i]);
			arrived(there[i]);
		}
		sync();
	}

	/** @return the row of the tabs, a part that F6 goes to */
	JComponent getStrip() {
		return row;
	}

	@Override
	public void addNotify() {
		super.addNotify();
		KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(keys);
		Toolkit.getDefaultToolkit().addAWTEventListener(input, AWTEvent.KEY_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK);
	}

	@Override
	public void removeNotify() {
		KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(keys);
		Toolkit.getDefaultToolkit().removeAWTEventListener(input);
		check.stop();
		super.removeNotify();
	}

	/** The frames follow the desktop's size at once, not in an event after it. */
	@Override
	public void doLayout() {
		super.doLayout();
		if (sides != null) {
			sides.doLayout();
		}
		for (Tab tab : tabs) {
			place(tab);
		}
	}

	// ---- the start page

	/**
	 * Gives the start page the first tab. It shows whenever no frame is open, and when the user chooses it.
	 *
	 * @param page an opaque component; it is told to be visible each time it comes to the front
	 * @param name the word on its tab
	 */
	void setStart(JComponent page, String name) {
		startPage = page;
		startTab = new StartTab(name);
		row.add(startTab, 0);
		page.setVisible(false);
		page.addMouseListener(new MouseAdapter() {
			// a click beside its buttons would go to the frame below it
		});
		remove(desktop);
		sides = new Sides();
		add(sides, BorderLayout.CENTER);
		sync();
	}

	/** @return whether the start page is in front, so that no frame is selected */
	boolean isStartShown() {
		return startShown;
	}

	/** Brings the start page to the front, unless the selected frame refuses to lose the selection. */
	void showStart() {
		if (startPage == null || dialogIsOpen() || !deselect()) {
			return;
		}
		startShown = true;
		startPage.setVisible(true);
		sides.follow();
		Component focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
		if (focused == null || SwingUtilities.isDescendingFrom(focused, desktop)) {
			startPage.requestFocusInWindow(); // or the keys would go to a canvas that nobody sees
		}
	}

	private void leaveStart(JInternalFrame frame) {
		startShown = false;
		leftFor = frame;
		startPage.setVisible(false);
		sides.follow();
	}

	/** @return whether no frame is selected now */
	private boolean deselect() {
		JInternalFrame selected = desktop.getSelectedFrame();
		if (selected != null) {
			try {
				selected.setSelected(false);
			} catch (PropertyVetoException e) {
				Debug.println(getClass(), selected.getTitle() + " refused to leave the front", e);
				return false;
			}
			if (desktop.getSelectedFrame() == selected) {
				desktop.setSelectedFrame(null); // a look and feel whose desktop doesn't follow
			}
		}
		return true;
	}

	/**
	 * The start page over the desktop. The desktop stays "showing" below it, because Swing ignores the selection of a frame
	 * that isn't, and a plug-in that selects its frame has to bring it to the front. So the keyboard and screen readers have
	 * to be told that only the page is there.
	 */
	private class Sides extends JPanel {

		private static final long serialVersionUID = 1L;

		Sides() {
			super(null);
			add(startPage);
			add(desktop);
			startPage.setFocusTraversalPolicyProvider(true);
			setFocusTraversalPolicy(new OnlyThePage());
		}

		void follow() {
			setFocusTraversalPolicyProvider(startShown);
			repaint();
		}

		@Override
		public void doLayout() {
			startPage.setBounds(0, 0, getWidth(), getHeight());
			desktop.setBounds(0, 0, getWidth(), getHeight());
		}

		@Override
		public Dimension getPreferredSize() {
			return desktop.getPreferredSize();
		}

		@Override
		public Dimension getMinimumSize() {
			return desktop.getMinimumSize();
		}

		@Override
		public boolean isOptimizedDrawingEnabled() {
			return false; // they overlap
		}

		@Override
		public AccessibleContext getAccessibleContext() {
			if (accessibleContext == null) {
				accessibleContext = new AccessibleJPanel() {
					private static final long serialVersionUID = 1L;

					@Override
					public int getAccessibleChildrenCount() {
						return 1;
					}

					@Override
					public Accessible getAccessibleChild(int i) {
						return i != 0 ? null : startShown ? (Accessible) startPage : desktop;
					}
				};
			}
			return accessibleContext;
		}
	}

	/** Goes through the start page only, not through the frames below it. In use only while the page shows. */
	private class OnlyThePage extends LayoutFocusTraversalPolicy {

		private static final long serialVersionUID = 1L;

		private Container of(Container container) {
			return container == sides ? startPage : container;
		}

		@Override
		public Component getComponentAfter(Container container, Component from) {
			return super.getComponentAfter(of(container), from);
		}

		@Override
		public Component getComponentBefore(Container container, Component from) {
			return super.getComponentBefore(of(container), from);
		}

		@Override
		public Component getFirstComponent(Container container) {
			return super.getFirstComponent(of(container));
		}

		@Override
		public Component getLastComponent(Container container) {
			return super.getLastComponent(of(container));
		}

		@Override
		public Component getDefaultComponent(Container container) {
			return super.getDefaultComponent(of(container));
		}
	}

	// ---- tabs, tile and cascade

	/** @return where the frames are now */
	Arrangement getArrangement() {
		return arrangement;
	}

	/** @return whether there are two frames, so that they can be tiled */
	boolean canTile() {
		return canTile;
	}

	private boolean isTiled() {
		return arrangement == Arrangement.TILE || arrangement == Arrangement.TILE_DOWN;
	}

	/**
	 * Moves the frames. A tile needs a second one beside it, so with fewer than two frames they stay tabs. A frame that
	 * opens or closes later is part of the arrangement.
	 */
	void arrange(Arrangement wanted) {
		if (startShown && !tabs.isEmpty()) {
			leaveStart(null);
		}
		Tab shown = shown();
		setArrangement(wanted);
		if (wanted == Arrangement.CASCADE) {
			cascade();
		}
		keepShown(shown);
		sync();
	}

	/** Swing selects a frame that leaves or enters the maximised state, so the shown one is selected again. */
	private void keepShown(Tab shown) {
		if (shown != null && shown() != shown && !dialogIsOpen()) {
			select(shown);
		}
	}

	private void setArrangement(Arrangement value) {
		Arrangement old = arrangement;
		arrangement = value;
		if (!isTiled()) {
			for (Tab tab : tabs) {
				desktop.remove(tab.title);
			}
		}
		firePropertyChange(ARRANGEMENT_PROPERTY, old, value);
	}

	/** The one in front comes last, so that it stands before the others and shows all of itself. */
	private void cascade() {
		int step = UIScale.scale(CASCADE_STEP);
		int steps = Math.max(1, Math.min(tabs.size(), desktop.getHeight() / 2 / step)); // many start again at the corner
		JInternalFrame[] frames = desktop.getAllFrames();
		int at = 0;
		for (int i = frames.length - 1; i >= 0; i--) {
			if (tabOf(frames[i]) != null) {
				restore(frames[i]);
				showTitleBar(frames[i]);
				frames[i].setBounds(at % steps * step, at % steps * step, desktop.getWidth() - (steps - 1) * step,
						desktop.getHeight() - (steps - 1) * step);
				frames[i].moveToFront();
				at++;
			}
		}
	}

	/** @return how many tiles stand beside each other */
	private int columns() {
		int all = tabs.size();
		if (all <= TILES_IN_A_ROW && arrangement == Arrangement.TILE_DOWN) {
			return 1;
		}
		int wanted = all <= TILES_IN_A_ROW ? all : (int) Math.ceil(Math.sqrt(all));
		int wideEnough = Math.max(2, desktop.getWidth() / UIScale.scale(NARROWEST_TILE));
		return Math.min(wanted, wideEnough);
	}

	/** @return the place of the tile with this number; the tiles of a last row that isn't full are wider */
	private Rectangle tile(int index) {
		int all = tabs.size(), columns = columns();
		int rows = (all + columns - 1) / columns;
		int row = index / columns, column = index % columns;
		int inThisRow = row < rows - 1 ? columns : all - row * columns;
		int x = desktop.getWidth() * column / inThisRow, y = desktop.getHeight() * row / rows;
		return new Rectangle(x, y, desktop.getWidth() * (column + 1) / inThisRow - x,
				desktop.getHeight() * (row + 1) / rows - y);
	}

	/**
	 * Puts a frame where the arrangement has it, with the title that belongs to it. A tile's title stands on the desktop
	 * above the frame: Swing would add it to the frame's own content.
	 */
	private void place(Tab tab) {
		if (arrangement == Arrangement.TABS) {
			fill(tab.frame);
		} else if (isTiled()) {
			restore(tab.frame);
			hideTitleBar(tab.frame, new TileBorder());
			if (tab.title.getParent() != desktop) {
				SwingUtilities.updateComponentTreeUI(tab.title); // it wasn't there while the theme changed
				desktop.add(tab.title);
			}
			Rectangle tile = tile(tabs.indexOf(tab));
			int height = tab.title.getPreferredSize().height;
			tab.title.setBounds(tile.x, tile.y, tile.width, height);
			tab.title.doLayout();
			setBounds(tab.frame, new Rectangle(tile.x, tile.y + height, tile.width, Math.max(0, tile.height - height)));
		} else if (!tab.frame.isIcon() && !tab.frame.isMaximum()) {
			showTitleBar(tab.frame);
			keepReachable(tab.frame);
		}
	}

	private static void setBounds(JInternalFrame frame, Rectangle bounds) {
		if (!frame.getBounds().equals(bounds)) {
			frame.setBounds(bounds);
		}
	}

	/** The desktop doesn't scroll, so a part of the title bar always stays inside it. */
	private void keepReachable(JInternalFrame frame) {
		int part = UIScale.scale(REACHABLE), bar = UIScale.scale(CASCADE_STEP);
		Rectangle bounds = frame.getBounds();
		bounds.x = Math.max(part - bounds.width, Math.min(bounds.x, desktop.getWidth() - part));
		bounds.y = Math.max(0, Math.min(bounds.y, desktop.getHeight() - bar));
		setBounds(frame, bounds);
	}

	/** Leaves the maximised and the minimised state. */
	private void restore(JInternalFrame frame) {
		try {
			if (frame.isIcon()) {
				frame.setIcon(false);
			}
			if (frame.isMaximum()) {
				frame.setMaximum(false);
			}
		} catch (PropertyVetoException e) {
			Debug.println(getClass(), frame.getTitle() + " refused to leave its size; it is moved anyway", e);
		}
	}

	/** Gives a frame the theme's title bar and border again, if the tabs or the tiles took them away. */
	private static void showTitleBar(JInternalFrame frame) {
		if (frame.getUI() instanceof BasicInternalFrameUI && ((BasicInternalFrameUI) frame.getUI()).getNorthPane() == null) {
			frame.setBorder(null);
			frame.updateUI(); // makes both
		}
	}

	// ---- the frames

	private void listenTo(JInternalFrame frame) {
		stopListeningTo(frame); // a frame can be added again, also from its icon
		frame.addComponentListener(frameListener);
		frame.addPropertyChangeListener(frameListener);
	}

	private void stopListeningTo(JInternalFrame frame) {
		frame.removeComponentListener(frameListener);
		frame.removePropertyChangeListener(frameListener);
	}

	/** What can happen to a frame while it is open. */
	private class FrameListener extends ComponentAdapter implements PropertyChangeListener {

		@Override
		public void componentMoved(ComponentEvent e) {
			fillAgain(e);
		}

		@Override
		public void componentResized(ComponentEvent e) {
			fillAgain(e);
		}

		private void fillAgain(ComponentEvent e) {
			Tab tab = tabOf((JInternalFrame) e.getComponent());
			if (tab != null) {
				place(tab);
			}
		}

		@Override
		public void componentShown(ComponentEvent e) {
			syncLater();
		}

		@Override
		public void componentHidden(ComponentEvent e) {
			syncLater();
		}

		@Override
		public void propertyChange(PropertyChangeEvent e) {
			JInternalFrame frame = (JInternalFrame) e.getSource();
			String what = e.getPropertyName();
			if (!moving && JInternalFrame.IS_SELECTED_PROPERTY.equals(what) && Boolean.TRUE.equals(e.getNewValue())) {
				if (startShown) {
					leaveStart(frame); // it opened, or somebody wants it to be seen
				} else if (leftFor != null && leftFor != frame && !isDialog(leftFor)) {
					leftFor = null; // a plug-in took its new window back and brought its open one to the front
				}
			}
			if ("UI".equals(what) && tabOf(frame) != null) {
				place(tabOf(frame)); // a change of theme made a new title bar
			} else if (PageWindow.READY.equals(what)) {
				ready(frame);
				return;
			}
			if (JInternalFrame.IS_SELECTED_PROPERTY.equals(what) && Boolean.TRUE.equals(e.getNewValue())) {
				frame.putClientProperty(PageWindow.READY, null); // its tab is in front: it was seen
			}
			if (JInternalFrame.TITLE_PROPERTY.equals(what) || JInternalFrame.IS_SELECTED_PROPERTY.equals(what)
					|| JInternalFrame.IS_CLOSED_PROPERTY.equals(what) || JInternalFrame.IS_ICON_PROPERTY.equals(what)
					|| JInternalFrame.IS_MAXIMUM_PROPERTY.equals(what) || "closable".equals(what)) {
				syncLater();
			}
		}
	}

	/** A page has something ready, or it was seen: see {@link PageWindow#READY}. */
	private void ready(JInternalFrame frame) {
		Tab tab = tabOf(frame);
		if (tab == null) {
			return;
		}
		String sentence = (String) frame.getClientProperty(PageWindow.READY);
		Tab front = shown();
		if (sentence != null && front == tab) {
			frame.putClientProperty(PageWindow.READY, null);
			return;
		}
		tab.ready = sentence;
		tab.update();
		row.revalidate();
		row.repaint();
		if (sentence != null && front != null) {
			tell.accept(front.frame, sentence);
		}
	}

	/** Notes when a frame came to the desktop; one that is noted already keeps its place. */
	private void arrived(JInternalFrame frame) {
		if (!added.contains(frame)) {
			added.add(frame);
		}
	}

	/** Brings the tabs in line with the frames when the event of now has ended; many changes make one update. */
	void syncLater() {
		if (!syncWaits) {
			syncWaits = true;
			SwingUtilities.invokeLater(this::sync);
		}
	}

	private void sync() {
		syncWaits = false;
		List<JInternalFrame> open = new ArrayList<JInternalFrame>();
		for (JInternalFrame frame : desktop.getAllFrames()) {
			if (hasTab(frame)) {
				open.add(frame);
			}
		}
		for (Tab tab : new ArrayList<Tab>(tabs)) {
			if (!open.remove(tab.frame)) {
				tabs.remove(tab);
				row.remove(tab);
				row.remove(tab.close);
				desktop.remove(tab.title);
				if (!Arrays.asList(desktop.getAllFrames()).contains(tab.frame)) {
					stopListeningTo(tab.frame);
				}
			}
		}
		boolean opened = !open.isEmpty();
		added.retainAll(Arrays.asList(desktop.getAllFrames())); // a frame added again later counts as new
		open.sort(Comparator.comparingInt(added::indexOf));
		for (JInternalFrame frame : open) {
			Tab tab = new Tab(frame);
			tabs.add(tab);
			row.add(tab, row.getComponentCount() - 1); // before the menu
			row.add(tab.close, row.getComponentCount() - 1);
		}
		boolean couldTile = canTile;
		canTile = tabs.size() > 1;
		firePropertyChange(CAN_TILE_PROPERTY, couldTile, canTile);
		if (isTiled() && !canTile || arrangement == Arrangement.CASCADE && isOneMaximum()) {
			setArrangement(Arrangement.TABS); // maximising a window of a cascade is the way back
		}
		if (startShown && (opened || dialogIsOpen())) {
			leaveStart(openDialog());
		}
		Tab before = shown();
		moving = true;
		for (Tab tab : tabs) {
			place(tab);
		}
		moving = false;
		keepShown(before);
		if (startShown) {
			deselect();
		} else if (startPage != null && !dialogIsOpen()
				&& (tabs.isEmpty() || !opened && leftFor != null && tabOf(leftFor) == null)) {
			showStart(); // also when what took it away was a dialog, or a frame that didn't stay
		}
		if (!dialogIsOpen()) {
			leftFor = null;
		}
		if (!startShown && shown() == null && !tabs.isEmpty() && !tabOfFrameInFront().frame.isIcon()) {
			select(tabOfFrameInFront()); // a plug-in removed its frame without closing it
		}
		nameTabs();
		Tab shown = shown();
		for (Tab tab : tabs) {
			tab.setSelected(tab == shown);
			tab.close.setVisible(tab.frame.isClosable());
			tab.update();
		}
		if (shown != null) {
			check.restart();
		}
		if (startTab != null) {
			startTab.setSelected(startShown);
		}
		row.setVisible(startTab != null || !tabs.isEmpty());
		row.revalidate();
		row.repaint();
	}

	/** @return whether no frame is open or one was maximised */
	private boolean isOneMaximum() {
		for (Tab tab : tabs) {
			if (tab.frame.isMaximum()) {
				return true;
			}
		}
		return tabs.isEmpty();
	}

	/** @return whether this frame is open, and not a dialog that Swing put in the desktop */
	private static boolean hasTab(JInternalFrame frame) {
		return !frame.isClosed() && (frame.isVisible() || frame.isIcon()) && !isDialog(frame);
	}

	private static boolean isDialog(JInternalFrame frame) {
		return JLayeredPane.getLayer(frame) >= JLayeredPane.MODAL_LAYER;
	}

	/** @return whether a dialog inside the desktop waits for its answer; it keeps the selection and the keys */
	private boolean dialogIsOpen() {
		return openDialog() != null;
	}

	private JInternalFrame openDialog() {
		for (JInternalFrame frame : desktop.getAllFrames()) {
			if (isDialog(frame) && frame.isVisible() && !frame.isClosed()) {
				return frame;
			}
		}
		return null;
	}

	/** Makes a frame fill the desktop, without a title bar. */
	private void fill(JInternalFrame frame) {
		try {
			if (frame.isIcon()) {
				frame.setIcon(false); // without a title bar, nobody could bring it back
			}
			if (!frame.isMaximum()) {
				frame.setMaximum(true);
			}
		} catch (PropertyVetoException e) {
			Debug.println(getClass(), frame.getTitle() + " refused to be maximised; it fills the desktop anyway", e);
		}
		hideTitleBar(frame, BorderFactory.createEmptyBorder());
		setBounds(frame, new Rectangle(desktop.getSize()));
	}

	private static void hideTitleBar(JInternalFrame frame, Border border) {
		if (frame.getUI() instanceof BasicInternalFrameUI) {
			BasicInternalFrameUI ui = (BasicInternalFrameUI) frame.getUI();
			if (ui.getNorthPane() != null || frame.getBorder() == null || frame.getBorder().getClass() != border.getClass()) {
				ui.setNorthPane(null);
				frame.setBorder(border);
				frame.revalidate();
			}
		}
	}

	// ---- the tabs

	/** @return where the frame's tab stands in the row, from 0; a frame without a tab comes after all of them */
	int positionOf(JInternalFrame frame) {
		Tab tab = tabOf(frame);
		return tab == null ? Integer.MAX_VALUE : tabs.indexOf(tab);
	}

	private Tab tabOf(JInternalFrame frame) {
		for (Tab tab : tabs) {
			if (tab.frame == frame) {
				return tab;
			}
		}
		return null;
	}

	/** @return the tab of the frame in front; of a minimised one only if all are */
	private Tab tabOfFrameInFront() {
		for (JInternalFrame frame : desktop.getAllFrames()) {
			if (tabOf(frame) != null && !frame.isIcon()) {
				return tabOf(frame);
			}
		}
		return tabs.get(0);
	}

	/** @return the tab of the frame that is shown, also when a dialog inside the desktop is in front of it, or null */
	private Tab shown() {
		JInternalFrame selected = desktop.getSelectedFrame();
		Tab tab = selected == null ? null : tabOf(selected);
		return tab == null && !tabs.isEmpty() && dialogIsOpen() ? tabOfFrameInFront() : tab;
	}

	private void show(Tab tab) {
		if (!dialogIsOpen()) {
			select(tab);
		}
		syncLater(); // also when it was refused, so that the row shows the tab that is really in front
	}

	private void chooseStart() {
		showStart();
		syncLater();
	}

	private void close(Tab tab) {
		if (tab.frame.isClosable() && !dialogIsOpen()) {
			tab.frame.doDefaultCloseAction();
		}
	}

	/** Never asks for an update itself: {@link #sync()} calls it, and a frame can refuse, or not be showing. */
	private void select(Tab tab) {
		try {
			if (tab.frame.isIcon()) {
				tab.frame.setIcon(false);
			}
			tab.frame.setSelected(true);
			tab.frame.moveToFront();
		} catch (PropertyVetoException e) {
			Debug.println(getClass(), tab.frame.getTitle() + " could not be shown", e);
		}
	}

	/** @return the names of the tabs, from left to right, also those in the menu */
	List<String> names() {
		List<String> names = new ArrayList<String>();
		for (Tab tab : tabs) {
			names.add(tab.fullName);
		}
		return names;
	}

	/** Gives each tab its name, with the folder when another tab has the same: <i>asia.net — examples</i>. */
	private void nameTabs() {
		for (Tab tab : tabs) {
			String name = nameOf.apply(tab.frame);
			tab.name = name == null || name.trim().isEmpty() ? words.getString("windowTabNoName") : name;
			File file = fileOf.apply(tab.frame);
			tab.file = file == null ? null : file.getAbsoluteFile();
		}
		for (Tab tab : tabs) {
			Set<File> files = new HashSet<File>();
			for (Tab other : tabs) {
				if (other.name.equals(tab.name)) {
					files.add(other.file);
				}
			}
			// the same file opened twice has only one folder, which tells nothing
			tab.folder = tab.file == null || files.size() < 2 ? null : folderThatDiffers(tab.file, files);
		}
	}

	/** @return the file's folder, with as many of the folders above it as it takes to differ from the other files' */
	private static String folderThatDiffers(File file, Set<File> files) {
		String folder = "";
		for (File up = file.getParentFile(); up != null; up = up.getParentFile()) {
			String name = up.getName(); // a disk's root has none
			folder = name.isEmpty() ? up.getPath() + folder : folder.isEmpty() ? name : name + File.separator + folder;
			boolean differs = true;
			for (File other : files) {
				differs &= other == null || other.equals(file)
						|| !(File.separator + other.getParent()).endsWith(File.separator + folder);
			}
			if (differs) {
				break;
			}
		}
		return folder.isEmpty() ? null : folder;
	}

	/** Cuts in the middle: versions of a file often differ only at the end. */
	private static String shorten(String text, int longest) {
		int end = longest / 2 - 1;
		return text.length() <= longest ? text
				: text.substring(0, longest - 1 - end) + "\u2026" + text.substring(text.length() - end);
	}

	/** Checks the shown window for unsaved changes, for its dot. */
	private void checkShown() {
		Tab tab = shown();
		if (tab == null) {
			return;
		}
		long start = System.nanoTime();
		Boolean unsaved = hasUnsavedChanges.apply(tab.frame);
		int took = (int) ((System.nanoTime() - start) / 1000000);
		check.setInitialDelay(Math.max(CHECK_AFTER, took * CHECK_SHARE));
		if (unsaved != null && unsaved != tab.unsaved) {
			tab.unsaved = unsaved;
			tab.update();
			row.revalidate();
			row.repaint();
		}
	}

	/** The keys that work wherever the focus is in this window, but not in a dialog. */
	private boolean pressed(KeyEvent e) {
		java.awt.Window window = SwingUtilities.getWindowAncestor(this);
		return window != null && KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusedWindow() == window
				&& isKey(e, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask());
	}

	/**
	 * Closes the shown tab with the menu key and W, and goes to the next or the previous one with Ctrl+Tab and
	 * Ctrl+Shift+Tab.
	 * @param menuKey the modifier of the menus' shortcuts: Command on macOS, Ctrl elsewhere
	 * @return whether the key was one of these, so that nobody else gets it
	 */
	boolean isKey(KeyEvent e, int menuKey) {
		int modifiers = e.getModifiers() & (KeyEvent.CTRL_MASK | KeyEvent.META_MASK | KeyEvent.ALT_MASK
				| KeyEvent.SHIFT_MASK);
		if (tabs.isEmpty() || e.getID() != KeyEvent.KEY_PRESSED) {
			return false;
		}
		Tab shown = shown();
		if (e.getKeyCode() == KeyEvent.VK_W && modifiers == menuKey) {
			if (shown != null) {
				close(shown);
			}
			return true;
		}
		if (e.getKeyCode() == KeyEvent.VK_TAB && (modifiers & ~KeyEvent.SHIFT_MASK) == KeyEvent.CTRL_MASK) {
			int step = (modifiers & KeyEvent.SHIFT_MASK) == 0 ? 1 : -1;
			int first = startTab == null ? 0 : 1; // the start page comes before the frames
			int next = Math.floorMod((startShown ? 0 : tabs.indexOf(shown) + first) + step, tabs.size() + first);
			if (next < first) {
				chooseStart();
			} else {
				show(tabs.get(next - first));
			}
			return true;
		}
		return false;
	}

	/** The first tab, which has no dot and no ×. */
	private class StartTab extends PartButton {

		private static final long serialVersionUID = 1L;

		StartTab(String name) {
			super(name, null, 12.5f, SIDE, 7, AccessibleRole.PAGE_TAB);
			addActionListener(e -> {
				setSelected(startShown); // a click never turns the shown tab off
				chooseStart();
			});
		}

		@Override
		void paintState(Graphics2D g, CanvasPalette palette) {
			// the row paints the shown tab
		}

		@Override
		Color wordColor(CanvasPalette palette) {
			return isSelected() || isHovered() ? palette.text() : palette.mutedText();
		}
	}

	/** One tab: a dot when there are unsaved changes, and the name. Its × is a button of its own, beside it. */
	private class Tab extends PartButton {

		private static final long serialVersionUID = 1L;

		private final JInternalFrame frame;
		private final Close close = new Close(this);
		private final TileTitle title = new TileTitle(this);
		private String name = "";
		private File file;
		private String folder;
		private String fullName = "";
		private boolean unsaved;
		private String ready;

		Tab(JInternalFrame frame) {
			super("", null, 12.5f, SIDE, 7, AccessibleRole.PAGE_TAB);
			this.frame = frame;
			addActionListener(e -> {
				setSelected(shown() == this); // a click never turns the shown tab off
				WindowTabs.this.show(this);
			});
		}

		void update() {
			String dash = " \u2014 ";
			fullName = folder == null ? name : name + dash + folder;
			String text = shorten(name, LONGEST_NAME) + (folder == null ? "" : dash + shorten(folder, LONGEST_FOLDER));
			setText(text);
			// what is ready is said here too: not every page in front has a status line
			setToolTipText(ready != null ? ready : text.equals(fullName) ? null : fullName);
			setIcon(unsaved || ready != null ? new Dot() : null);
			String said = unsaved ? MessageFormat.format(words.getString("windowTabUnsaved"), fullName) : fullName;
			getAccessibleContext().setAccessibleName(ready == null ? said : said + ". " + ready);
			String closes = MessageFormat.format(words.getString("windowTabClose"), fullName);
			for (Close button : Arrays.asList(close, title.close)) {
				button.setToolTipText(closes);
				button.getAccessibleContext().setAccessibleName(closes);
			}
			title.update();
		}

		/** The × brings its own space, so the name needs none before it. */
		@Override
		int widthAfter() {
			return frame != null && frame.isClosable() ? -UIScale.scale(SIDE) : 0;
		}

		@Override
		void paintState(Graphics2D g, CanvasPalette palette) {
			// the row paints the shown tab, because it goes under the × too
		}

		@Override
		Color wordColor(CanvasPalette palette) {
			return isSelected() || isHovered() ? palette.text() : palette.mutedText();
		}
	}

	/** The × of a tab. */
	private class Close extends PartButton {

		private static final long serialVersionUID = 1L;

		Close(Tab tab) {
			super(null, new Cross(), 12.5f, 12, 7, AccessibleRole.PUSH_BUTTON);
			addActionListener(e -> close(tab));
		}

		@Override
		void paintState(Graphics2D g, CanvasPalette palette) {
			if (isHovered()) {
				int size = UIScale.scale(18);
				int arc = UIScale.scale(6);
				g.setColor(palette.divider());
				g.fillRoundRect((getWidth() - size) / 2, (getHeight() - size) / 2, size, size, arc, arc);
			}
		}

		@Override
		Color wordColor(CanvasPalette palette) {
			return palette.mutedText();
		}
	}

	/** The first line of a tile: its name and ×. A double-click goes back to the tabs. */
	private class TileTitle extends JPanel {

		private static final long serialVersionUID = 1L;

		private final Tab tab;
		private final JLabel name = new JLabel();
		private final Close close;

		TileTitle(Tab tab) {
			super(new BorderLayout());
			this.tab = tab;
			close = new Close(tab);
			close.setFocusable(false); // or a selected window gives it the focus first; the tab has a × for the keyboard
			name.putClientProperty("html.disable", true);
			add(name, BorderLayout.CENTER);
			add(close, BorderLayout.EAST);
			addMouseListener(new MouseAdapter() {
				@Override
				public void mousePressed(MouseEvent e) {
					WindowTabs.this.show(tab);
				}

				@Override
				public void mouseClicked(MouseEvent e) {
					if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
						arrange(Arrangement.TABS);
					}
				}
			});
		}

		@Override
		public void updateUI() {
			super.updateUI();
			if (tab != null) { // null while the constructor above calls this
				update();
			}
		}

		void update() {
			CanvasPalette palette = CanvasPalette.current();
			name.setText(tab.getText());
			setToolTipText(tab.getToolTipText());
			name.setFont(PartButton.font(tab.isSelected() ? Font.BOLD : Font.PLAIN, 12.5f));
			name.setForeground(tab.isSelected() ? palette.text() : palette.mutedText());
			name.setBorder(BorderFactory.createEmptyBorder(0, UIScale.scale(12), 0, 0));
			close.setVisible(tab.frame.isClosable());
		}

		@Override
		protected void paintComponent(Graphics g) {
			g.setColor(CanvasPalette.current().nodeFill());
			g.fillRect(0, 0, getWidth(), getHeight());
			if (getX() + getWidth() < getParent().getWidth()) { // the line of the tile's border goes on
				int line = Math.max(1, UIScale.scale(1));
				g.setColor(CanvasPalette.current().divider());
				g.fillRect(getWidth() - line, 0, line, getHeight());
			}
		}
	}

	/** The line between a tile and the ones beside and below it. */
	private static class TileBorder extends AbstractBorder {

		private static final long serialVersionUID = 1L;

		@Override
		public Insets getBorderInsets(Component c, Insets insets) {
			int line = c.getParent() == null ? 0 : Math.max(1, UIScale.scale(1));
			insets.set(0, 0, line > 0 && c.getY() + c.getHeight() < c.getParent().getHeight() ? line : 0,
					line > 0 && c.getX() + c.getWidth() < c.getParent().getWidth() ? line : 0);
			return insets;
		}

		@Override
		public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
			Insets line = getBorderInsets(c);
			g.setColor(CanvasPalette.current().divider());
			g.fillRect(x + width - line.right, y, line.right, height);
			g.fillRect(x, y + height - line.bottom, width, line.bottom);
		}
	}

	/** The menu with the tabs that don't fit. */
	private class More extends PartButton {

		private static final long serialVersionUID = 1L;

		More(String name) {
			super(null, new Dots(), 12.5f, 12, 7, AccessibleRole.PUSH_BUTTON);
			setToolTipText(name);
			getAccessibleContext().setAccessibleName(name);
			addActionListener(e -> menu().show(this, 0, getHeight()));
		}

		@Override
		void paintState(Graphics2D g, CanvasPalette palette) {
			// only the dots
		}

		@Override
		Color wordColor(CanvasPalette palette) {
			return palette.text();
		}
	}

	/** @return a menu with the tabs that the row doesn't show, in their order */
	JPopupMenu menu() {
		JPopupMenu menu = new JPopupMenu();
		for (final Tab tab : tabs) {
			if (!tab.isVisible()) {
				JMenuItem item = new JMenuItem(tab.fullName, tab.getIcon());
				item.putClientProperty("html.disable", true);
				item.getAccessibleContext().setAccessibleName(tab.getAccessibleContext().getAccessibleName());
				item.addActionListener(e -> show(tab));
				menu.add(item);
			}
		}
		return menu;
	}

	/** A shape in one of the palette's colours. */
	private abstract static class Shape implements Icon {

		private final int width, height;

		Shape(int width, int height) {
			this.width = width;
			this.height = height;
		}

		abstract void paint(Graphics2D g, CanvasPalette palette);

		@Override
		public void paintIcon(Component c, Graphics g0, int x, int y) {
			Graphics2D g = (Graphics2D) g0.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.translate(x, y);
			paint(g, CanvasPalette.current());
			g.dispose();
		}

		@Override
		public int getIconWidth() {
			return UIScale.scale(width);
		}

		@Override
		public int getIconHeight() {
			return UIScale.scale(height);
		}
	}

	private static class Dot extends Shape {
		Dot() {
			super(7, 7);
		}

		@Override
		void paint(Graphics2D g, CanvasPalette palette) {
			g.setColor(palette.text());
			g.fillOval(0, 0, getIconWidth(), getIconHeight());
		}
	}

	private static class Dots extends Shape {
		Dots() {
			super(13, 3);
		}

		@Override
		void paint(Graphics2D g, CanvasPalette palette) {
			g.setColor(palette.text());
			for (int i = 0; i < 3; i++) {
				g.fillOval(UIScale.scale(5 * i), 0, UIScale.scale(3), UIScale.scale(3));
			}
		}
	}

	private static class Cross extends Shape {
		Cross() {
			super(7, 7);
		}

		@Override
		void paint(Graphics2D g, CanvasPalette palette) {
			g.setColor(palette.mutedText());
			g.setStroke(new java.awt.BasicStroke(UIScale.scale(1.4f)));
			g.drawLine(0, 0, getIconWidth(), getIconHeight());
			g.drawLine(0, getIconHeight(), getIconWidth(), 0);
		}
	}

	/** The row: each tab with its ×, and the menu when they don't all fit. The shown tab always shows. */
	private class Row extends PartRow implements LayoutManager {

		private static final long serialVersionUID = 1L;

		Row() {
			super(null);
			setLayout(this);
		}

		private int widthOfStart() {
			return startTab == null ? 0 : startTab.getPreferredSize().width;
		}

		private int widthOf(Tab tab) {
			return tab.getPreferredSize().width + (tab.frame.isClosable() ? tab.close.getPreferredSize().width : 0);
		}

		@Override
		public void layoutContainer(Container parent) {
			int all = widthOfStart();
			for (Tab tab : tabs) {
				all += widthOf(tab);
			}
			List<Tab> visible = new ArrayList<Tab>(tabs);
			if (all > getWidth()) {
				visible.clear();
				Tab chosen = shown();
				int room = getWidth() - widthOfStart() - more.getPreferredSize().width - (chosen == null ? 0 : widthOf(chosen));
				boolean full = false;
				for (Tab tab : tabs) {
					if (tab == chosen) {
						visible.add(tab);
					} else if (!full && widthOf(tab) <= room) {
						visible.add(tab);
						room -= widthOf(tab);
					} else {
						full = true; // the ones after it go too, so that the menu keeps their order
					}
				}
			}
			int x = widthOfStart();
			if (startTab != null) {
				startTab.setBounds(0, 0, x, getHeight());
			}
			for (Tab tab : tabs) {
				boolean show = visible.contains(tab);
				tab.setVisible(show);
				tab.close.setVisible(show && tab.frame.isClosable());
				if (show) {
					int width = tab.getPreferredSize().width;
					tab.setBounds(x, 0, width, getHeight());
					tab.close.setBounds(x + width, 0, widthOf(tab) - width, getHeight());
					x += widthOf(tab);
				}
			}
			more.setVisible(visible.size() < tabs.size());
			more.setBounds(x, 0, more.getPreferredSize().width, getHeight());
		}

		@Override
		protected void paintComponent(Graphics g) {
			CanvasPalette palette = CanvasPalette.current();
			int line = Math.max(1, UIScale.scale(1));
			g.setColor(palette.canvas());
			g.fillRect(0, 0, getWidth(), getHeight());
			g.setColor(palette.divider());
			g.fillRect(0, 0, getWidth(), line);
			g.fillRect(0, getHeight() - line, getWidth(), line);
			if (startTab != null) {
				paintTab(g, palette, startTab, widthOfStart(), line);
			}
			for (Tab tab : tabs) {
				if (tab.isVisible()) {
					paintTab(g, palette, tab, widthOf(tab), line);
				}
			}
		}

		private void paintTab(Graphics g, CanvasPalette palette, PartButton tab, int width, int line) {
			if (tab.isSelected()) { // it joins the window below it
				g.setColor(palette.nodeFill());
				g.fillRect(tab.getX(), 0, width, getHeight());
				g.setColor(palette.accent());
				g.fillRect(tab.getX(), 0, width, UIScale.scale(2));
			}
			g.setColor(palette.divider());
			g.fillRect(tab.getX() + width - line, 0, line, getHeight());
		}

		/** Inside the button, because the row has no room around it. */
		@Override
		void paintFocus(Graphics g, Rectangle bounds) {
			Rectangle inside = new Rectangle(bounds);
			inside.grow(0, -UIScale.scale(2));
			paintOutline(g, inside, -UIScale.scale(2f));
		}

		@Override
		public Dimension preferredLayoutSize(Container parent) {
			int width = widthOfStart(), height = more.getPreferredSize().height;
			for (Tab tab : tabs) {
				width += widthOf(tab);
				height = Math.max(height, tab.getPreferredSize().height);
			}
			return new Dimension(width, height);
		}

		@Override
		public Dimension minimumLayoutSize(Container parent) {
			return new Dimension(more.getPreferredSize().width, preferredLayoutSize(parent).height);
		}

		@Override
		public void addLayoutComponent(String name, Component c) {
			// the list of tabs is enough
		}

		@Override
		public void removeLayoutComponent(Component c) {
			// the list of tabs is enough
		}

		@Override
		public AccessibleContext getAccessibleContext() {
			if (accessibleContext == null) {
				accessibleContext = new AccessibleJPanel() {
					private static final long serialVersionUID = 1L;

					@Override
					public AccessibleRole getAccessibleRole() {
						return AccessibleRole.PAGE_TAB_LIST;
					}
				};
			}
			return accessibleContext;
		}
	}
}
