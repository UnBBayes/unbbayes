package unbbayes.prs.sbn.sensitivity;

import java.util.HashMap;
import java.util.Map;

import org.apache.commons.math3.stat.descriptive.StatisticalSummary;
import org.apache.commons.math3.stat.descriptive.SummaryStatistics;

import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.sbn.IterativeJunctionTreeSBNAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * Simple what-if sensitivity analysis
 * 
 * @author Shou Matsumoto
 *
 */
public class WhatIfSBNSensitivityAnalysis implements ISBNSensitivityAnalysis {

	private IInferenceAlgorithm algorithm;

	/**
	 * Simple what-if sensitivity analysis.
	 * 
	 * @see #getInstance()
	 * @see #getInstance(IInferenceAlgorithm)
	 */
	protected WhatIfSBNSensitivityAnalysis() {
		// TODO Auto-generated constructor stub
	}

	/**
	 * Default constructor method initializing fields
	 * 
	 * @param algorithm
	 * @return a new instance
	 */
	public static ISBNSensitivityAnalysis getInstance(IInferenceAlgorithm algorithm) {
		WhatIfSBNSensitivityAnalysis ret = new WhatIfSBNSensitivityAnalysis();
		ret.setAlgorithm(algorithm);
		return ret;
	}

	/**
	 * @return {@link #getInstance(IInferenceAlgorithm)} with a new instance of
	 *         {@link IterativeJunctionTreeSBNAlgorithm}
	 */
	public static ISBNSensitivityAnalysis getInstance() {
		return getInstance(new IterativeJunctionTreeSBNAlgorithm());
	}

	@Override
	public Map<String, StatisticalSummary> run(Graph graph, String nodeName, int state) {

		if (!(graph instanceof ProbabilisticNetwork)) {
			throw new ClassCastException(
					"SBN cannot should be an instance of '" + ProbabilisticNetwork.class + "'. Got " + graph);
		}

		IInferenceAlgorithm algorithm = getAlgorithm();
		algorithm.setNetwork(graph);
		algorithm.run();

		ProbabilisticNetwork net = (ProbabilisticNetwork) algorithm.getNetwork();
		ProbabilisticNode queryNode = (ProbabilisticNode) net.getNode(nodeName);
		if (queryNode == null) {
			throw new NullPointerException("No node with name '" + nodeName + "' was found...");
		}
		if (state < 0) {
			state = 0;
		}

		Map<String, StatisticalSummary> ret = new HashMap<>();
		for (Node n : net.getNodes()) {
			if (!(n instanceof ProbabilisticNode) || n.getName().equals(nodeName)) {
				continue;
			}
			algorithm.reset();

			ProbabilisticNode node = (ProbabilisticNode) n;

			// do not add evidence to the uncertainty state
			int numStates = node.getStatesSize() - 1;

			SummaryStatistics stat = new SummaryStatistics();
			
			// collect statistics without evidence
			algorithm.propagate();
			if (state >= node.getStatesSize()) {
				state = node.getStatesSize() - 1;
			}
			stat.addValue(queryNode.getMarginalAt(state));
			
			algorithm.reset();
			//collect statistics with evidence
			for (int evidenceState = 0; evidenceState < numStates; evidenceState++) {

				node.addFinding(evidenceState);
				algorithm.propagate();

//				if (state >= node.getStatesSize()) {
//					state = node.getStatesSize() - 1;
//				}

				stat.addValue(queryNode.getMarginalAt(state));
			}

			ret.put(node.getName(), stat);
		}

		return ret;
	}

	/**
	 * @return the algorithm
	 */
	public synchronized IInferenceAlgorithm getAlgorithm() {
		if (algorithm == null) {
			algorithm = new IterativeJunctionTreeSBNAlgorithm();
		}
		return algorithm;
	}

	/**
	 * @param algorithm the algorithm to set
	 */
	public synchronized void setAlgorithm(IInferenceAlgorithm algorithm) {
		this.algorithm = algorithm;
	}

}
