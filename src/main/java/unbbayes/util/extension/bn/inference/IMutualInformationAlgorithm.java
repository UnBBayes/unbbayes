package unbbayes.util.extension.bn.inference;

import unbbayes.prs.INode;

/**
 * 
 * Common interface for Bayes net algorithms that can calculate mutual
 * information and entropy of nodes.
 * 
 * @author cardialfly
 *
 */
public interface IMutualInformationAlgorithm extends IInferenceAlgorithm {

	/**
	 * Obtains the mutual information between two nodes. In probability theory
	 * and information theory, the mutual information (MI) or (formerly)
	 * trans-information of two random variables is a measure of the variables'
	 * mutual dependence. The mutual information for nodes X and Y is the
	 * expected value of log(P(X,Y) / P(X)P(Y)). In other words, it is the SUM [
	 * P(X,Y) * log(P(X,Y) / P(X)P(Y)) ] for all states of X and Y. It uses
	 * natural logarithm.
	 * 
	 * @param node1
	 *            : one of the node to estimate mutual information.
	 * @param node2
	 *            : the other node to estimate mutual information.
	 * @return : the mutual information. In other words, the expected log(P(X,Y)
	 *         / P(X)P(Y)).
	 */
	public double getMutualInformation(INode node1, INode node2);

	/**
	 * This method calculates the entropy of a node, which is
	 * -SUM[P(x)*log(P(x))] for each state x of the variable.
	 * 
	 * @param node
	 *            : the node to calculate entropy.
	 * @return the entropy of the node
	 */
	public double getEntropy(INode node);

}
