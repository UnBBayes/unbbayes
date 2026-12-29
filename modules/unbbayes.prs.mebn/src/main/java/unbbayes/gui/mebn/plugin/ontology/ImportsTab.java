package unbbayes.gui.mebn.plugin.ontology;

import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.File;
import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;


import unbbayes.draw.CanvasPalette;
import unbbayes.gui.mebn.plugin.EditorContext;
import unbbayes.gui.mebn.plugin.EditorContextListener;

/**
 * <i>Imports</i>, above the editor: the ontologies that the model's own one imports, and what those import. Only the model's own
 * ontology is changed, because saving writes only that one; the classic tab also changes the others.
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 */
public abstract class ImportsTab extends OntologyTab {

	@Override
	JComponent create(EditorContext context, ModelOntology ontology) {
		return new View(context, ontology);
	}

	/** An ontology in the tree. */
	private static final class OntologyNode extends DefaultMutableTreeNode {

		private static final long serialVersionUID = 1L;

		OntologyNode(ImportedOntology ontology) {
			super(ontology);
		}

		ImportedOntology ontology() {
			return (ImportedOntology) getUserObject();
		}

		@Override
		public String toString() {
			return ontology().getAddress();
		}
	}

	/** The tree with its buttons. */
	static class View extends JPanel {

		private static final long serialVersionUID = 1L;

		private final transient EditorContext context;
		private final transient ModelOntology ontology;
		final JTree tree = new JTree();
		final JButton addFile = button("importFile");
		final JButton addAddress = button("importAddress");
		final JButton remove = button("removeImport");
		/** Why the last import failed; empty if it didn't. */
		final Muted problem = Muted.wrapped("");
		private final JLabel title = new JLabel(Texts.get("importsTitle"));
		private final transient Runnable ontologyListener = () -> SwingUtilities.invokeLater(this::fill);

		View(EditorContext context, ModelOntology ontology) {
			super(new BorderLayout(0, 12));
			this.context = context;
			this.ontology = ontology;
			setBorder(BorderFactory.createEmptyBorder(16, 16, 12, 16));

			JPanel top = new JPanel();
			top.setOpaque(false);
			top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
			title.setAlignmentX(LEFT_ALIGNMENT);
			top.add(title);
			top.add(Box.createVerticalStrut(4));
			Muted hint = Muted.wrapped(Texts.get("importsHint"));
			hint.setAlignmentX(LEFT_ALIGNMENT);
			top.add(hint);
			add(top, BorderLayout.NORTH);

			tree.setName("imports");
			tree.getAccessibleContext().setAccessibleName(Texts.get("importsTitle"));
			tree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
			tree.setShowsRootHandles(true);
			tree.addTreeSelectionListener(e -> showButtons());
			add(new JScrollPane(tree), BorderLayout.CENTER);

			addFile.addActionListener(e -> {
				File file = askFile();
				if (file != null) {
					add(file.toURI());
				}
			});
			addAddress.addActionListener(e -> {
				String address = askAddress();
				if (address != null && !address.trim().isEmpty()) {
					try {
						add(new URI(address.trim()));
					} catch (java.net.URISyntaxException bad) {
						problem.setText(Texts.get("notAnAddress", address.trim()));
					}
				}
			});
			remove.addActionListener(e -> remove());
			JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
			buttons.setOpaque(false);
			buttons.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
			buttons.add(addFile);
			buttons.add(addAddress);
			buttons.add(remove);
			problem.setName("importProblem");
			JPanel bottom = new JPanel(new BorderLayout(0, 10));
			bottom.setOpaque(false);
			bottom.add(buttons, BorderLayout.NORTH);
			bottom.add(problem, BorderLayout.CENTER);
			add(bottom, BorderLayout.SOUTH);

			context.addListener(new EditorContextListener() {
				@Override
				public void editingPausedChanged() {
					showButtons();
				}
			});
			fill();
			theme();
		}

		private static JButton button(String key) {
			JButton button = new JButton(Texts.get(key));
			button.setName(key);
			return button;
		}

		@Override
		public void updateUI() {
			super.updateUI();
			if (title != null) { // null while JPanel's constructor calls this
				SwingUtilities.invokeLater(this::theme); // after the texts and the tree have the new theme too
			}
		}

