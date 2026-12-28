package unbbayes.prs.bn.numeric;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTree;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * Evidence on the values of numbers, for one calculation. It makes a copy of the network, and nothing in the network itself
 * changes: not its bins, its tables or a file saved from it.
 * <ul>
 * <li><b>A value</b> weighs each combination of the node's parents by the density of the value there, and the node's children are
 * calculated at the value itself. In a node with <code>bins { ... }</code> it counts as its bin.</li>
 * <li><b>A range</b> that ends inside a bin splits the bin. The answer adds the parts up again.</li>
 * </ul>
 * To use it: make it, compile {@link #getNetwork()}, call {@link #enter()}, enter other findings on the nodes of
 * {@link #copyOf(Node)}, propagate, call
 * {@link #check(JunctionTreeAlgorithm)}, and read {@link #beliefs(Node)}.
 */
public final class NumericEvidence {

	private final Map<Node, NumericFinding> findings;
	private final Map<Node, Node> copies = new IdentityHashMap<Node, Node>();
	private final ProbabilisticNetwork network;
	private final ProbabilisticNetwork copy;
	private final NumericTables tables;
	/** for {@link #summaryInNetwork}: they stay the same while only findings change */
	private final Map<Node, NumericDistribution[]> rows = new IdentityHashMap<Node, NumericDistribution[]>();
	/** the nodes of the copy with a soft finding that was propagated */
	private final Set<Node> soft = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());

	private NumericEvidence(ProbabilisticNetwork network, Map<ProbabilisticNode, NumericFinding> findings) {
		this.findings = new IdentityHashMap<Node, NumericFinding>(findings);
		for (Map.Entry<ProbabilisticNode, NumericFinding> each : findings.entrySet()) {
			check(network, each.getKey(), each.getValue());
		}
		this.network = network;
		this.copy = copy(network);
		Map<Node, NumericFinding> onCopy = new IdentityHashMap<Node, NumericFinding>();
		findings.forEach((node, finding) -> onCopy.put(copies.get(node), finding));
		this.tables = NumericTables.forEvidence(copy, onCopy);
	}

	/**
	 * @param network its calculated tables must be up to date; it doesn't change
	 * @param findings what was observed of its numbers; other evidence is entered on the copy
	 * @throws NumericModelException if a finding can't be used; the message starts with the node's name
	 * @throws ImpossibleEvidenceException if the distribution of an observed node never gives its value
	 */
	public static NumericEvidence of(ProbabilisticNetwork network, Map<ProbabilisticNode, NumericFinding> findings) {
		return new NumericEvidence(network, findings);
	}

	private static void check(ProbabilisticNetwork network, ProbabilisticNode node, NumericFinding finding) {
		if (network.getNode(node.getName()) != node) {
			throw new NumericModelException(node.getName() + ": it isn't in this network.");
		}
		check(node, finding);
	}

	/**
	 * Checks a finding without calculating anything. {@link #of} can still refuse it: when it ends inside a bin of
	 * <code>bins { ... }</code>, or makes a table too large.
	 * @throws NumericModelException if the node isn't a number, or its type has no such value; the message starts with its name
	 */
	public static void check(ProbabilisticNode node, NumericFinding finding) {
		NumericPart part = node.getNumericPart();
		if (part == null || !part.isNumeric()) {
			throw new NumericModelException(node.getName() + ": it isn't a number, so it can't be " + finding + ".");
		}
		NumericType type = part.getType();
		if (finding.isValue()) {
			if (!type.contains(finding.getLow())) {
				throw new NumericModelException(node.getName() + ": " + finding + " is not a value of type " + type + ".");
			}
			return;
		}
		double[] ends = NumericTables.ends(finding, type);
		double low = Math.max(finding.getLow(), type.getLow());
		double high = Math.min(finding.getHigh(), type.getHigh());
		if (low > high || !type.isWhole() && low == high || !(ends[0] < ends[1])) {
			throw new NumericModelException(node.getName() + ": the range " + finding + (low == high && !type.isWhole()
					? " is a single value: observe the value instead." : " has no value of type " + type + "."));
		}
	}

	private ProbabilisticNetwork copy(ProbabilisticNetwork network) {
		ProbabilisticNetwork result = new ProbabilisticNetwork(network.getName());
		for (Node node : network.getNodes()) {
			Node twin;
			if (node.getClass() == ProbabilisticNode.class) {
				twin = new ProbabilisticNode();
				((ProbabilisticNode) twin).setNumericPart(((ProbabilisticNode) node).getNumericPart());
			} else if (node.getClass() == DecisionNode.class) {
				twin = new DecisionNode();
			} else if (node.getClass() == UtilityNode.class) {
				twin = new UtilityNode();
			} else {
				throw new NumericModelException(node.getName() + ": evidence on the value of a number can't be used in a network with this"
						+ " type of node.");
			}
			twin.setName(node.getName());
			NumericTables.states(node).forEach(twin::appendState);
			if (twin instanceof IRandomVariable) {
				table(twin).addVariable(twin);
			}
			result.addNode(twin);
			copies.put(node, twin);
		}
		for (Node node : network.getNodes()) {
			PotentialTable table = table(node);
			if (table == null) {
				for (INode parent : node.getParentNodes()) {
					arc(result, (Node) parent, node);
				}
				continue;
			}
			// in the order of the table, not of the arcs
			for (int i = 1; i < table.getVariablesSize(); i++) {
				arc(result, (Node) table.getVariableAt(i), node);
			}
			PotentialTable twin = table(copies.get(node));
			for (int i = 0; i < table.tableSize(); i++) {
				twin.setValue(i, table.getValue(i));
			}
		}
		return result;
	}

	private static PotentialTable table(Node node) {
		return node instanceof IRandomVariable ? (PotentialTable) ((IRandomVariable) node).getProbabilityFunction() : null;
	}

	private void arc(ProbabilisticNetwork network, Node parent, Node child) {
		try {
			network.addEdge(new Edge(copies.get(parent), copies.get(child)));
		} catch (InvalidParentException e) {
			throw new IllegalStateException(e); // the network has this arc, so its copy can too
		}
	}

	/** @return the network to calculate with */
	public ProbabilisticNetwork getNetwork() {
		return copy;
	}

	/** @return the node in {@link #getNetwork()} for a node of the network that this was made from */
	public Node copyOf(Node node) {
		return copies.get(node);
	}

	/** @return whether a value of this node of the network was observed, not a range */
	public boolean hasValue(Node node) {
		return findings.containsKey(node) && findings.get(node).isValue();
	}

	/** Enters the values and ranges in {@link #getNetwork()}, which must be compiled and have no findings on these nodes yet. */
	public void enter() {
		if (copy.getJunctionTree() instanceof JunctionTree) {
			((JunctionTree) copy.getJunctionTree()).setLogTables(tables.getLogTables());
		}
		findings.forEach((node, finding) -> {
			TreeVariable variable = (TreeVariable) copies.get(node);
			if (finding.isValue()) {
				variable.addFinding(0);
				return;
			}
			BinEdges edges = tables.edgesOf(variable);
			double[] ends = NumericTables.ends(finding, edges.getType());
			float[] inside = new float[edges.getBinCount()];
			boolean all = true;
			for (int i = 0; i < inside.length; i++) {
				inside[i] = edges.getEdge(i) >= ends[0] && edges.getEdge(i + 1) <= ends[1] ? 1 : 0;
				all &= inside[i] == 1;
			}
			if (!all) { // a range with every value says nothing
				variable.addLikeliHood(inside);
			}
		});
	}

	/**
	 * Call it after the propagation, and before reading an answer.
	 * @throws ImpossibleEvidenceException if there is no answer: the findings can't all be true, or they are too improbable. With an
	 *             open decision, it is enough that they are so under one of its options: its expected utility would read 0
	 */
	public void check(JunctionTreeAlgorithm algorithm) {
		rememberSoftFindings();
		JunctionTreeAlgorithm.checkEvidence(algorithm);
		if (OptionWeights.areLost(copy, tables.getLogTables())) {
			throw new ImpossibleEvidenceException("These findings are too improbable to compute expected utilities with, at least under one"
					+ " option of a decision. Make the decision first, or remove a finding.", true);
		}
	}

	/**
	 * @param node a node of the network that this was made from
	 * @return the belief of each of its states after propagation; a number's present bins, with the parts of a split bin added up
	 */
	public double[] beliefs(Node node) {
		TreeVariable variable = (TreeVariable) copies.get(node);
		double[] beliefs = new double[node.getStatesSize()];
		if (!(node instanceof ProbabilisticNode) || ((ProbabilisticNode) node).getNumericPart() == null
				|| !((ProbabilisticNode) node).getNumericPart().isNumeric()) {
			for (int i = 0; i < beliefs.length; i++) {
				beliefs[i] = variable.getMarginalAt(i);
			}
			return beliefs;
		}
		int[] present = tables.presentBinsOf(variable);
		if (findings.containsKey(node) && findings.get(node).isValue()) {
			beliefs[present[0]] = 1;
			return beliefs;
		}
		for (int i = 0; i < present.length; i++) {
			beliefs[present[i]] += variable.getMarginalAt(i);
		}
		return beliefs;
	}

	/**
	 * Call it after {@link #check}. Not for a node that isn't a number.
	 * @param node a node of the network that this was made from
	 * @return what is believed about the number, also inside its bins
	 * @throws NumericModelException if there is no junction tree, and so no beliefs about a node together with its parents
	 */
	public NumericSummary summary(ProbabilisticNode node) {
		Node twin = copies.get(node);
		if (twin == null || node.getNumericPart() == null || !node.getNumericPart().isNumeric()) {
			throw new NumericModelException(node.getName() + ": it isn't a number of this network.");
		}
		NumericFinding finding = findings.get(node);
		if (finding != null && finding.isValue()) {
			return new NumericSummary(finding.getLow());
		}
		return new NumericSummary(tables.edgesOf(twin), tables.rowsOf(twin), jointBeliefs(copy, twin),
				AnswerPrecision.isValueUsedByEvidence(node, known()), AnswerPrecision.areBinsUsedByEvidence(node, known()), precision(node));
	}

	/**
	 * For {@link CalculatedNumbers}: as {@link #summary(ProbabilisticNode)}, with the beliefs from the junction tree of the network
	 * itself. This was made without findings, so its copy has the same states as the network.
	 */
	NumericSummary summaryInNetwork(ProbabilisticNode node) {
		Node twin = copies.get(node);
		double[] joint = jointBeliefs(network, node);
		double total = Arrays.stream(joint).sum();
		if (!(total > 0) || Double.isInfinite(total)) {
			throw new NumericModelException(node.getName() + ": there is no answer.");
		}
		AnswerPrecision.Known known = new AnswerPrecision.Known(findings, null, Collections.<Node>emptySet());
		return new NumericSummary(tables.edgesOf(twin), rows.computeIfAbsent(twin, tables::rowsOf), joint,
				AnswerPrecision.isValueUsedByEvidence(node, known), AnswerPrecision.areBinsUsedByEvidence(node, known),
				AnswerPrecision.of(network, node, known));
	}

	/**
	 * Call it when all findings are entered; it says the same before and after the propagation.
	 * @param query a node of the network that this was made from
	 * @return whether its probabilities, and what {@link #summary} says, are exact
	 */
	public AnswerPrecision precision(Node query) {
		return AnswerPrecision.of(network, query, known());
	}

	/**
	 * As {@link #precision(Node)}, for the probabilities of several nodes together, and so for what follows from them, such as how
	 * often some of the nodes tell the state of another.
	 */
	public AnswerPrecision precision(Collection<? extends Node> queries) {
		return AnswerPrecision.of(network, queries, known());
	}

	/** As {@link #precision(Node)}, for the expected utilities and the best choices of a network with decisions. */
	public AnswerPrecision precisionOfUtilities() {
		return AnswerPrecision.ofUtilities(network, known());
	}

	/** As {@link #precision(Node)}, for the probability of the evidence. */
	public AnswerPrecision precisionOfEvidence() {
		return AnswerPrecision.ofEvidence(network, known());
	}

	/**
	 * @param node a node of the network that this was made from
	 * @return for each state of its copy, which of its own states that is part of. A bin that a range splits has two or three
	 *         parts, and the copy of a node with an observed value has only that value and the rest: of those, only the first counts
	 */
	public int[] presentStatesOf(Node node) {
		Node twin = copies.get(node);
		boolean isNumber = node instanceof ProbabilisticNode && ((ProbabilisticNode) node).getNumericPart() != null
				&& ((ProbabilisticNode) node).getNumericPart().isNumeric();
		return isNumber ? tables.presentBinsOf(twin).clone() : IntStream.range(0, twin.getStatesSize()).toArray();
	}

	/**
	 * For evidence that depends on other nodes. A part of a bin that a range splits has the weights of its bin, and so has a value.
	 * <b>Not yet public API.</b>
	 * @param table for each state of the node, fastest, and of each given node; the node itself isn't split
	 * @param given nodes of the network that this was made from
	 * @return the same for the states of the copies
	 */
	public float[] tableForCopy(float[] table, Node node, List<? extends Node> given) {
		int states = node.getStatesSize();
		int[] columns = { 0 }; // for each combination of the copies' states, the column of the table
		int stride = 1;
		for (Node each : given) {
			int[] present = presentStatesOf(each);
			int[] more = new int[columns.length * present.length];
			for (int i = 0; i < more.length; i++) {
				more[i] = columns[i % columns.length] + stride * present[i / columns.length];
			}
			columns = more;
			stride *= each.getStatesSize();
		}
		float[] result = new float[columns.length * states];
		for (int i = 0; i < columns.length; i++) {
			System.arraycopy(table, columns[i] * states, result, i * states, states);
		}
		return result;
	}

	private AnswerPrecision.Known known() {
		rememberSoftFindings();
		return new AnswerPrecision.Known(findings, copies, soft);
	}

	/**
	 * The propagation takes a soft finding out of its node, and gives the node an observed child instead, which isn't in the network
	 * that this was made from. The child can be removed again, but this is for one calculation, so the finding still counts.
	 */
	private void rememberSoftFindings() {
		Set<Node> own = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
		own.addAll(copies.values());
		for (Node node : copy.getNodes()) {
			if (!own.contains(node)) {
				for (INode parent : node.getParentNodes()) {
					soft.add((Node) parent);
				}
			}
		}
	}

	/** @return the belief in each cell of the node's table: the state of the node and of all its parents together */
	private static double[] jointBeliefs(ProbabilisticNetwork copy, Node twin) {
		PotentialTable family = table(twin);
		List<INode> variables = new ArrayList<INode>();
		int[] familyStrides = new int[family.getVariablesSize()];
		int size = 1;
		for (int i = 0; i < familyStrides.length; i++) {
			variables.add(family.getVariableAt(i));
			familyStrides[i] = size;
			size *= family.getVariableAt(i).getStatesSize();
		}
		Clique smallest = null;
		if (copy.getJunctionTree() != null) {
			for (Clique clique : copy.getJunctionTree().getCliques()) {
				if (clique.getNodes().containsAll(variables) && (smallest == null
						|| clique.getProbabilityFunction().tableSize() < smallest.getProbabilityFunction().tableSize())) {
					smallest = clique;
				}
			}
		}
		if (smallest == null) {
			throw new NumericModelException(twin.getName() + ": this way to calculate gives only the probability of each bin.");
		}
		PotentialTable cells = smallest.getProbabilityFunction();
		int[] sizes = new int[cells.getVariablesSize()];
		int[] strides = new int[sizes.length];
		for (int i = 0; i < sizes.length; i++) {
			sizes[i] = cells.getVariableAt(i).getStatesSize();
			int at = variables.indexOf(cells.getVariableAt(i));
			strides[i] = at < 0 ? 0 : familyStrides[at];
		}
		double[] result = new double[size];
		int[] state = new int[sizes.length];
		int to = 0;
		for (int from = 0; from < cells.tableSize(); from++) {
			result[to] += cells.getValue(from);
			for (int i = 0; i < sizes.length; i++) {
				to += strides[i];
				if (++state[i] < sizes[i]) {
					break;
				}
				to -= strides[i] * sizes[i];
				state[i] = 0;
			}
		}
		return result;
	}

	/**
	 * The density of an observed value is divided by the largest one under any combination of the node's parents. So the
	 * probability that the engine reports is too large by this factor.
	 * @return its natural logarithm; 0 if no value was observed
	 */
	public double getLogScale() {
		return tables.getLogScale();
	}
}
