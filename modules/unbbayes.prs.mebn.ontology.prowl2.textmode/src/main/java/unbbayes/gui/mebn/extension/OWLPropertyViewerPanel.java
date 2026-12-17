package unbbayes.gui.mebn.extension;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.datatransfer.Transferable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.stream.Collectors;

import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JToolBar;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import javax.swing.TransferHandler;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyChange;
import org.semanticweb.owlapi.model.OWLOntologyChangeListener;
import org.semanticweb.owlapi.model.OWLProperty;
import org.semanticweb.owlapi.model.parameters.Imports;
import org.semanticweb.owlapi.vocab.OWLRDFVocabulary;

import edu.stanford.smi.protegex.owl.ui.OWLLabeledComponent;
import unbbayes.gui.mebn.auxiliary.MebnToolkit;
import unbbayes.io.mebn.MEBNStorageImplementorDecorator;
import unbbayes.io.mebn.prowl2.owlapi.IOWLAPIStorageImplementorDecorator;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.prowl2.OWLPropertyDTO;
import unbbayes.util.Debug;
import unbbayes.util.ResourceController;

/**
 * This panel shows OWL properties
 * 
 * @author Shou Matsumoto
 *
 */
public class OWLPropertyViewerPanel extends JPanel {

	// before any Protege 3 class runs SystemUtilities' initializer: no warning for its Plastic look and feel (#2179)
	static {
		unbbayes.prs.mebn.prowl2.Protege3Logging.install();
	}

	private static final long serialVersionUID = 8241778125317380963L;

	/**
	 * Property to be included in
	 * {@link MultiEntityBayesianNetwork#addProperty(String, Object)}. If true,
	 * properties like {@link OWLRDFVocabulary#RDF_TYPE} will be shown as an OWL
	 * property.
	 */
	public static final String SHOW_RDF_TYPE_AS_PROPERTY = OWLPropertyViewerPanel.class.toString() + ".SHOW_RDF_TYPE_AS_PROPERTY";

	private transient ResourceBundle resource = ResourceController.newInstance().getBundle(
			unbbayes.gui.mebn.extension.resources.PROWL2Resources.class.getName(), Locale.getDefault(),
			this.getClass().getClassLoader());

	private transient MultiEntityBayesianNetwork mebn;
	private DefaultListModel<OWLProperty> propertyListModel;
	private JList<OWLProperty> propertyList;

	private JScrollPane propertyListScrollPane;

	private OWLLabeledComponent owlLabeledComponent;

	private transient OWLOntologyChangeListener modelListener;

	private JTextField filterTextField;

	private JLabel filterLabel;

	/**
	 * Default constructor is at least protected to allow inheritance.
	 */
	protected OWLPropertyViewerPanel() {
	}

	/**
	 * Default constructor method using fields.
	 * 
	 * @param owlModelHolder : this is a storage implementor. Usually,
	 *                       {@link unbbayes.prs.mebn.MultiEntityBayesianNetwork.MultiEntityBayesianNetwork#getStorageImplementor()}
	 *                       holds a instance of this class.
	 * @return a panel
	 */
	public static OWLPropertyViewerPanel newInstance(MultiEntityBayesianNetwork mebn) {
		OWLPropertyViewerPanel ret = new OWLPropertyViewerPanel();
		ret.setMebn(mebn);
		ret.initComponents();
		ret.initListeners();
		ret.setVisible(true);
		return ret;
	}

	/**
	 * Initialize components. This is called within
	 * {@link #newInstance(MEBNStorageImplementorDecorator)} to build this panel
	 */
	protected void initComponents() {
		if (getOwlLabeledComponent() != null) {
			this.remove(getOwlLabeledComponent());
		}

		OWLOntology owlModel = this.getOwlModelHolder().getAdaptee();

		// create list data
		this.setPropertyListModel(new DefaultListModel<>());

		// fill list data with RDF properties (mostly OWL properties)
		List<OWLProperty> propertiesToShow = generatePropertyList(owlModel);
		propertiesToShow.stream().forEach(property -> this.getPropertyListModel().addElement(property));

		// create list on GUI
		this.setPropertyList(new JList<>(this.getPropertyListModel()));

		// make sure entries are shown up nicely, with icons
		this.getPropertyList().setCellRenderer(new ListCellRenderer<OWLProperty>() {
			public Component getListCellRendererComponent(JList<? extends OWLProperty> list, OWLProperty value,
					int index, boolean isSelected, boolean cellHasFocus) {

				// the text to display
				String text = value.getIRI().getFragment();

				// the icon to display
				Icon icon = DefinesUncertaintyOfPanel.ANNOTATION_PROPERTY_ICON;
				if (value.isOWLObjectProperty()) {
					icon = DefinesUncertaintyOfPanel.OBJECT_PROPERTY_ICON;
				} else if (value.isOWLDataProperty()) {
					icon = DefinesUncertaintyOfPanel.DATA_PROPERTY_ICON;
				} // else render as annotation property

				JLabel label = new JLabel();
				label.setText(text);
				label.setIcon(icon);
				label.setOpaque(true);

				// show full IRI as tool tip text
				label.setToolTipText(value.getIRI().toString());

				if (isSelected) {
					label.setBackground(list.getSelectionBackground());
					label.setForeground(list.getSelectionForeground());
				} else {
					label.setBackground(list.getBackground());
					label.setForeground(list.getForeground());
				}

				return label;
			}
		});

		this.getPropertyList().setDragEnabled(true); // enable drag and drop
		this.getPropertyList().setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);

