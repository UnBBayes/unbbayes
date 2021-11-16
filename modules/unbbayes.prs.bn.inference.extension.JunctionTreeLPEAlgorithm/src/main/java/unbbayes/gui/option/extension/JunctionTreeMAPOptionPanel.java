package unbbayes.gui.option.extension;

import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.prs.bn.inference.extension.JunctionTreeMAPAlgorithm;

/**
 * Option panel for abductive reasoning, such as the Maximum a Posteriori (MAP)
 * algorithm. This can be also used for Most Probable Explanation (MPE) if MAP
 * is applied for all nodes in the network.
 * 
 * @author Shou Matsumoto
 */
public class JunctionTreeMAPOptionPanel extends JunctionTreeOptionPanel {

	private static final long serialVersionUID = -955549833425583758L;

	/**
	 * Default constructor of plug-ins must be public.
	 */
	public JunctionTreeMAPOptionPanel() {
		super();
		JunctionTreeMAPAlgorithm algorithmToSet = new JunctionTreeMAPAlgorithm();
		algorithmToSet.setOptionPanel(this);
		this.setInferenceAlgorithm(algorithmToSet);
		this.setName("JunctionTreeMAP");
	}

}
