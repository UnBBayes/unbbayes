package unbbayes.prs.sbn.sensitivity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.math3.stat.descriptive.StatisticalSummary;
import org.apache.commons.math3.stat.descriptive.SummaryStatistics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.objecthunter.exp4j.Expression;
import net.objecthunter.exp4j.ExpressionBuilder;
import net.objecthunter.exp4j.ValidationResult;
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

	private static Logger logger = LoggerFactory.getLogger(WhatIfSBNSensitivityAnalysis.class);

	private String beliefVariableName = "b";

	private String disbeliefVariableName = "d";

	private String uncertaintyMassVariableName = "u";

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
	public Map<String, StatisticalSummary> run(Graph graph, String nodeName, String expressionString) {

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

		// check if expression is a simple integer
		// (which should be interpreted as a state index)
		try {
			// substitute raw index numbers with b<index>.
			int stateIndex = Integer.parseInt(expressionString);

			// If it's a raw integer number, we should interpret it as an state index
			logger.debug("Output is specified as state index: {}", stateIndex);

			// auto-adjust the state index if it's negative
			while (stateIndex < 0) {
				// count negative indexes backwards, from the largest state
				// -1 is the last state, -2 is the 2nd last state, and so on...
				stateIndex += queryNode.getStatesSize();
				logger.debug("Auto-adjusting negative state index: {}", stateIndex);
			}

			// "truncate" state index if out-of-bound
			if (stateIndex >= queryNode.getStatesSize()) {
				stateIndex = queryNode.getStatesSize() - 1;
				logger.debug("Out-of-bound state index auto-adjusted to {}", stateIndex);
			}

			if (stateIndex == queryNode.getStatesSize() - 1) {
				// last state is the uncertainty mass
				expressionString = getUncertaintyMassVariableName();
			} else {
				// "b0", "b1", "b2", etc.
				expressionString = getBeliefVariableName() + stateIndex;
			}
			logger.debug("Index {} translated to simple expression/term '{}'", stateIndex, expressionString);
		} catch (NumberFormatException e) {
			// It's not an integer number. Interpret it as an expression.
			logger.debug("Sensitivity output is specified as an expression: {}", expressionString);
		}

		// declare the belief variables for non-boolean discrete nodes
		List<String> beliefVariables = new ArrayList<String>();
		// last state is uncertainty, so no need to consider the last state here
		for (int stateIndex = 0; stateIndex < queryNode.getStatesSize() - 1; stateIndex++) {
			// "b0", "b1", "b2", ...
			beliefVariables.add(getBeliefVariableName() + stateIndex);
		}

		// parse/build the expression
		Expression parsedExpression = new ExpressionBuilder(expressionString)
				// variables: b0, b1, b2, ...
				.variables(beliefVariables.toArray(new String[beliefVariables.size()]))
				// also declare the default disbelief, belief, uncertainty variables...
				.variables(getDisbeliefVariableName(), getBeliefVariableName(), getUncertaintyMassVariableName())
				// parse the expression
				.build();
		ValidationResult validation = parsedExpression.validate(false);
		if (!validation.isValid()) {
			StringBuilder builder = new StringBuilder("Error parsing expression: " + expressionString);
			for (String error : validation.getErrors()) {
				builder.append("\n\t " + error);
			}
			throw new IllegalArgumentException(builder.toString());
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

			// populate the variables in the expression without evidence
			// fill the default belief, disbelief, and uncertainty variables
			Expression expressionToEvaluate = new Expression(parsedExpression)
					// disbelief is always the state 0
					.setVariable(getDisbeliefVariableName(), queryNode.getMarginalAt(0))
					// use the state next to disbelief as the belief mass
					.setVariable(getBeliefVariableName(), queryNode.getMarginalAt(1))
					// uncertainty is always the last state
					.setVariable(getUncertaintyMassVariableName(), queryNode.getMarginalAt(queryNode.getStatesSize() - 1));
			// fill the belief mass variables
			// (useful when queryNode is non-boolean categorical).
			for (int stateIndex = 0; stateIndex < beliefVariables.size(); stateIndex++) {
				expressionToEvaluate = expressionToEvaluate.setVariable(
						// b0, b1, b2, ...
						beliefVariables.get(stateIndex),
						// respective belief mass
						queryNode.getMarginalAt(stateIndex));
			}

			// evaluate the expression and add it to the statistics
			stat.addValue(expressionToEvaluate.evaluate());

			algorithm.reset();

			// collect statistics with evidence
			for (int evidenceState = 0; evidenceState < numStates; evidenceState++) {

				node.addFinding(evidenceState);
				algorithm.propagate();

				// populate the variables in the expression with evidence
				// fill the default belief, disbelief, and uncertainty variables
				expressionToEvaluate = new Expression(parsedExpression)
						// disbelief is always the state 0
						.setVariable(getDisbeliefVariableName(), queryNode.getMarginalAt(0))
						// use the state next to disbelief as the belief mass
						.setVariable(getBeliefVariableName(), queryNode.getMarginalAt(1))
						// uncertainty is always the last state
						.setVariable(getUncertaintyMassVariableName(), queryNode.getMarginalAt(queryNode.getStatesSize() - 1));
				// fill the belief mass variables
				// (useful when queryNode is non-boolean categorical).
				for (int stateIndex = 0; stateIndex < beliefVariables.size(); stateIndex++) {
					expressionToEvaluate = expressionToEvaluate.setVariable(
							// b0, b1, b2, ...
							beliefVariables.get(stateIndex),
							// respective belief mass
							queryNode.getMarginalAt(stateIndex));
				}

				// evaluate the expression and add it to the statistics
				stat.addValue(expressionToEvaluate.evaluate());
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

	/**
	 * @return the prefix of variables in the expression of
	 *         {@link #run(Graph, String, String)} to be interpreted as belief mass
	 *         states. E.g., default prefix is "b" -- "b0", "b1", "b2" ... This is
	 *         also used for the name of the belief mass variable.
	 * 
	 * @see #getDisbeliefVariableName()
	 * @see #getUncertaintyMassVariableName()
	 */
	public String getBeliefVariableName() {
		return beliefVariableName;
	}

	/**
	 * @param beliefVariableName : the prefix of variables in the expression of
	 *                             {@link #run(Graph, String, String)} to be
	 *                             interpreted as belief mass states. E.g., default
	 *                             prefix is "b" -- "b0", "b1", "b2" ... This is
	 *                             also used for the name of the belief mass
	 *                             variable.
	 * 
	 * @see #getDisbeliefVariableName()
	 * @see #getUncertaintyMassVariableName()
	 */
	public void setBeliefVariableName(String beliefVariableName) {
		this.beliefVariableName = beliefVariableName;
	}

	/**
	 * @return the name of the uncertainty mass variable used in the expression of
	 *         {@link #run(Graph, String, String)}. Default is "u".
	 * 
	 * @see #getBeliefVariableName()
	 * @see #getDisbeliefVariableName()
	 */
	public String getUncertaintyMassVariableName() {
		return uncertaintyMassVariableName;
	}

	/**
	 * @param uncertaintyMassVariableName : the name of the uncertainty mass
	 *                                    variable used in the expression of
	 *                                    {@link #run(Graph, String, String)}.
	 *                                    Default is "u".
	 * 
	 * @see #getBeliefVariableName()
	 * @see #getDisbeliefVariableName()
	 */
	public void setUncertaintyMassVariableName(String uncertaintyMassVariableName) {
		this.uncertaintyMassVariableName = uncertaintyMassVariableName;
	}

	/**
	 * @return the name of the disbelief mass variable used in the expression of
	 *         {@link #run(Graph, String, String)}. Default is "d".
	 * 
	 * @see #getBeliefVariableName()
	 * @see #getUncertaintyMassVariableName()
	 */
	public String getDisbeliefVariableName() {
		return disbeliefVariableName;
	}

	/**
	 * @param disbeliefVariableName : the name of the disbelief mass variable used
	 *                              in the expression of
	 *                              {@link #run(Graph, String, String)}. Default is
	 *                              "d".
	 * 
	 * @see #getBeliefVariableName()
	 * @see #getUncertaintyMassVariableName()
	 */
	public void setDisbeliefVariableName(String disbeliefVariableName) {
		this.disbeliefVariableName = disbeliefVariableName;
	}

}
