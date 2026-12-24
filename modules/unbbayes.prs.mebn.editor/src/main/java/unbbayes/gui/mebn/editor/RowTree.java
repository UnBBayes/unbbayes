package unbbayes.gui.mebn.editor;

import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JToolTip;
import javax.swing.JTree;
import javax.swing.KeyStroke;
import javax.swing.plaf.basic.BasicTreeUI;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreeCellRenderer;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * The tree of a tab of the side bar: each row has a shape, a name, and some have a count at the right edge. F2, a double-click
 * or the row's menu renames, Enter goes to the inspector, and a right click, the menu key or Shift+F10 opens the menu.
 * <p>
 * Each row is a {@link DefaultMutableTreeNode} whose user object is the element it shows. The subclass says what an element
 * is called and what can be done with it. {@link JTree}'s constructor asks before the subclass's fields are there; the element
 * is null then.
 */
abstract class RowTree extends JTree {

	private static final long serialVersionUID = 1L;

	/** Why nothing can be renamed or done from a menu now; null when it can (#2880). */
	private String paused;

	RowTree() {
		super(new DefaultTreeModel(new DefaultMutableTreeNode()));
		getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
		setCellRenderer(new Row());
		setToggleClickCount(0); // a double-click renames; the arrow opens and closes
		setInvokesStopCellEditing(true); // a click elsewhere keeps the new name
		setEditable(true);
		// some themes have F2 for this, but not on a Mac
		onKey("rename", () -> rename(selected()), KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0));
		onKey("inspect", this::inspect, KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
		onKey("menu", () -> {
			Rectangle row = getPathBounds(getSelectionPath());
			if (row != null) {
				showMenu(getSelectionPath(), row.x, row.y + row.height);
			}
		}, KeyStroke.getKeyStroke(KeyEvent.VK_CONTEXT_MENU, 0), KeyStroke.getKeyStroke(KeyEvent.VK_F10, InputEvent.SHIFT_DOWN_MASK));
		addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				popup(e);
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				popup(e); // Windows asks for the menu here
			}

