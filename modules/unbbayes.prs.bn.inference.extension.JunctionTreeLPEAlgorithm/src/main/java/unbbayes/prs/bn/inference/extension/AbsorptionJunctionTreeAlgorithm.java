package unbbayes.prs.bn.inference.extension;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IJunctionTree;
import unbbayes.prs.bn.ILikelihoodExtractor;
import unbbayes.prs.bn.IncrementalJunctionTreeAlgorithm;
import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.bn.JunctionTree;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.Separator;
import unbbayes.prs.bn.SoftEvidenceFit;
import unbbayes.prs.bn.TreeVariable;

/**
 * The junction tree of the algorithm with automatic absorption. It takes each piece of evidence into its tables for good, one
 * after the other. That is right for likelihoods, but new probabilities (soft evidence by Jeffrey's rule) depend on all other
 * evidence: what came later moved the node away from its numbers again (#4309).
 * <p>
 * So {@link #fitNewProbabilities()} first lets {@link JunctionTreeAlgorithm} fit all of them on a copy. What it finds is one
 * likelihood vector for each node, and these are what is absorbed.
 */
public class AbsorptionJunctionTreeAlgorithm extends IncrementalJunctionTreeAlgorithm {

	/** The cliques and separators of another tree, with tables that hold the probabilities already. */
	private static final class FilledTree extends JunctionTree {
		private FilledTree(IJunctionTree tree) {
			getCliques().addAll(tree.getCliques());
			for (Separator separator : tree.getSeparators()) {
				addSeparator(separator);
			}
			setInitialized(true);
		}

		// JunctionTree answers these two only for its own class, because the trees of some plug-ins keep other numbers than
		// probabilities. Not getN(): it is a float, so it is 0 for evidence that is only very improbable too.

		@Override
		protected boolean isEvidenceImpossible() {
			return getLogN() == Double.NEGATIVE_INFINITY;
		}

		@Override
		protected boolean isEvidenceTooImprobable() {
			return Double.isNaN(getLogN());
		}
	}

	/** The likelihood vector of each node with new probabilities that still wait for the propagation. */
	private final Map<INode, float[]> fittedVectors = new HashMap<INode, float[]>();

	/** How the last fit went; null if the last propagation needed none. */
	private SoftEvidenceFit softEvidenceFit;

	/** Asked during a fit; null if it can't be canceled. */
	private BooleanSupplier fitCanceled;

	/**
	 * Call it before a propagation, while all evidence is still in the nodes. It calculates that evidence on a copy first, and
	 * refuses it if it can't all be true: once it is absorbed, it can't be taken back (#4352). Without evidence it does nothing.
	 * <p>
	 * It also finds the vectors with which every node with new
	 * probabilities ends on its numbers, given the other findings, and {@link #getLikelihoodExtractor()} then gives them. What was
	 * absorbed earlier belongs to the network.
	 * <p>
	 * It changes nothing in the network, also if it throws.
	 *
	 * @throws unbbayes.prs.bn.ImpossibleEvidenceException if no probabilities fit the numbers and the findings, or the findings
	 *             can't all be true. Its message is for the user
	 * @throws java.util.concurrent.CancellationException if it was canceled, see {@link #setFitCanceled(BooleanSupplier)}
	 */
	public void fitNewProbabilities() {
		fittedVectors.clear();
		softEvidenceFit = null;
		ProbabilisticNetwork network = getNet();
		if (network == null || !(network.getJunctionTree() instanceof JunctionTree) || network.isID()) {
			return; // absorption refuses networks with decisions
		}
		boolean evidence = false;
		List<TreeVariable> waiting = new ArrayList<TreeVariable>();
		for (Node node : network.getNodes()) {
			if (node instanceof TreeVariable) {
				evidence |= ((TreeVariable) node).hasEvidence();
				if (((TreeVariable) node).hasLikelihood()) {
					waiting.add((TreeVariable) node);
				}
			}
		}
		if (!evidence && waiting.isEmpty()) {
			return;
		}
		JunctionTreeAlgorithm fit = copyWithEvidence(network, waiting);
		fit.setFitCanceled(fitCanceled);
		fit.propagate();
		JunctionTreeAlgorithm.checkEvidence(fit);
		if (waiting.isEmpty() || !(getLikelihoodExtractor() instanceof JeffreyRuleLikelihoodExtractor)) {
			return; // findings and likelihoods are absorbed as they are
		}
		Map<INode, float[]> vectors = new LinkedHashMap<INode, float[]>();
		for (TreeVariable node : waiting) {
			vectors.put(node, vectorOf(node, fit));
		}
		fittedVectors.putAll(vectors);
		softEvidenceFit = fit.getSoftEvidenceFit();
	}

