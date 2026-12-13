package unbbayes.gui.option;

import java.awt.GridLayout;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;

import unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel;

/**
 * This is the default option panel for
 * {@link IterativeSecondOrderJunctionTreeAlgorithm}
 * 
 * @author Shou Matsumoto
 */
public class IterativeSecondOrderJunctionTreeAlgorithmOptionPanel extends InferenceAlgorithmOptionPanel {

	private static final long serialVersionUID = 509270989919398605L;

	private transient IInferenceAlgorithm inferenceAlgorithm;

	private JLabel maxIterationsLabel;

	private JPanel maxIterationsPanel;

	private JTextField maxIterationsTextField;

	private JPanel maxTimeMillisPanel;

	private JLabel maxTimeMillisLabel;

	private JTextField maxTimeMillisTextField;

	private JPanel initialVirtualCountsPanel;

	private JLabel initialVirtualCountsLabel;

	private JTextField initialVirtualCountsTextField;

	private JPanel virtualCountMultiplierPanel;

	private JLabel virtualCountMultiplierLabel;

	private JTextField virtualCountMultiplierTextField;

	/**
	 * Default constructor is kept public in order to allow plug-in framework to
	 * instantiate it
	 */
	public IterativeSecondOrderJunctionTreeAlgorithmOptionPanel() {
		super();
		this.removeAll();
		IterativeSecondOrderJunctionTreeAlgorithm alg = new IterativeSecondOrderJunctionTreeAlgorithm();
		alg.setOptionPanel(this);
		this.setInferenceAlgorithm(alg);
		this.initComponents();
		this.initListeners();
		this.setName("IterativeSecondOrderJunctionTree");
	}

	/**
	 * @return the inferenceAlgorithm
	 */
	@Override
	public IInferenceAlgorithm getInferenceAlgorithm() {
		return this.inferenceAlgorithm;
	}

	/**
	 * @param inferenceAlgorithm the inferenceAlgorithm to set
	 */
	public void setInferenceAlgorithm(IInferenceAlgorithm inferenceAlgorithm) {
		this.inferenceAlgorithm = inferenceAlgorithm;
	}

	/**
	 * Initializes the GUI components
	 * 
	 * @see IterativeSecondOrderJunctionTreeAlgorithmOptionPanel
	 * @see #initListeners()
	 * @see #resetFields()
	 */
	protected void initComponents() {
		this.setLayout(new GridLayout(0, 1));

		// the form to edit the maxIterations
		maxIterationsPanel = new JPanel(new GridLayout(0, 2));
		this.add(maxIterationsPanel);

		maxIterationsLabel = new JLabel("Max iterations: ");
		maxIterationsPanel.add(maxIterationsLabel);

		maxIterationsTextField = new JTextField(10);
		maxIterationsTextField.setToolTipText(
				"The algorithm will simulate this number of times to calculate the intervals of probabilities.");
		maxIterationsPanel.add(maxIterationsTextField);

		// the form to edit the maxTimeMillis
		maxTimeMillisPanel = new JPanel(new GridLayout(0, 2));
		this.add(maxTimeMillisPanel);

		maxTimeMillisLabel = new JLabel("Timeout (ms): ");
		maxTimeMillisPanel.add(maxTimeMillisLabel);

		maxTimeMillisTextField = new JTextField(10);
		maxTimeMillisTextField.setToolTipText(
				"The algorithm will timeout after running for this amount of time (in milliseconts) and return the results it obtained so far.");
		maxTimeMillisPanel.add(maxTimeMillisTextField);

		// the form to edit the initialVirtualCounts
		initialVirtualCountsPanel = new JPanel(new GridLayout(0, 2));
		this.add(initialVirtualCountsPanel);

		initialVirtualCountsLabel = new JLabel("Prior virtual counts: ");
		initialVirtualCountsPanel.add(initialVirtualCountsLabel);

		initialVirtualCountsTextField = new JTextField(10);
		initialVirtualCountsTextField
				.setToolTipText("The arguments of the Dirichlet distribution will be initialized with this value.\n"
						+ "If \"1\", this is equivalent to setting the prior probabilities to the uniform distribution, \n"
						+ "with the weight equivalent to \"1\" data entry.");
		initialVirtualCountsPanel.add(initialVirtualCountsTextField);

		// the form to edit the virtualCountMultiplier
		virtualCountMultiplierPanel = new JPanel(new GridLayout(0, 2));
		this.add(virtualCountMultiplierPanel);

		virtualCountMultiplierLabel = new JLabel("Virtual counts multiplier: ");
		virtualCountMultiplierPanel.add(virtualCountMultiplierLabel);

		virtualCountMultiplierTextField = new JTextField(10);
		virtualCountMultiplierTextField.setToolTipText("The virtual counts will be multiplied with this weight.\n"
				+ "High values indicate high weight to new data, \n"
				+ "while low values indicate higher weights to the prior probability distribution.");
		virtualCountMultiplierPanel.add(virtualCountMultiplierTextField);

		this.resetFields();
		this.updateUI();
		this.repaint();
	}

