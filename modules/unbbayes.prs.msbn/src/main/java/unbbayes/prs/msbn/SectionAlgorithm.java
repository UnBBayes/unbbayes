package unbbayes.prs.msbn;

import java.util.ArrayList;

import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.TreeVariable;

/**
 * The junction tree algorithm for a section of a compiled MSBN. A plain one calculates the same. This one also says why there is no
 * answer: it throws the {@link ImpossibleEvidenceException} of the section, which a plain one hides in another exception (#3093).
 */
public class SectionAlgorithm extends JunctionTreeAlgorithm {

	private Runnable check = () -> { };

	/** @param check runs before each calculation, and throws an exception with a message for the user if that would be wrong */
	public void setCheck(Runnable check) {
		this.check = check;
	}

	/**
	 * Only takes the old likelihoods out. The superclass also calculates the other findings here, which likelihoods don't need. If those
	 * findings contradict each other, that would fail, and the new likelihood would be lost.
	 */
	@Override
	protected void retractOldLikelihoodEvidence() {
		for (Node node : new ArrayList<Node>(getNet().getNodes())) {
			if (node instanceof TreeVariable && ((TreeVariable) node).hasLikelihood()) {
				removeVirtualNodes(node);
			}
		}
	}

	/** @throws ImpossibleEvidenceException if there is no answer for the findings of all sections together */
	@Override
	public void propagate(Clique rootOfSubtree, boolean isToUpdateMarginals) {
		check.run();
		try {
			super.propagate(rootOfSubtree, isToUpdateMarginals);
		} catch (RuntimeException e) {
			if (e.getCause() instanceof ImpossibleEvidenceException) {
				throw (ImpossibleEvidenceException) e.getCause();
			}
			throw e;
		}
	}
}
