package unbbayes.gui.mebn.extension.prowl2;

import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.File;
import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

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

import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLImportsDeclaration;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyChangeListener;
import org.semanticweb.owlapi.model.RemoveImport;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.mebn.extension.OWLImportTreePanelBuilder;
import unbbayes.gui.mebn.plugin.EditorContext;
import unbbayes.gui.mebn.plugin.EditorContextListener;
import unbbayes.gui.mebn.plugin.EditorPanel;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * <i>Imports</i>, above the editor: the ontologies that the model's own one imports, and what those import. The work itself is the
 * classic tab's ({@link OWLImportTreePanelBuilder}).
 */
public class ImportsTab implements EditorPanel {

	@Override
	public boolean isFor(MultiEntityBayesianNetwork model) {
		return Ontologies.of(model) != null;
	}

	@Override
	public JComponent create(EditorContext context) {
		return new View(context);
	}

	/** An ontology in the tree. */
	private static final class OntologyNode extends DefaultMutableTreeNode {

		private static final long serialVersionUID = 1L;

		OntologyNode(OWLOntology ontology) {
			super(ontology);
		}

		OWLOntology ontology() {
			return (OWLOntology) getUserObject();
		}

		@Override
		public String toString() {
			return address(ontology()).toString();
		}
	}

	/** @return the ontology's IRI, or where it was read from if it has none */
	private static IRI address(OWLOntology ontology) {
		return ontology.getOntologyID().getOntologyIRI()
				.orElseGet(() -> ontology.getOWLOntologyManager().getOntologyDocumentIRI(ontology));
	}

	/** The tree with its buttons. */
	static class View extends JPanel {

		private static final long serialVersionUID = 1L;

		private final transient EditorContext context;
		final JTree tree = new JTree();
		final JButton addFile = button("importFile");
		final JButton addAddress = button("importAddress");
		final JButton remove = button("removeImport");
		/** Why the last import failed; empty if it didn't. */
		final Muted problem = Muted.wrapped("");
		private final JLabel title = new JLabel(Texts.get("importsTitle"));
		private final transient OWLOntologyChangeListener ontologyListener = changes -> SwingUtilities.invokeLater(this::fill);

		View(EditorContext context) {
			super(new BorderLayout(0, 12));
			this.context = context;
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
			OWLOntology ontology = Ontologies.of(context.getModel());
			if (ontology != null) {
				ontology.getOWLOntologyManager().addOntologyChangeListener(ontologyListener);
			}
			fill();
		}

		@Override
		public void removeNotify() {
			OWLOntology ontology = Ontologies.of(context.getModel());
			if (ontology != null) {
				ontology.getOWLOntologyManager().removeOntologyChangeListener(ontologyListener);
			}
			super.removeNotify();
		}

		/** Reads the imports again. The same ontology stays selected, if it is still there. */
		final void fill() {
			OWLOntology own = Ontologies.of(context.getModel());
			OntologyNode selected = selected();
			OntologyNode root = own == null ? null : node(own, new ArrayList<OWLOntology>());
			tree.setModel(new DefaultTreeModel(root));
			for (int i = 0; i < tree.getRowCount(); i++) {
				tree.expandRow(i);
			}
			for (int i = 0; i < tree.getRowCount() && selected != null; i++) {
				if (((OntologyNode) tree.getPathForRow(i).getLastPathComponent()).ontology() == selected.ontology()) {
					tree.setSelectionRow(i);
					break;
				}
			}
			showButtons();
		}

		/** @param above the ontologies on the way to this one: two may import each other */
		private static OntologyNode node(OWLOntology ontology, List<OWLOntology> above) {
			OntologyNode node = new OntologyNode(ontology);
			if (!above.contains(ontology)) {
				above.add(ontology);
				List<OWLOntology> imports = ontology.getOWLOntologyManager().directImports(ontology).distinct()
						.sorted(Comparator.comparing(ImportsTab::address)).collect(Collectors.toList());
				for (OWLOntology one : imports) {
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
			remove.setEnabled(on && selected() != null && !selected().isRoot()); // the model's own ontology is no import
		}

		/** Imports an ontology into the selected one, or into the model's own if none is selected. */
		private void add(URI address) {
			OWLOntology to = selected() == null ? Ontologies.of(context.getModel()) : selected().ontology();
			problem.setText("");
			setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR)); // it may come from the web
			try {
				context.edit(() -> {
					try {
						new OWLImportTreePanelBuilder().addOWLImportDeclarationToOntology(to, address);
					} catch (Exception e) { // also a runtime exception of a parser: the file isn't an ontology
						e.printStackTrace();
						problem.setText(Texts.get("importFailed", address, firstLine(e)));
					}
				});
			} finally {
				setCursor(null);
			}
			fill();
		}

		/** The OWL API's messages go on for pages, with one part for each format it tried. */
		private static String firstLine(Exception e) {
			String message = e.getMessage() == null ? "" : e.getMessage().trim();
			String line = message.split("\\R", 2)[0];
			return line.isEmpty() ? e.getClass().getSimpleName() : line;
		}

		private void remove() {
			OntologyNode node = selected();
			OWLOntology from = ((OntologyNode) node.getParent()).ontology();
			problem.setText("");
			context.edit(() -> {
				// a file may name an import by its IRI or by where it is
				List<OWLImportsDeclaration> declarations = from.importsDeclarations()
						.filter(one -> node.ontology().equals(from.getOWLOntologyManager().getImportedOntology(one)))
						.collect(Collectors.toList());
				for (OWLImportsDeclaration one : declarations) {
					from.getOWLOntologyManager().applyChange(new RemoveImport(from, one));
				}
			});
			fill();
		}

		/** Asks with a window. A test answers in its place, as for the one below. */
		File askFile() {
			return new OWLImportTreePanelBuilder().chooseFile();
		}

		String askAddress() {
			return JOptionPane.showInputDialog(this, Texts.get("importAddressQuestion"), Texts.get("importsTitle"),
					JOptionPane.PLAIN_MESSAGE);
		}
	}
}