	/**
	 * Sets the fields in this form to the current values read from
	 * {@link #getInferenceAlgorithm()}
	 * 
	 * @see #initComponents()
	 * @see #revertChanges()
	 * @see #commitFields()
	 * 
	 * @see #getMaxIterationsTextField()
	 * @see #getMaxTimeMillisTextField()
	 * @see #getInitialVirtualCountsTextField()
	 * @see #getVirtualCountMultiplierTextField()
	 */
	protected void resetFields() {

		IInferenceAlgorithm algorithm = getInferenceAlgorithm();

		if (algorithm instanceof IterativeSecondOrderJunctionTreeAlgorithm) {
			// reset the value in the text field about the maximum number of iterations
			getMaxIterationsTextField().setText(
					Integer.toString(((IterativeSecondOrderJunctionTreeAlgorithm) algorithm).getMaxIterations()));

			// reset the value in the text field about the timeout threshold in ms
			getMaxTimeMillisTextField()
					.setText(Long.toString(((IterativeSecondOrderJunctionTreeAlgorithm) algorithm).getMaxTimeMillis()));

			// reset the value in the text field about the initial virtual counts
			getInitialVirtualCountsTextField().setText(
					Float.toString(((IterativeSecondOrderJunctionTreeAlgorithm) algorithm).getInitialVirtualCounts()));

			// reset the value in the text field about the virtual counts multiplier
			getVirtualCountMultiplierTextField().setText(Float
					.toString(((IterativeSecondOrderJunctionTreeAlgorithm) algorithm).getVirtualCountMultiplier()));
		}
	}

	/**
	 * Initializes the listeners of the GUI components created at
	 * {@link #initComponents()}. The current implementation does not perform
	 * anything, but subclasses may extend this method to add extra behavior to the
	 * components created in {@link #initComponents()}.
	 * 
	 * @see IterativeSecondOrderJunctionTreeAlgorithmOptionPanel
	 * @see #commitChanges()
	 * 
	 * @see #getMaxIterationsTextField()
	 * @see #getMaxIterationsLabel()
	 * @see #getMaxIterationsPanel()
	 * @see #getMaxTimeMillisTextField()
	 * @see #getMaxTimeMillisLabel()
	 * @see #getMaxTimeMillisPanel()
	 * @see #getInitialVirtualCountsTextField()
	 * @see #getInitialVirtualCountsLabel()
	 * @see #getInitialVirtualCountsPanel()
	 * @see #getVirtualCountMultiplierTextField()
	 * @see #getVirtualCountMultiplierLabel()
	 * @see #getVirtualCountMultiplierPanel()
	 */
	protected void initListeners() {
		// no need for listeners because changes are committed in #commitChanges()
	}

