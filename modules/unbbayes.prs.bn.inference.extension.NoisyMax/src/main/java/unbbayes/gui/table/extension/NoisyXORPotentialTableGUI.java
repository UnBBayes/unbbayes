package unbbayes.gui.table.extension;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IIndependenceCausalInfluenceCPTConverter;
import unbbayes.util.extension.bn.inference.SimpleICICPTConverter;

/**
 * GUI for potential tables to collect the parameters of noisy-XOR.
 * 
 * @author cardialfly
 *
 */
public class NoisyXORPotentialTableGUI extends AbstractICIPotentialTableGUI {

	/**
	 * @param potentialTable
	 */
	public NoisyXORPotentialTableGUI(PotentialTable potentialTable) {
		super(potentialTable);
		try {
			setICICPTConverter(new SimpleICICPTConverter(SimpleICICPTConverter.Distribution.NOISY_XOR));
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to initialize ICI CPT converter to Noisy XOR", e);
		}
//		try {
//			// force the number of rows to show in GUI table to be 1 (true only).
//			setForceNumRowsToShow(1);
//		} catch (Exception e) {
//			Debug.println(getClass(), "Failed to force number of rows to show", e);
//		}
	}

	@Override
	public SimpleICICPTConverter getICICPTConverter() {
		// lazy initialization if null
		IIndependenceCausalInfluenceCPTConverter iciCPTConverter = super.getICICPTConverter();
		if (iciCPTConverter == null || !(iciCPTConverter instanceof SimpleICICPTConverter)) {
			iciCPTConverter = new SimpleICICPTConverter(SimpleICICPTConverter.Distribution.NOISY_XOR);
			setICICPTConverter(iciCPTConverter);
		}
		return (SimpleICICPTConverter) iciCPTConverter;
	}

}
