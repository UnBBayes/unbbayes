package unbbayes.sbn.gui.option;

import unbbayes.prs.sbn.IterativeJunctionTreeSBNAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel;

/**
 * GUI forms to configure the SBN algorithm. This is the default option panel
 * for {@link IterativeJunctionTreeSBNAlgorithm}
 * 
 * 
 * @author Shou Matsumoto
 * @author Han Jun Yoon
 * 
 * @see unbbayes.gui.option.IterativeSecondOrderJunctionTreeAlgorithmOptionPanel
 *
 */
public class IterativeJunctionTreeSBNAlgorithmOptionPanel extends InferenceAlgorithmOptionPanel {

	/**
	 * Default constructor is kept public in order to allow plug-in framework to
	 * instantiate it
	 */
	public IterativeJunctionTreeSBNAlgorithmOptionPanel() {
		// TODO Auto-generated constructor stub
	}

	@Override
	public IInferenceAlgorithm getInferenceAlgorithm() {
		// TODO Auto-generated method stub
		return new IterativeJunctionTreeSBNAlgorithm();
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