			private void popup(MouseEvent e) {
				if (e.isPopupTrigger() && isEnabled()) {
					showMenu(rowForMenu(e.getX(), e.getY()), e.getX(), e.getY());
				}
			}
		});
		setToolTipText(""); // so that the rows' tooltips show
		addComponentListener(new ComponentAdapter() {
			/** The counts at the right move with the edge, and the tree keeps the sizes of its rows. */
			@Override
			public void componentResized(ComponentEvent e) {
				for (int row = 0; row < getRowCount(); row++) {
					((DefaultTreeModel) getModel()).nodeChanged((DefaultMutableTreeNode) getPathForRow(row).getLastPathComponent());
				}
			}
		});
	}

	/** @return the element's name, as the row shows it */
	abstract String label(Object element);

	/** @return the element's shape, or null */
	abstract Icon icon(Object element);

	/** @return what is at the right edge of the element's row, or null */
	abstract String count(Object element);

	/** @return a second line below the element's name, muted; null for none. All rows are as high then, see {@link #hasSecondLine}. */
	String below(Object element) {
		return null;
	}

	/** @return what is wrong with an element, in words: its row is marked, and the tooltip says it; null for nothing */
	String problem(Object element) {
		return null;
	}

	/** @return whether the rows have room for {@link #below} */
	boolean hasSecondLine() {
		return false;
	}

	/** @return what a screen reader says */
	abstract String spoken(Object element);

	abstract boolean canRename(Object element);

	/** Opens the field that renames an element's row. */
	abstract void rename(Object element);

	/** Goes to what the inspector says about the selected element. */
	abstract void inspect();

	/** @return the menu of a row, which is selected */
	abstract JPopupMenu menuOf(Object element);

	/** Does something with the selected row; without one the key does nothing. */
	final void onKey(String name, Runnable action, KeyStroke... keys) {
		for (KeyStroke key : keys) {
			getInputMap().put(key, name);
		}
		getActionMap().put(name, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				if (getSelectionPath() != null) {
					action.run();
				}
			}
		});
	}

	static Object elementOf(TreePath path) {
		return ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
	}

	/** @return the selected element, or null */
	final Object selected() {
		return getSelectionPath() == null ? null : elementOf(getSelectionPath());
	}

	/** @return the row whose menu a click opens: the one at that height, also beside its name; null for none */
	TreePath rowForMenu(int x, int y) {
		TreePath path = getClosestPathForLocation(x, y);
		Rectangle row = path == null ? null : getPathBounds(path);
		return row != null && y >= row.y + row.height ? null : path;
	}

	private void showMenu(TreePath path, int x, int y) {
		if (path != null && !isEditing()) {
			setSelectionPath(path); // the menu is about the row that is marked
			menuFor(elementOf(path)).show(this, x, y);
		}
	}

	/** @return the menu of a row, with what edits turned off while editing is paused */
	final JPopupMenu menuFor(Object element) {
		JPopupMenu menu = menuOf(element);
		if (paused != null) {
			Pause.apply(menu, paused);
		}
		return menu;
	}

	/** Turns renaming and the menus off. A name that is being typed is given up. @param why the tooltip; null turns them on */
	final void setPaused(String why) {
		if (why != null) {
			cancelEditing();
		}
		paused = why;
	}

	final boolean isPaused() {
		return paused != null;
	}

	@Override
	public boolean isPathEditable(TreePath path) {
		return paused == null && canRename(elementOf(path));
	}

	void applyTheme(CanvasPalette palette) {
		setBackground(palette.nodeFill());
		setBorder(BorderFactory.createEmptyBorder(0, UIScale.scale(12), 0, 0));
		setRowHeight(UIScale.scale(hasSecondLine() ? 40 : 25));
		Map<String, Object> style = new LinkedHashMap<String, Object>();
		style.put("wideSelection", true);
		style.put("selectionBackground", palette.selectionFill());
		style.put("selectionInactiveBackground", palette.selectionFill());
		style.put("selectionForeground", palette.text());
		style.put("selectionInactiveForeground", palette.text());
		style.put("icon.expandedColor", palette.mutedText());
		style.put("icon.collapsedColor", palette.mutedText());
		putClientProperty("FlatLaf.style", style);
	}

	/** The tree is as wide as the side bar: a name that is longer is cut at its end, and its tooltip has all of it. */
	@Override
	public boolean getScrollableTracksViewportWidth() {
		return true;
	}

	/** Showing a row moves the tree only up or down: a long name would push the left edge, where all names begin, out of sight. */
	@Override
	public void scrollRectToVisible(Rectangle place) {
		super.scrollRectToVisible(new Rectangle(getVisibleRect().x, place.y, 1, place.height));
	}

	/** What typing the first letters finds. */
	@Override
	public String convertValueToText(Object value, boolean selected, boolean expanded, boolean leaf, int row, boolean hasFocus) {
		Object element = value instanceof DefaultMutableTreeNode ? ((DefaultMutableTreeNode) value).getUserObject() : null;
		return element == null ? "" : label(element);
	}

	@Override
	public String getToolTipText(MouseEvent event) {
		TreePath path = getPathForLocation(event.getX(), event.getY());
		if (path == null) {
			return null;
		}
		if (problem(elementOf(path)) != null) {
			return problem(elementOf(path));
		}
		// only a name that is cut needs one
		Rectangle row = getPathBounds(path);
		String second = below(elementOf(path));
		return row != null && row.x + row.width > getVisibleRect().x + getVisibleRect().width
				? convertValueToText(path.getLastPathComponent(), false, false, false, 0, false) + (second == null ? "" : " \u00b7 " + second)
				: null;
	}

	/** A name is text, also when it begins with &lt;html>, as in {@link Row}. */
	@Override
	public JToolTip createToolTip() {
		JToolTip tip = super.createToolTip();
		tip.putClientProperty("html.disable", Boolean.TRUE);
		return tip;
	}

	/** @return how far from the tree's left edge the rows of this depth begin */
	private int indent(int level) {
		if (!(getUI() instanceof BasicTreeUI)) {
			return 0;
		}
		BasicTreeUI ui = (BasicTreeUI) getUI();
		int depth = level + (isRootVisible() ? 0 : -1) + (getShowsRootHandles() ? 1 : 0);
		return depth * (ui.getLeftChildIndent() + ui.getRightChildIndent());
	}

	/** The rows' model. {@link RenameField} has renamed the element already, and the row keeps the element. */
	static class Rows extends DefaultTreeModel {

		private static final long serialVersionUID = 1L;

		Rows(DefaultMutableTreeNode root) {
			super(root);
		}

		@Override
		public void valueForPathChanged(TreePath path, Object name) {
			// the default would put the text in the element's place
		}
	}

	/** An icon of a row that is off. */
	private static class Faded implements Icon {

		private final Icon icon;

		Faded(Icon icon) {
			this.icon = icon;
		}

		@Override
		public void paintIcon(Component on, Graphics g, int x, int y) {
			Graphics2D faded = (Graphics2D) g.create();
			faded.setComposite(AlphaComposite.SrcOver.derive(0.42f)); // as the tools that are off
			icon.paintIcon(on, faded, x, y);
			faded.dispose();
		}

		@Override
		public int getIconWidth() {
			return icon.getIconWidth();
		}

		@Override
		public int getIconHeight() {
			return icon.getIconHeight();
		}
	}

	/** Paints a row. */
	private class Row extends JPanel implements TreeCellRenderer {

		private static final long serialVersionUID = 1L;

		private final JLabel name = new JLabel();
		private final JLabel count = new JLabel();
		/** Below the name; it has no text in most trees. */
		private final JLabel second = new JLabel();
		/** Of a row with a count: up to the right edge. */
		private int width;
		/** The selected row is bold, and the tree asks for a row's width only once, before it is. */
		private int bold;

		Row() {
			super(new BorderLayout());
			setOpaque(false);
			name.putClientProperty("html.disable", Boolean.TRUE); // a name is text, also when it begins with <html>
			add(name, BorderLayout.CENTER);
			add(count, BorderLayout.EAST);
			if (hasSecondLine()) {
				second.putClientProperty("html.disable", Boolean.TRUE);
				add(second, BorderLayout.SOUTH);
			}
		}

		@Override
		public Component getTreeCellRendererComponent(JTree tree, Object value, boolean selected, boolean expanded,
				boolean leaf, int row, boolean hasFocus) {
			DefaultMutableTreeNode node = (DefaultMutableTreeNode) value;
			Object element = node.getUserObject();
			String text = tree.convertValueToText(value, selected, expanded, leaf, row, hasFocus);
			CanvasPalette palette = CanvasPalette.current();
			name.setText(text);
			name.setIcon(element == null ? null : icon(element));
			name.setIconTextGap(UIScale.scale(8));
			name.setFont(tree.getFont().deriveFont(selected ? Font.BOLD : Font.PLAIN));
			name.setForeground(palette.text());
			name.setEnabled(tree.isEnabled()); // then the text has the theme's colour of text that is off
			name.setDisabledIcon(name.getIcon() == null ? null : new Faded(name.getIcon())); // Swing would draw none
			Font strong = tree.getFont().deriveFont(Font.BOLD);
			bold = tree.getFontMetrics(strong).stringWidth(text) - tree.getFontMetrics(name.getFont()).stringWidth(text);
			String problem = element == null ? null : problem(element);
			String number = problem != null ? "!" : element == null ? null : count(element);
			count.setText(number);
			count.setFont(problem != null ? strong : tree.getFont().deriveFont(tree.getFont().getSize2D() - UIScale.scale(1f)));
			count.setForeground(problem != null ? palette.warning() : palette.mutedText());
			count.setBorder(BorderFactory.createEmptyBorder(0, UIScale.scale(10), 0, UIScale.scale(12)));
			if (hasSecondLine()) {
				second.setText(element == null ? null : below(element));
				second.setFont(count.getFont());
				second.setForeground(palette.mutedText());
				int icon = name.getIcon() == null ? 0 : name.getIcon().getIconWidth() + name.getIconTextGap();
				second.setBorder(BorderFactory.createEmptyBorder(0, icon, UIScale.scale(4), 0)); // it begins where the name does
				name.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(4), 0, 0, 0));
			}
			width = number == null || tree.getParent() == null ? 0
					: tree.getParent().getWidth() - tree.getInsets().left - indent(node.getLevel()) - UIScale.scale(2);
			getAccessibleContext().setAccessibleName(element == null ? "" : spoken(element) + (problem == null ? "" : ", " + problem));
			return this;
		}

		/** The tree gives a row all the width it asks for. It ends at the tree's edge, so that the label cuts the name and says so. */
		@Override
		public void setBounds(int x, int y, int width, int height) {
			int edge = RowTree.this.getWidth();
			super.setBounds(x, y, edge == 0 ? width : Math.max(0, Math.min(width, edge - x)), height);
		}

		/** A row with a count is as wide as the tree, so that the count is at the right edge. */
		@Override
		public Dimension getPreferredSize() {
			Dimension size = super.getPreferredSize();
			size.width = Math.max(size.width + Math.max(0, bold), width);
			return size;
		}
	}
}