	/**
	 * Updates the attributes of {@link #getInferenceAlgorithm()} with the values
	 * read from the fields in the form in this GUI panel. This is basically the
	 * opposite of {@link #resetFields()} (which reads the values in
	 * {@link #getInferenceAlgorithm()} and writes to the fields in the form).
	 * 
	 * @see #initComponents()
	 * @see #commitChanges()
	 * @see #resetFields()
	 * 
	 * @see #getMaxIterationsTextField()
	 * @see #getMaxTimeMillisTextField()
	 * @see #getInitialVirtualCountsTextField()
	 * @see #getVirtualCountMultiplierTextField()
	 */
	protected void commitFields() {

		IInferenceAlgorithm algorithm = getInferenceAlgorithm();

		if (algorithm instanceof IterativeSecondOrderJunctionTreeAlgorithm) {

			// will check if something has failed
			boolean hasFailed = false;

			// the maximum number of iterations
			try {
				((IterativeSecondOrderJunctionTreeAlgorithm) algorithm)
						.setMaxIterations(Integer.parseInt(getMaxIterationsTextField().getText()));
			} catch (Exception e) {
				hasFailed = true;
				Debug.println(getClass(), "Failed to set maxIterations", e);

				// print the stack trace to a string and show the string in a dialog
				ByteArrayOutputStream stream = new ByteArrayOutputStream();
				try (PrintStream printer = new PrintStream(stream)) {
					e.printStackTrace(printer);
				}
				JOptionPane.showMessageDialog(this, stream.toString(), "Failed to set maximum number of iterations",
						JOptionPane.WARNING_MESSAGE);

				// Note: closing a ByteArrayOutputStream has no effect
				// so no need to close it explicitly
			}

			// the timeout threshold in ms
			try {
				((IterativeSecondOrderJunctionTreeAlgorithm) algorithm)
						.setMaxTimeMillis(Long.parseLong(getMaxTimeMillisTextField().getText()));
			} catch (Exception e) {
				hasFailed = true;
				Debug.println(getClass(), "Failed to set maxTimeMillis", e);

				// print the stack trace to a string and show the string in a dialog
				ByteArrayOutputStream stream = new ByteArrayOutputStream();
				try (PrintStream printer = new PrintStream(stream)) {
					e.printStackTrace(printer);
				}
				JOptionPane.showMessageDialog(this, stream.toString(), "Failed to set timeout threshold",
						JOptionPane.WARNING_MESSAGE);

				// Note: closing a ByteArrayOutputStream has no effect
				// so no need to close it explicitly
			}

			// the initial virtual counts
			try {
				((IterativeSecondOrderJunctionTreeAlgorithm) algorithm)
						.setInitialVirtualCounts(Float.parseFloat(getInitialVirtualCountsTextField().getText()));
			} catch (Exception e) {
				hasFailed = true;
				Debug.println(getClass(), "Failed to set initialVirtualCounts", e);

				// print the stack trace to a string and show the string in a dialog
				ByteArrayOutputStream stream = new ByteArrayOutputStream();
				try (PrintStream printer = new PrintStream(stream)) {
					e.printStackTrace(printer);
				}
				JOptionPane.showMessageDialog(this, stream.toString(), "Failed to set the initial virtual counts",
						JOptionPane.WARNING_MESSAGE);

				// Note: closing a ByteArrayOutputStream has no effect
				// so no need to close it explicitly
			}

			// the virtual counts multiplier
			try {
				((IterativeSecondOrderJunctionTreeAlgorithm) algorithm)
						.setVirtualCountMultiplier(Float.parseFloat(getVirtualCountMultiplierTextField().getText()));
			} catch (Exception e) {
				hasFailed = true;
				Debug.println(getClass(), "Failed to set virtualCountMultiplier", e);

				// print the stack trace to a string and show the string in a dialog
				ByteArrayOutputStream stream = new ByteArrayOutputStream();
				try (PrintStream printer = new PrintStream(stream)) {
					e.printStackTrace(printer);
				}
				JOptionPane.showMessageDialog(this, stream.toString(), "Failed to set the virtual counts weight",
						JOptionPane.WARNING_MESSAGE);

				// Note: closing a ByteArrayOutputStream has no effect
				// so no need to close it explicitly
			}

			// if something failed, then reset the fields
			// to the values we can read from the algorithm
			if (hasFailed) {
				this.resetFields();
			}
		}
	}

	@Override
	public void commitChanges() {
		this.commitFields();
	}

	/**
	 * @see #resetFields()
	 */
	@Override
	public void revertChanges() {
		this.resetFields();
	}

	/**
	 * @return the maxIterationsLabel
	 */
	public JLabel getMaxIterationsLabel() {
		return maxIterationsLabel;
	}

	/**
	 * @param maxIterationsLabel the maxIterationsLabel to set
	 */
	public void setMaxIterationsLabel(JLabel maxIterationsLabel) {
		this.maxIterationsLabel = maxIterationsLabel;
	}

	/**
	 * @return the maxIterationsPanel
	 */
	public JPanel getMaxIterationsPanel() {
		return maxIterationsPanel;
	}

	/**
	 * @param maxIterationsPanel the maxIterationsPanel to set
	 */
	public void setMaxIterationsPanel(JPanel maxIterationsPanel) {
		this.maxIterationsPanel = maxIterationsPanel;
	}

	/**
	 * @return the maxIterationsTextField
	 */
	public JTextField getMaxIterationsTextField() {
		return maxIterationsTextField;
	}

