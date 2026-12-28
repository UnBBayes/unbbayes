package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.KeyEvent;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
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
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/**
 * The side bar's <i>Entities</i> tab (#2879): each entity type with its subtypes and its entities under it, a field that
 * filters them, and buttons that add one. While the field has text, a type with that name shows all it has, and any other
 * type only what matches.
 */
class EntityTree extends JPanel {

	private static final long serialVersionUID = 1L;

	/** What the user can do here. An element is an {@link ObjectEntity}, which is a type, or an {@link ObjectEntityInstance}. */
	interface Commands {

		/** Shows an element that was selected. */
		void open(Entity element);

		/** Goes to what the inspector says about the selected element. */
		void inspect();

		/** @param parent the type that gets a subtype; null for none */
		void addType(ObjectEntity parent);

		/** Asks for the name of a new entity. */
		void addEntity(ObjectEntity type);

		/** Moves an entity of an ordered type one place. */
		void move(ObjectEntityInstance entity, boolean up);

		void delete(Entity element);

		/** Gives an element another name. @return why it can't have it, in words; null if it has it now */
		String rename(Entity element, String name);

		/** Shows a line of text in the status line; null for what it shows when there is nothing to say. */
		void say(String text);
	}

	private static final int MARGIN = 12;

	private final Words words;
	private final transient Entities entities;
	private final transient Commands commands;
	private final JTextField filter = new JTextField();
	private final Tree tree = new Tree();
	private final JTextArea nothing = Look.wrapped("");
	private final CardLayout cards = new CardLayout();
	private final JPanel body = new JPanel(cards);
	private final JScrollPane scroll = new JScrollPane(tree, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
			JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
	private final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, UIScale.scale(8), 0));
	private final JButton addEntity;
	/** The types the user has open while there is no filter. */
	private final transient Set<Object> open = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
	/** By identity: a type and an entity can't be told apart by their names alone. */
	private final transient Map<Object, DefaultMutableTreeNode> rows = new IdentityHashMap<Object, DefaultMutableTreeNode>();
	/** What is selected, also while the filter hides its row; null for nothing. */
	private transient Entity current;
	/** On while the tree is filled or follows the editor, so that it doesn't answer itself. */
	private boolean quiet;

	EntityTree(Words words, Entities entities, Commands commands) {
		super(new BorderLayout());
		this.words = words;
		this.entities = entities;
		this.commands = commands;
		setName("entitiesTab");
		filter.setName("entityFilter");
		filter.putClientProperty("JTextField.placeholderText", words.get("filterEntities"));
		filter.putClientProperty("JTextField.showClearButton", true);
		filter.putClientProperty("JTextField.leadingIcon", new FlatSearchIcon());
		filter.getAccessibleContext().setAccessibleName(words.get("filterEntities"));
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
		tree.setName("entityTree");
		tree.setCellEditor(new RenameField(words.get("renameField"), (element, name) -> commands.rename((Entity) element, name),
				commands::say));
		tree.getAccessibleContext().setAccessibleName(words.get("tabEntities"));
		tree.addTreeSelectionListener(e -> {
			if (!quiet && e.getNewLeadSelectionPath() != null) {
				current = (Entity) RowTree.elementOf(e.getNewLeadSelectionPath());
				showButtons();
				commands.open(current);
			}
		});
		tree.addTreeExpansionListener(new TreeExpansionListener() {
			@Override
			public void treeExpanded(TreeExpansionEvent event) {
				if (!quiet && filterText().isEmpty()) {
					open.add(RowTree.elementOf(event.getPath()));
				}
			}

			@Override
			public void treeCollapsed(TreeExpansionEvent event) {
				if (!quiet && filterText().isEmpty()) {
					open.remove(RowTree.elementOf(event.getPath()));
				}
			}
		});
		nothing.setName("entitiesNothing");
		body.add(scroll, "tree");
		body.add(nothing, "nothing");
		JButton addType = Look.button("addType", words.get("addType"), null);
		addType.addActionListener(e -> commands.addType(null));
		addEntity = Look.button("addEntity", words.get("addEntity"), null);
		addEntity.addActionListener(e -> commands.addEntity(Entities.typeOf(current)));
		buttons.add(addType);
		buttons.add(addEntity);
		add(filter, BorderLayout.NORTH);
		add(body, BorderLayout.CENTER);
		add(buttons, BorderLayout.SOUTH);
		applyTheme();
		readModel();
	}

	private String filterText() {
		return filter.getText().trim().toLowerCase(Locale.ROOT);
	}

	/** Reads the model again. The selection and the open types stay. */
	final void readModel() {
		if (tree.isEditing() && !entities.has(RowTree.elementOf(tree.getEditingPath()))) {
			tree.cancelEditing(); // or new rows would end the edit, and give the name to something that is gone
		}
		open.removeIf(element -> !entities.has(element));
		if (current != null && !entities.has(current)) {
			current = null;
		}
		fill();
	}

	private void fill() {
		String wanted = filterText();
		rows.clear();
		DefaultMutableTreeNode root = new DefaultMutableTreeNode();
		for (ObjectEntity type : entities.typesUnder(null)) {
			addRow(root, type, wanted);
		}
		boolean any = root.getChildCount() > 0;
		quiet = true;
		try {
			tree.setModel(new RowTree.Rows(root));
			rows.forEach((element, row) -> {
				if (row.getChildCount() > 0 && (!wanted.isEmpty() || open.contains(element))) {
					tree.expandPath(new TreePath(row.getPath()));
				}
			});
			show(current, false);
		} finally {
			quiet = false;
		}
		boolean empty = entities.typesUnder(null).isEmpty();
		filter.setVisible(!empty); // nothing to filter yet
		if (!any) {
			nothing.setText(empty ? words.get("entitiesNone") : words.get("filterEntitiesNothing", filter.getText().trim()));
		}
		cards.show(body, any ? "tree" : "nothing");
		showButtons();
	}

	/** Adds a type with what is under it, if any of that matches. */
	private void addRow(DefaultMutableTreeNode parent, ObjectEntity type, String wanted) {
		DefaultMutableTreeNode row = new DefaultMutableTreeNode(type);
		boolean all = matches(type, wanted);
		for (ObjectEntityInstance entity : entities.entitiesOf(type)) {
			if (all || matches(entity, wanted)) {
				DefaultMutableTreeNode one = new DefaultMutableTreeNode(entity);
				rows.put(entity, one);
				row.add(one);
			}
		}
		for (ObjectEntity subtype : entities.typesUnder(type)) {
			addRow(row, subtype, all ? "" : wanted);
		}
		if (all || row.getChildCount() > 0) {
			rows.put(type, row);
			parent.add(row);
		}
	}

	private static boolean matches(Entity element, String wanted) {
		return element.getName().toLowerCase(Locale.ROOT).contains(wanted);
	}

	private void showButtons() {
		if (!tree.isPaused()) { // else they are off, and say why
			addEntity.setEnabled(current != null);
			addEntity.setToolTipText(current == null ? words.get("addEntityWhere") : null);
		}
	}

	/** Turns off what edits. The rows can still be looked at. @param why the tooltip; null turns it on */
	void setPaused(String why) {
		tree.setPaused(why);
		Pause.apply(buttons, why);
		showButtons();
	}

	/** Selects an element's row, opens what it is in and scrolls to it, without opening it. Null selects nothing. */
	void select(Entity element) {
		current = element;
		quiet = true;
		try {
			show(element, true);
		} finally {
			quiet = false;
		}
		showButtons();
	}

	/** @return the selected type or entity, or null */
	Entity getSelected() {
		return current;
	}

	private void show(Entity element, boolean scrollTo) {
		DefaultMutableTreeNode row = element == null ? null : rows.get(element);
		if (row == null) {
			tree.clearSelection();
			return;
		}
		TreePath path = new TreePath(row.getPath());
		tree.setSelectionPath(path); // it opens what it is in
		if (scrollTo) {
			for (TreePath above = path.getParentPath(); above != null && filterText().isEmpty(); above = above.getParentPath()) {
				if (RowTree.elementOf(above) != null) {
					open.add(RowTree.elementOf(above)); // and it stays open when the tree is filled again
				}
			}
			tree.scrollPathToVisible(path);
		}
	}

	/** Opens the field that renames a row. A filter that hides the row is emptied. */
	void rename(Object element) {
		if (rows.get(element) == null) {
			filter.setText("");
		}
		if (rows.get(element) != null) {
			TreePath path = new TreePath(rows.get(element).getPath());
			tree.scrollPathToVisible(path);
			tree.startEditingAtPath(path);
		}
	}

	/** @return the menu of a row, which the click that asked for it has selected and opened */
	JPopupMenu menuOf(Entity element) {
		JPopupMenu menu = new JPopupMenu();
		menu.setName("entityMenu");
		// the tree has the keys; the menu shows them
		item(menu, "menuRename", () -> rename(element)).setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0));
		menu.addSeparator();
		if (element instanceof ObjectEntity) {
			item(menu, "addEntityMenu", () -> commands.addEntity((ObjectEntity) element));
			item(menu, "addTypeUnder", () -> commands.addType((ObjectEntity) element));
			menu.addSeparator();
		} else if (Entities.typeOf(element).isOrdereable()) {
			item(menu, "moveUp", () -> commands.move((ObjectEntityInstance) element, true)).setAccelerator(EntityPanel.UP);
			item(menu, "moveDown", () -> commands.move((ObjectEntityInstance) element, false)).setAccelerator(EntityPanel.DOWN);
			menu.addSeparator();
		}
		item(menu, "menuDelete", () -> commands.delete(element));
		return menu;
	}

	private JMenuItem item(JPopupMenu menu, String key, Runnable action) {
		JMenuItem item = new JMenuItem(words.get(key));
		item.setName(key);
		item.addActionListener(e -> action.run());
		menu.add(item);
		return item;
	}

	RowTree getTree() {
		return tree;
	}

	JTextField getFilter() {
		return filter;
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (buttons != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		CanvasPalette palette = CanvasPalette.current();
		int margin = UIScale.scale(MARGIN);
		setBackground(palette.nodeFill());
		body.setBackground(palette.nodeFill());
		buttons.setBackground(palette.nodeFill());
		buttons.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(8), UIScale.scale(4), margin, 0));
		setBorder(BorderFactory.createEmptyBorder(margin, 0, 0, 0));
		filter.setMargin(new java.awt.Insets(2, 4, 2, 4));
		scroll.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(8), 0, 0, 0));
		scroll.setBackground(palette.nodeFill());
		scroll.getViewport().setBackground(palette.nodeFill());
		Look.theme(nothing, Font.PLAIN, 0, true);
		nothing.setBorder(BorderFactory.createEmptyBorder(margin, margin, 0, margin));
		tree.applyTheme(palette);
	}

	/** The filter field has the tab's margins; the rows go from edge to edge, as in the <i>Model</i> tab. */
	@Override
	public void doLayout() {
		super.doLayout();
		int margin = UIScale.scale(MARGIN);
		filter.setBounds(margin, filter.getY(), Math.max(0, getWidth() - 2 * margin), filter.getHeight());
	}

	/** The rows: a shape and a name, and beside a type how many entities it has. */
	private class Tree extends RowTree {

		private static final long serialVersionUID = 1L;

		Tree() {
			setRootVisible(false);
			setShowsRootHandles(true);
			onKey("delete", () -> commands.delete((Entity) selected()), KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0));
			onKey("moveUp", () -> move(true), EntityPanel.UP);
			onKey("moveDown", () -> move(false), EntityPanel.DOWN);
		}

		private void move(boolean up) {
			if (selected() instanceof ObjectEntityInstance && Entities.typeOf(selected()).isOrdereable()) {
				commands.move((ObjectEntityInstance) selected(), up);
			}
		}

		@Override
		String label(Object element) {
			return ((Entity) element).getName();
		}

		@Override
		Icon icon(Object element) {
			return new PartIcon(Part.of(element));
		}

		@Override
		String count(Object element) {
			if (!(element instanceof ObjectEntity)) {
				return null;
			}
			ObjectEntity type = (ObjectEntity) element;
			int found = type.getInstanceList().size();
			return type.isOrdereable() ? words.get("countOrdered", found) : String.valueOf(found);
		}

		@Override
		String spoken(Object element) {
			return label(element) + ", " + words.get(Part.of(element).key)
					+ (element instanceof ObjectEntity ? ", " + words.entities((ObjectEntity) element) : "");
		}

		@Override
		boolean canRename(Object element) {
			return element != null;
		}

		@Override
		void rename(Object element) {
			EntityTree.this.rename(element);
		}

		@Override
		void inspect() {
			commands.inspect();
		}

		@Override
		JPopupMenu menuOf(Object element) {
			return EntityTree.this.menuOf((Entity) element);
		}
	}
}
