package unbbayes.prs.mebn.prowl2.kb.extension.owlapi;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.UIManager;
import javax.swing.text.View;

import unbbayes.gui.mebn.extension.OWLPropertyViewerPanel;
import unbbayes.gui.mebn.extension.kb.IKBOptionPanelBuilder;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.prowl2.entity.ontology.owlapi.OWLReasonerInfo;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.resources.Resources;
import unbbayes.util.Debug;
import unbbayes.util.ResourceController;

/**
 * This is the option panel related to {@link PROWL2KnowledgeBaseBuilder}: two check boxes, and a line that names the reasoner,
 * which can't be changed. It has no title of its own, because the options that show it name the knowledge base above it (#2217).
 * 
 * @author Shou Matsumoto
 *
 */
public class PROWL2KnowledgeBaseOptionPanelBuilder extends JScrollPane implements IKBOptionPanelBuilder {

	private static final long serialVersionUID = 852831723404785005L;

	/** How wide a line of text wants to be, in letters; it fits in the narrowest options window. */
	private static final int TEXT_COLUMNS = 45;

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
		return text("noKnowledgeBase");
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
		if (getChooseFileCheckBox() != null) {
			getChooseFileCheckBox().setSelected(!((PROWL2KnowledgeBase) this.getKB()).isToUseSameOntology());
		}

		// and the choice of using rdf:type, which stayed as the user had left it (#2217)
		if (getEnableRDFTypeCheckBox() != null) {
			getEnableRDFTypeCheckBox().setSelected(((PROWL2KnowledgeBase) this.getKB()).supportsRDFType());
		}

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
		this.showSettings();
	}

	/**
	 * Fills this panel for the current knowledge base. A change of theme doesn't, or it would undo what the user has just
	 * chosen; each part takes the colours of the theme by itself.
	 */
	private void showSettings() {
		JPanel newView = column();
		newView.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

		try {
			JComponent chooseFileComponent = this.chooseFileOptionPanel();
			if (chooseFileComponent != null) {
				newView.add(chooseFileComponent);
				newView.add(Box.createVerticalStrut(10));
				newView.add(text("reasoner"));
			}
		} catch (Exception e) {
			Debug.println(getClass(), "Error creating choose File Option Panel", e);
		}

		JPanel top = new JPanel(new BorderLayout()); // in a tall window the settings stay together at the top
		top.setOpaque(false);
		top.add(newView, BorderLayout.NORTH);
		this.setViewportView(top);
		this.setBorder(BorderFactory.createEmptyBorder());
		this.setOpaque(false);
		this.getViewport().setOpaque(false);
		this.setHorizontalScrollBarPolicy(HORIZONTAL_SCROLLBAR_AS_NEEDED);
	}

	private static JPanel column() {
		JPanel column = new JPanel();
		column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
		column.setOpaque(false);
		column.setAlignmentX(Component.LEFT_ALIGNMENT);
		return column;
	}

	/** @return a line that wraps in a narrow window and that Tab skips */
	private static JTextArea text(String key) {
		JTextArea text = new JTextArea(word(key)) {
			private static final long serialVersionUID = 1L;

			@Override
			public void updateUI() {
				super.updateUI();
				setFont(UIManager.getFont("Label.font"));
				setForeground(UIManager.getColor("Label.foreground"));
			}

			/** The text's height depends on its width, which the options don't know yet when they ask for the size. */
			@Override
			public Dimension getPreferredSize() {
				int width = getFontMetrics(getFont()).charWidth('n') * TEXT_COLUMNS;
				View view = getUI().getRootView(this);
				view.setSize(width, Short.MAX_VALUE);
				return new Dimension(width, (int) Math.ceil(view.getPreferredSpan(View.Y_AXIS)));
			}

			@Override
			public Dimension getMaximumSize() {
				return new Dimension(Short.MAX_VALUE, getPreferredSize().height);
			}
		};
		text.setName(key);
		text.setLineWrap(true);
		text.setWrapStyleWord(true);
		text.setEditable(false);
		text.setFocusable(false);
		text.setOpaque(false);
		text.setBorder(BorderFactory.createEmptyBorder());
		text.setAlignmentX(Component.LEFT_ALIGNMENT);
		return text;
	}

	private static JCheckBox checkBox(String key, boolean selected) {
		JCheckBox box = new JCheckBox(word(key), selected);
		box.setName(key);
		box.setToolTipText(word(key + "Tip"));
		box.setOpaque(false);
		box.setAlignmentX(Component.LEFT_ALIGNMENT);
		return box;
	}

	/** @return the text in the language that UnBBayes shows */
	private static String word(String key) {
		ResourceBundle words = ResourceController.newInstance().getBundle(Resources.class.getName(), Locale.getDefault(),
				PROWL2KnowledgeBaseOptionPanelBuilder.class.getClassLoader()); // the program's own doesn't see a plug-in's classes
		return words.getString(key);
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
		JPanel ret = column();

		// instantiate the check box
		chooseFileCheckBox = checkBox("separateFile", !knowledgeBase.isToUseSameOntology());
		ret.add(chooseFileCheckBox);

		// instantiate another check box to enable type reasoning
		enableRDFTypeCheckBox = checkBox("rdfType", knowledgeBase.supportsRDFType());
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
