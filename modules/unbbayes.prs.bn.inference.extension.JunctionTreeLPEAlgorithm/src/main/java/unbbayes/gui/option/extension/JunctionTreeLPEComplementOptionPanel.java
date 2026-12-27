/**
 * 
 */
package unbbayes.gui.option.extension;

import unbbayes.prs.bn.inference.extension.JunctionTreeLPEComplementAlgorithm;

/**
 * The options of {@link JunctionTreeLPEComplementAlgorithm}. <code>plugin.xml</code> doesn't offer it.
 * 
 * @author Shou Matsumoto
 * @deprecated Its algorithm never gives an answer. Use {@link JunctionTreeLPEOptionPanel} for the least probable
 * explanation.
 */
@Deprecated
public class JunctionTreeLPEComplementOptionPanel extends JunctionTreeMAPOptionPanel {

	private static final long serialVersionUID = -7815171835909757541L;

	/**
	 * 
	 */
	public JunctionTreeLPEComplementOptionPanel() {
		JunctionTreeLPEComplementAlgorithm algToSet = new JunctionTreeLPEComplementAlgorithm();
		algToSet.setOptionPanel(this);
		this.setInferenceAlgorithm(algToSet);
		this.setName("JunctionTreeComplementLPE");
	}
	
	

}
