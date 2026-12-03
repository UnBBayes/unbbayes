package unbbayes.gui.table.extension;

/**
 * Builds a panel to edit CPT of noisy-adder (namely, the weighted average) nodes
 * 
 * @author cardialfly
 */
public class NoisyAveragePanelBuilder extends SimpleICIPanelBuilder {

	/**
	 * Default constructor must be public in order to allow plugin infrastructure to
	 * easily instantiate class
	 */
	public NoisyAveragePanelBuilder() {
		setGUITableFactory(new WeightedAveragePotentialTableGUI(null));
	}
}