package unbbayes.prs.bn.inference.extension;

import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Legacy class (kept for backward compatibility) for abductive reasoning with
 * Most Probable Explanation.
 * 
 * @author Shou Matsumoto
 * 
 * @deprecated use {@link JunctionTreeMAPAlgorithm} instead.
 */
@Deprecated
public class JunctionTreeMPEAlgorithm extends JunctionTreeMAPAlgorithm {

	/**
	 * @deprecated use {@link JunctionTreeMAPAlgorithm} instead.
	 */
	@Deprecated
	public JunctionTreeMPEAlgorithm() {
		super();
	}

	/**
	 * @deprecated use {@link JunctionTreeMAPAlgorithm} instead.
	 */
	@Deprecated
	public JunctionTreeMPEAlgorithm(ProbabilisticNetwork net) {
		super(net);
	}

}
