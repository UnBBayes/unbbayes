package unbbayes.prs.bn;

import java.util.ArrayList;
import java.util.List;

import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.util.Debug;

/**
 * This is the default implementation of {@link ILikelihoodExtractor}.
 * 
 * @author Shou Matsumoto
 */
public class LikelihoodExtractor implements ILikelihoodExtractor {

	/**
	 * default constructor is protected to allow inheritance.
	 * @deprecated use {@link #newInstance()} instead.
	 */
	protected LikelihoodExtractor() {
		// TODO Auto-generated constructor stub
	}
	
	/**
	 * Default constructor method.
	 * @return
	 */
	public static ILikelihoodExtractor newInstance() {
		return new LikelihoodExtractor();
	}

	/**
	 * Just extracts the likelihood of the first node, assuming that the node
	 * is a {@link TreeVariable}.
	 * @see unbbayes.prs.bn.ILikelihoodExtractor#extractLikelihoodRatio(java.util.List)
	 */
	public float[] extractLikelihoodRatio(Graph graph, INode node) {
		try {
			// retrieve the likelihood
			float[] ret = ((TreeVariable) node).getLikelihood();

			// if any value is not between [0,1], we need to normalize
//			double sum = 0d;
//			boolean normalize = false;
//			for (int i = 0; i < ret.length; i++) {
//				if (ret[i] < 0f) {
//					throw new IllegalArgumentException("Negative likelihood "
//							+ ret[i] + " found for node " + node);
//				} else if (ret[i] > 1f) {
//					normalize = true;
//				}
//				sum += ret[i];
//			}
//			if (normalize) {
//				// just divide by the sum
//				for (int i = 0; i < ret.length; i++) {
//					ret[i] /= sum;
//				}
//			}
			// the above block was moved to ConditionalLikelihoodEvidenceDialogBuilder
			// to avoid unnecessary overhead in core kernel methods.
			
			// TODO the neutral likelihood to keep the parent marginal untouched is proportional to current CPT;

			return ret;
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		return null;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.bn.ILikelihoodExtractor#extractLikelihoodParents(unbbayes.prs.Graph, unbbayes.prs.INode)
	 */
	public List<INode> extractLikelihoodParents(Graph graph, INode node) {
		List<INode> ret = null;
		try {
			ret = new ArrayList<INode>(((TreeVariable)node).getLikelihoodParents());
		} catch (ClassCastException e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		if (ret == null) {
			// return empty list instead of null
			ret = new ArrayList<INode>();
		}
		return ret;
	}

}
