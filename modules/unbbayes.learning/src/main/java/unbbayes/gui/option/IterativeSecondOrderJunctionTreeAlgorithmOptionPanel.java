package unbbayes.gui.option;

import unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel;

/**
 * This is the default option panel for
 * {@link IterativeSecondOrderJunctionTreeAlgorithm}
 * 
 * @author Shou Matsumoto
 */
public class IterativeSecondOrderJunctionTreeAlgorithmOptionPanel
		extends InferenceAlgorithmOptionPanel {

	private static final long serialVersionUID = 509270989919398605L;

	private IInferenceAlgorithm inferenceAlgorithm;

	/**
	 * Default constructor is kept public in order to allow plugin framework to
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
	 * @param inferenceAlgorithm
	 *            the inferenceAlgorithm to set
	 */
	public void setInferenceAlgorithm(IInferenceAlgorithm inferenceAlgorithm) {
		this.inferenceAlgorithm = inferenceAlgorithm;
	}

	protected void initComponents() {
		// TODO Auto-generated method stub
	}

	protected void initListeners() {
		// TODO Auto-generated method stub
	}

	@Override
	public void commitChanges() {
		// TODO Auto-generated method stub
	}

	@Override
	public void revertChanges() {
		// TODO Auto-generated method stub
		
	}

}
