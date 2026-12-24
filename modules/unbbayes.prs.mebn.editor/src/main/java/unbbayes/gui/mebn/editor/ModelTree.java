package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToolTip;
import javax.swing.JTree;
import javax.swing.KeyStroke;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeExpansionListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreeCellRenderer;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;

import com.formdev.flatlaf.icons.FlatSearchIcon;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;

/**
 * The side bar's <i>Model</i> tab: the model, its MFrags, and in each MFrag its resident, input and context nodes, with
 * a field that filters them by name. Ordinary variables aren't in it; they have a tab of their own.
 * <p>
 * While the field has text, an MFrag with that name shows all its nodes, and any other MFrag only the nodes that match.
 * What was open before comes back when the field is emptied.
 */
class ModelTree extends JPanel {

	private static final long serialVersionUID = 1L;

	/** What the user can do with a row. The element is the model, an MFrag or a node. */
	interface Commands {

		/** Shows an element that was selected. */
		void open(Object element);

		/** Goes to what the inspector says about the selected element. */
		void inspect();

		void addMFrag();

		/** Adds a node to an MFrag. */
		void addNode(Part kind, MFrag mfrag);

		void delete(Object element);

		/** Gives an element another name. @return why it can't have it, in words; null if it has it now */
		String rename(Object element, String name);

		/** Shows a line of text in the status line; null for what it shows when there is nothing to say. */
		void say(String text);
	}

	private static final int MARGIN = 12;

