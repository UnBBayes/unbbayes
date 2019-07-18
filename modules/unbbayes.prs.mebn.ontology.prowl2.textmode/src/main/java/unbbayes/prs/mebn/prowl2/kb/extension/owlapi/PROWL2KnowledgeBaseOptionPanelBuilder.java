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

	private KnowledgeBase kb;

	private JCheckBox chooseFileCheckBox = null;

	/**
	 * Default constructor must be public for plug-in support
	 */
	public PROWL2KnowledgeBaseOptionPanelBuilder() {
		try {
			this.setName("Available OWL2 Reasoners");
		} catch (Throwable e) {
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
		if (this.getKB() == null || !(this.getKB() instanceof OWL2KnowledgeBase)) {
			Debug.println(this.getClass(), "No KB to commit...");
			return;
		}

		// extract the KB
		OWL2KnowledgeBase kb = (OWL2KnowledgeBase) this.getKB();

		try {

			// let the KB to build the reasoner
			// Reasoner info is probably ignored in current version, but extensions may need
			// to use it, so provide a stub
			kb.setDefaultOWLReasoner(kb.buildOWLReasoner(new OWLReasonerInfo() {
				public String getReasonerName() {
					return "HermiT";
				}

				public String getReasonerId() {
					return "org.semanticweb.hermit-1.4.3.517";
				}
			}));

			// handle the checkbox if we can
			if (kb instanceof PROWL2KnowledgeBase) {
				JCheckBox chooseFileCheckBox = getChooseFileCheckBox();
				((PROWL2KnowledgeBase) kb).setToUseSameOntology(!chooseFileCheckBox.isSelected());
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
		if (this.getKB() == null || !(this.getKB() instanceof PROWL2KnowledgeBase)) {
			return; // do nothing if no PROWL2KnowledgeBase is set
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
		if (this.getKB() == null || !(this.getKB() instanceof PROWL2KnowledgeBase)) {
			return null;
		}

		PROWL2KnowledgeBase kb = ((PROWL2KnowledgeBase) this.getKB());

		// this is the return of this method
		JPanel ret = new JPanel(new GridLayout(0, 1));
		ret.setBackground(Color.WHITE);
		ret.setBorder(new TitledBorder("File configuration"));

		// instantiate the check box
		JCheckBox checkBox = new JCheckBox("Choose a separate file for findings.", !kb.isToUseSameOntology());
		checkBox.setBackground(Color.WHITE);
		setChooseFileCheckBox(checkBox); // make sure the checkbox is an attribute which is accessible from other
											// methods

		// return the check box
		ret.add(checkBox);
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

}
