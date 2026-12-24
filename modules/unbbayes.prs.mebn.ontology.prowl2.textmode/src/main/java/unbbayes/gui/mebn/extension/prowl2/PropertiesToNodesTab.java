package unbbayes.gui.mebn.extension.prowl2;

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

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableCellRenderer;

import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLProperty;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.SvgIcons;
import unbbayes.gui.mebn.extension.ArgumentMappingDialog;
import unbbayes.gui.mebn.extension.PropertySelectionDialog;
import unbbayes.gui.mebn.plugin.EditorContext;
import unbbayes.gui.mebn.plugin.EditorContextListener;
import unbbayes.gui.mebn.plugin.EditorPanel;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.Argument;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.prowl2.IRIAwareMultiEntityBayesianNetwork;

/**
 * <i>Properties to nodes</i>, above the editor: for each resident node, the OWL property that holds its facts, and which part of
 * the property each of its arguments is. An argument that nothing is said about is a warning, because its facts can't be read.
 */
public class PropertiesToNodesTab implements EditorPanel {

	@Override
	public boolean isFor(MultiEntityBayesianNetwork model) {
		return Ontologies.of(model) != null;
	}

	@Override
	public JComponent create(EditorContext context) {
		return new View(context);
	}

	/** What the table says about one node. */
	static final class Row {

		final ResidentNode node;
		/** Null if the node has none. */
		final IRI property;
		/** What is known of the arguments, such as "obj is the subject"; may be empty. */
		final String said;
		/** What isn't, such as "t: Not said"; empty if nothing is missing. */
		final String missing;

		Row(MultiEntityBayesianNetwork model, ResidentNode node) {
			this.node = node;
			property = IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(model, node);
			List<String> known = new ArrayList<String>(), unknown = new ArrayList<String>();
			if (property != null) {
				for (Argument argument : node.getArgumentList()) {
					String words = words(model, argument);
					if (words == null) {
						unknown.add(name(argument));
					} else {
						known.add(words);
					}
				}
			}
			said = String.join(", ", known);
			if (known.isEmpty() && !unknown.isEmpty()) {
				missing = Texts.get("notSaid"); // of all of them
			} else {
				List<String> parts = new ArrayList<String>();
				for (String argument : unknown) {
					parts.add(Texts.get("argumentProperty", argument, Texts.get("notSaid")));
				}
				missing = String.join(", ", parts);
			}
		}

		private String words(MultiEntityBayesianNetwork model, Argument argument) {
			Collection<IRI> subject = IRIAwareMultiEntityBayesianNetwork.getIsSubjectFromMEBN(model, argument);
			Collection<IRI> object = IRIAwareMultiEntityBayesianNetwork.getIsObjectFromMEBN(model, argument);
			if (subject != null && subject.contains(property)) {
				return Texts.get("isSubject", name(argument));
			}
			if (object != null && object.contains(property)) {
				return Texts.get("isObject", name(argument));
			}
			// a relation of more than two things has a property for each
			IRI other = first(subject) != null ? first(subject) : first(object);
			return other == null ? null : Texts.get("argumentProperty", name(argument), Ontologies.name(other));
		}

		private static IRI first(Collection<IRI> some) {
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
			return property == null ? Texts.get("none") : Ontologies.name(property);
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
		private transient List<Row> rows = new ArrayList<Row>();
		private final Rows model = new Rows();
		final JTable table = new JTable(model);
		final JButton choose = button("chooseProperty");
		final JButton match = button("matchArguments");
		final JButton remove = button("removeLink");
		final JLabel count = new JLabel();
		private final JLabel title = new JLabel(Texts.get("nodesTitle"));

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

			choose.addActionListener(e -> choose());
			match.addActionListener(e -> match());
			remove.addActionListener(e -> remove());
			JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
			buttons.setOpaque(false);
			buttons.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
			buttons.add(choose);
			buttons.add(match);
			buttons.add(remove);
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
			for (ResidentNode node : Ontologies.nodes(context.getModel())) {
				Row row = new Row(context.getModel(), node);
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
			ResidentNode node = selected().node;
			OWLProperty chosen = askProperty();
			if (chosen != null) {
				context.edit(() -> IRIAwareMultiEntityBayesianNetwork.addDefineUncertaintyToMEBN(context.getModel(), node, chosen.getIRI()));
			}
		}

		private void match() {
			Row before = selected();
			askArguments(before.node);
			// the window writes to the model itself; a cancel changes nothing, and then the model must not count as changed
			if (!new Row(context.getModel(), before.node).argumentWords().equals(before.argumentWords())) {
				context.edit(() -> { });
			}
		}

		private void remove() {
			Row row = selected();
			if (!confirms(Texts.get("removeLinkQuestion", row.node.getName(), row.propertyWords()))) {
				return;
			}
			context.edit(() -> {
				MultiEntityBayesianNetwork mebn = context.getModel();
				IRIAwareMultiEntityBayesianNetwork.addDefineUncertaintyToMEBN(mebn, row.node, null);
				for (Argument argument : row.node.getArgumentList()) {
					IRIAwareMultiEntityBayesianNetwork.clearObjectMappingOfMEBN(mebn, argument);
					IRIAwareMultiEntityBayesianNetwork.clearSubjectMappingOfMEBN(mebn, argument);
				}
			});
		}

		/** Asks with the classic window. A test answers in its place, as for the two below. */
		OWLProperty askProperty() {
			PropertySelectionDialog dialog = PropertySelectionDialog.newInstance(context.getModel());
			OWLProperty[] chosen = new OWLProperty[1];
			dialog.getOkButton().addActionListener(e -> chosen[0] = dialog.getSelectedValue());
			show(dialog);
			return chosen[0];
		}

		/** Lets the classic window change how the node's arguments fit. */
		void askArguments(ResidentNode node) {
			ArgumentMappingDialog dialog = ArgumentMappingDialog.newInstance(context.getModel(), null, node);
			dialog.pack();
			show(dialog);
		}

		private void show(JDialog dialog) {
			dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
			dialog.setLocationRelativeTo(this);
			dialog.setVisible(true); // until it is closed
			dialog.dispose();
		}

		boolean confirms(String question) {
			Object[] answers = {Texts.get("removeLink"), Texts.get("cancel")};
			Muted words = Muted.wrapped(question);
			words.setForeground(UIManager.getColor("Label.foreground"));
			words.setColumns(36);
			words.setSize(words.getPreferredSize()); // so that it knows how many lines it has
			return JOptionPane.showOptionDialog(this, words, Texts.get("removeLink"), JOptionPane.DEFAULT_OPTION,
					JOptionPane.QUESTION_MESSAGE, null, answers, answers[1]) == 0;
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
				setToolTipText(column == 1 && row.property != null ? row.property.toString() : words.isEmpty() ? null : words);
				getAccessibleContext().setAccessibleName(words);
				return this;
			}
		}
	}
}
