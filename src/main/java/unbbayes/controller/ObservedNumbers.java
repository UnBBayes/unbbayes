package unbbayes.controller;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SoftEvidenceFit;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.NumericEvidence;
import unbbayes.prs.bn.numeric.NumericFinding;

/**
 * Calculates the answer of a window in which a value or a range of a number was observed (#4031). The window's own network can't
 * take such evidence: a range can end inside a calculation step. So a copy is calculated with it and with all evidence that was
 * propagated in the network, and {@link #showIn} writes the beliefs into the nodes, where the window reads them.
 */
final class ObservedNumbers {

	private final ProbabilisticNetwork network;
	private final JunctionTreeAlgorithm algorithm;
	private final NumericEvidence evidence;
	private final JunctionTreeAlgorithm onCopy;
	/** Given numbers in the place of likelihoods: they are worked out again, because they depend on all other evidence. */
	private final Map<TreeVariable, double[]> newProbabilities = new LinkedHashMap<TreeVariable, double[]>();
	/** The added node of the network whose new probabilities depend on other nodes, or null; there is only one at a time. */
	private Node withConditions;

	private ObservedNumbers(ProbabilisticNetwork network, JunctionTreeAlgorithm algorithm, Map<ProbabilisticNode, NumericFinding> findings) {
		this.network = network;
		this.algorithm = algorithm;
		this.evidence = NumericEvidence.of(network, findings);
		this.onCopy = new JunctionTreeAlgorithm(evidence.getNetwork());
	}

	/**
	 * @param network all other evidence is propagated in it; it doesn't change
	 * @param algorithm the one that did that
	 * @param canceled asked while new probabilities on several nodes are fitted, which can take a while
	 * @throws unbbayes.prs.bn.numeric.NumericModelException if a finding can't be used
	 * @throws ImpossibleEvidenceException if there is no answer for all evidence together
	 */
	static ObservedNumbers calculate(ProbabilisticNetwork network, JunctionTreeAlgorithm algorithm,
			Map<ProbabilisticNode, NumericFinding> findings, BooleanSupplier canceled) {
		ObservedNumbers numbers = new ObservedNumbers(network, algorithm, findings);
		numbers.calculate(canceled);
		return numbers;
	}

	private void calculate(BooleanSupplier canceled) {
		onCopy.run();
		enterCertain();
		Map<TreeVariable, float[]> vectors = new LinkedHashMap<TreeVariable, float[]>();
		if (!newProbabilities.isEmpty() || withConditions != null) {
			propagate();
			if (withConditions == null) {
				SoftEvidenceFit fit = SoftEvidenceFit.of(evidence.getNetwork(), newProbabilities, canceled);
				if (fit == null) {
					throw new ImpossibleEvidenceException("The other findings alone have no answer.", false);
				}
				newProbabilities.keySet().forEach(node -> vectors.put(node, fit.getVector(node)));
			}
			float[] vector = withConditions == null ? null : vectorWithConditions();
			onCopy.clearVirtualNodes();
			onCopy.reset();
			enterCertain();
			vectors.forEach(TreeVariable::addLikeliHood);
			if (vector != null) {
				about(withConditions).addLikeliHood(vector, conditionsOnCopy());
			}
		}
		propagate();
		evidence.check(onCopy);
	}

	private void propagate() {
		onCopy.propagate();
		JunctionTreeAlgorithm.checkEvidence(onCopy);
	}

	/** Enters everything but new probabilities, and remembers those. */
	private void enterCertain() {
		evidence.enter();
		for (Node node : network.getNodes()) {
			if (!(node instanceof TreeVariable) || !((TreeVariable) node).hasEvidence()) {
				continue;
			}
			TreeVariable variable = (TreeVariable) node;
			TreeVariable twin = (TreeVariable) evidence.copyOf(node);
			float[] given = algorithm.getNewProbabilities(node);
			boolean added = algorithm.getVirtualNodesToCliquesAndSeparatorsMap().containsKey(node);
			if (given == null && variable.getVectorFinding() != null) {
				twin.addLikeliHood(variable.getVectorFinding());
			} else if (given == null || !added && variable.getVectorFinding() == null) {
				twin.addFinding(variable.getEvidence(), variable.isNegativeFinding()); // for an added node, its likelihood
			} else if (added && node.getParentNodes().size() > 1) {
				withConditions = node;
			} else {
				newProbabilities.put(added ? about(node) : twin, toDouble(given));
			}
		}
	}

	/** @return the copy of the node that an added node says something about */
	private TreeVariable about(Node added) {
		return (TreeVariable) evidence.copyOf((Node) added.getParentNodes().get(0));
	}

	private List<Node> conditions() {
		List<Node> all = new ArrayList<Node>();
		List<INode> parents = withConditions.getParentNodes();
		parents.subList(1, parents.size()).forEach(each -> all.add((Node) each));
		return all;
	}

	private List<INode> conditionsOnCopy() {
		List<INode> all = new ArrayList<INode>();
		conditions().forEach(each -> all.add(evidence.copyOf(each)));
		return all;
	}

	private float[] vectorWithConditions() {
		TreeVariable about = about(withConditions);
		about.addLikeliHood(evidence.tableForCopy(algorithm.getNewProbabilities(withConditions),
				(Node) withConditions.getParentNodes().get(0), conditions()), conditionsOnCopy());
		return JeffreyRuleLikelihoodExtractor.newInstance().extractLikelihoodRatio(evidence.getNetwork(), about).clone();
	}

	private static double[] toDouble(float[] values) {
		double[] all = new double[values.length];
		Arrays.setAll(all, i -> values[i]);
		return all;
	}

	/** Writes the beliefs, and the expected utilities of decisions, into the nodes of the network. */
	void showIn() {
		for (Node node : network.getNodes()) {
			if (node instanceof TreeVariable) {
				double[] beliefs = evidence.beliefs(node);
				for (int i = 0; i < beliefs.length; i++) {
					((TreeVariable) node).setMarginalAt(i, (float) beliefs[i]);
				}
			}
		}
	}

	NumericEvidence getEvidence() {
		return evidence;
	}

	/** @return whether the probability of the evidence is exact */
	boolean isProbabilityExact() {
		return evidence.precisionOfEvidence().isExact();
	}

	/**
	 * @return the probability of the evidence as a natural logarithm; NaN if it has none, because a real number was observed at a value,
	 *         or because of new probabilities
	 */
	double getLogProbability(Map<ProbabilisticNode, NumericFinding> findings) {
		boolean none = !newProbabilities.isEmpty() || withConditions != null || findings.entrySet().stream()
				.anyMatch(each -> each.getValue().isValue() && !each.getKey().getNumericPart().getType().isWhole());
		return none ? Double.NaN : evidence.getNetwork().getJunctionTree().getLogN() + evidence.getLogScale();
	}
}
