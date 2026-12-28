/**
 * 
 */
package unbbayes.prs.bn.inference.extension;

import unbbayes.prs.bn.DefaultJunctionTreeBuilder;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Looks for the least probable explanation with 1 minus each probability.
 * 
 * @author Shou Matsumoto
 * @deprecated It never gives an answer: {@link #reset()} calls {@link #propagate()}, which first calls {@link #reset()},
 * until the stack is full. Use {@link JunctionTreeLPEAlgorithm} for the least probable explanation.
 */
@Deprecated
public class JunctionTreeLPEComplementAlgorithm extends JunctionTreeMAPAlgorithm {


	/**
	 * 
	 */
	public JunctionTreeLPEComplementAlgorithm() {
		this(null);
	}

	/**
	 * @param net
	 */
	public JunctionTreeLPEComplementAlgorithm(ProbabilisticNetwork net) {
		super(net);
		// initialize default junction tree with a min-product operator
		try{
			this.setDefaultJunctionTreeBuilder(new DefaultJunctionTreeBuilder(MinProductJunctionTreeComplement.class));
		} catch (Exception e) {
			e.printStackTrace();
		}
	}
	

	
	/* (non-Javadoc)
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getDescription()
	 */
	public String getDescription() {
		return LPEText.get("lpeComplementAlgorithmDescription");
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getName()
	 */
	public String getName() {
		return LPEText.get("lpeComplementAlgorithmName");
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#reset()
	 */
	public void reset() {
		super.reset();
		this.propagate();
	}

	
}
