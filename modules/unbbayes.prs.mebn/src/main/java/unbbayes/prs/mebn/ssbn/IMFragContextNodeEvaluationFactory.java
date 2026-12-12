package unbbayes.prs.mebn.ssbn;

/**
 * Common interface for a factory to instantiate {@link IMFragContextNodeAvaliator}.
 * @author cardialfly
 */
public interface IMFragContextNodeEvaluationFactory {
	
	/**
	 * @param ssbn instance of SSBN containing nodes to consider in evaluation
	 * @return new instance of {@link IMFragContextNodeAvaliator}
	 */
	public IMFragContextNodeAvaliator getInstance(SSBN ssbn);

}
