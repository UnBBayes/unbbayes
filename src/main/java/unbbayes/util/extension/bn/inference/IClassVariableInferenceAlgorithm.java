package unbbayes.util.extension.bn.inference;

import unbbayes.prs.INode;

/**
 * Implementations of this class are algorithms that will perform inference on
 * some main variable.
 * 
 * @author cardialfly
 */
public interface IClassVariableInferenceAlgorithm extends IInferenceAlgorithm {

	/**
	 * @param node
	 *            : this will be set as the main variable (e.g., the class
	 *            variable in classification problem, the queried node in Bayes
	 *            net inference, etc.).
	 * 
	 * @see #getMainVariable()
	 * @see #clearMainVariable()
	 */
	public void setMainVariable(INode node);

	/**
	 * @return this is be the main variable (e.g., the class variable in
	 *         classification problem, the queried node in Bayes net inference,
	 *         etc.).
	 * 
	 * @see #setMainVariable(INode)
	 * @see #clearMainVariable()
	 */
	public INode getMainVariable();

	/**
	 * Clears any configuration about main variable (e.g., the class variable in
	 * classification problem, the queried node in Bayes net inference, etc.).
	 * 
	 * @see #setMainVariable(INode)
	 * @see #getMainVariable()
	 */
	public void clearMainVariable();

}
