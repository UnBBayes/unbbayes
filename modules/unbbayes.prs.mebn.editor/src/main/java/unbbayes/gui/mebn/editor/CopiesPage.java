package unbbayes.gui.mebn.editor;

import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Locale;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreePath;

import com.formdev.flatlaf.icons.FlatSearchIcon;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.ResidentNode;

/** <b>Copies › Choose…</b> in the inspector (#2878): the resident nodes of the model, which a field filters, for an input node to copy. */
class CopiesPage extends PartPanel {

	private static final long serialVersionUID = 1L;

	/** So many rows show at once. */
	private static final int ROWS = 7;

	private final transient InputNode node;
	private final transient NodeEdits edits;
	private final transient PartHost host;
	private final transient Runnable back;
	private final JTextField filter = new JTextField();
	private final Tree tree = new Tree();
	private final JScrollPane scroll = new JScrollPane(tree);
	private final JTextArea nothing = note("filterNothing", "");
	private final JButton use;
	/** The list was filled once: from then on the user's row stays selected, not the node that is copied. */
	private boolean filled;

	CopiesPage(InputNode node, Words words, NodeEdits edits, PartHost host, Runnable back) {
		super(node, words);
		this.node = node;
		this.edits = edits;
		this.host = host;
		this.back = back;
		setName("copiesPage");
		add(0, back(back));
		add(12, note("copiesLine", words.get("copiesLine")));
		filter.setName("filterResidents");
		filter.putClientProperty("JTextField.placeholderText", words.get("filter"));
		filter.putClientProperty("JTextField.showClearButton", true);
		filter.putClientProperty("JTextField.leadingIcon", new FlatSearchIcon());
		filter.getAccessibleContext().setAccessibleName(words.get("filter"));
		filter.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				refresh();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				refresh();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// only a style
			}
		});
		filter.addActionListener(e -> useSelected()); // Enter takes the only one, or the one that is selected
		filter.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "toTree"); // as in the side bar
		filter.getActionMap().put("toTree", new AbstractAction() {

			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				tree.requestFocusInWindow();
			}
		});
		add(8, filter);
		tree.setName("residents");
		tree.getAccessibleContext().setAccessibleName(words.get("copiesLine"));
		tree.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() == 2 && tree.rowForMenu(e.getX(), e.getY()) != null) {
					useSelected();
				}
			}
		});
		add(8, scroll);
		add(0, nothing);
		use = Look.button("useResident", words.get("useNode"), null);
		use.addActionListener(e -> useSelected());
		tree.addTreeSelectionListener(e -> showUse());
		add(10, use);
		applyTheme();
		refresh();
	}

	/** The rows' colours aren't the theme's own, so a new theme doesn't change them. */
	@Override
	public void updateUI() {
		super.updateUI();
		if (nothing != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		CanvasPalette palette = CanvasPalette.current();
		filter.setMargin(new java.awt.Insets(2, 4, 2, 4));
		filter.setMaximumSize(new Dimension(Integer.MAX_VALUE, filter.getPreferredSize().height));
		tree.applyTheme(palette);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getViewport().setBackground(palette.nodeFill());
	}

	@Override
	String getTitleKey() {
		return "copies";
	}

	@Override
	final void refresh() {
		Object selected = filled ? tree.selected() : MFragNodeShape.homeOf(node);
		filled = true;
		String wanted = filter.getText().trim().toLowerCase(Locale.ROOT);
		DefaultMutableTreeNode root = new DefaultMutableTreeNode();
		DefaultMutableTreeNode row = null;
		for (ResidentNode one : edits.residents()) {
			if (one.getName().toLowerCase(Locale.ROOT).contains(wanted)
					|| one.getMFrag().getName().toLowerCase(Locale.ROOT).contains(wanted)) {
				DefaultMutableTreeNode added = new DefaultMutableTreeNode(one);
				root.add(added);
				if (one == selected) {
					row = added;
				}
			}
		}
		if (root.getChildCount() == 1) {
			row = (DefaultMutableTreeNode) root.getChildAt(0);
		}
		tree.setModel(new RowTree.Rows(root));
		boolean none = root.getChildCount() == 0;
		nothing.setText(words.get("filterNothing", filter.getText().trim()));
		nothing.setVisible(none && !wanted.isEmpty());
		scroll.setVisible(!none);
		// whole rows, and not only those that match: the button would jump while one types
		int high = Math.min(ROWS, Math.max(1, edits.residents().size())) * tree.getRowHeight();
		scroll.setPreferredSize(new Dimension(UIScale.scale(120), high));
		scroll.setMinimumSize(new Dimension(0, high));
		scroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, high));
		if (row != null) {
			tree.setSelectionPath(new TreePath(row.getPath()));
			// by whole rows, also before the page has a size, so that the first one isn't cut
			int first = Math.max(0, root.getIndex(row) - ROWS + 1);
			tree.setSize(tree.getPreferredSize());
			scroll.getViewport().setViewPosition(new java.awt.Point(0, first * tree.getRowHeight()));
		}
		showUse();
		revalidate();
	}

	/** The node that is copied already can't be used again. */
	private void showUse() {
		use.setEnabled(tree.selected() != null && tree.selected() != node.getInputInstanceOf());
	}

	private void useSelected() {
		ResidentNode chosen = (ResidentNode) tree.selected();
		if (chosen != null && (chosen == node.getInputInstanceOf()
				|| host.editKept(node, words.get("stepInput", node.getName()), () -> edits.setCopied(node, chosen), words.get("nowCopies", chosen.getName())))) {
			back.run();
		}
	}

	/** The rows: a resident node, and its MFrag below, because the filter finds that too. */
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
			return PartIcon.of(element);
		}

		@Override
		String count(Object element) {
			return null;
		}

		@Override
		boolean hasSecondLine() {
			return true;
		}

		@Override
		String below(Object element) {
			return ((ResidentNode) element).getMFrag().getName();
		}

		@Override
		String spoken(Object element) {
			return label(element) + ", " + below(element);
		}

		@Override
		boolean canRename(Object element) {
			return false; // a node is renamed on its own page
		}

		@Override
		void rename(Object element) {
			// see canRename
		}

		/** Enter. */
		@Override
		void inspect() {
			useSelected();
		}

		@Override
		JPopupMenu menuOf(Object element) {
			JPopupMenu menu = new JPopupMenu();
			menu.setName("residentsMenu");
			JMenuItem item = new JMenuItem(words.get("useNode"));
			item.setName("useNode");
			item.setEnabled(use.isEnabled());
			item.addActionListener(e -> useSelected());
			menu.add(item);
			return menu;
		}
	}
}
