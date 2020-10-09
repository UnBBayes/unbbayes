package unbbayes.util.extension.bn.inference;

import java.util.List;

/**
 * Common interface for users of {@link Distribution}
 * 
 * @author cardialfly
 */
public interface ICIDistributionTypeHandler {

	/**
	 * The canonical distribution types supported by {@link SimpleICICPTConverter}.
	 * <ul>
	 * <li>{@link Distribution#NOISY_MAX} : generalization of Noisy-OR (noisy
	 * extension of boolean OR) for categorical variables with more than 2
	 * states.</li>
	 * <li>{@link Distribution#NOISY_MIN} : generalization of Noisy-AND (noisy
	 * extension of boolean AND) for categorical variables with more than 2
	 * states.</li>
	 * <li>{@link Distribution#NOISY_XOR} : Noisy extension to the boolean XOR
	 * (exclusive OR).</li>
	 * </ul>
	 * 
	 * @author cardialfly
	 */
	public static enum Distribution {
		/**
		 * Generalization of Noisy-OR (noisy extension of boolean OR) for categorical
		 * variables with more than 2 states
		 */
		NOISY_MAX,
		/**
		 * Generalization of Noisy-AND (noisy extension of boolean AND) for categorical
		 * variables with more than 2 states
		 */
		NOISY_MIN,
		/** Noisy extension to the boolean XOR (exclusive OR) */
		NOISY_XOR,
//		/** Probabilistic Independence of Causal Influence with weighted average */
//		WEIGHTED_AVERAGE,
	}

	/**
	 * @return the distributionType
	 * 
	 * @see #getSupportedDistributions()
	 */
	Distribution getDistributionType();

	/**
	 * @param distributionType the distributionType to set
	 * 
	 * @see #getSupportedDistributions()
	 */
	void setDistributionType(Distribution distributionType);

	/**
	 * @return the types of distributions supported by the class.
	 */
	List<Distribution> getSupportedDistributions();

}