package unbbayes.gui.table.extension;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IIndependenceCausalInfluenceCPTConverter;
import unbbayes.util.extension.bn.inference.NoisyMaxCPTConverter;

/**
 * This is a GUI for potential tables for Noisy Max distributions.
 * 
 * @author Shou Matsumoto
 *
 * @deprecated use {@link SimpleICIPotentialTableGUI} instead
 */
public class NoisyMaxPotentialTableGUI extends AbstractICIPotentialTableGUI {

	/**
	 * @param potentialTable
	 */
	public NoisyMaxPotentialTableGUI(PotentialTable potentialTable) {
		super(potentialTable);
		try {
			setICICPTConverter(new NoisyMaxCPTConverter());
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to initialize ICI CPT converter to Noisy Max", e);
		}
	}

	/**
	 * @return the iciCPTConverter: object responsible for reading specific columns
	 *         of the CPT and automatically fill other cells of the same CPT in
	 *         order to result in some distribution with independence of causal
	 *         influence (ICI). Noisy-max has ICI property. If it was null, this
	 *         method will lazy-initialize and instantiate
	 *         {@link NoisyMaxCPTConverter}
	 * 
	 * @see NoisyMaxCPTConverter
	 */
	@Override
	public IIndependenceCausalInfluenceCPTConverter getICICPTConverter() {
		// lazy initialization if null
		IIndependenceCausalInfluenceCPTConverter iciCPTConverter = super.getICICPTConverter();
		if (iciCPTConverter == null) {
			iciCPTConverter = new NoisyMaxCPTConverter();
			setICICPTConverter(iciCPTConverter);
		}
		return iciCPTConverter;
	}

}
