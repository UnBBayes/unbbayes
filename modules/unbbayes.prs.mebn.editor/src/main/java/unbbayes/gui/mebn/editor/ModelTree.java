package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.KeyStroke;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeExpansionListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreePath;

import com.formdev.flatlaf.icons.FlatSearchIcon;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.OrdinaryVariable;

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

		/** @return what is wrong with a node, in words; null for nothing */
		String problemOf(Node node);

		/** @return whether an MFrag has a card on the map; only the user hides one */
		boolean isOnMap(MFrag mfrag);

		/** Takes an MFrag's card off the map, or puts it back. */
		void showOnMap(MFrag mfrag, boolean shown);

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
	/** What is wrong with the nodes, by identity. It is asked once each time the model is read, and not whenever a row is painted. */
	private final Map<Object, String> problems = new IdentityHashMap<Object, String>();
	private MultiEntityBayesianNetwork model;
	/** What is selected, also while the filter hides its row. */
	private Object current;
	/** On while the tree is filled or follows the canvas, so that it doesn't answer itself. */
	private boolean quiet;

	/** @param commands is told what the user selects and asks for */
	ModelTree(Words words, Commands commands) {
		this(words, commands, "model", words.get("tree"), words.get("filter"));
	}

	/**
	 * @param name       the beginning of the parts' names for tests
	 * @param spoken     what a screen reader calls the tree
	 * @param filterWord what the empty filter field says
	 */
	ModelTree(Words words, Commands commands, String name, String spoken, String filterWord) {
		super(new BorderLayout());
		this.words = words;
		this.commands = commands;
		setName(name + "Tab");
		filter.setName(name + "Filter");
		filter.putClientProperty("JTextField.placeholderText", filterWord);
		filter.putClientProperty("JTextField.showClearButton", true);
		filter.putClientProperty("JTextField.leadingIcon", new FlatSearchIcon());
		filter.getAccessibleContext().setAccessibleName(filterWord);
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
		tree.setName(name + "Tree");
		tree.setCellEditor(new RenameField(words.get("renameField"), commands::rename, commands::say));
		tree.getAccessibleContext().setAccessibleName(spoken);
		tree.addTreeSelectionListener(e -> {
			if (!quiet && e.getNewLeadSelectionPath() != null) {
				current = RowTree.elementOf(e.getNewLeadSelectionPath());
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

	/** @return the first node with a problem in an MFrag's closed row, where nobody would see it; null for none */
	private Node hiddenProblem(MFrag mfrag) {
		DefaultMutableTreeNode row = rows.get(mfrag);
		return row == null || tree.isExpanded(new TreePath(row.getPath())) ? null
				: childrenOf(mfrag).stream().filter(problems::containsKey).findFirst().orElse(null);
	}

	private void remember(TreeExpansionEvent event, boolean opened) {
		// its mark comes or goes, and the tree keeps the sizes of its rows
		((RowTree.Rows) tree.getModel()).nodeChanged((DefaultMutableTreeNode) event.getPath().getLastPathComponent());
		Object element = RowTree.elementOf(event.getPath());
		if (!quiet && filterText().isEmpty() && element instanceof MFrag) {
			if (opened) {
				open.add((MFrag) element);
			} else {
				open.remove(element);
			}
		}
	}

	private String filterText() {
		return filter.getText().trim().toLowerCase(Locale.ROOT);
	}

	/** Reads the model again. The selection and the open MFrags stay. */
	void setModel(MultiEntityBayesianNetwork model) {
		this.model = model;
		if (tree.isEditing() && !has(RowTree.elementOf(tree.getEditingPath()))) {
			tree.cancelEditing(); // or new rows would end the edit, and give the name to something that is gone
		}
		problems.clear();
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (Node node : childrenOf(mfrag)) {
				String problem = commands.problemOf(node);
				if (problem != null) {
					problems.put(node, problem);
				}
			}
		}
		open.retainAll(new HashSet<MFrag>(model.getDomainMFragList()));
		fill();
	}

	/** Whether the model has this very element, and not only one with its name. */
	private boolean has(Object element) {
		for (MFrag mfrag : model.getDomainMFragList()) {
			if (mfrag == element || childrenOf(mfrag).stream().anyMatch(node -> node == element)) {
				return true;
			}
		}
		return element == model;
	}

	// ---- what the Variables tab does in another way ----

	/** @return the nodes that have a row under their MFrag */
	List<Node> childrenOf(MFrag mfrag) {
		return nodesOf(mfrag);
	}

	/** @return what the filter looks for in a node */
	String soughtOf(Node node) {
		return labelOf(node);
	}

	String labelOf(Object element) {
		return element instanceof MFrag ? ((MFrag) element).getName()
				: element instanceof MultiEntityBayesianNetwork ? ((MultiEntityBayesianNetwork) element).getName()
						: Part.label((Node) element, words);
	}

	/** @return the muted text beside a row's name; null for none */
	String countOf(Object element) {
		if (!(element instanceof MultiEntityBayesianNetwork)) {
			return null;
		}
		int mfrags = ((MultiEntityBayesianNetwork) element).getDomainMFragList().size();
		return mfrags == 0 ? words.get("mfragsNone") : words.count("mfrags", mfrags);
	}

	/** @return the MFrag whose row stands for a node that has none here; null for a node that has one */
	MFrag homeOf(Node node) {
		return node instanceof OrdinaryVariable ? ((OrdinaryVariable) node).getMFrag() : null;
	}

	boolean mayRename(Object element) {
		return canRename(element);
	}

	void addVariable(MFrag mfrag) {
		commands.addNode(Part.VARIABLE, mfrag);
	}

	// ---- and what it needs for that ----

	final Words getWords() {
		return words;
	}

	final MultiEntityBayesianNetwork getModel() {
		return model;
	}

	/** @return what is selected, also while the filter hides its row */
	final Object getCurrent() {
		return current;
	}

	/** Shows what is in an MFrag. */
	final void openRow(MFrag mfrag) {
		open.add(mfrag);
		if (rows.get(mfrag) != null) {
			tree.expandPath(new TreePath(rows.get(mfrag).getPath()));
		}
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
			for (Node node : childrenOf(mfrag)) {
				if (all || matches(soughtOf(node), wanted)) {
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
			tree.setModel(new RowTree.Rows(root));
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
		if (row == null && element instanceof Node) {
			row = rows.get(homeOf((Node) element));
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
		if (row != null && mayRename(element)) {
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
		if (mayRename(element)) {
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
				item(menu, "menuAddVariable", () -> addVariable((MFrag) element));
				menu.addSeparator();
				boolean shown = commands.isOnMap((MFrag) element);
				Pause.stays(item(menu, shown ? "mapHide" : "mapShowOne", () -> commands.showOnMap((MFrag) element, !shown)));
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

	/** Turns off what edits; the rows can still be looked at. @param why the tooltip; null turns it on */
	void setPaused(String why) {
		tree.setPaused(why);
	}

	/** @return the row whose menu a click opens, for tests */
	TreePath rowForMenu(int x, int y) {
		return tree.rowForMenu(x, y);
	}

	/** @return what a row does, for the question's panel and for tests */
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

	void applyTheme() {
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

	/** The rows: a shape and a name, and beside the model how many MFrags it has. */
	private class Tree extends RowTree {

		private static final long serialVersionUID = 1L;

		Tree() {
			setRootVisible(true);
			setShowsRootHandles(false);
		}

		@Override
		String label(Object element) {
			return labelOf(element);
		}

		@Override
		Icon icon(Object element) {
			return element instanceof MultiEntityBayesianNetwork ? null : PartIcon.of(element);
		}

		@Override
		String count(Object element) {
			return countOf(element);
		}

		@Override
		String problem(Object element) {
			Node hidden = element instanceof MFrag ? hiddenProblem((MFrag) element) : null;
			return hidden == null ? problems.get(element)
					: getWords().get(Part.of(hidden) != Part.RESIDENT ? "problemInMFrag"
							: ((ResidentNode) hidden).isNumberWithoutType() ? "numberProblemInMFrag" : "tableProblemInMFrag");
		}

		@Override
		String spoken(Object element) {
			String count = count(element);
			return label(element) + ", " + (count != null ? count : words.get(Part.of(element).key));
		}

		@Override
		boolean canRename(Object element) {
			return mayRename(element);
		}

		@Override
		void rename(Object element) {
			ModelTree.this.rename(element);
		}

		@Override
		void inspect() {
			commands.inspect();
		}

		@Override
		JPopupMenu menuOf(Object element) {
			return ModelTree.this.menuOf(element);
		}

		/** Below the last row it is the model's, so that a click on nothing never offers to delete something. */
		@Override
		TreePath rowForMenu(int x, int y) {
			TreePath path = super.rowForMenu(x, y);
			return path == null ? getPathForRow(0) : path;
		}
	}
}
