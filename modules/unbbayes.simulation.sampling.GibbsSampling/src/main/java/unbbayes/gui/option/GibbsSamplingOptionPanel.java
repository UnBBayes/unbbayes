/**
 * 
 */
package unbbayes.gui.option;

import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;
import javax.swing.SwingUtilities;
import javax.swing.JOptionPane;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.util.ResourceBundle;

import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.event.UndoableEditEvent;
import javax.swing.event.UndoableEditListener;

import unbbayes.simulation.sampling.GibbsSampling;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel;

/**
 * Options of Gibbs sampling in the Global Option dialog: the sample size and, since #550, the number of
 * chains (1 runs the single chain of version 1.1.0).
 * @author Shou Matsumoto
 *
 */
public class GibbsSamplingOptionPanel extends InferenceAlgorithmOptionPanel {

	private static final long serialVersionUID = -4223727107755931892L;

	private GibbsSampling gibbsAlgorithm;

	private JTextField textField;
	private JLabel label;
	/** The number of chains (#550). */
	private JTextField chainsField;
	private JLabel chainsLabel;
	
	
	/** Load resource file from this package */
	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
			unbbayes.gui.resources.GuiResources.class.getName());
	
	public GibbsSamplingOptionPanel() {
		super();
		this.setGibbsAlgorithm(new GibbsSampling());
		this.initComponents();
	}
	
	/**
	 * Initialize the content of this panel.
	 */
	protected void initComponents() {
		this.setLayout(new GridLayout(0, 1));
		
		this.setLabel(new JLabel(resource.getString("sampleSizeInputMessage")));
		this.add(this.getLabel());
		
		this.setTextField(new JTextField("" + this.getGibbsAlgorithm().getSampleSize()));
		acceptOnlyNumbers(this.getTextField());
		this.add(this.getTextField());

		// the number of chains (#550), with this plug-in's texts
		this.chainsLabel = new JLabel(GibbsSampling.resources().getString("chainsLabel"));
		this.add(this.chainsLabel);
		this.chainsField = new JTextField("" + this.getGibbsAlgorithm().getChains());
		acceptOnlyNumbers(this.chainsField);
		this.add(this.chainsField);
	}

	/** Undoes any edit of the field that does not leave a whole number (or an empty field). */
	private static void acceptOnlyNumbers(final JTextField field) {
		field.getDocument().addUndoableEditListener(new UndoableEditListener() {
			public void undoableEditHappened(UndoableEditEvent e) {
				try{
					if (field.getText() != null && field.getText().length() > 0) {
						Integer.parseInt(field.getText());
					}
				} catch (Exception exc) {
					e.getEdit().undo();
				}
			}
		});
	}

	/** @return the field of the number of chains */
	public JTextField getChainsField() {
		return chainsField;
	}

	/* (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel#getInferenceAlgorithm()
	 */
	@Override
	public IInferenceAlgorithm getInferenceAlgorithm() {
		return this.getGibbsAlgorithm();
	}

	/**
	 * @return the gibbsAlgorithm
	 */
	public GibbsSampling getGibbsAlgorithm() {
		return gibbsAlgorithm;
	}

	/**
	 * @param gibbsAlgorithm the gibbsAlgorithm to set
	 */
	public void setGibbsAlgorithm(GibbsSampling gibbsAlgorithm) {
		this.gibbsAlgorithm = gibbsAlgorithm;
		gibbsAlgorithm.addInferencceAlgorithmListener(warner);
	}

	/** Shows the warning of an unreliable run over the network window (#54: the algorithm doesn't know the window). */
	private final IInferenceAlgorithmListener warner = new IInferenceAlgorithmListener() {
		public void onBeforeRun(IInferenceAlgorithm algorithm) {
		}

		public void onAfterRun(IInferenceAlgorithm algorithm) {
			warnIfUnreliable((GibbsSampling) algorithm);
		}

		public void onBeforeReset(IInferenceAlgorithm algorithm) {
		}

		public void onAfterReset(IInferenceAlgorithm algorithm) {
		}

		public void onBeforePropagate(IInferenceAlgorithm algorithm) {
		}

		public void onAfterPropagate(IInferenceAlgorithm algorithm) {
			warnIfUnreliable((GibbsSampling) algorithm);
		}
	};

	private void warnIfUnreliable(GibbsSampling gibbs) {
		if (!gibbs.isWarningShown() || getMediator() == null) {
			return;
		}
		String warning = gibbs.getReliabilityWarning();
		if (warning != null) {
			showWarning(warning);
		}
	}

	/** Shows the warning in a dialog, after what the window does about the run; nothing without a display. */
	protected void showWarning(String warning) {
		if (!GraphicsEnvironment.isHeadless()) {
			SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(getMediator().getScreen(), warning,
					GibbsSampling.resources().getString("gibbsUnreliableTitle"), JOptionPane.WARNING_MESSAGE));
		}
	}

	/**
	 * @return the textField
	 */
	public JTextField getTextField() {
		return textField;
	}

	/**
	 * @param textField the textField to set
	 */
	public void setTextField(JTextField textField) {
		this.textField = textField;
	}

	/**
	 * @return the label
	 */
	public JLabel getLabel() {
		return label;
	}

	/**
	 * @param label the label to set
	 */
	public void setLabel(JLabel label) {
		this.label = label;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel#commitChanges()
	 */
	public void commitChanges() {
		if (getTextField().getText() == null || getTextField().getText().length() <= 0) {
			this.getGibbsAlgorithm().setSampleSize(0);
		} else {
			this.getGibbsAlgorithm().setSampleSize(Integer.parseInt(getTextField().getText()));
		}
		// an empty or non-positive number of chains keeps the current one
		String chains = getChainsField().getText();
		if (chains != null && chains.length() > 0 && Integer.parseInt(chains) >= 1) {
			this.getGibbsAlgorithm().setChains(Integer.parseInt(chains));
		} else {
			getChainsField().setText(String.valueOf(this.getGibbsAlgorithm().getChains()));
		}
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel#revertChanges()
	 */
	public void revertChanges() {
		this.getTextField().setText(String.valueOf(this.getGibbsAlgorithm().getSampleSize()));
		this.getChainsField().setText(String.valueOf(this.getGibbsAlgorithm().getChains()));
	}

}
