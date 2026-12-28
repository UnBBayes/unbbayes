package unbbayes.util.resources;

import java.util.*;

/**
 * <p>Title: UnBBayes</p>
 * <p>Description: Resources file for unbbayes.util package. Localization = english.</p>
 * @author Rommel Novaes Carvalho
 * @author Michael Onishi
 * @version 1.0
 * @since 02/05/2002
 */

public class UtilResources extends ListResourceBundle {

    /**
	 *  Override getContents and provide an array, where each item in the array is a pair
	 *	of objects. The first element of each pair is a String key,
	 *	and the second is the value associated with that key.
	 *
	 * @return The resources' contents
	 */
	public Object[][] getContents() {
		return contents;
	}

	/**
	 * The resources
	 */
	static final Object[][] contents =
	{	{"IllegalCapacityException","Illegal Capacity: "},
		{"IllegalAccessException","Error in clone routine. No access"},
		{"InstantiationException","Error in clone routine. Instantiation"},
		
		// inference algorithms
		{"junctionTreeAlgorithmName" , "Junction tree"},
		// MessageFormat, so '' is an apostrophe: {0} the algorithm, {1} a node, {2} the junction tree's name
		{"distributionRefused" , "\"{0}\" can''t calculate this network, because the table of {1} comes from a distribution. Only \"{2}\" can do that."},
		{"distributionRefusedNoName" , "The chosen algorithm can''t calculate this network, because the table of {1} comes from a distribution. Only \"{2}\" can do that."},
		{"likelihoodWeightingAlgorithmName" , "Likelihood weighting"},
		{"gibbsAlgorithmName" , "Gibbs"},
		{"gaussianMixtureAlgorithmName" , "Gaussian Mixture"},
		{"junctionTreeAlgorithmDescription" , "Compile network using junktion tree (default)"},
		{"likelihoodWeightingAlgorithmDescription" , "Compile network using likelihood weighting"},
		{"gibbsAlgorithmDescription" , "Compile network using Gibbs algorithm"},
		{"gaussianMixtureAlgorithmDescription" , "Compile network using Gaussian Mixture algorithm"},
		
		
		
	};
}