		// wrap list with scroll pane
		this.setPropertyListScrollPane(new JScrollPane(this.getPropertyList(),
				ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_ALWAYS));

		// Wrap the list together with a button bar
		this.setOwlLabeledComponent(new OWLLabeledComponent(this.getResource().getString("OWLProperties"),
				this.getPropertyListScrollPane()));

		this.setLayout(new BorderLayout());
		this.setBorder(MebnToolkit.getBorderForTabPanel(this.getResource().getString("DnDOWLProperty")));
		this.add(getOwlLabeledComponent(), BorderLayout.CENTER);

		// text field for filtering in a tool bar
		filterTextField = new JTextField(10);
		JToolBar filterToolBar = new JToolBar(resource.getString("filter"), SwingConstants.HORIZONTAL);
		filterLabel = new JLabel(resource.getString("filter") + ": ");
		filterToolBar.add(filterLabel);
		filterToolBar.add(filterTextField);
		this.add(filterToolBar, BorderLayout.NORTH);

	}

	/**
	 * @param owlModel
	 * 
	 * @return a list of OWL object/data properties in the signature. If
	 *         {@link MultiEntityBayesianNetwork#getProperty(String)} is true for
	 *         the key {@link #SHOW_RDF_TYPE_AS_PROPERTY}, then this list will also
	 *         include rdf:type.
	 * 
	 * @see #getMebn()
	 */
	public List<OWLProperty> generatePropertyList(OWLOntology owlModel) {

		List<OWLProperty> ret = new ArrayList<>();

		// add the properties in signature
		ret.addAll(owlModel.objectPropertiesInSignature(Imports.INCLUDED).collect(Collectors.toList()));
		ret.addAll(owlModel.dataPropertiesInSignature(Imports.INCLUDED).collect(Collectors.toList()));

		// add rdf:type if flag is on
		Object property = getMebn().getProperty(SHOW_RDF_TYPE_AS_PROPERTY);
		if (property != null && Boolean.parseBoolean(property.toString())) {
			// include rdf:type in the list.
			ret.add(owlModel.getOWLOntologyManager().getOWLDataFactory()
					.getOWLAnnotationProperty(OWLRDFVocabulary.RDF_TYPE.getIRI()));
		}

		return ret;
	}

	/**
	 * Initialize components' listeners. This is called within
	 * {@link #newInstance(MEBNStorageImplementorDecorator)} to create listeners of
	 * components
	 */
	protected void initListeners() {

		// what happens when OWLModel changes (someone adds or removes properties)
		if (this.getOwlModelHolder() != null && this.getOwlModelHolder().getAdaptee() != null) {

			this.setModelListener(new OWLOntologyChangeListener() {
				public void ontologiesChanged(List<? extends OWLOntologyChange> changes) {
					initComponents();
					updateUI();
					repaint();
				}
			});


			this.getOwlModelHolder().getAdaptee().getOWLOntologyManager().addOntologyChangeListener(getModelListener());
		}


		// what happens when user drag and drops OWL property to graph panel
		this.getPropertyList().setTransferHandler(new TransferHandler() {

			private static final long serialVersionUID = 7971107551255885954L;

			@Override
			protected Transferable createTransferable(JComponent c) {
				try {
					// obtains the currently selected properties
					List<OWLProperty> selectedObjects = getPropertyList().getSelectedValuesList();
					Debug.println(this.getClass(), "Creating transferable element for objects: " + selectedObjects);

					return OWLPropertyDTO.newInstance(selectedObjects);
				} catch (Exception e) {
					Debug.println(getClass(), "Error creating transferable", e);
					JOptionPane.showMessageDialog(OWLPropertyViewerPanel.this, e.getMessage(), "TransferHandler",
							JOptionPane.ERROR_MESSAGE);
				}
				return null;
			}

			@Override
			public int getSourceActions(JComponent c) {
				// declares that only copy mode is enabled
				// copy mode means that the source is not deleted
				return TransferHandler.COPY;
			}
		});
		
		// the filter
		getFilterTextField().getDocument().addDocumentListener(new DocumentListener() {
			
			public void removeUpdate(DocumentEvent e) {
				this.changedUpdate(e);
			}
			
			public void insertUpdate(DocumentEvent e) {
				this.changedUpdate(e);
			}
			
			public void changedUpdate(DocumentEvent e) {

				// clean list
				getPropertyListModel().removeAllElements();

				// the filter to apply
				String filter = getFilterTextField().getText();
				if (filter == null) {
					filter = "";
				}
				final String finalFilter = filter.toUpperCase();

				// re-generate the list of properties and then filter it
				generatePropertyList(getOwlModelHolder().getAdaptee()).stream()
						.filter(property -> (finalFilter.isEmpty()
								|| property.getIRI().getFragment().toUpperCase().contains(finalFilter)))
						// fill list data with RDF properties (mostly OWL properties)
						.forEach(property -> getPropertyListModel().addElement(property));
			}
		});

	}

	/**
	 * Removes all components and calls {@link #initComponents()} and then
	 * {@link #initListeners()}
	 */
	public void resetComponents() {
		// remove old listeners of "global" objects, to avoid memory leak
		if (this.getOwlModelHolder() != null && this.getOwlModelHolder().getAdaptee() != null
				&& this.getModelListener() != null) {
			this.getOwlModelHolder().getAdaptee().getOWLOntologyManager()
					.removeOntologyChangeListener(this.getModelListener());
			this.setModelListener(null);
		}
		this.removeAll();
		this.initComponents();
		this.initListeners();
	}

	/**
	 * This is a wrapper for
	 * {@link MultiEntityBayesianNetwork#getStorageImplementor()}
	 * 
	 * @return the owlModelHolder or null if it cannot be extracted
	 */
	public IOWLAPIStorageImplementorDecorator getOwlModelHolder() {
		try {
			return (IOWLAPIStorageImplementorDecorator) this.getMebn().getStorageImplementor();
		} catch (Exception e) {
			// probably, a nullpointerexception or classcastexception...
			Debug.println(this.getClass(),
					"If this is just a nullpointerexception or classcastexception, there is no problem.", e);
		}
		return null;
	}

	/**
	 * @return the propertyListModel
	 */
	public DefaultListModel<OWLProperty> getPropertyListModel() {
		return propertyListModel;
	}

	/**
	 * @param propertyListModel the propertyListModel to set
	 */
	public void setPropertyListModel(DefaultListModel<OWLProperty> propertyListModel) {
		this.propertyListModel = propertyListModel;
	}

	/**
	 * @return the propertyList
	 */
	public JList<OWLProperty> getPropertyList() {
		return propertyList;
	}

	/**
	 * @param propertyList the propertyList to set
	 */
	public void setPropertyList(JList<OWLProperty> propertyList) {
		this.propertyList = propertyList;
	}

	/**
	 * @return the resource
	 */
	public ResourceBundle getResource() {
		return resource;
	}

	/**
	 * @param resource the resource to set
	 */
	public void setResource(ResourceBundle resource) {
		this.resource = resource;
	}

	/**
	 * @return the propertyListScrollPane
	 */
	public JScrollPane getPropertyListScrollPane() {
		return propertyListScrollPane;
	}

	/**
	 * @param propertyListScrollPane the propertyListScrollPane to set
	 */
	public void setPropertyListScrollPane(JScrollPane propertyListScrollPane) {
		this.propertyListScrollPane = propertyListScrollPane;
	}

	/**
	 * @return the owlLabeledComponent
	 */
	public OWLLabeledComponent getOwlLabeledComponent() {
		return owlLabeledComponent;
	}

	/**
	 * @param owlLabeledComponent the owlLabeledComponent to set
	 */
	public void setOwlLabeledComponent(OWLLabeledComponent owlLabeldComponent) {
		this.owlLabeledComponent = owlLabeldComponent;
	}

	/**
	 * @return the modelListener
	 */
	public OWLOntologyChangeListener getModelListener() {
		return modelListener;
	}

	/**
	 * @param modelListener the modelListener to set
	 */
	public void setModelListener(OWLOntologyChangeListener modelListener) {
		this.modelListener = modelListener;
	}

	/**
	 * @return the mebn
	 */
	public MultiEntityBayesianNetwork getMebn() {
		return mebn;
	}

	/**
	 * @param mebn the mebn to set
	 */
	public void setMebn(MultiEntityBayesianNetwork mebn) {
		this.mebn = mebn;
	}

	/**
	 * @return the filterTextField
	 */
	public JTextField getFilterTextField() {
		return filterTextField;
	}

	/**
	 * @param filterTextField the filterTextField to set
	 */
	public void setFilterTextField(JTextField filterTextField) {
		this.filterTextField = filterTextField;
	}

	/**
	 * @return the filterLabel
	 */
	public JLabel getFilterLabel() {
		return filterLabel;
	}

	/**
	 * @param filterLabel the filterLabel to set
	 */
	public void setFilterLabel(JLabel filterLabel) {
		this.filterLabel = filterLabel;
	}

}
