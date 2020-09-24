package unbbayes.util.extension.bn.inference;

import unbbayes.prs.Graph;

/**
 * This is an entry of {@link ChainOfResponsibilityInferenceDelegator}
 * @author Shou Matsumoto
 */
public interface IAlgorithmChainEntry {

	/**
	 * @param g : the graph to check for compatibility
	 * @return true if {@link #getInferenceAlgorithm()} supports this graph.
	 * False otherwise.
	 */
	public boolean supports(Graph g);
	
	/**
	 * @return the inference algorithm supporting 
	 * the graph provided in {@link #supports(Graph)}
	 */
	public IInferenceAlgorithm getInferenceAlgorithm();
	
}
