package unbbayes.prs.bn.sensitivity;

import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.commons.math3.stat.descriptive.StatisticalSummary;

import unbbayes.util.DirichletSampler;
import unbbayes.prs.INode;
import unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTableProxy;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.Debug;

/**
 * This is an extension to {@link IterativeSecondOrderJunctionTreeAlgorithm}
 * which performs multiple iterations in order to sample CPTs from dirichlet
 * distribution (as in second order BN) and then it uses quasi monte-carlo
 * simulation in order to calculate the variability of nodes given evidence in
 * all states of selected nodes. The selected nodes are those with likelihood
 * evidence set to equal likelihood for all states (i.e., adding a likelihood
 * evidence that won't change the probability will tell this algorithm to use
 * the node for quasi monte carlo iterations).
 * 
 * @author Shou Matsumoto
 */
public class SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithm
		extends IterativeSecondOrderJunctionTreeAlgorithm {

	/**
	 * Default constructor made visible for easy inheritance
	 */
	public SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithm() {
		super();
	}

	/**
	 * Constructor initializing fields
	 * 
	 * @param net
	 *            : second order Bayes net to be compiled
	 * @param maxIterations
	 *            : maximum number of samples to generate. The sampling process
	 *            will stop if this number of iterations or maxTimeMillis is
	 *            reached.
	 * @param maxTimeMillis
	 *            : maximum time (milliseconds) to wait before stopping
	 *            samplings. The sampling process will stop if this time is
	 *            reached, or maxIterations numbers of simulations is reached.
	 * @see #propagate(boolean)
	 * @see #setNet(ProbabilisticNetwork)
	 * @see #setMaxIterations(int)
	 * @see #setMaxTimeMillis(long)
	 */
	public SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithm(
			ProbabilisticNetwork net, int maxIterations, long maxTimeMillis) {
		this();
		try {
			this.setNet(net);
			this.setMaxIterations(maxIterations);
			this.setMaxTimeMillis(maxTimeMillis);
		} catch (Throwable t) {
			Debug.println(getClass(), "Failed to initialize fields.", t);
		}
	}

	/**
	 * <p>
	 * This method will insert evidence to each state of nodes selected for
	 * quasi monte-carlo iteration ("selected" nodes are those with uniform
	 * likelihood evidence -- i.e., likelihood evidence with same number for all
	 * states -- which supposedly won't change the probabilities) and perform
	 * the superclass' propagation, then append the statistics about the
	 * marginal probabilities.
	 * </p>
	 * <p>
	 * This is equivalent to performing the following steps:
	 * </p>
	 * <ol>
	 * <li>Sample the CPTs</li>
	 * <li>Perform quasi monte-carlo iterations on those selected nodes (i.e.,
	 * those with uniform likelihood evidence). This is performed by:</li>
	 * <ol>
	 * <li>Add evidence to a state of the selected node (joint state if multiple
	 * nodes are selected)</li>
	 * <li>Propagate evidence</li>
	 * <li>Collect the marginals of other non-selected nodes</li>
	 * <li>Repeat the process for the next state</li>
	 * </ol>
	 * <li>Repeat the process</li>
	 * <li>Calculate statistics of all the collected marginals</li>
	 * </ol>
	 * <p>
	 * The following is an illustrative instantiation:
	 * </p>
	 * <ol>
	 * <li>Sample the CPTs (resulted in CPT1)</li>
	 * <li>Perform quasi monte-carlo iterations on nodes E based on CPT1</li>
	 * <ol>
	 * <li>Add evidence to a state e1 of the E</li>
	 * <li>Propagate evidence based on CPT1</li>
	 * <li>Collect the marginals of other non-selected nodes X. Obtained P(X|e1,
	 * CPT1)</li>
	 * <li>Add evidence to a state e2 of the E</li>
	 * <li>Propagate evidence based on CPT1</li>
	 * <li>Collect the marginals of other non-selected nodes X. Obtained P(X|e2,
	 * CPT1)</li>
	 * </ol>
	 * <li>Sample the CPTs (resulted in CPT2)</li>
	 * <li>Perform quasi monte-carlo iterations on nodes E based on CPT2</li>
	 * <ol>
	 * <li>Add evidence to a state e1 of the E</li>
	 * <li>Propagate evidence based on CPT2</li>
	 * <li>Collect the marginals of other non-selected nodes X. Obtained P(X|e1,
	 * CPT2)</li>
	 * <li>Add evidence to a state e2 of the E</li>
	 * <li>Propagate evidence based on CPT2</li>
	 * <li>Collect the marginals of other non-selected nodes X. Obtained P(X|e2,
	 * CPT2)</li>
	 * </ol>
	 * <li>Calculate statistics of P(X|e1, CPT1), P(X|e2, CPT1), P(X|e1, CPT2),
	 * and P(X|e2, CPT2).</li>
	 * </ol>
	 * 
	 * @see #getSensitivityAnalysisNodes(ProbabilisticNetwork)
	 */
	@Override
	public synchronized void propagate(boolean resampleCPT) {

		// net will also be accessed multiple times
		ProbabilisticNetwork net = getNet();
		if (net == null) {
			throw new IllegalStateException(
					"No registered Bayes net found. Use setNet(ProbabilisticNetwork net).");
		}

		// initialize the main data structures
		// statistics to fill
		Map<ProbabilisticNode, List<StatisticalSummary>> mapStatisticsByState = new LinkedHashMap<ProbabilisticNode, List<StatisticalSummary>>();
		// dirichlet dist
		Map<ProbabilisticNode, List<DirichletSampler>> mapDirichletCPT = new LinkedHashMap<ProbabilisticNode, List<DirichletSampler>>();
		// backups of evidence
		Map<String, Integer> evidenceMap = new HashMap<String, Integer>();
		Set<String> negativeEvidenceNodeNames = new HashSet<String>();
		Map<String, float[]> likelihoodMap = new HashMap<String, float[]>();

		// Retrieve the nodes which were selected for sensitivity analysis.
		// The effect of these nodes to all other nodes will be checked.
		List<INode> selectedNodes = getSensitivityAnalysisNodes(net);
		// do not let initialization to create virtual nodes
		// for nodes selected for sensitivity analysis
		for (INode var : selectedNodes) {
			if (var != null && var instanceof TreeVariable) {
				// reset likelihood evidence to make sure
				// virtual nodes are not created in initialization
				((TreeVariable) var).resetLikelihood();
				((TreeVariable) var).resetEvidence();
			}
		}

		// run initialization
		initStatMappings(resampleCPT, net, mapStatisticsByState,
				mapDirichletCPT, evidenceMap, negativeEvidenceNodeNames,
				likelihoodMap);

		// use a PotentialTable to iterate in the space of joint states.
		// Use a proxy, so that no actual space is allocated for probabilities
		PotentialTable jointStates = ProbabilisticTableProxy.getInstance();
		for (INode node : selectedNodes) {
			if (node == null) {
				// ignore null entries
				getLogger().warn(
						"getSensitivityAnalysisNodes returned a null node. Ignoring it...");
				continue;
			}
			if (!(node instanceof ProbabilisticNode)) {
				getLogger().warn(
						"Current implementation does not support non probabilistic nodes. Found "
								+ node.getClass() + ". Ignoring...");
				continue;
			}
			jointStates.addVariable(node);
		}

		// number of selected vars and joint states will be
		// accessed multiple times in later loop
		int numSelectedVars = jointStates.getVariablesSize();
		int numJointStates = jointStates.tableSize();
		if (numSelectedVars <= 0 || numJointStates <= 0) {
			// no node/state selected for sensitivity analysis.
			// just perform the same of superclass
			super.propagate(resampleCPT);
			return;
		}

		// following values will also be accessed in later loop
		long maxTimeMillis = getMaxTimeMillis();
		int maxIterations = getMaxIterations();
		getLogger().debug("Starting " + maxIterations
				+ " iterations of sensitivity analysis for " + maxTimeMillis
				+ " milliseconds.");

		getLogger().debug(numSelectedVars
				+ " node(s) selected for quasi monte-carlo simulation. Number of joint states to iterate = "
				+ numJointStates);

		// track start time of sampling process
		long startTime = System.currentTimeMillis();

		// start sampling cpts and calculating marginals
		for (int iteration = 0; iteration < maxIterations; iteration++) {

			// 1. Sample the CPTs
			if (resampleCPT) {
				resampleCPTs(true, net, mapDirichletCPT, evidenceMap,
						negativeEvidenceNodeNames, likelihoodMap);
			}

			// 2. Perform quasi monte-carlo iterations on those selected nodes
			for (int jointIndex = 0; jointIndex < numJointStates; jointIndex++) {
				// 2.1. Add evidence to the current joint states
				// This can be done by obtaining the respective states of each
				// node
				// and by adding hard evidence on such states.

				// Following is the state of each node (i.e., a coordinate).
				int[] evidenceCoord = jointStates
						.getMultidimensionalCoord(jointIndex);

				// add evidence for each node in joint state table
				for (int varIndex = 0; varIndex < numSelectedVars; varIndex++) {

					// this table contains only non-null ProbabilisticNode
					// (checked when created & populated)
					ProbabilisticNode node = (ProbabilisticNode) jointStates
							.getVariableAt(varIndex);

					// add hard evidence to respective state
					node.addFinding(evidenceCoord[varIndex]);

				}

				// 2.2. Propagate evidence without changing the CPT

//				// make sure probabilities are not reverted at the end
//				boolean flagBackup = isToPropagateOriginalTableAfterSecondOrderPropagation();
//				setToPropagateOriginalTableAfterSecondOrderPropagation(false);
//				// just run 1 iteration
//				setMaxIterations(1);
//				super.propagate(false);
//				// revert configurations to backup
//				setToPropagateOriginalTableAfterSecondOrderPropagation(
//						flagBackup);
//				setMaxIterations(maxIterations);

				// the above changes (and restoration of backup) of flags
				// could be substituted with a direct call
				// to following method, which is equivalent to
				// JunctionTreeAlgorithm#propagate
				this.propagate(null, true);

				// 2.3. Collect the marginals and
				// Calculate statistics of all the collected marginals
				fillStateStatistics(net, mapStatisticsByState);
			}

			// stop sampling CPTs if reached time limit
			if ((System.currentTimeMillis() - startTime) > maxTimeMillis) {
				getLogger().debug(
						"Halting CPT sampling because max time was reached: "
								+ (System.currentTimeMillis() - startTime));
				break;
			}
		}

		// reset the evidence on selected nodes
		// because they were changed during quasi monte carlo simulation
		for (int varIndex = 0; varIndex < numSelectedVars; varIndex++) {

			// At this point, table contains only non-null ProbabilisticNode
			ProbabilisticNode node = (ProbabilisticNode) jointStates
					.getVariableAt(varIndex);

			// clear the evidence state
			node.resetEvidence();
		}

		// restore original cpts,
		// update the old means and standard deviations fields,
		// and run propagation with original table if prompted
		postProcess(net, mapStatisticsByState, evidenceMap,
				negativeEvidenceNodeNames, likelihoodMap);

		// finally, backup the summary statistics
		net.addProperty(STATE_SUMMARY_STATISTICS_PROPERTY_NAME,
				mapStatisticsByState);
	}

	/**
	 * Retrieve the nodes which were selected for sensitivity analysis. The
	 * effect of these nodes to all other nodes will be checked. A node will be
	 * selected if a likelihood evidence with uniform values (i.e., an evidence
	 * which will not change the posterior probability) is present. For
	 * instance, if a 3-state node has a likelihood evidence of [1,1,1], then
	 * this node will be select4ed.
	 * 
	 * @param net
	 *            : Bayes net where nodes will be searched.
	 * @return : collection of nodes selected for sensitivity analysis. Quasi
	 *         monte-carlo simulation will be performed on these nodes and
	 *         effects on other nodes will be calculated by this algorithm.
	 * @see #propagate(boolean)
	 * @see ProbabilisticNode#addLikeliHood(float[])
	 */
	public List<INode> getSensitivityAnalysisNodes(ProbabilisticNetwork net) {

		// basic assertions
		if (net == null || net.getNodeCount() <= 0) {
			return Collections.emptyList();
		}

		List<INode> ret = new ArrayList<INode>();

		// iterate on nodes and include those with uniform likelihood evidence
		// (with error margin)
		for (INode var : net.getNodes()) {
			if (var == null) {
				// ignore null entries
				continue;
			}
			// check if this has likelihood evidence
			if (var instanceof TreeVariable
					&& ((TreeVariable) var).hasLikelihood()) {

				// check if this is uniform likelihood
				float[] likelihood = ((TreeVariable) var).getLikelihood();
				// just double-checking the likelihood
				if (likelihood == null) {
					// visit next node
					continue;
				}

				// Check that a likelihood in some state is always equal to
				// likelihood in previous state.
				// If so, all likelihood values are the same (uniform).
				boolean isUniform = true;
				// Sensitivity analysis only make senses with nodes with more
				// than 2 states anyway, so start on index 1
				for (int state = 1; state < likelihood.length; state++) {
					if (Math.abs(likelihood[state]
							- likelihood[state - 1]) > ERROR_MARGIN) {
						// likelihood was not equal
						// (difference was above error margin)
						isUniform = false;
						break;
					}
				}

				if (isUniform) {
					// At this point, the likelihood is uniform.
					ret.add(var);

					// uniform likelihood does not change posterior probability,
					// so clear it, for performance.
//					((TreeVariable) var).resetLikelihood();
					// The above is performed outside this method
				}

			} // end of if var has likelihood evidence

		} // end of for each node

		return ret;

	}

}