		private void theme() {
			title.setFont(getFont().deriveFont(Font.BOLD, getFont().getSize2D() + 2));
			problem.setForeground(CanvasPalette.current().warning());
			DefaultTreeCellRenderer renderer = new DefaultTreeCellRenderer(); // it takes the theme's colours when it is made
			renderer.setLeafIcon(null);
			renderer.setOpenIcon(null);
			renderer.setClosedIcon(null);
			renderer.putClientProperty("html.disable", Boolean.TRUE);
			tree.setCellRenderer(renderer);
		}

		/** While the tab is in a window it follows the ontology. */
		@Override
		public void addNotify() {
			super.addNotify();
			ontology.addListener(ontologyListener);
			fill();
		}

		@Override
		public void removeNotify() {
			ontology.removeListener(ontologyListener);
			super.removeNotify();
		}

		/** Reads the imports again. The same ontology stays selected, if it is still there. */
		final void fill() {
			OntologyNode selected = selected();
			OntologyNode root = node(ontology.getOntology(), new ArrayList<ImportedOntology>());
			tree.setModel(new DefaultTreeModel(root));
			for (int i = 0; i < tree.getRowCount(); i++) {
				tree.expandRow(i);
			}
			for (int i = 0; i < tree.getRowCount() && selected != null; i++) {
				if (((OntologyNode) tree.getPathForRow(i).getLastPathComponent()).ontology().equals(selected.ontology())) {
					tree.setSelectionRow(i);
					break;
				}
			}
			showButtons();
		}

		/** @param above the ontologies on the way to this one: two may import each other */
		private static OntologyNode node(ImportedOntology ontology, List<ImportedOntology> above) {
			OntologyNode node = new OntologyNode(ontology);
			if (!above.contains(ontology)) {
				above.add(ontology);
				List<ImportedOntology> imports = new ArrayList<ImportedOntology>(ontology.getImports());
				imports.sort(Comparator.comparing(ImportedOntology::getAddress));
				for (ImportedOntology one : imports) {
					node.add(node(one, above));
				}
				above.remove(ontology);
			}
			return node;
		}

		private OntologyNode selected() {
			TreePath path = tree.getSelectionPath();
			return path == null || !(path.getLastPathComponent() instanceof OntologyNode) ? null
					: (OntologyNode) path.getLastPathComponent();
		}

		private void showButtons() {
			boolean on = !context.isEditingPaused();
			addFile.setEnabled(on);
			addAddress.setEnabled(on);
			remove.setEnabled(on && selected() != null && canRemove(selected()));
		}

		/** Only what the model's own ontology imports, and never PR-OWL itself: saving puts that one back. */
		private static boolean canRemove(OntologyNode node) {
			return node.getLevel() == 1 && !OwlProperty.isProwlOntology(node.ontology().getAddress());
		}

		/** Imports an ontology into the model's own, whatever is selected. */
		private void add(URI address) {
			problem.setText("");
			setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR)); // it may come from the web
			try {
				context.edit(() -> {
					try {
						ontology.addImport(ontology.getOntology(), address);
					} catch (ImportRefusedException e) {
						problem.setText(e.getWords(name(address)));
					} catch (Exception e) { // also a runtime exception of a parser: the file isn't an ontology
						e.printStackTrace();
						problem.setText(Texts.get("importFailed", name(address), Texts.details(e)));
					}
				});
			} finally {
				setCursor(null);
			}
			fill();
		}

		/** @return what the user calls it: a file's name, or the address on the web */
		private static String name(URI address) {
			return "file".equalsIgnoreCase(address.getScheme()) ? new File(address).getName() : address.toString();
		}

		private void remove() {
			OntologyNode node = selected();
			if (!confirms(Texts.get("removeImportQuestion", node.ontology().getAddress()))) {
				return;
			}
			problem.setText("");
			context.edit(() -> ontology.removeImport(ontology.getOntology(), node.ontology()));
			fill();
		}

		/** Asks with a window. A test answers in its place, as for the two below. */
		File askFile() {
			return ontology.askFile(this);
		}

		boolean confirms(String question) {
			return OntologyTab.confirms(this, question, Texts.get("removeImport"));
		}

		String askAddress() {
			return JOptionPane.showInputDialog(this, Texts.get("importAddressQuestion"), Texts.get("importsTitle"),
					JOptionPane.PLAIN_MESSAGE);
		}
	}
}
