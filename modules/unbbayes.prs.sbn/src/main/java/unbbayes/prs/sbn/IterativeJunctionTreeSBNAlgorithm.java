package unbbayes.prs.sbn;

import unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;

/**
 * <p>
 * Provides minor extensions to
 * {@link IterativeSecondOrderJunctionTreeAlgorithm} so that:
 * </p>
 * <ol>
 * <li>Posterior Beta/Dirichlet parameters are estimated, after belief
 * propagation, based on statistics
 * ({@link org.apache.commons.math3.stat.descriptive.StatisticalSummary}) about
 * the marginal probabilities of each node (see
 * {@link IterativeSecondOrderJunctionTreeAlgorithm#STATE_SUMMARY_STATISTICS_PROPERTY_NAME}).</li>
 * <li>Posterior opinions should be calculated back from the estimated
 * Beta/Dirichlet parameters either by solving a system of equations (exact
 * method) or by using maximum likelihood estimation methods (approximate
 * method, for nodes with large number of possible states).</li>
 * <li>Posterior opinions should be stored in-memory for later quick reference
 * (useful when retrieving posterior opinion in non-GUI context/API).</li>
 * <li>Posterior opinions should be shown/displayed in GUI if GUI is
 * enabled.</li>
 * </ol>
 * 
 * <p>
 * Note: a quick and dirty way to display the marginal posterior opinions would
 * be to model the epistemic uncertainty as an additional state of nodes.
 * </p>
 * <p>
 * For instance, we can clone the original network, add 1 state (epistemic
 * uncertainty) to each node, use {@link TreeVariable#setMarginalAt(int, float)}
 * to set the beliefs (and epistemic uncertainty values) based on estimated
 * posterior marginal opinions, and invoke GUI classes/methods to display such
 * beliefs in GUI.
 * </p>
 * 
 * 
 * @author Shou Matsumoto
 * @author Han Jun Yoon
 * 
 * @see org.apache.commons.math3.stat.descriptive.StatisticalSummary
 * @see IterativeSecondOrderJunctionTreeAlgorithm#propagate(boolean)
 * @see IterativeSecondOrderJunctionTreeAlgorithm#STATE_SUMMARY_STATISTICS_PROPERTY_NAME
 */
public class IterativeJunctionTreeSBNAlgorithm extends IterativeSecondOrderJunctionTreeAlgorithm {

	/**
	 * Default constructor made visible for easy inheritance
	 */
	public IterativeJunctionTreeSBNAlgorithm() {
		// TODO Auto-generated constructor stub
	}

	/**
	 * Constructor initializing fields from superclass.
	 * 
	 * @param net
	 * @param maxIterations
	 * @param maxTimeMillis
	 */
	public IterativeJunctionTreeSBNAlgorithm(ProbabilisticNetwork net, int maxIterations, long maxTimeMillis) {
		super(net, maxIterations, maxTimeMillis);
		// TODO Auto-generated constructor stub
	}

	@Override
	public String getName() {
		return "Monte-Carlo SBN";
	}

}
