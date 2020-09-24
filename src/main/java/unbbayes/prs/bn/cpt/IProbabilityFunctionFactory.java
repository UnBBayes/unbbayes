package unbbayes.prs.bn.cpt;

import unbbayes.prs.bn.IProbabilityFunction;

/**
 * This is just a factory for instantiating instances 
 * of {@link IProbabilityFunction}
 * @author cardialfly
 */
public interface IProbabilityFunctionFactory {
	
	/**
	 * @return a new instance of {@link IProbabilityFunction}
	 */
	public IProbabilityFunction getProbabilityFunction();
}