	private final Words words;
	private final Commands commands;
	private final JTextField filter = new JTextField();
	private final Tree tree = new Tree();
	private final JTextArea nothing = Look.wrapped(""); // plain text: what was typed is never HTML
	private final CardLayout cards = new CardLayout();
	private final JPanel body = new JPanel(cards);
	private final JScrollPane scroll = new JScrollPane(tree, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
			JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
	/** The MFrags the user has open while there is no filter. */
	private final Set<MFrag> open = new HashSet<MFrag>();
	/** By identity: a node's hash code is its name's, which can change. */
	private final Map<Object, DefaultMutableTreeNode> rows = new IdentityHashMap<Object, DefaultMutableTreeNode>();
	private MultiEntityBayesianNetwork model;
	/** What is selected, also while the filter hides its row. */
	private Object current;
	/** On while the tree is filled or follows the canvas, so that it doesn't answer itself. */
	private boolean quiet;

	/** @param commands is told what the user selects and asks for */
	ModelTree(Words words, Commands commands) {
		super(new BorderLayout());
		this.words = words;
		this.commands = commands;
		setName("modelTab");
		filter.setName("modelFilter");
		filter.putClientProperty("JTextField.placeholderText", words.get("filter"));
		filter.putClientProperty("JTextField.showClearButton", true);
		filter.putClientProperty("JTextField.leadingIcon", new FlatSearchIcon());
		filter.getAccessibleContext().setAccessibleName(words.get("filter"));
		filter.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				fill();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				fill();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// only styles: there are none
			}
		});
		filter.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "toTree");
		filter.getActionMap().put("toTree", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				tree.requestFocusInWindow();
			}
		});
		tree.setName("modelTree");
		tree.setCellEditor(new RenameField(words.get("renameField"), commands::rename, commands::say));
		tree.getAccessibleContext().setAccessibleName(words.get("tree"));
		tree.addTreeSelectionListener(e -> {
			if (!quiet && e.getNewLeadSelectionPath() != null) {
				current = elementOf(e.getNewLeadSelectionPath());
				commands.open(current);
			}
		});
		tree.addTreeExpansionListener(new TreeExpansionListener() {
			@Override
			public void treeExpanded(TreeExpansionEvent event) {
				remember(event, true);
			}

			@Override
			public void treeCollapsed(TreeExpansionEvent event) {
				remember(event, false);
			}
		});
		nothing.setName("filterNothing");
		body.add(scroll, "tree");
		body.add(nothing, "nothing");
		add(filter, BorderLayout.NORTH);
		add(body, BorderLayout.CENTER);
		applyTheme();
	}

	private void remember(TreeExpansionEvent event, boolean opened) {
		Object element = elementOf(event.getPath());
		if (!quiet && filterText().isEmpty() && element instanceof MFrag) {
			if (opened) {
				open.add((MFrag) element);
			} else {
				open.remove(element);
			}
		}
	}

	private static Object elementOf(TreePath path) {
		return ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
	}

	private String filterText() {
		return filter.getText().trim().toLowerCase(Locale.ROOT);
	}

	/** Reads the model again. The selection and the open MFrags stay. */
	void setModel(MultiEntityBayesianNetwork model) {
		this.model = model;
		if (tree.isEditing() && !has(elementOf(tree.getEditingPath()))) {
			tree.cancelEditing(); // or new rows would end the edit, and give the name to something that is gone
		}
		open.retainAll(new HashSet<MFrag>(model.getDomainMFragList()));
		fill();
	}

	/** Whether the model has this very element, and not only one with its name. */
	private boolean has(Object element) {
		for (MFrag mfrag : model.getDomainMFragList()) {
			if (mfrag == element || nodesOf(mfrag).stream().anyMatch(node -> node == element)) {
				return true;
			}
		}
		return element == model;
	}

	private void fill() {
		if (model == null) {
			return;
		}
		String wanted = filterText();
		rows.clear();
		DefaultMutableTreeNode root = row(model);
		boolean any = wanted.isEmpty() || model.getDomainMFragList().isEmpty(); // no field to empty then
		for (MFrag mfrag : model.getDomainMFragList()) {
			boolean all = matches(mfrag.getName(), wanted);
			List<Node> shown = new ArrayList<Node>();
			for (Node node : nodesOf(mfrag)) {
				if (all || matches(Part.label(node, words), wanted)) {
					shown.add(node);
				}
			}
			if (all || !shown.isEmpty()) {
				any = true;
				DefaultMutableTreeNode row = row(mfrag);
				root.add(row);
				for (Node node : shown) {
					row.add(row(node));
				}
			}
		}
		quiet = true;
		try {
			tree.setModel(new Rows(root));
			for (Map.Entry<Object, DefaultMutableTreeNode> row : rows.entrySet()) {
				if (row.getKey() instanceof MFrag && (!wanted.isEmpty() || open.contains(row.getKey()))) {
					tree.expandPath(new TreePath(row.getValue().getPath()));
				}
			}
			show(current, false);
		} finally {
			quiet = false;
		}
		filter.setVisible(!model.getDomainMFragList().isEmpty()); // nothing to filter yet
		if (!any) {
			nothing.setText(words.get("filterNothing", filter.getText().trim()));
		}
		cards.show(body, any ? "tree" : "nothing");
	}

	private static boolean matches(String name, String wanted) {
		return name != null && name.toLowerCase(Locale.ROOT).contains(wanted);
	}

	private DefaultMutableTreeNode row(Object element) {
		DefaultMutableTreeNode row = new DefaultMutableTreeNode(element);
		rows.put(element, row);
		return row;
	}

	/** The nodes of an MFrag in the order the tree shows them: resident, input, context, then those of plug-ins. */
	static List<Node> nodesOf(MFrag mfrag) {
		List<Node> nodes = new ArrayList<Node>();
		nodes.addAll(mfrag.getResidentNodeList());
		nodes.addAll(mfrag.getInputNodeList());
		nodes.addAll(mfrag.getContextNodeList());
		// by identity: two nodes with the same name are equal
		Set<Node> known = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
		known.addAll(nodes);
		for (Node node : mfrag.getNodes()) {
			if (!known.contains(node) && !(node instanceof OrdinaryVariable)) {
				nodes.add(node);
			}
		}
		return nodes;
	}

	/**
	 * Selects a row, opens what it is in and scrolls to it, without opening it. An element that has no row, such as
	 * a variable, selects its MFrag.
	 */
	void select(Object element) {
		current = element;
		quiet = true;
		try {
			show(element, true);
		} finally {
			quiet = false;
		}
	}

	private void show(Object element, boolean scrollTo) {
		DefaultMutableTreeNode row = rows.get(element);
		if (row == null && element instanceof OrdinaryVariable) {
			row = rows.get(((OrdinaryVariable) element).getMFrag());
		}
		if (row == null) {
			tree.clearSelection();
			return;
		}
		TreePath path = new TreePath(row.getPath());
		if (path.equals(tree.getSelectionPath())) {
			return;
		}
		tree.setSelectionPath(path);
		if (scrollTo) {
			if (row.getUserObject() instanceof Node && filterText().isEmpty()) {
				// it was opened for the selection, and stays open when the filter is used and emptied
				open.add((MFrag) ((DefaultMutableTreeNode) row.getParent()).getUserObject());
			}
			tree.scrollPathToVisible(path);
		}
	}

	/** Names can be changed for the model, an MFrag and a resident node; the others are named by what they say. */
	static boolean canRename(Object element) {
		Part part = Part.of(element);
		return element != null && (part == Part.MODEL || part == Part.MFRAG || part == Part.RESIDENT);
	}

	/** Opens the field that renames a row. */
	void rename(Object element) {
		DefaultMutableTreeNode row = rows.get(element);
		if (row != null && canRename(element)) {
			tree.startEditingAtPath(new TreePath(row.getPath()));
		}
	}

	/** @return the menu of a row, which the click that asked for it has selected and opened */
	JPopupMenu menuOf(Object element) {
		JPopupMenu menu = new JPopupMenu();
		menu.setName("treeMenu");
		fillMenu(menu, element);
		return menu;
	}

	/** Adds what can be done with an element, also to the canvas' menu. */
	void fillMenu(JPopupMenu menu, Object element) {
		Part part = Part.of(element);
		if (canRename(element)) {
			// the tree has the key; the menu shows it
			item(menu, "menuRename", () -> rename(element)).setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0));
		}
		if (part == Part.MODEL) {
			menu.addSeparator();
			item(menu, "menuAddMFrag", commands::addMFrag);
		} else {
			if (part == Part.MFRAG) {
				menu.addSeparator();
				item(menu, "menuAddResident", () -> commands.addNode(Part.RESIDENT, (MFrag) element));
				item(menu, "menuAddInput", () -> commands.addNode(Part.INPUT, (MFrag) element));
				item(menu, "menuAddContext", () -> commands.addNode(Part.CONTEXT, (MFrag) element));
			}
			if (menu.getComponentCount() > 0) {
				menu.addSeparator();
			}
			item(menu, "menuDelete", () -> commands.delete(element));
		}
	}

	private JMenuItem item(JPopupMenu menu, String key, Runnable action) {
		JMenuItem item = new JMenuItem(words.get(key));
		item.setName(key);
		item.addActionListener(e -> action.run());
		menu.add(item);
		return item;
	}

	/**
	 * @return the row whose menu a click opens: the one at that height, also beside its name; below the last row the model's, so that
	 *         a click on nothing never offers to delete something
	 */
	TreePath rowForMenu(int x, int y) {
		TreePath path = tree.getClosestPathForLocation(x, y);
		Rectangle row = path == null ? null : tree.getPathBounds(path);
		return row != null && y >= row.y + row.height ? tree.getPathForRow(0) : path;
	}

	private void showMenu(TreePath path, int x, int y) {
		if (path != null && !tree.isEditing()) {
			tree.setSelectionPath(path); // the menu is about the row that is marked
			menuOf(elementOf(path)).show(tree, x, y);
		}
	}

	/** @return what a row does, for tests */
	Commands getCommands() {
		return commands;
	}

	/** @return the tree, for tests and for the window's focus */
	JTree getTree() {
		return tree;
	}

	JTextField getFilter() {
		return filter;
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (tree != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		CanvasPalette palette = CanvasPalette.current();
		int margin = UIScale.scale(MARGIN);
		setBackground(palette.nodeFill());
		body.setBackground(palette.nodeFill());
		setBorder(BorderFactory.createEmptyBorder(margin, 0, 0, 0));
		filter.setMargin(new java.awt.Insets(2, 4, 2, 4));
		scroll.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(8), 0, 0, 0));
		scroll.setBackground(palette.nodeFill());
		scroll.getViewport().setBackground(palette.nodeFill());
		Look.theme(nothing, Font.PLAIN, 0, true);
		nothing.setBorder(BorderFactory.createEmptyBorder(margin, margin, 0, margin));
		tree.applyTheme(palette);
	}

	/** The filter field has the tab's margins; the rows go from edge to edge, so that a long name has all the room. */
	@Override
	public void doLayout() {
		super.doLayout();
		int margin = UIScale.scale(MARGIN);
		filter.setBounds(margin, filter.getY(), Math.max(0, getWidth() - 2 * margin), filter.getHeight());
	}

	/** The rows' model. {@link RenameField} has renamed the element already, and the row keeps the element. */
	private class Rows extends DefaultTreeModel {

		private static final long serialVersionUID = 1L;

		Rows(DefaultMutableTreeNode root) {
			super(root);
		}

		@Override
		public void valueForPathChanged(TreePath path, Object name) {
			// the default would put the text in the element's place
		}
	}

	/** The rows: a shape and a name, and beside the model how many MFrags it has. */
	private class Tree extends JTree {

		private static final long serialVersionUID = 1L;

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

		Tree() {
			super(new DefaultTreeModel(new DefaultMutableTreeNode()));
			setRootVisible(true);
			setShowsRootHandles(false);
			getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
			setCellRenderer(new Row());
			setToggleClickCount(0); // a double-click renames; the arrow opens and closes
			setInvokesStopCellEditing(true); // a click elsewhere keeps the new name
			setEditable(true);
			// some themes have F2 for this, but not on a Mac
			getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0), "rename");
			getActionMap().put("rename", new AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(ActionEvent e) {
					if (getSelectionPath() != null) {
						rename(elementOf(getSelectionPath()));
					}
				}
			});
			getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "inspect");
			getActionMap().put("inspect", new AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(ActionEvent e) {
					if (getSelectionPath() != null) {
						commands.inspect();
					}
				}
			});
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
					if (e.isPopupTrigger()) {
						showMenu(rowForMenu(e.getX(), e.getY()), e.getX(), e.getY());
					}
				}
			});
			getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_CONTEXT_MENU, 0), "menu");
			getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_F10, InputEvent.SHIFT_DOWN_MASK), "menu");
			getActionMap().put("menu", new AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(ActionEvent e) {
					Rectangle row = getSelectionPath() == null ? null : getPathBounds(getSelectionPath());
					if (row != null) {
						showMenu(getSelectionPath(), row.x, row.y + row.height);
					}
				}
			});
			setToolTipText(""); // so that the rows' tooltips show
			addComponentListener(new ComponentAdapter() {
				/** The count at the right moves with the edge, and the tree keeps the sizes of its rows. */
				@Override
				public void componentResized(ComponentEvent e) {
					if (getModel().getRoot() != null) {
						((DefaultTreeModel) getModel()).nodeChanged((DefaultMutableTreeNode) getModel().getRoot());
					}
				}
			});
		}

		@Override
		public boolean isPathEditable(TreePath path) {
			return canRename(elementOf(path));
		}

		void applyTheme(CanvasPalette palette) {
			setBackground(palette.nodeFill());
			setBorder(BorderFactory.createEmptyBorder(0, UIScale.scale(12), 0, 0));
			setRowHeight(UIScale.scale(25));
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

		/** What typing the first letters finds, and what a screen reader says. */
		@Override
		public String convertValueToText(Object value, boolean selected, boolean expanded, boolean leaf, int row,
				boolean hasFocus) {
			Object element = value instanceof DefaultMutableTreeNode ? ((DefaultMutableTreeNode) value).getUserObject()
					: null;
			if (element == null || words == null) {
				return "";
			}
			if (element instanceof MFrag) {
				return ((MFrag) element).getName();
			}
			return element instanceof MultiEntityBayesianNetwork ? ((MultiEntityBayesianNetwork) element).getName()
					: Part.label((Node) element, words);
		}

		@Override
		public String getToolTipText(MouseEvent event) {
			TreePath path = getPathForLocation(event.getX(), event.getY());
			if (path == null) {
				return null;
			}
			// only a name that is cut needs one
			Rectangle row = getPathBounds(path);
			return row != null && row.x + row.width > getVisibleRect().x + getVisibleRect().width
					? convertValueToText(path.getLastPathComponent(), false, false, false, 0, false) : null;
		}

		/** A name is text, also when it begins with &lt;html>, as in {@link Row}. */
		@Override
		public JToolTip createToolTip() {
			JToolTip tip = super.createToolTip();
			tip.putClientProperty("html.disable", Boolean.TRUE);
			return tip;
		}
	}

	/** Paints a row. */
	private class Row extends JPanel implements TreeCellRenderer {

		private static final long serialVersionUID = 1L;

		private final JLabel name = new JLabel();
		private final JLabel count = new JLabel();
		/** The model's row: up to the right edge. */
		private int width;
		/** The selected row is bold, and the tree asks for a row's width only once, before it is. */
		private int bold;

		Row() {
			super(new BorderLayout());
			setOpaque(false);
			name.putClientProperty("html.disable", Boolean.TRUE); // a name is text, also when it begins with <html>
			add(name, BorderLayout.CENTER);
			add(count, BorderLayout.EAST);
		}

		@Override
		public Component getTreeCellRendererComponent(JTree tree, Object value, boolean selected, boolean expanded,
				boolean leaf, int row, boolean hasFocus) {
			Object element = ((DefaultMutableTreeNode) value).getUserObject();
			String text = tree.convertValueToText(value, selected, expanded, leaf, row, hasFocus);
			CanvasPalette palette = CanvasPalette.current();
			boolean root = element instanceof MultiEntityBayesianNetwork;
			name.setText(text);
			name.setIcon(element == null || root ? null : new PartIcon(Part.of(element)));
			name.setIconTextGap(UIScale.scale(8));
			name.setFont(tree.getFont().deriveFont(selected ? Font.BOLD : Font.PLAIN));
			name.setForeground(palette.text());
			Font strong = tree.getFont().deriveFont(Font.BOLD);
			bold = tree.getFontMetrics(strong).stringWidth(text) - tree.getFontMetrics(name.getFont()).stringWidth(text);
			int mfrags = root ? ((MultiEntityBayesianNetwork) element).getDomainMFragList().size() : 0;
			count.setText(!root ? null : mfrags == 0 ? words.get("mfragsNone") : words.count("mfrags", mfrags));
			count.setFont(tree.getFont().deriveFont(tree.getFont().getSize2D() - UIScale.scale(1f)));
			count.setForeground(palette.mutedText());
			count.setBorder(BorderFactory.createEmptyBorder(0, UIScale.scale(10), 0, UIScale.scale(12)));
			width = root ? tree.getParent() == null ? 0 : tree.getParent().getWidth() - tree.getInsets().left - UIScale.scale(2) : 0;
			getAccessibleContext().setAccessibleName(root ? text + ", " + count.getText()
					: element == null ? "" : text + ", " + words.get(Part.of(element).key));
			return this;
		}

		/** The tree gives a row all the width it asks for. It ends at the tree's edge, so that the label cuts the name and says so. */
		@Override
		public void setBounds(int x, int y, int width, int height) {
			super.setBounds(x, y, tree.getWidth() == 0 ? width : Math.max(0, Math.min(width, tree.getWidth() - x)), height);
		}

		/** The model's row is as wide as the tree, so that its count is at the right edge. */
		@Override
		public Dimension getPreferredSize() {
			Dimension size = super.getPreferredSize();
			size.width = Math.max(size.width + Math.max(0, bold), width);
			return size;
		}
	}
}
