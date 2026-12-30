package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.KeyboardFocusManager;
import java.awt.LayoutManager;
import java.awt.event.ActionEvent;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * The three columns of an editor (Core 5.0, #2981): the list at the left, the canvas, and the {@link SidePanel} at the
 * right. The user can change the width of the list and of the panel, with the mouse or, once the line between them has
 * the focus, with the left and right arrows.
 * <p>
 * <b>Folding.</b> In less than {@value #PANEL_FOLDS} px the panel is no longer beside the canvas. It is closed, and
 * {@link #setPanelOpen} opens it over the canvas. In less than {@value #LIST_FOLDS} px the list does the same. Then
 * the window shows a button that opens them: {@link #isPanelFolded} and {@link #isListFolded} say when, and the change
 * listeners are told. Only one of them is over the canvas at a time, and Esc closes it. What counts is the width of
 * these columns, not of the main window, because an editor may be one of several windows.
 * <p>
 * When the window gets wide again, the list comes back. The panel does too, unless it was closed: then it waits for
 * {@link #setPanelOpen}, which the window calls on the next selection.
 * <p>
 * <b>Widths.</b> Beside the list and the panel, the canvas keeps 320 px. In a window that is too
 * small for the widths that were chosen, the columns are narrower than that, and get their widths back when it grows.
 * <p>
 * When the panel or the list closes while it has the keyboard's focus, the focus goes back to where it was.
 * <p>
 * It needs nothing from the main window, and it follows a change of theme while it is open. Use it on the interface
 * thread, like every Swing component.
 * <p>
 * <b>Not yet public API:</b> nothing in Core 4.x uses it, and it may change until MEBN 2.0 ships.
 */
public class EditorColumns extends JPanel {

	private static final long serialVersionUID = 1L;

	/** Below this width the panel folds, in pixels at 100%. */
	public static final int PANEL_FOLDS = 1000;
	/** Below this width the list folds, in pixels at 100%. */
	public static final int LIST_FOLDS = 800;

	private static final int LIST_WIDTH = 252, PANEL_WIDTH = 284;
	/** How far a list grows by itself to show the names of all its tabs. */
	private static final int LIST_GROWS_TO = 340;
	/** The least the user can make them; the panel's buttons don't wrap. */
	private static final int SMALLEST_LIST = 180, SMALLEST_PANEL = 240, SMALLEST_CANVAS = 320;
	/** How much of the canvas shows next to a column that is over it. */
	private static final int CANVAS_BESIDE_OVER = 40;
	/** How far one press of an arrow moves a line. */
	private static final int STEP = 16;

	private final Component listContent;
	private final Side list;
	private final Side panel;
	private final Component canvas;

	/** @param list, canvas, panel what stands in each column; a {@link TextTabs} as list decides how wide it starts */
	public EditorColumns(Component list, Component canvas, SidePanel panel) {
		this(list, canvas, panel, unbbayes.util.ResourceController.newInstance()
				.getBundle(unbbayes.gui.resources.GuiResources.class.getName()));
	}

	/** @param resource the words, from {@code unbbayes.gui.resources.GuiResources} */
	EditorColumns(Component list, Component canvas, SidePanel panel, ResourceBundle resource) {
		super(null);
		this.listContent = list;
		this.canvas = canvas;
		this.list = new Side(list, 1, LIST_FOLDS, resource.getString("columnsListWidth"));
		this.panel = new Side(panel, -1, PANEL_FOLDS, resource.getString("columnsPanelWidth"));
		this.list.divider.setName("listWidth"); // the same in every language, for tests and picture scenarios
		this.panel.divider.setName("panelWidth");
		setLayout(new Columns());
		// the first ones are painted over the ones after them
		add(this.panel.divider);
		add(this.panel);
		add(this.list.divider);
		add(this.list);
		add(canvas);
		panel.addCloseListener(e -> setPanelOpen(false));
		getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "closeOver");
		getActionMap().put("closeOver", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			/** Off when there is nothing to close, so that Esc can mean something else to the window. */
			@Override
			public boolean isEnabled() {
				return EditorColumns.this.list.isOver() || EditorColumns.this.panel.isOver();
			}

			@Override
			public void actionPerformed(ActionEvent e) {
				if (EditorColumns.this.list.isOver()) {
					setListOpen(false);
				} else {
					setPanelOpen(false);
				}
			}
		});
	}

	/** @return the parts that F6 goes through, in their order: list, canvas, panel; a closed one doesn't show */
	List<JComponent> getParts() {
		List<JComponent> parts = new ArrayList<JComponent>();
		parts.add(list);
		if (canvas instanceof ModelTableDock) { // the canvas with its table under it
			parts.addAll(((ModelTableDock) canvas).getParts());
		} else if (canvas instanceof JComponent) {
			parts.add((JComponent) canvas);
		}
		parts.add(panel);
		return parts;
	}

	/** @return whether the panel shows, beside the canvas or over it */
	public boolean isPanelOpen() {
		return panel.isOpen();
	}

	/**
	 * Shows the panel or closes it. In a narrow window it opens over the canvas. When it closes with the focus inside, the
	 * focus goes back to where it was at the last call that opened it, also if it was open already.
	 */
	public void setPanelOpen(boolean open) {
		setOpen(panel, list, open);
	}

	/** @return whether there is too little width to have the panel beside the canvas */
	public boolean isPanelFolded() {
		return panel.folded;
	}

	/** @return whether the list shows, beside the canvas or over it */
	public boolean isListOpen() {
		return list.isOpen();
	}

	/** Shows the list or closes it. In a narrow window it opens over the canvas. */
	public void setListOpen(boolean open) {
		setOpen(list, panel, open);
	}

	/** @return whether there is too little width to have the list beside the canvas */
	public boolean isListFolded() {
		return list.folded;
	}

	/** @return the width of the panel's column, in pixels at 100%; it may be narrower while the window is too small */
	public int getPanelWidth() {
		return panel.width > 0 ? panel.width : PANEL_WIDTH;
	}

	/** Changes the width of the panel's column, for example to the one the user left. The canvas keeps some room. */
	public void setPanelWidth(int width) {
		setWidth(panel, width);
	}

	/** @return the width of the list's column, in pixels at 100%; it may be narrower while the window is too small */
	public int getListWidth() {
		if (list.width > 0) {
			return list.width;
		}
		int names = listContent instanceof TextTabs
				? (int) Math.ceil(UIScale.unscale((float) ((TextTabs) listContent).getWidthOfAllTabs())) : 0;
		return Math.max(LIST_WIDTH, Math.min(LIST_GROWS_TO, names));
	}

	/** @return whether {@link #getListWidth} was chosen, by the user or by {@link #setListWidth}; if not, it follows the tabs */
	public boolean isListWidthChosen() {
		return list.width > 0;
	}

	/** Changes the width of the list's column, for example to the one the user left. The canvas keeps some room. */
	public void setListWidth(int width) {
		setWidth(list, width);
	}

	/** @param listener is told when a column opens, closes, folds, unfolds or changes its width */
	public void addChangeListener(ChangeListener listener) {
		listenerList.add(ChangeListener.class, listener);
	}

	public void removeChangeListener(ChangeListener listener) {
		listenerList.remove(ChangeListener.class, listener);
	}

	private void changed() {
		list.showOrHide();
		panel.showOrHide();
		revalidate();
		repaint();
		ChangeEvent event = new ChangeEvent(this);
		for (ChangeListener listener : listenerList.getListeners(ChangeListener.class)) {
			listener.stateChanged(event);
		}
	}

	private void setOpen(Side side, Side other, boolean open) {
		if (open && !side.hasFocusInside()) {
			side.focusBefore = new WeakReference<Component>(focusOwner());
		}
		if (side.isOpen() == open) {
			return;
		}
		boolean hadFocus = !open && side.hasFocusInside();
		if (side.folded) {
			side.over = open;
			if (open) {
				other.over = false;
			} else if (side == panel) {
				side.beside = false; // the next selection brings it back; the list has nothing that would
			}
		} else {
			side.beside = open;
		}
		changed();
		if (hadFocus) {
			Component back = side.focusBefore == null ? null : side.focusBefore.get();
			if (back == null || !back.isShowing() || !back.requestFocusInWindow()) {
				Component inCanvas = PartKeys.firstControl(canvas);
				(inCanvas == null ? canvas : inCanvas).requestFocusInWindow();
			}
		}
	}

	/** @return what has the keyboard's focus; a test's window can't take it, so a test answers for itself */
	Component focusOwner() {
		return KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
	}

	private void setWidth(Side side, int width) {
		int allowed = Math.max(side.least(), width);
		if (getWidth() > 0) {
			Side other = other(side);
			int othersWidth = other.standsBeside() ? shownWidth(other) : 0;
			int most = widthAt100() - (side.folded ? CANVAS_BESIDE_OVER : SMALLEST_CANVAS + othersWidth);
			allowed = Math.max(side.least(), Math.min(most, width));
			if (side.width > 0 && allowed == shownWidth(side)) {
				return; // nothing would move, so a wider one that was chosen stays chosen
			}
			if (!side.folded && othersWidth > 0 && other.width > 0) {
				other.width = othersWidth; // else it would take the room that this one gives
			}
		}
		if (side.width != allowed) {
			side.width = allowed;
			changed();
		}
	}

	private Side other(Side side) {
		return side == list ? panel : list;
	}

	/** @return the width of these columns, in pixels at 100% */
	private int widthAt100() {
		return (int) UIScale.unscale((float) getWidth());
	}

	/**
	 * How wide a column is in this window: what was chosen, or less if the canvas would have too little room. Then the
	 * chosen widths give way, each by its share of what it has above its least. A width that nobody chose stays, since
	 * there is always room for it.
	 *
	 * @return the width in pixels at 100%
	 */
	private int shownWidth(Side side) {
		int width = side.currentWidth();
		if (side.folded) {
			return Math.max(0, Math.min(width, widthAt100() - CANVAS_BESIDE_OVER));
		}
		Side other = other(side);
		int tooMuch = width + (other.standsBeside() ? other.currentWidth() : 0) - (widthAt100() - SMALLEST_CANVAS);
		int gives = side.canGive();
		if (tooMuch <= 0 || gives == 0) {
			return width;
		}
		int all = gives + (other.standsBeside() ? other.canGive() : 0);
		double share = tooMuch * (double) gives / all;
		// one of them rounds up and the other down, so that together they give what is needed
		return width - Math.min(gives, (int) (side == list ? Math.ceil(share) : Math.floor(share)));
	}

	/** Folds and unfolds before the layout, so that a listener can still change the window around these columns. */
	@Override
	public void setBounds(int x, int y, int width, int height) {
		boolean resized = width != getWidth();
		super.setBounds(x, y, width, height);
		if (resized && list != null && list.fold(width) | panel.fold(width)) {
			changed();
		}
	}

	/** The columns overlap: the lines between them always, and in a narrow window the list and the panel. */
	@Override
	public boolean isOptimizedDrawingEnabled() {
		return false;
	}

	/** @return the line that changes the width of the list, for tests */
	Component getListDivider() {
		return list.divider;
	}

	/** @return the line that changes the width of the panel, for tests */
	Component getPanelDivider() {
		return panel.divider;
	}

	/** The list or the panel, with the state of its column. */
	private class Side extends JPanel {

		private static final long serialVersionUID = 1L;

		private final int foldsAt;
		private final Divider divider;
		/** The width the user chose, in pixels at 100%; 0 until then. */
		private int width;
		/** Whether it shows when there is room beside the canvas. */
		private boolean beside = true;
		/** Whether it shows over the canvas, when there is no room beside it. */
		private boolean over;
		private boolean folded;
		private WeakReference<Component> focusBefore;

		/** @param direction 1 if it grows when its line moves to the right, -1 if it shrinks */
		Side(Component content, int direction, int foldsAt, String widthName) {
			super(new BorderLayout());
			this.foldsAt = foldsAt;
			divider = new Divider(this, direction, widthName);
			add(content, BorderLayout.CENTER);
			MouseAdapter nothing = new MouseAdapter() {
			};
			addMouseListener(nothing); // else a click or the wheel over it would reach the canvas below
			addMouseMotionListener(nothing);
			addMouseWheelListener(nothing);
		}

		boolean isOpen() {
			return folded ? over : beside;
		}

		boolean standsBeside() {
			return !folded && beside;
		}

		/** @return the least the user can make it, in pixels at 100% */
		int least() {
			return this == list ? SMALLEST_LIST : SMALLEST_PANEL;
		}

		/** @return how much narrower it can be for the canvas's sake; nothing if its width wasn't chosen */
		int canGive() {
			return width > 0 ? width - least() : 0;
		}

		boolean isOver() {
			return folded && over;
		}

		/** @return whether this width folds or unfolds it */
		boolean fold(int columnsWidth) {
			boolean now = columnsWidth < UIScale.scale(foldsAt);
			if (now == folded) {
				return false;
			}
			if (over) {
				beside = true; // it was open over the canvas, and stays open
			}
			over = false;
			folded = now;
			return true;
		}

		void showOrHide() {
			setVisible(isOpen());
			divider.setVisible(isOpen());
		}

		boolean hasFocusInside() {
			Component owner = focusOwner();
			return owner != null && (SwingUtilities.isDescendingFrom(owner, this) || owner == divider);
		}

		int currentWidth() {
			return this == list ? getListWidth() : getPanelWidth();
		}
	}

	/** Places the columns. */
	private class Columns implements LayoutManager {

		@Override
		public void layoutContainer(Container parent) {
			int width = getWidth();
			int height = getHeight();
			int left = place(list, width, height);
			int right = place(panel, width, height);
			canvas.setBounds(left, 0, Math.max(0, width - left - right), height);
		}

		/** @return the width it takes from the canvas */
		private int place(Side side, int width, int height) {
			if (!side.isOpen()) {
				return 0;
			}
			int w = UIScale.scale(shownWidth(side));
			int x = side == list ? 0 : width - w;
			side.setBounds(x, 0, w, height);
			int line = side.divider.getPreferredSize().width;
			side.divider.setBounds(side == list ? w - 1 : x + 1 - line, 0, line, height);
			return side.folded ? 0 : w;
		}

		@Override
		public Dimension preferredLayoutSize(Container parent) {
			int width = canvas.getPreferredSize().width;
			int height = canvas.getPreferredSize().height;
			for (Side side : new Side[] {list, panel}) {
				if (side.isOpen()) {
					width += side.folded ? 0 : UIScale.scale(side.currentWidth());
					height = Math.max(height, side.getPreferredSize().height);
				}
			}
			return new Dimension(width, height);
		}

		@Override
		public Dimension minimumLayoutSize(Container parent) {
			return new Dimension(UIScale.scale(SMALLEST_CANVAS), 0);
		}

		@Override
		public void addLayoutComponent(String name, Component c) {
			// the fields are enough
		}

		@Override
		public void removeLayoutComponent(Component c) {
			// the fields are enough
		}
	}

	/** The line at the edge of a column: 1 px to see, and a few more over the canvas to take hold of. */
	private class Divider extends JComponent {

		private static final long serialVersionUID = 1L;

		private final int direction;
		private boolean focused;

		Divider(final Side side, final int direction, String name) {
			this.direction = direction;
			setFocusable(true);
			setCursor(Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR));
			getAccessibleContext().setAccessibleName(name);
			MouseAdapter drag = new MouseAdapter() {
				private int from;
				private int widthThen;

				@Override
				public void mousePressed(MouseEvent e) {
					from = e.getXOnScreen();
					widthThen = shownWidth(side);
				}

				@Override
				public void mouseDragged(MouseEvent e) {
					float moved = UIScale.unscale((float) (e.getXOnScreen() - from));
					setWidth(side, widthThen + direction * Math.round(moved));
				}
			};
			addMouseListener(drag);
			addMouseMotionListener(drag);
			onArrow(side, KeyEvent.VK_LEFT, -STEP);
			onArrow(side, KeyEvent.VK_RIGHT, STEP);
			addFocusListener(new FocusListener() {
				@Override
				public void focusGained(FocusEvent e) {
					focused = true;
					repaint();
				}

				@Override
				public void focusLost(FocusEvent e) {
					focused = false;
					repaint();
				}
			});
		}

		private void onArrow(final Side side, int key, final int step) {
			getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(key, 0), "move" + step);
			getActionMap().put("move" + step, new AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(ActionEvent e) {
					setWidth(side, shownWidth(side) + direction * step);
				}
			});
		}

		@Override
		public Dimension getPreferredSize() {
			return new Dimension(UIScale.scale(6), 0);
		}

		@Override
		protected void paintComponent(Graphics g) {
			CanvasPalette palette = CanvasPalette.current();
			int line = Math.max(1, UIScale.scale(focused ? 2 : 1));
			g.setColor(focused ? palette.text() : palette.divider());
			g.fillRect(direction > 0 ? 0 : getWidth() - line, 0, line, getHeight());
		}

		@Override
		public AccessibleContext getAccessibleContext() {
			if (accessibleContext == null) {
				accessibleContext = new AccessibleJComponent() {
					private static final long serialVersionUID = 1L;

					@Override
					public AccessibleRole getAccessibleRole() {
						return AccessibleRole.SPLIT_PANE;
					}
				};
			}
			return accessibleContext;
		}
	}
}
