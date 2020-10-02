package unbbayes.gui.table.extension;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IIndependenceCausalInfluenceCPTConverter;
import unbbayes.util.extension.bn.inference.SimpleICICPTConverter;

/**
 * GUI for potential tables to collect the parameters of noisy-min.
 * 
 * @author cardialfly
 */
public class NoisyMinPotentialTableGUI extends AbstractICIPotentialTableGUI {

	/**
	 * @param potentialTable
	 */
	public NoisyMinPotentialTableGUI(PotentialTable potentialTable) {
		super(potentialTable);
		try {
			setICICPTConverter(new SimpleICICPTConverter(SimpleICICPTConverter.Distribution.NOISY_MIN));
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to initialize ICI CPT converter to Noisy Min", e);
		}
	}

	@Override
	public SimpleICICPTConverter getICICPTConverter() {
		// lazy initialization if null
		IIndependenceCausalInfluenceCPTConverter iciCPTConverter = super.getICICPTConverter();
		if (iciCPTConverter == null || !(iciCPTConverter instanceof SimpleICICPTConverter)) {
			iciCPTConverter = new SimpleICICPTConverter(SimpleICICPTConverter.Distribution.NOISY_MIN);
			setICICPTConverter(iciCPTConverter);
		}
		return (SimpleICICPTConverter) iciCPTConverter;
	}

}
