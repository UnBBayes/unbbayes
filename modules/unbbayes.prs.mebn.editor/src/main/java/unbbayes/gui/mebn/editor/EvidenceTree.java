package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Font;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreePath;

import com.formdev.flatlaf.icons.FlatSearchIcon;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.prs.mebn.ResidentNode;

/** The side bar's <i>Evidence</i> tab (#2879): the resident nodes, how many observations each has, and a field that filters them. */
class EvidenceTree extends JPanel {

	private static final long serialVersionUID = 1L;

	/** What the user can do here. */
	interface Commands {

		/** Shows a node's observations. */
		void open(ResidentNode node);

		/** Goes to what the inspector says about the selected node. */
		void inspect();

		/** Shows the node on the canvas. */
		void showOnCanvas(ResidentNode node);
	}

	private static final int MARGIN = 12;

	private final Words words;
	private final transient Evidence evidence;
	private final transient Commands commands;
	private final JTextField filter = new JTextField();
	private final Tree tree = new Tree();
	private final JTextArea nothing = Look.wrapped("");
	private final CardLayout cards = new CardLayout();
	private final JPanel body = new JPanel(cards);
	private final JScrollPane scroll = new JScrollPane(tree);
	private final transient Map<Object, DefaultMutableTreeNode> rows = new IdentityHashMap<Object, DefaultMutableTreeNode>();
	/** What is selected, also while the filter hides its row; null for nothing. */
	private transient ResidentNode current;
	/** On while the tree is filled or follows the editor, so that it doesn't answer itself. */
	private boolean quiet;

	EvidenceTree(Words words, Evidence evidence, Commands commands) {
		super(new BorderLayout());
		this.words = words;
		this.evidence = evidence;
		this.commands = commands;
		setName("evidenceTab");
		filter.setName("evidenceFilter");
		filter.putClientProperty("JTextField.placeholderText", words.get("filterEvidence"));
		filter.putClientProperty("JTextField.showClearButton", true);
		filter.putClientProperty("JTextField.leadingIcon", new FlatSearchIcon());
		filter.getAccessibleContext().setAccessibleName(words.get("filterEvidence"));
		filter.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				readModel();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				readModel();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// only styles: there are none
			}
		});
		tree.setName("evidenceTree");
		tree.getAccessibleContext().setAccessibleName(words.get("tabEvidence"));
		tree.addTreeSelectionListener(e -> {
			if (!quiet && e.getNewLeadSelectionPath() != null) {
				current = (ResidentNode) RowTree.elementOf(e.getNewLeadSelectionPath());
				commands.open(current);
			}
		});
		nothing.setName("evidenceNothing");
		body.add(scroll, "tree");
		body.add(nothing, "nothing");
		add(filter, BorderLayout.NORTH);
		add(body, BorderLayout.CENTER);
		applyTheme();
		readModel();
	}

	/** Reads the model again. The selection stays. */
	final void readModel() {
		String wanted = filter.getText().trim().toLowerCase(Locale.ROOT);
		if (current != null && !evidence.has(current)) {
			current = null;
		}
		rows.clear();
		DefaultMutableTreeNode root = new DefaultMutableTreeNode();
		for (ResidentNode node : evidence.nodes()) {
			if (Part.label(node, words).toLowerCase(Locale.ROOT).contains(wanted)) {
				DefaultMutableTreeNode row = new DefaultMutableTreeNode(node);
				rows.put(node, row);
				root.add(row);
			}
		}
		quiet = true;
		try {
			tree.setModel(new RowTree.Rows(root));
			show(current);
		} finally {
			quiet = false;
		}
		boolean empty = evidence.nodes().isEmpty();
		filter.setVisible(!empty);
		nothing.setText(empty ? words.get("evidenceNoNodes") : words.get("filterEvidenceNothing", filter.getText().trim()));
		cards.show(body, rows.isEmpty() ? "nothing" : "tree");
	}

	/** Selects a node's row without opening it. Null selects nothing. */
	void select(ResidentNode node) {
		current = node;
		quiet = true;
		try {
			show(node);
			if (tree.getSelectionPath() != null) {
				tree.scrollPathToVisible(tree.getSelectionPath());
			}
		} finally {
			quiet = false;
		}
	}

	private void show(ResidentNode node) {
		DefaultMutableTreeNode row = node == null ? null : rows.get(node);
		if (row == null) {
			tree.clearSelection();
		} else {
			tree.setSelectionPath(new TreePath(row.getPath()));
		}
	}

	/** @return the selected node, or null */
	ResidentNode getSelected() {
		return current;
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
		if (scroll != null) { // null while JPanel's constructor calls this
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

	/** The filter field has the tab's margins; the rows go from edge to edge, as in the other tabs. */
	@Override
	public void doLayout() {
		super.doLayout();
		int margin = UIScale.scale(MARGIN);
		filter.setBounds(margin, filter.getY(), Math.max(0, getWidth() - 2 * margin), filter.getHeight());
	}

	/** The rows: a node with its arguments, and how many observations it has. */
	private class Tree extends RowTree {

		private static final long serialVersionUID = 1L;

		Tree() {
			setRootVisible(false);
			setShowsRootHandles(false);
		}

		@Override
		String label(Object element) {
			return Part.label((ResidentNode) element, words);
		}

		@Override
		Icon icon(Object element) {
			return new PartIcon(Part.of(element));
		}

		@Override
		String count(Object element) {
			int found = ((ResidentNode) element).getRandomVariableFindingList().size();
			return found == 0 ? "" : String.valueOf(found); // empty and not null: the row still goes up to the edge
		}

		@Override
		String spoken(Object element) {
			int found = ((ResidentNode) element).getRandomVariableFindingList().size();
			return label(element) + ", " + (found == 0 ? words.get("observationsZero") : words.count("observations", found));
		}

		@Override
		boolean canRename(Object element) {
			return false; // a node is renamed in the Model tab
		}

		@Override
		void rename(Object element) {
			// see canRename
		}

		@Override
		void inspect() {
			commands.inspect();
		}

		@Override
		JPopupMenu menuOf(Object element) {
			JPopupMenu menu = new JPopupMenu();
			menu.setName("evidenceMenu");
			JMenuItem show = Pause.stays(new JMenuItem(words.get("showOnCanvas")));
			show.setName("showOnCanvas");
			show.addActionListener(e -> commands.showOnCanvas((ResidentNode) element));
			menu.add(show);
			return menu;
		}
	}
}
