package unbbayes.gui.mebn.plugin.ontology;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.awt.datatransfer.Transferable;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;


import unbbayes.draw.CanvasPalette;
import unbbayes.gui.mebn.plugin.EditorContext;
import unbbayes.gui.mebn.plugin.EditorContextListener;

/**
 * The side bar's <i>OWL properties</i>: the properties of the ontology that the model is stored in. One that is dragged to the
 * canvas becomes a resident node ({@link PropertyDrop}).
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 */
public abstract class OwlPropertiesTab extends OntologyTab {

	@Override
	JComponent create(EditorContext context, ModelOntology ontology) {
		PropertyDrop drop = new PropertyDrop(context, ontology);
		context.addDropHandler(drop);
		return new View(context, ontology, drop);
	}

	/** The list, and the field that filters it. */
	static class View extends JPanel {

		private static final long serialVersionUID = 1L;

		private final transient EditorContext context;
		private final transient ModelOntology ontology;
		private final DefaultListModel<OwlProperty> shown = new DefaultListModel<OwlProperty>();
		final JList<OwlProperty> list = new JList<OwlProperty>(shown);
		final JTextField filter = new JTextField();
		/** What to do with the list, under it. */
		final Muted dragHint = Muted.wrapped(Texts.get("dragProperty"));
		final JCheckBox prowlItself = new JCheckBox();
		/** The properties that have a node. */
		private transient Set<String> linked = Collections.emptySet();
		/** Kept, so that it can be taken away again. */
		private final transient Runnable ontologyListener = () -> SwingUtilities.invokeLater(this::fill);

		View(EditorContext context, ModelOntology ontology, PropertyDrop drop) {
			super(new BorderLayout(0, 8));
			this.context = context;
			this.ontology = ontology;
			setOpaque(false);
			setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

			filter.setName("owlPropertyFilter");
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
					fill();
				}
			});
			prowlItself.setName("showProwlItself");
			prowlItself.setOpaque(false);
			prowlItself.addActionListener(e -> fill());

			list.setName("owlProperties");
			list.getAccessibleContext().setAccessibleName(Texts.get("owlProperties"));
			list.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
			list.setCellRenderer(new Renderer(property -> linked.contains(property.getAddress())));
			// the way without a mouse: the same as a drop on the open MFrag
			list.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "addNodes");
			list.getActionMap().put("addNodes", new AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(ActionEvent e) {
					drop.addAll(list.getSelectedValuesList(), null);
				}
			});
			list.setTransferHandler(new TransferHandler() {
				private static final long serialVersionUID = 1L;

				@Override
				public int getSourceActions(JComponent c) {
					return COPY;
				}

				@Override
				protected Transferable createTransferable(JComponent c) {
					List<OwlProperty> chosen = list.getSelectedValuesList();
					return chosen.isEmpty() ? null : new OwlPropertyTransfer(chosen);
				}
			});
			if (!GraphicsEnvironment.isHeadless()) {
				list.setDragEnabled(true);
			}

			add(filter, BorderLayout.NORTH);
			JPanel below = new JPanel(new BorderLayout(0, 8));
			below.setOpaque(false);
			below.add(prowlItself, BorderLayout.NORTH);
			below.add(dragHint, BorderLayout.CENTER);
			add(below, BorderLayout.SOUTH);
			JScrollPane scroll = new JScrollPane(list);
			scroll.setBorder(BorderFactory.createEmptyBorder());
			add(scroll, BorderLayout.CENTER);

			context.addListener(new EditorContextListener() {
				@Override
				public void modelChanged() {
					fill(); // rdf:type can be turned on in the options, and nodes come and go
				}
			});
			fill();
		}

		/** While the tab is in a window it follows the ontology, which other tabs change, such as Imports. */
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

		/** Reads the properties again. What was selected stays selected, if it is still there. */
		final void fill() {
			String wanted = filter.getText().trim().toLowerCase(Locale.ROOT);
			List<OwlProperty> found = new ArrayList<OwlProperty>();
			int own = 0, all = 0;
			for (OwlProperty property : OntologyTab.properties(ontology)) {
				boolean isOwn = property.isProwlItself();
				own += isOwn ? 1 : 0;
				if (prowlItself.isSelected() || !isOwn) {
					all++;
					if (property.getName().toLowerCase(Locale.ROOT).contains(wanted)) {
						found.add(property);
					}
				}
			}
			String hint = all == 1 ? Texts.get("filterOneProperty") : Texts.get("filterProperties", all);
			filter.putClientProperty("JTextField.placeholderText", hint);
			filter.getAccessibleContext().setAccessibleName(hint);
			filter.repaint();
			prowlItself.setText(Texts.get("showProwlItself", own));
			linked = OntologyTab.linked(context.getModel(), ontology);
			list.repaint();
			if (found.equals(Collections.list(shown.elements()))) {
				return;
			}
			List<OwlProperty> selected = list.getSelectedValuesList();
			shown.clear();
			found.forEach(shown::addElement);
			for (OwlProperty property : selected) {
				int at = shown.indexOf(property);
				if (at >= 0) {
					list.addSelectionInterval(at, at);
				}
			}
		}
	}

	/** The property's name, with an icon for its kind, and whether it has a node; the whole address is in the tooltip. */
	private static class Renderer extends JPanel implements ListCellRenderer<OwlProperty> {

		private static final long serialVersionUID = 1L;

		private final JLabel name = new JLabel();
		private final JLabel hasNode = new JLabel(Texts.get("hasNode"));
		private final transient Predicate<OwlProperty> linked;

		Renderer(Predicate<OwlProperty> linked) {
			super(new BorderLayout(8, 0));
			this.linked = linked;
			setBorder(BorderFactory.createEmptyBorder(3, 4, 3, 4));
			name.putClientProperty("html.disable", Boolean.TRUE);
			add(name, BorderLayout.CENTER);
			add(hasNode, BorderLayout.EAST);
		}

		@Override
		public Component getListCellRendererComponent(JList<? extends OwlProperty> list, OwlProperty property, int index,
				boolean selected, boolean focus) {
			setBackground(selected ? list.getSelectionBackground() : list.getBackground());
			name.setFont(list.getFont());
			hasNode.setFont(list.getFont());
			name.setForeground(selected ? list.getSelectionForeground() : list.getForeground());
			hasNode.setForeground(selected ? list.getSelectionForeground() : CanvasPalette.current().mutedText());
			name.setText(property.getName());
			name.setIcon(property.getIcon());
			boolean has = linked.test(property);
			hasNode.setVisible(has);
			setToolTipText(property.getAddress());
			// the colour of the icon isn't the only sign of the kind
			String kind = Texts.get(property.getKind() == OwlProperty.Kind.OBJECT ? "objectProperty"
					: property.getKind() == OwlProperty.Kind.DATA ? "dataProperty" : "otherProperty");
			getAccessibleContext().setAccessibleName(name.getText());
			getAccessibleContext().setAccessibleDescription(has ? kind + ", " + hasNode.getText() : kind);
			return this;
		}
	}
}
