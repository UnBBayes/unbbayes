package unbbayes.gui.mebn.plugin.ontology;

import java.awt.Dimension;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import javax.swing.JOptionPane;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableCellRenderer;


import unbbayes.prs.mebn.MFrag;
import unbbayes.draw.CanvasPalette;
import unbbayes.gui.SvgIcons;
import unbbayes.gui.mebn.plugin.EditorContext;
import unbbayes.gui.mebn.plugin.EditorContextListener;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.Argument;
import unbbayes.prs.mebn.ResidentNode;

/**
 * <i>Properties to nodes</i>, above the editor: for each resident node, the OWL property that holds its facts, and which part of
 * the property each of its arguments is. An argument that nothing is said about is a warning, and so is a node with
 * a property but without arguments, because their facts can't be read.
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 */
public abstract class PropertiesToNodesTab extends OntologyTab {

	@Override
	JComponent create(EditorContext context, ModelOntology ontology) {
		return new View(context, ontology);
	}

	/** What the table says about one node. */
	static final class Row {

		final ResidentNode node;
		/** Null if the node has none. */
		final String property;
		/** What is known of the arguments, such as "obj is the subject"; may be empty. */
		final String said;
		/** What isn't, such as "t: Not said"; empty if nothing is missing. */
		final String missing;

		Row(ModelOntology ontology, ResidentNode node) {
			this.node = node;
			property = ontology.getProperty(node);
			List<String> known = new ArrayList<String>(), unknown = new ArrayList<String>();
			if (property != null) {
				for (Argument argument : node.getArgumentList()) {
					String words = words(ontology, argument);
					if (words == null) {
						unknown.add(name(argument));
					} else {
						known.add(words);
					}
				}
			}
			said = String.join(", ", known);
			if (property != null && node.getArgumentList().isEmpty()) {
				missing = Texts.get("noArguments"); // reading the facts skips such a node, and says so only in the log
			} else if (known.isEmpty() && !unknown.isEmpty()) {
				missing = Texts.get("notSaid"); // of all of them
			} else {
				List<String> parts = new ArrayList<String>();
				for (String argument : unknown) {
					parts.add(Texts.get("argumentProperty", argument, Texts.get("notSaid")));
				}
				missing = String.join(", ", parts);
			}
		}

		private String words(ModelOntology ontology, Argument argument) {
			Collection<String> subject = ontology.getSubjectOf(argument);
			Collection<String> object = ontology.getObjectOf(argument);
			if (subject != null && subject.contains(property)) {
				return Texts.get("isSubject", name(argument));
			}
			if (object != null && object.contains(property)) {
				return Texts.get("isObject", name(argument));
			}
			// a relation of more than two things has a property for each
			String other = first(subject) != null ? first(subject) : first(object);
			return other == null ? null : Texts.get("argumentProperty", name(argument), OwlProperty.nameOf(other));
		}

		private static String first(Collection<String> some) {
			return some == null || some.isEmpty() ? null : some.iterator().next();
		}

		private static String name(Argument argument) {
			return argument.getOVariable() == null ? argument.getName() : argument.getOVariable().getName();
		}

		/** Such as <code>MTI(rpt, t)</code>. */
		String nodeWords() {
			List<String> names = new ArrayList<String>();
			for (Argument argument : node.getArgumentList()) {
				names.add(name(argument));
			}
			return names.isEmpty() ? node.getName() : node.getName() + "(" + String.join(", ", names) + ")";
		}

		String propertyWords() {
			return property == null ? Texts.get("none") : OwlProperty.nameOf(property);
		}

		boolean isWarning() {
			return !missing.isEmpty();
		}

		String argumentWords() {
			return said.isEmpty() || missing.isEmpty() ? said + missing : said + ", " + missing;
		}
	}

	/** The table with its buttons. */
	static class View extends JPanel {

		private static final long serialVersionUID = 1L;

		private final transient EditorContext context;
		private final transient ModelOntology ontology;
		private transient List<Row> rows = new ArrayList<Row>();
		private final Rows model = new Rows();
		final JTable table = new JTable(model);
		final JButton choose = button("chooseProperty");
		final JButton match = button("matchArguments");
		final JButton remove = button("removeLink");
		final JButton make = button("makeNode");
		/** The list of <i>OWL properties</i>, beside the table: what <i>Make a node</i> makes nodes of, and what can be dragged. */
		final OwlPropertiesTab.View properties;
		private final transient PropertyDrop drop;
		final JLabel count = new JLabel();
		private final JLabel title = new JLabel(Texts.get("nodesTitle"));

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
			Muted hint = Muted.wrapped(Texts.get("nodesHint"));
			hint.setAlignmentX(LEFT_ALIGNMENT);
			top.add(hint);
			add(top, BorderLayout.NORTH);

