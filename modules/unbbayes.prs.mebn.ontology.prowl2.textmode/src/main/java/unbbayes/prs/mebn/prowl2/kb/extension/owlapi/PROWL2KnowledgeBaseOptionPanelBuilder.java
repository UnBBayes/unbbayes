package unbbayes.prs.mebn.prowl2.kb.extension.owlapi;

import java.awt.Color;
import java.awt.GridLayout;

import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.UIManager;
import javax.swing.border.TitledBorder;

import unbbayes.gui.mebn.extension.OWLPropertyViewerPanel;
import unbbayes.gui.mebn.extension.kb.IKBOptionPanelBuilder;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.prowl2.entity.ontology.owlapi.OWLReasonerInfo;
import unbbayes.util.Debug;

/**
 * This is the option panel related to {@link PROWL2KnowledgeBaseBuilder}
 * 
 * @author Shou Matsumoto
 *
 */
public class PROWL2KnowledgeBaseOptionPanelBuilder extends JScrollPane implements IKBOptionPanelBuilder {

	private static final long serialVersionUID = 852831723404785005L;

	private transient KnowledgeBase kb;

	private JCheckBox chooseFileCheckBox = null;

	private JCheckBox enableRDFTypeCheckBox;

	/**
	 * Default constructor must be public for plug-in support
	 */
	public PROWL2KnowledgeBaseOptionPanelBuilder() {
		try {
			this.setName("Available OWL2 Reasoners");
		} catch (Exception e) {
			// the constructor must not fail in initializing fields accessible by public
			// methods, because callers may initialize them afterwards
			Debug.println(getClass(), "Error during construction", e);
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.gui.mebn.extension.IPanelBuilder#getPanel()
	 */
	public JComponent getPanel() {
		return this;
	}

	/**
	 * Sets up default panel (which displays error messages)
	 * 
	 * @return
	 */
	protected JComponent createDefaultErrorPanel() {
		JTextArea textArea = new JTextArea("Could not create OWL2 Knowledge Base");
		textArea.setEditable(false);
		return textArea;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.gui.mebn.extension.kb.IKBOptionPanelBuilder#commitChanges()
	 */
	public void commitChanges() {
		// force KB to reset (undo) its "clear" commands
		if (this.getKB() instanceof OWL2KnowledgeBase) {
			OWL2KnowledgeBase owl2KnowledgeBase = (OWL2KnowledgeBase) this.getKB();
			owl2KnowledgeBase.undoClearKnowledgeBase();
		}

		// initial assertion
		if (!(this.getKB() instanceof OWL2KnowledgeBase)) {
			Debug.println(this.getClass(), "No KB to commit...");
			return;
		}

		// extract the KB
		OWL2KnowledgeBase knowledgeBase = (OWL2KnowledgeBase) this.getKB();

		try {

			// let the KB to build the reasoner
			// Reasoner info is probably ignored in current version, but extensions may need
			// to use it, so provide a stub
			knowledgeBase.setDefaultOWLReasoner(knowledgeBase.buildOWLReasoner(new OWLReasonerInfo() {
				public String getReasonerName() {
					return "HermiT";
				}

				public String getReasonerId() {
					return "org.semanticweb.hermit-1.4.3.517";
				}
			}));

			// handle the checkbox if we can
			if (knowledgeBase instanceof PROWL2KnowledgeBase) {
				// whether to use separate file for findings
				JCheckBox checkBox = getChooseFileCheckBox();
				if (checkBox != null) {
					((PROWL2KnowledgeBase) knowledgeBase).setToUseSameOntology(!checkBox.isSelected());
				}
				// whether to enable RDF:type reasoning
				checkBox = getEnableRDFTypeCheckBox();
				((PROWL2KnowledgeBase) knowledgeBase).getDefaultMEBN().addProperty(
						OWLPropertyViewerPanel.SHOW_RDF_TYPE_AS_PROPERTY,
						// disable if no checkbox is present or if it was not selected
						(checkBox != null && checkBox.isSelected()));
			}

		} catch (Exception e) {
			Debug.println(getClass(), "Error selecting OWLAPI Reasoner", e);
			JOptionPane.showMessageDialog(this, e.getMessage(), UIManager.getString("OptionPane.messageDialogTitle"),
					JOptionPane.ERROR_MESSAGE);
		}

	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.gui.mebn.extension.kb.IKBOptionPanelBuilder#discardChanges()
	 */
	public void discardChanges() {

		// check if this panel is aggregated to some OWL2KnowledgeBase
		if (!(this.getKB() instanceof PROWL2KnowledgeBase)) {
			// do nothing if no PROWL2KnowledgeBase is set
			// note: instanceof returns false for null
			return; 
		}

		// revert the choice of using separate file for ontology
		getChooseFileCheckBox().setSelected(!((PROWL2KnowledgeBase) this.getKB()).isToUseSameOntology());
		getChooseFileCheckBox().updateUI();
		getChooseFileCheckBox().repaint();

	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.gui.mebn.extension.kb.IKBOptionPanelBuilder#getKB()
	 */
	public KnowledgeBase getKB() {
		return kb;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * unbbayes.gui.mebn.extension.kb.IKBOptionPanelBuilder#setKB(unbbayes.prs.mebn.
	 * kb.KnowledgeBase)
	 */
	public void setKB(KnowledgeBase kb) {
		if (this.kb == kb) {
			// no change. Do nothing
			return;
		}
		this.kb = kb;
		this.updateUI();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see javax.swing.JScrollPane#updateUI()
	 */
	@Override
	public void updateUI() {

		JPanel newView = new JPanel(new GridLayout(0, 1));
		newView.setBackground(Color.WHITE);
		newView.setBorder(new TitledBorder(this.getName()));

		try {
			JComponent chooseFileComponent = this.chooseFileOptionPanel();
			if (chooseFileComponent != null) {
				newView.add(chooseFileComponent);
			}
		} catch (Exception e) {
			Debug.println(getClass(), "Error creating choose File Option Panel", e);
		}

		this.setViewportView(newView);

		super.updateUI();

		this.repaint();

	}

	/**
	 * Set up a panel with an option to whether select a separate owl file for
	 * findings or not
	 * 
	 * @return the panel
	 */
	protected JComponent chooseFileOptionPanel() {
		if (!(this.getKB() instanceof PROWL2KnowledgeBase)) {
			return null;
		}

		PROWL2KnowledgeBase knowledgeBase = ((PROWL2KnowledgeBase) this.getKB());

		// this is the return of this method
		JPanel ret = new JPanel(new GridLayout(0, 1));
		ret.setBackground(Color.WHITE);
		ret.setBorder(new TitledBorder("File configuration"));

		// instantiate the check box
		chooseFileCheckBox = new JCheckBox("Choose a separate file for findings.",
				!knowledgeBase.isToUseSameOntology());
		chooseFileCheckBox.setBackground(Color.WHITE);
		ret.add(chooseFileCheckBox);

		// check whether we should enable reasoning with rdf:type
		Object property = knowledgeBase.getDefaultMEBN().getProperty(OWLPropertyViewerPanel.SHOW_RDF_TYPE_AS_PROPERTY);
		// instantiate another check box to enable type reasoning
		enableRDFTypeCheckBox = new JCheckBox("Enable reasoning with rdf:type.",
				(property != null && Boolean.parseBoolean(property.toString())));
		enableRDFTypeCheckBox.setBackground(Color.WHITE);
		ret.add(enableRDFTypeCheckBox);

		return ret;
	}

	/**
	 * @return the chooseFileCheckBox : this is the checkbox which indicates whether
	 *         the user should specify a separate file for findigns (if checked) or
	 *         not (if unchecked).
	 */
	public JCheckBox getChooseFileCheckBox() {
		return chooseFileCheckBox;
	}

	/**
	 * @param chooseFileCheckBox : this is the checkbox which indicates whether the
	 *                           user should specify a separate file for findigns
	 *                           (if checked) or not (if unchecked).
	 */
	public void setChooseFileCheckBox(JCheckBox chooseFileCheckBox) {
		this.chooseFileCheckBox = chooseFileCheckBox;
	}

	/**
	 * @return the check box to indicate whether to enable or disable reasoning
	 *         involving rdf:type.
	 * 
	 * @see OWLPropertyViewerPanel#SHOW_RDF_TYPE_AS_PROPERTY
	 */
	public JCheckBox getEnableRDFTypeCheckBox() {
		return enableRDFTypeCheckBox;
	}

	/**
	 * @param enableRDFTypeCheckBox : the check box to indicate whether to enable or
	 *                              disable reasoning involving rdf:type.
	 * 
	 * @see OWLPropertyViewerPanel#SHOW_RDF_TYPE_AS_PROPERTY
	 */
	public void setEnableRDFTypeCheckBox(JCheckBox enableRDFTypeCheckBox) {
		this.enableRDFTypeCheckBox = enableRDFTypeCheckBox;
	}

}