	/**
	 * @param maxIterationsTextField the maxIterationsTextField to set
	 */
	public void setMaxIterationsTextField(JTextField maxIterationsTextField) {
		this.maxIterationsTextField = maxIterationsTextField;
	}

	/**
	 * @return the maxTimeMillisPanel
	 */
	public JPanel getMaxTimeMillisPanel() {
		return maxTimeMillisPanel;
	}

	/**
	 * @param maxTimeMillisPanel the maxTimeMillisPanel to set
	 */
	public void setMaxTimeMillisPanel(JPanel maxTimeMillisPanel) {
		this.maxTimeMillisPanel = maxTimeMillisPanel;
	}

	/**
	 * @return the maxTimeMillisLabel
	 */
	public JLabel getMaxTimeMillisLabel() {
		return maxTimeMillisLabel;
	}

	/**
	 * @param maxTimeMillisLabel the maxTimeMillisLabel to set
	 */
	public void setMaxTimeMillisLabel(JLabel maxTimeMillisLabel) {
		this.maxTimeMillisLabel = maxTimeMillisLabel;
	}

	/**
	 * @return the maxTimeMillisTextField
	 */
	public JTextField getMaxTimeMillisTextField() {
		return maxTimeMillisTextField;
	}

	/**
	 * @param maxTimeMillisTextField the maxTimeMillisTextField to set
	 */
	public void setMaxTimeMillisTextField(JTextField maxTimeMillisTextField) {
		this.maxTimeMillisTextField = maxTimeMillisTextField;
	}

	/**
	 * @return the initialVirtualCountsPanel
	 */
	public JPanel getInitialVirtualCountsPanel() {
		return initialVirtualCountsPanel;
	}

	/**
	 * @param initialVirtualCountsPanel the initialVirtualCountsPanel to set
	 */
	public void setInitialVirtualCountsPanel(JPanel initialVirtualCountsPanel) {
		this.initialVirtualCountsPanel = initialVirtualCountsPanel;
	}

	/**
	 * @return the initialVirtualCountsLabel
	 */
	public JLabel getInitialVirtualCountsLabel() {
		return initialVirtualCountsLabel;
	}

	/**
	 * @param initialVirtualCountsLabel the initialVirtualCountsLabel to set
	 */
	public void setInitialVirtualCountsLabel(JLabel initialVirtualCountsLabel) {
		this.initialVirtualCountsLabel = initialVirtualCountsLabel;
	}

	/**
	 * @return the initialVirtualCountsTextField
	 */
	public JTextField getInitialVirtualCountsTextField() {
		return initialVirtualCountsTextField;
	}

	/**
	 * @param initialVirtualCountsTextField the initialVirtualCountsTextField to set
	 */
	public void setInitialVirtualCountsTextField(JTextField initialVirtualCountsTextField) {
		this.initialVirtualCountsTextField = initialVirtualCountsTextField;
	}

	/**
	 * @return the virtualCountMultiplierPanel
	 */
	public JPanel getVirtualCountMultiplierPanel() {
		return virtualCountMultiplierPanel;
	}

	/**
	 * @param virtualCountMultiplierPanel the virtualCountMultiplierPanel to set
	 */
	public void setVirtualCountMultiplierPanel(JPanel virtualCountMultiplierPanel) {
		this.virtualCountMultiplierPanel = virtualCountMultiplierPanel;
	}

	/**
	 * @return the virtualCountMultiplierLabel
	 */
	public JLabel getVirtualCountMultiplierLabel() {
		return virtualCountMultiplierLabel;
	}

	/**
	 * @param virtualCountMultiplierLabel the virtualCountMultiplierLabel to set
	 */
	public void setVirtualCountMultiplierLabel(JLabel virtualCountMultiplierLabel) {
		this.virtualCountMultiplierLabel = virtualCountMultiplierLabel;
	}

	/**
	 * @return the virtualCountMultiplierTextField
	 */
	public JTextField getVirtualCountMultiplierTextField() {
		return virtualCountMultiplierTextField;
	}

	/**
	 * @param virtualCountMultiplierTextField the virtualCountMultiplierTextField to
	 *                                        set
	 */
	public void setVirtualCountMultiplierTextField(JTextField virtualCountMultiplierTextField) {
		this.virtualCountMultiplierTextField = virtualCountMultiplierTextField;
	}

}
// throwaway timing probe for #1508, do not merge