			table.setName("propertiesToNodes");
			table.getAccessibleContext().setAccessibleName(Texts.get("nodesTitle"));
			table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
			table.getTableHeader().setReorderingAllowed(false);
			// each heading above the start of its words
			TableCellRenderer heading = table.getTableHeader().getDefaultRenderer();
			table.getTableHeader().setDefaultRenderer((in, value, selected, focus, row, column) -> {
				Component cell = heading.getTableCellRendererComponent(in, value, selected, focus, row, column);
				if (cell instanceof JLabel) {
					((JLabel) cell).setHorizontalAlignment(SwingConstants.LEADING);
				}
				return cell;
			});
			table.setFillsViewportHeight(true);
			table.setDefaultRenderer(Object.class, new Renderer());
			int[] widths = {200, 200, 360};
			for (int i = 0; i < widths.length; i++) {
				table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
			}
			table.getSelectionModel().addListSelectionListener(e -> showButtons());
			table.addMouseListener(new MouseAdapter() {
				@Override
				public void mouseClicked(MouseEvent e) {
					if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e) && table.rowAtPoint(e.getPoint()) >= 0) {
						open();
					}
				}
			});
			// Enter would go to the next row
			table.getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "openNode");
			table.getActionMap().put("openNode", new AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(ActionEvent e) {
					open();
				}
			});
			add(new JScrollPane(table), BorderLayout.CENTER);
			drop = new PropertyDrop(context, ontology);
			properties = new OwlPropertiesTab.View(context, ontology, drop);
			properties.dragHint.setText(Texts.get("selectProperty")); // no MFrag is on screen to drag to
			properties.setPreferredSize(new Dimension(340, 0));
			add(properties, BorderLayout.WEST);
			properties.list.addListSelectionListener(e -> showButtons());

			choose.addActionListener(e -> choose());
			match.addActionListener(e -> match());
			remove.addActionListener(e -> remove());
			JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
			buttons.setOpaque(false);
			buttons.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
			buttons.add(choose);
			buttons.add(match);
			buttons.add(remove);
			buttons.add(make);
			make.addActionListener(e -> makeNodes());
			count.setName("nodesCount");
			JPanel bottom = new JPanel(new BorderLayout(0, 10));
			bottom.setOpaque(false);
			bottom.add(buttons, BorderLayout.NORTH);
			bottom.add(count, BorderLayout.SOUTH);
			add(bottom, BorderLayout.SOUTH);

			context.addListener(new EditorContextListener() {
				@Override
				public void modelChanged() {
					fill();
				}

				@Override
				public void editingPausedChanged() {
					showButtons();
				}
			});
			addHierarchyListener(e -> {
				if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
					selectAsInTheEditor();
				}
			});
			fill();
			selectAsInTheEditor();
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
				theme();
			}
		}

		private void theme() {
			title.setFont(getFont().deriveFont(Font.BOLD, getFont().getSize2D() + 2));
			count.setForeground(CanvasPalette.current().mutedText());
			table.setRowHeight(table.getFontMetrics(table.getFont()).getHeight() + 10);
		}

		/** Reads the nodes again; the same node stays selected. */
		final void fill() {
			ResidentNode selected = selected() == null ? null : selected().node;
			List<Row> read = new ArrayList<Row>();
			int warnings = 0;
			for (ResidentNode node : OntologyTab.nodes(context.getModel())) {
				Row row = new Row(ontology, node);
				read.add(row);
				warnings += row.isWarning() ? 1 : 0;
			}
			rows = read;
			model.fireTableDataChanged();
			select(selected);
			String nodes = read.size() == 1 ? Texts.get("oneNode") : Texts.get("manyNodes", read.size());
			count.setText(warnings == 0 ? Texts.get("nodesCount", nodes) : Texts.get("nodesToLookAt", nodes, warnings));
			showButtons();
		}

		/** The node that is selected in the editor is the selected row, if it is a resident node. */
		final void selectAsInTheEditor() {
			for (Node node : context.getSelectedNodes()) {
				if (node instanceof ResidentNode) {
					select((ResidentNode) node);
					return;
				}
			}
		}

		private void select(ResidentNode node) {
			for (int i = 0; i < rows.size(); i++) {
				if (rows.get(i).node == node) {
					table.setRowSelectionInterval(i, i);
					table.scrollRectToVisible(table.getCellRect(i, 0, true));
				}
			}
		}

		private Row selected() {
			int at = table.getSelectedRow();
			return at < 0 || at >= rows.size() ? null : rows.get(at);
		}

		private void showButtons() {
			make.setEnabled(properties != null && !properties.list.isSelectionEmpty() && !context.isEditingPaused()
					&& !context.getModel().getDomainMFragList().isEmpty());
			Row row = selected();
			boolean on = row != null && !context.isEditingPaused();
			choose.setEnabled(on);
			match.setEnabled(on && row.property != null);
			remove.setEnabled(on && row.property != null);
		}

		private void open() {
			if (selected() != null) {
				context.selectNode(selected().node);
			}
		}

		private void choose() {
			Row row = selected();
			String chosen = askProperty();
			if (chosen != null && !chosen.equals(row.property)) {
				context.edit(() -> {
					for (Argument argument : row.node.getArgumentList()) {
						if (row.property != null && (contains(ontology.getSubjectOf(argument), row.property)
								|| contains(ontology.getObjectOf(argument), row.property))) {
							ontology.clear(argument); // it said how the argument fits the old property; now that is to be said again
						}
					}
					ontology.setProperty(row.node, chosen);
				});
			}
		}

		private static boolean contains(Collection<String> some, String property) {
			return some != null && some.contains(property);
		}

		private void match() {
			Row before = selected();
			askArguments(before.node);
			// the window writes to the model itself; a cancel changes nothing, and then the model must not count as changed
			if (!new Row(ontology, before.node).argumentWords().equals(before.argumentWords())) {
				context.edit(() -> { });
			}
		}

		private void remove() {
			Row row = selected();
			if (!confirms(Texts.get("removeLinkQuestion", row.node.getName(), row.propertyWords()))) {
				return;
			}
			context.edit(() -> {
				ontology.setProperty(row.node, null);
				row.node.getArgumentList().forEach(ontology::clear);
			});
		}

		/** What dragging the selected properties to an MFrag does, without a mouse: the MFrag is chosen in a list. */
		private void makeNodes() {
			List<OwlProperty> chosen = properties.list.getSelectedValuesList();
			List<MFrag> mfrags = new ArrayList<MFrag>(context.getModel().getDomainMFragList());
			if (chosen.isEmpty() || mfrags.isEmpty()) {
				return; // the button is disabled then
			}
			MFrag mfrag = askMFrag(mfrags);
			if (mfrag != null) {
				context.showMFrag(mfrag);
				drop.addAll(chosen, null);
			}
		}

		MFrag askMFrag(List<MFrag> mfrags) {
			String[] names = mfrags.stream().map(MFrag::getName).toArray(String[]::new);
			MFrag current = context.getCurrentMFrag();
			Object name = JOptionPane.showInputDialog(this, Texts.get("inWhichMFrag"), Texts.get("makeNode"),
					JOptionPane.QUESTION_MESSAGE, null, names, current == null ? names[0] : current.getName());
			return mfrags.stream().filter(mfrag -> mfrag.getName().equals(name)).findFirst().orElse(null);
		}

		/** Asks with a window. A test answers in its place, as for the two below. */
		String askProperty() {
			return ontology.askProperty(this);
		}

		void askArguments(ResidentNode node) {
			ontology.askArguments(this, node);
		}

		boolean confirms(String question) {
			return OntologyTab.confirms(this, question, Texts.get("removeLink"));
		}

		/** The rows as a table. */
		private class Rows extends AbstractTableModel {

			private static final long serialVersionUID = 1L;

			private final String[] columns = {Texts.get("node"), Texts.get("owlProperty"), Texts.get("arguments")};

			@Override
			public int getRowCount() {
				return rows == null ? 0 : rows.size(); // null while the panel is being made
			}

			@Override
			public int getColumnCount() {
				return columns.length;
			}

			@Override
			public String getColumnName(int column) {
				return columns[column];
			}

			@Override
			public Object getValueAt(int row, int column) {
				Row one = rows.get(row);
				return column == 0 ? one.nodeWords() : column == 1 ? one.propertyWords() : one.argumentWords();
			}
		}

		/** A cell: a warning has an icon before its words, and not only another colour. */
		private class Renderer extends JPanel implements TableCellRenderer {

			private static final long serialVersionUID = 1L;

			private final JLabel said = new JLabel();
			private final JLabel missing = new JLabel();

			Renderer() {
				setLayout(new BoxLayout(this, BoxLayout.X_AXIS));
				setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
				said.putClientProperty("html.disable", Boolean.TRUE);
				missing.putClientProperty("html.disable", Boolean.TRUE);
				missing.setIcon(SvgIcons.tinted(SvgIcons.LUCIDE_DIR + "triangle-alert.svg", 16, () -> CanvasPalette.current().warning()));
				add(said);
				add(missing);
			}

			@Override
			public Component getTableCellRendererComponent(JTable in, Object value, boolean selected, boolean focus, int at, int column) {
				Row row = rows.get(at);
				boolean warns = column == 2 && row.isWarning();
				said.setText(column == 2 ? warns && !row.said.isEmpty() ? row.said + ", " : row.said : value.toString());
				missing.setText(row.missing);
				missing.setVisible(warns);
				setBackground(selected ? in.getSelectionBackground() : in.getBackground());
				boolean muted = column == 1 && row.property == null;
				said.setForeground(selected ? in.getSelectionForeground() : muted ? CanvasPalette.current().mutedText() : in.getForeground());
				missing.setForeground(selected ? in.getSelectionForeground() : CanvasPalette.current().warning());
				said.setFont(in.getFont());
				missing.setFont(in.getFont());
				String words = value.toString();
				setToolTipText(column == 1 && row.property != null ? row.property : words.isEmpty() ? null : words);
				getAccessibleContext().setAccessibleName(words);
				return this;
			}
		}
	}
}
