package unbbayes.gui.mebn.extension.prowl2;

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
import javax.swing.Icon;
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

import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyChangeListener;
import org.semanticweb.owlapi.model.OWLProperty;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.mebn.extension.Prowl2Icons;
import unbbayes.gui.mebn.plugin.EditorContext;
import unbbayes.gui.mebn.plugin.EditorContextListener;
import unbbayes.gui.mebn.plugin.EditorPanel;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.prowl2.OWLPropertyDTO;

/**
 * The side bar's <i>OWL properties</i>: the properties of the ontology that the model is stored in. One that is dragged to the
 * canvas becomes a resident node ({@link PropertyDrop}).
 */
public class OwlPropertiesTab implements EditorPanel {

	@Override
	public boolean isFor(MultiEntityBayesianNetwork model) {
		return Ontologies.of(model) != null;
	}

	@Override
	public JComponent create(EditorContext context) {
		PropertyDrop drop = new PropertyDrop(context);
		context.addDropHandler(drop);
		return new View(context, drop);
	}

	/** The list, and the field that filters it. */
	static class View extends JPanel {

		private static final long serialVersionUID = 1L;

		private final transient EditorContext context;
		private final DefaultListModel<OWLProperty> shown = new DefaultListModel<OWLProperty>();
		final JList<OWLProperty> list = new JList<OWLProperty>(shown);
		final JTextField filter = new JTextField();
		final JCheckBox prowlItself = new JCheckBox();
		/** The properties that have a node. */
		private transient Set<IRI> linked = Collections.emptySet();
		/** Kept, so that it can be taken away again. */
		private final transient OWLOntologyChangeListener ontologyListener = changes -> SwingUtilities.invokeLater(this::fill);

		View(EditorContext context, PropertyDrop drop) {
			super(new BorderLayout(0, 8));
			this.context = context;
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
			list.setCellRenderer(new Renderer(property -> linked.contains(property.getIRI())));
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
					List<OWLProperty> chosen = list.getSelectedValuesList();
					return chosen.isEmpty() ? null : OWLPropertyDTO.newInstance(new ArrayList<OWLProperty>(chosen));
				}
			});
			if (!GraphicsEnvironment.isHeadless()) {
				list.setDragEnabled(true);
			}

			add(filter, BorderLayout.NORTH);
			JPanel below = new JPanel(new BorderLayout(0, 8));
			below.setOpaque(false);
			below.add(prowlItself, BorderLayout.NORTH);
			below.add(Muted.wrapped(Texts.get("dragProperty")), BorderLayout.CENTER);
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

		/** Reads the properties again. What was selected stays selected, if it is still there. */
		final void fill() {
			String wanted = filter.getText().trim().toLowerCase(Locale.ROOT);
			List<OWLProperty> found = new ArrayList<OWLProperty>();
			int own = 0, all = 0;
			for (OWLProperty property : Ontologies.properties(context.getModel())) {
				boolean isOwn = Ontologies.isProwlItself(property);
				own += isOwn ? 1 : 0;
				if (prowlItself.isSelected() || !isOwn) {
					all++;
					if (Ontologies.name(property.getIRI()).toLowerCase(Locale.ROOT).contains(wanted)) {
						found.add(property);
					}
				}
			}
			String hint = all == 1 ? Texts.get("filterOneProperty") : Texts.get("filterProperties", all);
			filter.putClientProperty("JTextField.placeholderText", hint);
			filter.getAccessibleContext().setAccessibleName(hint);
			filter.repaint();
			prowlItself.setText(Texts.get("showProwlItself", own));
			linked = Ontologies.linked(context.getModel());
			list.repaint();
			if (found.equals(Collections.list(shown.elements()))) {
				return;
			}
			List<OWLProperty> selected = list.getSelectedValuesList();
			shown.clear();
			found.forEach(shown::addElement);
			for (OWLProperty property : selected) {
				int at = shown.indexOf(property);
				if (at >= 0) {
					list.addSelectionInterval(at, at);
				}
			}
		}
	}

	/** The property's name, with an icon for its kind, and whether it has a node; the whole address is in the tooltip. */
	private static class Renderer extends JPanel implements ListCellRenderer<OWLProperty> {

		private static final long serialVersionUID = 1L;

		private final Icon object = Prowl2Icons.objectProperty();
		private final Icon data = Prowl2Icons.dataProperty();
		private final Icon other = Prowl2Icons.annotationProperty();
		private final JLabel name = new JLabel();
		private final JLabel hasNode = new JLabel(Texts.get("hasNode"));
		private final transient Predicate<OWLProperty> linked;

		Renderer(Predicate<OWLProperty> linked) {
			super(new BorderLayout(8, 0));
			this.linked = linked;
			setBorder(BorderFactory.createEmptyBorder(3, 4, 3, 4));
			name.putClientProperty("html.disable", Boolean.TRUE);
			add(name, BorderLayout.CENTER);
			add(hasNode, BorderLayout.EAST);
		}

		@Override
		public Component getListCellRendererComponent(JList<? extends OWLProperty> list, OWLProperty property, int index,
				boolean selected, boolean focus) {
			setBackground(selected ? list.getSelectionBackground() : list.getBackground());
			name.setFont(list.getFont());
			hasNode.setFont(list.getFont());
			name.setForeground(selected ? list.getSelectionForeground() : list.getForeground());
			hasNode.setForeground(selected ? list.getSelectionForeground() : CanvasPalette.current().mutedText());
			name.setText(Ontologies.name(property.getIRI()));
			boolean isObject = property.isOWLObjectProperty();
			boolean isData = property.isOWLDataProperty();
			name.setIcon(isObject ? object : isData ? data : other);
			boolean has = linked.test(property);
			hasNode.setVisible(has);
			setToolTipText(property.getIRI().toString());
			// the colour of the icon isn't the only sign of the kind
			String kind = Texts.get(isObject ? "objectProperty" : isData ? "dataProperty" : "otherProperty");
			getAccessibleContext().setAccessibleName(name.getText());
			getAccessibleContext().setAccessibleDescription(has ? kind + ", " + hasNode.getText() : kind);
			return this;
		}
	}
}