	/** @return the junction tree algorithm on a copy of the network as it is now, with the same evidence, not propagated yet */
	private JunctionTreeAlgorithm copyWithEvidence(ProbabilisticNetwork network, List<TreeVariable> waiting) {
		ProbabilisticNetwork copy = cloneProbabilisticNetwork(network);
		copy.getNodesCopy(); // makes the list, which the network needs to go back to the probabilities without evidence
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(copy);
		if (getLikelihoodExtractor() instanceof JeffreyRuleLikelihoodExtractor) {
			algorithm.setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
		}
		// The copy starts from the tables of the cliques. Compiled again from the nodes' tables, it could be another network:
		// evidence can make two nodes depend on each other that have no arc between them (#4306). With no evidence in the map,
		// this method only says that the tables as they are now are the ones to start from.
		copy.setJunctionTree(new FilledTree(copy.getJunctionTree()));
		algorithm.setAsPermanentEvidence(Collections.<INode, List<Float>>singletonMap(copy.getNodes().get(0), null), false);
		for (TreeVariable node : waiting) {
			List<INode> conditions = new ArrayList<INode>();
			for (INode condition : node.getLikelihoodParents()) {
				conditions.add(copy.getNode(condition.getName()));
			}
			// a copy of the numbers, because the extractor changes them
			((TreeVariable) copy.getNode(node.getName())).addLikeliHood(node.getLikelihood().clone(), conditions);
		}
		return algorithm;
	}

	/** @return the likelihood that the fit entered for this node: one number for each state, and for each state of its conditions */
	private static float[] vectorOf(TreeVariable node, JunctionTreeAlgorithm fit) {
		for (INode added : fit.getVirtualNodesToCliquesAndSeparatorsMap().keySet()) {
			if (added.getParentNodes().get(0).getName().equals(node.getName())) {
				// the added node has two states, and its finding is the first one
				PotentialTable table = ((ProbabilisticNode) added).getProbabilityFunction();
				float[] vector = new float[table.tableSize() / 2];
				for (int i = 0; i < vector.length; i++) {
					vector[i] = table.getValue(2 * i);
				}
				return vector;
			}
		}
		float[] vector = ((TreeVariable) fit.getNet().getNode(node.getName())).getVectorFinding(); // entered without a node
		if (vector == null) {
			throw new IllegalStateException("The fit has no likelihood for " + node.getName());
		}
		return vector;
	}

	@Override
	public SoftEvidenceFit getSoftEvidenceFit() {
		return softEvidenceFit;
	}

	@Override
	public void setFitCanceled(BooleanSupplier canceled) {
		fitCanceled = canceled;
	}

	/**
	 * Both this algorithm and {@link AssetAwareInferenceAlgorithm} around it ask here before they enter evidence.
	 *
	 * @return the extractor that was chosen; while vectors from {@link #fitNewProbabilities()} wait, one that gives these
	 */
	@Override
	public ILikelihoodExtractor getLikelihoodExtractor() {
		ILikelihoodExtractor chosen = super.getLikelihoodExtractor();
		// the constructor of the superclass may ask before there is a map
		return fittedVectors == null || fittedVectors.isEmpty() ? chosen : new FittedExtractor(chosen);
	}

	/** Gives each vector once: when all of them are entered, the extractor that was chosen is back. */
	private final class FittedExtractor extends JeffreyRuleLikelihoodExtractor {
		private final ILikelihoodExtractor chosen;

		private FittedExtractor(ILikelihoodExtractor chosen) {
			this.chosen = chosen;
		}

		@Override
		public float[] extractLikelihoodRatio(Graph graph, INode node) {
			float[] vector = fittedVectors.remove(node);
			return vector != null ? vector : chosen.extractLikelihoodRatio(graph, node);
		}
	}
}
