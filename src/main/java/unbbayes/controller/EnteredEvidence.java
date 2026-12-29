package unbbayes.controller;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import unbbayes.actions.NumericNodes;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ILikelihoodExtractor;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * All evidence of a compiled window at one moment, so that <i>Undo</i> can bring it back (#4031): states, likelihoods, new
 * probabilities, and what was observed of numbers. It doesn't change. A propagated likelihood is no longer in its node, but in a
 * node that the algorithm added, so it is read from there.
 */
final class EnteredEvidence {

	/** Weights or new probabilities, as they were given. */
	private static final class Uncertain {
		private final float[] numbers;
		private final List<INode> conditions;

		private Uncertain(float[] numbers, List<INode> conditions) {
			this.numbers = numbers.clone();
			this.conditions = new ArrayList<INode>(conditions);
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Uncertain && Arrays.equals(numbers, ((Uncertain) other).numbers)
					&& conditions.equals(((Uncertain) other).conditions);
		}

		@Override
		public int hashCode() {
			return Arrays.hashCode(numbers);
		}
	}

	private final Map<TreeVariable, Observation> states = new LinkedHashMap<TreeVariable, Observation>();
	private final Map<TreeVariable, Uncertain> uncertain = new LinkedHashMap<TreeVariable, Uncertain>();
	private final Map<ProbabilisticNode, NumericFinding> numbers;
	/** Says what the numbers in {@link #uncertain} mean: weights or new probabilities. Null if no junction tree has them. */
	private final ILikelihoodExtractor extractor;

	private EnteredEvidence(Map<ProbabilisticNode, NumericFinding> numbers, ILikelihoodExtractor extractor) {
		this.numbers = Collections.unmodifiableMap(new LinkedHashMap<ProbabilisticNode, NumericFinding>(numbers));
		this.extractor = extractor;
	}

	/**
	 * @param numbers what was observed of numbers, which isn't in their nodes
	 * @return the evidence that was propagated in the network; call it before anything new is entered
	 */
	static EnteredEvidence of(SingleEntityNetwork network, IInferenceAlgorithm algorithm, Map<ProbabilisticNode, NumericFinding> numbers) {
		EnteredEvidence all = new EnteredEvidence(numbers,
				algorithm instanceof JunctionTreeAlgorithm ? ((JunctionTreeAlgorithm) algorithm).getLikelihoodExtractor() : null);
		Collection<INode> added = addedNodes(network);
		for (Node node : network.getNodes()) {
			if (!(node instanceof TreeVariable) || !((TreeVariable) node).hasEvidence()) {
				continue;
			}
			TreeVariable variable = (TreeVariable) node;
			float[] given = algorithm.getNewProbabilities(node);
			if (added.contains(node)) {
				List<INode> about = node.getParentNodes();
				all.uncertain.put((TreeVariable) about.get(0), new Uncertain(given != null ? given : weights((ProbabilisticNode) node),
						about.subList(1, about.size())));
			} else if (variable.getVectorFinding() != null) {
				all.uncertain.put(variable, new Uncertain(given != null ? given : variable.getVectorFinding(), Collections.<INode>emptyList()));
			} else if (!variable.hasLikelihood()) {
				all.states.put(variable, variable.isNegativeFinding() ? Observation.isNot(variable.getEvidence())
						: Observation.is(variable.getEvidence()));
			}
		}
		return all;
	}

	/**
	 * @param algorithm the one that calculated the network
	 * @return like {@link #of}, and also the uncertain evidence that is still in its nodes: it waits there to be propagated, and
	 *         samplers leave it there
	 */
	static EnteredEvidence ofAll(SingleEntityNetwork network, IInferenceAlgorithm algorithm, Map<ProbabilisticNode, NumericFinding> numbers) {
		EnteredEvidence all = of(network, algorithm, numbers);
		for (Node node : network.getNodes()) {
			if (node instanceof TreeVariable && ((TreeVariable) node).hasLikelihood()) {
				TreeVariable variable = (TreeVariable) node;
				all.uncertain.put(variable, new Uncertain(variable.getLikelihood(),
						variable.getLikelihoodParents() == null ? Collections.<INode>emptyList() : variable.getLikelihoodParents()));
			}
		}
		return all;
	}

	/** @return the nodes that a junction tree added for likelihoods. The network knows them, whichever algorithm is chosen now */
	private static Collection<INode> addedNodes(SingleEntityNetwork network) {
		return network instanceof ProbabilisticNetwork
				? new JunctionTreeAlgorithm((ProbabilisticNetwork) network).getVirtualNodesToCliquesAndSeparatorsMap().keySet()
				: Collections.<INode>emptySet();
	}

	/** @return this evidence for the nodes of a copy of its network, by name (#2991). The copy has the same states in the same order */
	EnteredEvidence forCopy(SingleEntityNetwork copy) {
		Map<ProbabilisticNode, NumericFinding> numbersThere = new LinkedHashMap<ProbabilisticNode, NumericFinding>();
		numbers.forEach((node, finding) -> numbersThere.put((ProbabilisticNode) copy.getNode(node.getName()), finding));
		EnteredEvidence there = new EnteredEvidence(numbersThere, extractor);
		states.forEach((node, each) -> there.states.put((TreeVariable) copy.getNode(node.getName()), each));
		uncertain.forEach((node, each) -> there.uncertain.put((TreeVariable) copy.getNode(node.getName()), new Uncertain(each.numbers,
				each.conditions.stream().map(condition -> copy.getNode(condition.getName())).collect(Collectors.toList()))));
		return there;
	}

	/** @return the nodes with uncertain evidence */
	List<Node> getUncertain() {
		return new ArrayList<Node>(uncertain.keySet());
	}

	/** @return the rest of this evidence */
	EnteredEvidence withoutUncertain() {
		EnteredEvidence rest = new EnteredEvidence(numbers, extractor);
		rest.states.putAll(states);
		return rest;
	}

	/** @return the nodes with uncertain evidence and a state too. Both can't wait in one node: {@link #enterIntoNodes} propagates in between */
	List<Node> getUncertainBesideStates() {
		return uncertain.keySet().stream().filter(states::containsKey).collect(Collectors.toList());
	}

	/** @return this evidence with only the state in the nodes that have both */
	EnteredEvidence withoutUncertainBesideStates() {
		EnteredEvidence rest = new EnteredEvidence(numbers, extractor);
		rest.states.putAll(states);
		rest.uncertain.putAll(uncertain);
		rest.uncertain.keySet().removeAll(states.keySet());
		return rest;
	}

	/** @return the first row of an added node's table: how likely its finding is in each case */
	private static float[] weights(ProbabilisticNode added) {
		PotentialTable table = added.getProbabilityFunction();
		float[] weights = new float[table.tableSize() / 2];
		for (int i = 0; i < weights.length; i++) {
			weights[i] = table.getValue(2 * i);
		}
		return weights;
	}

	Map<ProbabilisticNode, NumericFinding> getNumbers() {
		return numbers;
	}

	boolean isEmpty() {
		return states.isEmpty() && uncertain.isEmpty() && numbers.isEmpty();
	}

	/** @return whether something is about the steps of a number, which means nothing for other steps */
	boolean isAboutSteps() {
		return states.keySet().stream().anyMatch(each -> NumericNodes.isNumber(each))
				|| uncertain.entrySet().stream().anyMatch(each -> NumericNodes.isNumber(each.getKey())
						|| each.getValue().conditions.stream().anyMatch(node -> NumericNodes.isNumber((Node) node)));
	}

	/** @return false if the meaning of likelihoods was changed since, in the options: then this can't be entered again */
	boolean fits(JunctionTreeAlgorithm algorithm) {
		return uncertain.isEmpty() || algorithm.getLikelihoodExtractor() == extractor;
	}

	/** Puts it in the nodes, in the place of all other evidence there. What was observed of numbers isn't entered; propagate after it. */
	void enter(JunctionTreeAlgorithm algorithm) {
		algorithm.reset();
		enterIntoNodes(algorithm);
	}

	/** Like {@link #enter}, in a network that has no evidence, as after it was compiled. */
	void enterIntoNodes(IInferenceAlgorithm algorithm) {
		uncertain.forEach((node, each) -> node.addLikeliHood(each.numbers.clone(), new ArrayList<INode>(each.conditions)));
		if (uncertain.keySet().stream().anyMatch(states::containsKey)) {
			algorithm.propagate(); // a state would take the place of a likelihood that waits in the same node
		}
		states.forEach((node, each) -> each.enterInto(node));
	}

	/** @return no evidence at all */
	static EnteredEvidence none() {
		return new EnteredEvidence(Collections.<ProbabilisticNode, NumericFinding>emptyMap(), null);
	}

	/**
	 * Puts what is new since then into the nodes, where it waits to be propagated.
	 * @param before the evidence that the nodes have, and that was propagated
	 */
	void enterChangesIntoNodes(EnteredEvidence before) {
		before.states.keySet().stream().filter(node -> !states.containsKey(node) && !uncertain.containsKey(node))
				.forEach(TreeVariable::resetEvidence);
		uncertain.forEach((node, each) -> {
			if (!each.equals(before.uncertain.get(node))) {
				node.addLikeliHood(each.numbers.clone(), new ArrayList<INode>(each.conditions));
			}
		});
		states.forEach((node, each) -> {
			if (!each.equals(before.states.get(node))) {
				each.enterInto(node);
			}
		});
	}

	@Override
	public boolean equals(Object other) {
		if (!(other instanceof EnteredEvidence)) {
			return false;
		}
		EnteredEvidence that = (EnteredEvidence) other;
		return states.equals(that.states) && uncertain.equals(that.uncertain) && written(numbers).equals(written(that.numbers));
	}

	@Override
	public int hashCode() {
		return Objects.hash(states.size(), uncertain.size(), numbers.size());
	}

	/** A finding has no equality of its own, and its text says all of it. */
	private static Map<Node, String> written(Map<ProbabilisticNode, NumericFinding> numbers) {
		Map<Node, String> all = new LinkedHashMap<Node, String>();
		numbers.forEach((node, finding) -> all.put(node, finding.isValue() + " " + finding.getLow() + " " + finding.getHigh()));
		return all;
	}
}
