package unbbayes.prs.sbn.sensitivity;

import java.util.Map;

import org.apache.commons.math3.stat.descriptive.StatisticalSummary;

import unbbayes.prs.Graph;

/**
 * Common interface for sensitivity analysis of SBN models
 * 
 * @author Shou Matsumoto
 *
 */
public interface ISBNSensitivityAnalysis {

	/**
	 * Perform sensitivity analysis of a given graph
	 * 
	 * @param graph          : graph to analyze
	 * 
	 * @param nodeToAnalyze  : name of the node analyze
	 * @param expressionToAnalyze : expression specifying the output to collect the statistics.
	 * For example: 'b0', 'b + 0.5*u', '1'
	 * 
	 * @return result of analysis. Key contains names of all nodes to permutate
	 *         (i.e., all nodes except the one to analyze) and the value is a
	 *         statistics of how the probability of the node to analyzed has
	 *         changed.
	 */
	Map<String, StatisticalSummary> run(Graph graph, String nodeToAnalyze, String expressionToAnalyze);

}
