package unbbayes.controller;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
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
 * <p>
 * {@link SENController#getEvidence()} gives it, and {@link SENController#showOnly(EnteredEvidence)} shows a changed one. So
 * whoever changes one finding keeps all others (#4361).
 * <p>
 * Not part of the plug-in API: it is a public class only so that other packages of the core can use it, and it can change in any
 * version.
 */
public final class EnteredEvidence {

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
	private final boolean newProbabilities;

	private EnteredEvidence(Map<ProbabilisticNode, NumericFinding> numbers, ILikelihoodExtractor extractor, boolean newProbabilities) {
		this.newProbabilities = newProbabilities;
		this.numbers = Collections.unmodifiableMap(new LinkedHashMap<ProbabilisticNode, NumericFinding>(numbers));
		this.extractor = extractor;
	}

	/**
	 * @param numbers what was observed of numbers, which isn't in their nodes
	 * @return the evidence that was propagated in the network; call it before anything new is entered
	 */
	static EnteredEvidence of(SingleEntityNetwork network, IInferenceAlgorithm algorithm, Map<ProbabilisticNode, NumericFinding> numbers) {
		EnteredEvidence all = new EnteredEvidence(numbers,
				algorithm instanceof JunctionTreeAlgorithm ? ((JunctionTreeAlgorithm) algorithm).getLikelihoodExtractor() : null,
				algorithm.takesNewProbabilities());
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

	/**
	 * @return the uncertain evidence in the nodes that a junction tree added, as weights: new probabilities too, because the added node
	 *         has the weights that lead to them. It leaves out what isn't propagated, and the numbers, on no other node, of a node on which a state was entered later
	 */
	static EnteredEvidence inAddedNodes(SingleEntityNetwork network) {
		EnteredEvidence all = new EnteredEvidence(Collections.<ProbabilisticNode, NumericFinding>emptyMap(), null, false); // weights
		for (INode added : addedNodes(network)) {
			List<INode> about = added.getParentNodes();
			if (!((TreeVariable) added).hasEvidence() || about.isEmpty()) {
				continue;
			}
			TreeVariable node = (TreeVariable) about.get(0);
			boolean excluded = node.isNegativeFinding(); // "not this state" entered later: both count, as in the compiled view
			// a state takes the place of numbers alone; numbers that depend on other nodes still say something about those nodes
			if (node.hasEvidence() && !excluded && about.size() == 1) {
				continue;
			}
			float[] numbers = weights((ProbabilisticNode) added);
			for (int i = node.getEvidence(); excluded && i < numbers.length; i += node.getStatesSize()) {
				numbers[i] = 0; // in each combination of the conditions, in which the node's states change fastest
			}
			all.uncertain.put(node, new Uncertain(numbers, about.subList(1, about.size())));
		}
		return all;
	}

	/** @return the nodes that a junction tree added for likelihoods. The network knows them, whichever algorithm is chosen now */
	static Collection<INode> addedNodes(SingleEntityNetwork network) {
		return network instanceof ProbabilisticNetwork
				? new JunctionTreeAlgorithm((ProbabilisticNetwork) network).getVirtualNodesToCliquesAndSeparatorsMap().keySet()
				: Collections.<INode>emptySet();
	}

	/** @return the numbers of the evidence that this added node stands for, as they were given */
	static float[] numbersOf(INode added, IInferenceAlgorithm algorithm) {
		float[] given = algorithm.getNewProbabilities(added);
		return given != null ? given : weights((ProbabilisticNode) added);
	}

	/** @return this evidence for the nodes of a copy of its network, by name (#2991). The copy has the same states in the same order */
	EnteredEvidence forCopy(SingleEntityNetwork copy) {
		Map<ProbabilisticNode, NumericFinding> numbersThere = new LinkedHashMap<ProbabilisticNode, NumericFinding>();
		numbers.forEach((node, finding) -> numbersThere.put((ProbabilisticNode) copy.getNode(node.getName()), finding));
		EnteredEvidence there = new EnteredEvidence(numbersThere, extractor, newProbabilities); // the numbers mean the same there
		states.forEach((node, each) -> there.states.put((TreeVariable) copy.getNode(node.getName()), each));
		uncertain.forEach((node, each) -> there.uncertain.put((TreeVariable) copy.getNode(node.getName()), new Uncertain(each.numbers,
				each.conditions.stream().map(condition -> copy.getNode(condition.getName())).collect(Collectors.toList()))));
		return there;
	}

	/** @return the nodes with uncertain evidence */
	List<Node> getUncertain() {
		return new ArrayList<Node>(uncertain.keySet());
	}

	/** @return the nodes that something was entered about, none twice */
	public Set<Node> getNodes() {
		Set<Node> nodes = new LinkedHashSet<Node>(states.keySet());
		nodes.addAll(uncertain.keySet());
		nodes.addAll(numbers.keySet());
		return nodes;
	}

	/** @return the state that the node is in or not in; null if no state was entered */
	public Observation getState(Node node) {
		return states.get(node);
	}

	/**
	 * @return the numbers of uncertain evidence on the node as they were given, one for each state; with {@link #getConditions}, as
	 *         many for each combination of their states, in which those of the first node change fastest. Null if there is none
	 */
	public float[] getUncertain(Node node) {
		return uncertain.containsKey(node) ? uncertain.get(node).numbers.clone() : null;
	}

	/** @return the nodes that the numbers of {@link #getUncertain(Node)} depend on; empty if on none */
	public List<INode> getConditions(Node node) {
		return uncertain.containsKey(node) ? Collections.unmodifiableList(uncertain.get(node).conditions) : Collections.<INode>emptyList();
	}

	/** @return whether the numbers of uncertain evidence are new probabilities (soft evidence), and not weights */
	public boolean isNewProbabilities() {
		return newProbabilities;
	}

	/** @return a copy that can be changed, until it is given to somebody */
	private EnteredEvidence copy(Map<ProbabilisticNode, NumericFinding> newNumbers) {
		EnteredEvidence copy = new EnteredEvidence(newNumbers, extractor, newProbabilities);
		copy.states.putAll(states);
		copy.uncertain.putAll(uncertain);
		return copy;
	}

	/** @return this evidence without anything about the node; what depends on its states stays */
	public EnteredEvidence without(Node node) {
		Map<ProbabilisticNode, NumericFinding> others = new LinkedHashMap<ProbabilisticNode, NumericFinding>(numbers);
		others.remove(node);
		EnteredEvidence rest = copy(others);
		rest.states.remove(node);
		rest.uncertain.remove(node);
		return rest;
	}

	/** @return this evidence with a state in the place of all that was entered about the node */
	public EnteredEvidence with(TreeVariable node, Observation observation) {
		EnteredEvidence all = without(node);
		all.states.put(node, observation);
		return all;
	}

	/** @return this evidence with observations that aren't propagated yet, each in the place of all that was entered about its node */
	EnteredEvidence withWaiting(Map<TreeVariable, Observation> observations) {
		EnteredEvidence all = this;
		for (Map.Entry<TreeVariable, Observation> each : observations.entrySet()) {
			TreeVariable node = each.getKey();
			if (each.getValue().getNumber() != null) {
				all = all.with((ProbabilisticNode) node, each.getValue().getNumber());
			} else if (each.getValue().isFinding()) {
				all = all.with(node, each.getValue());
			} else {
				all = all.without(node);
				all.uncertain.put(node, new Uncertain(each.getValue().getWeights(node.getStatesSize()), Collections.<INode>emptyList()));
			}
		}
		return all;
	}

	/** @return this evidence with what the other says about the node, in the place of all that was entered about it here */
	public EnteredEvidence with(Node node, EnteredEvidence other) {
		EnteredEvidence all = without(node);
		if (other.numbers.containsKey(node)) {
			return all.with((ProbabilisticNode) node, other.numbers.get(node));
		}
		if (other.states.containsKey(node)) {
			all.states.put((TreeVariable) node, other.states.get(node));
		}
		if (other.uncertain.containsKey(node)) {
			all.uncertain.put((TreeVariable) node, other.uncertain.get(node));
		}
		return all;
	}

	/** @return this evidence with a value or range in the place of all that was entered about the number */
	public EnteredEvidence with(ProbabilisticNode number, NumericFinding finding) {
		EnteredEvidence rest = without(number);
		Map<ProbabilisticNode, NumericFinding> all = new LinkedHashMap<ProbabilisticNode, NumericFinding>(rest.numbers);
		all.put(number, finding);
		return rest.copy(all);
	}

	/** @return the rest of this evidence */
	EnteredEvidence withoutUncertain() {
		EnteredEvidence rest = new EnteredEvidence(numbers, extractor, newProbabilities);
		rest.states.putAll(states);
		return rest;
	}

	/** @return the nodes with uncertain evidence and a state too. Both can't wait in one node: {@link #enterIntoNodes} propagates in between */
	List<Node> getUncertainBesideStates() {
		return uncertain.keySet().stream().filter(states::containsKey).collect(Collectors.toList());
	}

	/** @return this evidence with only the state in the nodes that have both */
	EnteredEvidence withoutUncertainBesideStates() {
		EnteredEvidence rest = new EnteredEvidence(numbers, extractor, newProbabilities);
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

	/** @return what was observed of numbers */
	public Map<ProbabilisticNode, NumericFinding> getNumbers() {
		return numbers;
	}

	public boolean isEmpty() {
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
	void enter(IInferenceAlgorithm algorithm) {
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
		return new EnteredEvidence(Collections.<ProbabilisticNode, NumericFinding>emptyMap(), null, false);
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
