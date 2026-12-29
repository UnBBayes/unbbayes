package unbbayes.prs.bn.inference.extension.resources;

import java.util.ListResourceBundle;

/**
 * User-visible texts of the least/most probable explanation plug-in, English (issue #534).
 * The plug-in owns its texts, as the other plug-ins do (for example {@code MCResources} of the sampling plug-in),
 * so it works with any core version.
 */
public class LPEResources extends ListResourceBundle {

	/** @return pairs of a key and its text */
	@Override
	public Object[][] getContents() {
		return contents;
	}

	static final Object[][] contents = {
		{"lpeAlgorithmName", "Junction Tree Least PE"},
		{"lpeAlgorithmDescription", "Least Probable Explanation with Junction Tree"},
		{"lpeComplementAlgorithmName", "Junction Tree Least PE, Compl"},
		{"lpeComplementAlgorithmDescription", "Least Probable Explanation with Junction Tree using MPE with complementar value"},
		{"mapAlgorithmName", "Maximum a Posteriori"},
		{"mapTooLarge", "Maximum a Posteriori over these nodes is too large to compute. Select more nodes or all of them."},
		{"mapAlgorithmDescription", "Most Probable Explanation with Junction Tree"},
		{"entropyArcExplanationName", "Entropy-based arc explanation ({0})"},
		{"bayesFactorArcExplanationName", "Bayes factor arc explanation ({0})"},
		{"bayesFactorUncertainFinding", "The Bayes factor can''t be calculated with an uncertain finding ({0}). Enter a state instead, or choose another algorithm."},
		{"mapSelectNodes", "Select the nodes to consider:"},
		{"mapIgnoreEvidence", "Ignore evidence in unselected nodes."},
		{"lpeLabel", "LPE"},
		{"absorptionJunctionTreeName", "Junction tree with absortion"},
		{"absorptionJunctionTreeDescription", "Evidence becomes part of the network when you propagate: a later finding can move a node away from new probabilities entered before."},
		{"absorptionTableTooLarge", "UnBBayes can''t absorb this evidence: the table of {0} would get too large, with {1} parents. Nothing was changed. Choose the algorithm Junction Tree, which leaves the tables as they are."},
		{"markovNetAlgorithmName", "Markov Net (alpha)"}
	};
}
