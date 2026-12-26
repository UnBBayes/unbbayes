package unbbayes.prs.bn.numeric;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.function.Consumer;

import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.numeric.BinEdges.Origin;
import unbbayes.prs.bn.numeric.NumericModelException.Reason;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * Chooses the bins of a network's numeric nodes and computes the tables of all nodes with a {@link NumericPart}. Only a call of
 * {@link #compute(Network)} does this: no table is computed again by itself when an arc, a state or a distribution changes.
 * <p>
 * A child that only compares a numeric parent with constants gets those constants as edges, and its table is exact. Any other use
 * of the parent's value, in a formula, a link or a comparison of two parents, takes the parent's mean in each bin, which is an
 * approximation. That mean and the automatic edges come from the node's distribution before evidence, with its parents taken as
 * independent. If they aren't, the bins are less even and the means are off a little.
 * <p>
 * The edges don't depend on the order in which nodes and arcs were added.
 */
public final class NumericTables {

	/** The system property for {@link #getMaxCells()}. */
	public static final String MAX_CELLS_PROPERTY = "unbbayes.numeric.maxTableCells";

	/** 2^22 cells: 16 MB for one table, and three numeric parents of a numeric node at 32 bins each. */
	public static final int DEFAULT_MAX_CELLS = 1 << 22;

	/** what is known of a node during one calculation */
	private static final class Plan {
		final ProbabilisticNode node;
		final NumericPart part;
		/** by the name in the text; a discrete parent has no plan of its own */
		final Map<String, Node> parents = new HashMap<String, Node>();
		/** each number that a child compares this node with that must be an edge, and the first child that does */
		final Map<Double, String> thresholds = new HashMap<Double, String>();
		BinEdges edges;
		NumericPart withEdges;
		/** whether the distribution has <code>bins { ... }</code>, which says nothing about the inside of a bin */
		boolean written;
		/** the first child that uses the value and not only a comparison with a constant, or null */
		String valueUser;
		/** the value that stands for each bin */
		double[] numbers;
		float[] cells;
		/** what was observed, in a calculation with evidence; null if nothing was, or for a stored network */
		NumericFinding finding;
		/** only with evidence: the node's present bin that each state of the calculation belongs to */
		int[] presentBin;
		/** only for an observed value: the logarithm of its density in each row, in the order of {@link Row} */
		double[] logDensities;
		/** the logarithm of each cell, only on a copy for evidence and if a float can't hold all cells; see {@link #getLogTables()} */
		double[] logCells;

		boolean hasValue() {
			return finding != null && finding.isValue();
		}

		Plan(ProbabilisticNode node) {
			this.node = node;
			this.part = node.getNumericPart();
		}

		Refusal refuse(String why) {
			return new Refusal(node.getName() + ": " + why, null);
		}

		/** @param where what comes after the message, such as the row */
		Refusal refuse(NumericModelException e, String where) {
			return new Refusal(node.getName() + ": " + e.getMessage() + where, e.getReason(), e.getAbout().toArray());
		}

		/** Does something for this node, and puts its name in front of every message. */
		void run(Consumer<Plan> step) {
			try {
				step.accept(this);
			} catch (Refusal | TableTooLargeException e) {
				throw e; // it names a node already
			} catch (NumericModelException e) {
				throw refuse(e, "");
			}
		}
	}

	/** A refusal that names its node already. */
	private static final class Refusal extends NumericModelException {
		private static final long serialVersionUID = 1L;

		Refusal(String message, Reason reason, Object... about) {
			super(message, -1, reason, about);
		}
	}

	private final Map<Node, Plan> plans = new IdentityHashMap<Node, Plan>();
	/** the same plans, in the order of the network */
	private final List<Plan> order = new ArrayList<Plan>();
	/** the probability of each state, with the parents of every node taken as independent */
	private final Map<Node, double[]> weights = new IdentityHashMap<Node, double[]>();

	/** what was observed, for a calculation on a copy that keeps the present edges; null for a stored network */
	private final Map<Node, NumericFinding> findings;
	/** the tables, for the new states, of nodes that were written by hand and have a parent with other states in the calculation */
	private final Map<Node, float[]> widened = new IdentityHashMap<Node, float[]>();
	private double logScale;

	/** numbers whose present edges have to stay, as under a hand-written table */
	private final Collection<? extends Node> held;

	private NumericTables(Map<Node, NumericFinding> findings, Collection<? extends Node> held) {
		this.findings = findings;
		this.held = held;
	}

	/** @return the largest number of cells that one table may have, from {@link #MAX_CELLS_PROPERTY} if that is above 0 */
	public static int getMaxCells() {
		long cells = Long.getLong(MAX_CELLS_PROPERTY, DEFAULT_MAX_CELLS);
		return cells <= 0 ? DEFAULT_MAX_CELLS : (int) Math.min(cells, Integer.MAX_VALUE - 8); // the longest array
	}

	/**
	 * Chooses the bins and computes the tables. A numeric node's states become its bins. Findings of a node whose bins change
	 * are removed. Compile the network afterwards. {@link NumericEdit} does the same and can be undone. A network without a {@link NumericPart} isn't touched.
	 * <p>
	 * A table that fits {@link #getMaxCells()} can still belong to a network that is too large to compile.
	 * @throws NumericModelException if something can't be computed; the message starts with the node's name, and the network is
	 *             as it was
	 */
	public static void compute(Network network) {
		compute(network, Collections.<Node>emptyList());
	}

	/**
	 * As {@link #compute(Network)}, but the present bins of some numbers have to stay, as if a hand-written table hung on them.
	 * @throws NumericModelException also if one of them needs other edges
	 */
	static void compute(Network network, Collection<? extends Node> held) {
		new NumericTables(null, held).computeAll(network);
	}

	private boolean isHeld(Plan plan) {
		return held.stream().anyMatch(node -> node == plan.node); // equals compares names
	}

	/**
	 * Computes the tables of a network that is used for one calculation only. The bins stay as they are, but a range that ends
	 * inside a bin splits it. A node whose value was observed gets two states: that value, and all others. The first one has
	 * the density of the value under the node's parents, divided by the largest one.
	 * @param copy a network of its own; its nodes have the parts and tables of the stored one
	 * @param findings by the nodes of the copy
	 * @return what is needed to read the answer
	 */
	static NumericTables forEvidence(Network copy, Map<Node, NumericFinding> findings) {
		NumericTables tables = new NumericTables(findings, Collections.<Node>emptyList());
		tables.computeAll(copy);
		return tables;
	}

	/** @return the logarithm of all that the densities were divided by */
	double getLogScale() {
		return logScale;
	}

	/** @return the logarithm of each cell, for the nodes whose tables have numbers that a float can't hold */
	Map<Node, double[]> getLogTables() {
		Map<Node, double[]> result = new IdentityHashMap<Node, double[]>();
		for (Plan plan : order) {
			if (plan.logCells != null) {
				result.put(plan.node, plan.logCells);
			}
		}
		return result;
	}

	/** @return the distribution of each row of a number's table, in the order of the table: the ones that filled it */
	NumericDistribution[] rowsOf(Node node) {
		Plan plan = plans.get(node);
		int states = size(node);
		Row row = new Row(node);
		NumericDistribution[] result = new NumericDistribution[row.cellCount() / states];
		do {
			result[row.start() / states] = distribution(plan, row);
		} while (row.next());
		return result;
	}

	/** @return the edges of a number in the calculation; for an observed value, the present ones */
	BinEdges edgesOf(Node node) {
		return plans.get(node).edges;
	}

	/** @return for each state of a number in the calculation, its present bin. For an observed value, only the first one counts */
	int[] presentBinsOf(Node node) {
		return plans.get(node).presentBin;
	}

	private void computeAll(Network network) {
		NumericTables tables = this;
		for (Node node : network.getNodes()) {
			if (node instanceof ProbabilisticNode && ((ProbabilisticNode) node).getNumericPart() != null) {
				Plan plan = new Plan((ProbabilisticNode) node);
				tables.plans.put(node, plan);
				tables.order.add(plan);
			}
		}
		tables.order.forEach(NumericTables::checkChildren);
		tables.order.forEach(plan -> plan.run(tables::readParents));
		tables.order.forEach(NumericTables::checkValueIsKnown);
		for (Node node : tables.parentsFirst()) {
			Plan plan = tables.plans.get(node);
			if (plan == null) {
				widen(node);
			}
			if (plan != null) {
				plan.run(tables::chooseEdges);
				plan.run(tables::checkSize);
				plan.run(tables::computeCells);
			}
			tables.weights.put(node, tables.weigh(node, plan));
		}
		network.getNodes().forEach(this::widen);
		if (findings != null) {
			weighValues();
		}
		// nothing is refused from here on
		tables.order.forEach(NumericTables::apply);
		widened.forEach((node, cells) -> write((ProbabilisticNode) node, null, cells));
		if (!tables.order.isEmpty()) {
			forgetLastCompilation(network);
		}
	}

	/** A decision would get one best choice for each bin, and a utility node one number: both would hang on where the edges are. */
	private static void checkChildren(Plan plan) {
		if (!plan.part.isNumeric()) {
			return;
		}
		for (INode child : plan.node.getChildNodes()) {
			if (child instanceof DecisionNode || child instanceof UtilityNode) {
				throw new Refusal(child.getName() + ": a " + (child instanceof DecisionNode ? "decision" : "utility node")
						+ " can't use the number " + plan.node.getName() + " yet. Put a node with states between them.", null);
			}
		}
	}

	/** Checks what the distribution says about each parent, and tells the numeric ones which edges it needs. */
	private void readParents(Plan plan) {
		if (!hasUsualTable(plan.node)) {
			throw plan.refuse("it needs a table with the node and its parents as variables.");
		}
		for (Node parent : plan.node.getParents()) {
			plan.parents.put(parent.getName(), parent);
		}
		if (plan.part.isNumeric() && plan.part.getEdges() != null && !isHeld(plan) // held bins may be new to the node
				&& plan.part.getEdges().getBinCount() != plan.node.getStatesSize()) {
			throw plan.refuse("it has " + plan.node.getStatesSize() + " states, but " + plan.part.getEdges().getBinCount()
					+ " bins. A numeric node's states can't be edited.");
		}
		plan.part.getDistribution().eachBody(body -> {
			plan.written |= body instanceof NodeDistribution.Bins;
			if (body instanceof NodeDistribution.Formula) {
				throw plan.refuse(((NodeDistribution.Formula) body).refusal(plan.part.getType()), "");
			}
		});
		plan.part.getDistribution().eachUse(new ParentUses() {
			@Override
			public void threshold(ParentReference parent, Comparison comparison, double constant) {
				Plan numeric = numericParent(plan, parent);
				for (double edge : BinEdges.thresholds(numeric.part.getType(), comparison, constant)) {
					numeric.thresholds.putIfAbsent(edge + 0.0, plan.node.getName()); // + 0.0: -0.0 is the same edge
				}
			}

			@Override
			public void value(ParentReference parent) {
				Plan numeric = numericParent(plan, parent);
				if (numeric.valueUser == null) {
					numeric.valueUser = plan.node.getName();
				}
			}

			@Override
			public void state(ParentReference parent, String state) {
				Node node = parent(plan, parent);
				if (isNumeric(node)) {
					throw plan.refuse(parent + " is a number, so it has no state " + state + ".");
				}
				if (!hasState(node, state)) {
					throw plan.refuse(parent + " has no state " + state + ".");
				}
			}
		});
	}

	private static void checkValueIsKnown(Plan plan) {
		if (plan.written && plan.valueUser != null) {
			throw plan.refuse(new NumericModelException(plan.valueUser + " uses its value, but nothing is known inside a bin of"
					+ " bins { ... }. Compare it with one of its edges instead.", -1, Reason.VALUE_IN_BINS, plan.valueUser), "");
		}
	}

	/**
	 * @return the nodes with a distribution and all nodes above them, each one after its parents
	 */
	private List<Node> parentsFirst() {
		List<Node> sorted = new ArrayList<Node>();
		Map<Node, Boolean> done = new IdentityHashMap<Node, Boolean>(); // false while the parents are being visited
		Deque<Node> stack = new ArrayDeque<Node>();
		for (Plan plan : order) {
			stack.push(plan.node);
			while (!stack.isEmpty()) {
				Node node = stack.peek();
				if (done.containsKey(node)) {
					stack.pop();
					if (!done.put(node, true)) {
						sorted.add(node);
					}
					continue;
				}
				done.put(node, false);
				for (INode parent : node.getParentNodes()) {
					Boolean visited = done.get(parent);
					if (visited == null) {
						stack.push((Node) parent);
					} else if (!visited) {
						throw new NumericModelException(node.getName() + ": it is in a cycle with " + parent.getName() + ".");
					}
				}
			}
		}
		return sorted;
	}

	private static boolean hasState(Node node, String state) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals(state)) {
				return true;
			}
		}
		return false;
	}

	private static Node parent(Plan plan, ParentReference reference) {
		Node parent = reference.getArguments() == null ? plan.parents.get(reference.getName()) : null;
		if (parent == null) {
			throw plan.refuse(reference + " isn't one of its parents.");
		}
		return parent;
	}

	private boolean isNumeric(Node node) {
		return plans.containsKey(node) && plans.get(node).part.isNumeric();
	}

	private Plan numericParent(Plan plan, ParentReference reference) {
		Node parent = parent(plan, reference);
		if (!isNumeric(parent)) {
			throw plan.refuse(reference + " isn't a number: compare it with one of its states.");
		}
		return plans.get(parent);
	}

	private void chooseEdges(Plan plan) {
		if (!plan.part.isNumeric()) {
			return;
		}
		if (findings != null) {
			chooseEdgesForEvidence(plan);
			return;
		}
		NumericType type = plan.part.getType();
		TreeSet<Double> thresholds = new TreeSet<Double>(plan.thresholds.keySet());
		List<Double> user = new ArrayList<Double>(plan.part.getUserEdges());
		if (plan.written) {
			addWrittenEdges(plan, user);
		}
		plan.edges = BinEdges.of(type, thresholds, user, Collections.<Double>emptyList());
		boolean keeps = !plan.written && plan.part.hasEdgesForWantedBins() && (isHeld(plan) || handWrittenChild(plan) != null)
				&& keepPresentEdges(plan, thresholds, user);
		boolean fills = !keeps && !plan.written && plan.edges.getBinCount() < plan.part.getWantedBins();
		if (fills) {
			// whole numbers can't have more bins than values
			double most = type.isWhole() ? Math.min(plan.part.getWantedBins(), type.getHigh() - type.getLow() + 1)
					: plan.part.getWantedBins();
			if (most > getMaxCells()) {
				checkSize(plan, most); // before making that many edges
			}
		}
		Mixture all = null;
		if (fills || plan.valueUser != null) {
			checkSize(plan); // there may be too many rows already
			all = mixture(plan);
		}
		if (fills) {
			plan.edges = BinEdges.of(type, thresholds, user, fill(plan, all));
		}
		plan.withEdges = plan.part.withEdges(plan.edges);
		plan.numbers = numbers(plan.edges, plan.valueUser == null ? null : all);
		checkHandWrittenChildren(plan);
	}

	/** The present edges stay. Only the ends of an observed range are added, for this calculation. */
	private void chooseEdgesForEvidence(Plan plan) {
		BinEdges present = plan.part.getEdges();
		if (present == null) {
			throw plan.refuse("its table hasn't been calculated yet.");
		}
		plan.edges = present;
		plan.finding = findings.get(plan.node);
		if (plan.hasValue()) {
			double value = plan.finding.getLow();
			plan.presentBin = new int[] { present.binOf(value), 0 };
			plan.numbers = new double[] { value, value };
			return;
		}
		if (plan.finding != null) {
			List<Double> ends = new ArrayList<Double>();
			for (double end : ends(plan.finding, present.getType())) {
				if (end > present.getEdge(0) && end < present.getEdge(present.getBinCount())) {
					ends.add(end);
				}
			}
			if (plan.written) {
				checkEndsAreWritten(plan, ends);
			}
			plan.edges = present.with(ends);
		}
		plan.presentBin = new int[plan.edges.getBinCount()];
		for (int i = 0; i < plan.presentBin.length; i++) {
			int bin = i == 0 ? 0 : plan.presentBin[i - 1];
			plan.presentBin[i] = i > 0 && plan.edges.getEdge(i) >= present.getEdge(bin + 1) ? bin + 1 : bin;
		}
		Mixture all = null;
		if (plan.valueUser != null) {
			checkSize(plan);
			all = mixture(plan);
		}
		plan.numbers = numbers(plan.edges, all);
	}

	/** @return the edges that a range needs: whole numbers up to 92 are those below 93 */
	static double[] ends(NumericFinding range, NumericType type) {
		return type.isWhole() ? new double[] { Math.ceil(range.getLow()), Math.floor(range.getHigh()) + 1 }
				: new double[] { range.getLow(), range.getHigh() };
	}

	private static void checkEndsAreWritten(Plan plan, List<Double> ends) {
		for (double end : ends) {
			if (!plan.part.getEdges().isEdge(end)) {
				throw plan.refuse("the range " + plan.finding + " ends inside a bin, and nothing is known inside a bin of bins { ... }."
						+ " Choose a range between its edges, " + plan.part.getEdges() + ", or add an edge to the distribution.");
			}
		}
	}

	/** @return the distributions of all rows, each with the probability of the row */
	private Mixture mixture(Plan plan) {
		List<NumericDistribution> rows = new ArrayList<NumericDistribution>();
		List<Double> rowWeights = new ArrayList<Double>();
		Row row = new Row(plan.node);
		do {
			double weight = row.weight();
			if (weight > 0) {
				rows.add(distribution(plan, row));
				rowWeights.add(weight);
			}
		} while (row.next());
		return new Mixture(rows, rowWeights, plan.part.getType().isWhole());
	}

	private static NumericDistribution distribution(Plan plan, Row row) {
		try {
			return plan.part.getDistribution().numeric(plan.part.getType(), row);
		} catch (NumericModelException e) {
			throw plan.refuse(e, row.explain());
		}
	}

	/** @return the probability of each state, if the node's parents were independent. The same for a hand-written table */
	private double[] weigh(Node node, Plan plan) {
		if (plan != null && plan.hasValue()) {
			return new double[] { 1, 0 };
		}
		double[] result = new double[size(node)];
		double sum = 0;
		if (hasUsualTable(node)) {
			PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
			float[] wide = widened.get(node);
			Row row = new Row(node);
			do {
				double weight = row.weight();
				for (int i = 0; i < result.length; i++) {
					result[i] += weight * (plan == null ? wide == null ? table.getValue(row.start() + i) : wide[row.start() + i] : plan.cells[row.start() + i]);
				}
			} while (row.next());
			for (double each : result) {
				sum += each;
			}
		}
		for (int i = 0; i < result.length; i++) {
			// a decision, or a table that nobody filled in yet: every state counts the same
			result[i] = sum > 0 ? result[i] / sum : 1.0 / result.length;
		}
		return result;
	}

	/** @return whether the node has a table over itself and exactly its parents */
	static boolean hasUsualTable(Node node) {
		if (!(node instanceof ProbabilisticNode)
				|| !(((ProbabilisticNode) node).getProbabilityFunction() instanceof PotentialTable)) {
			return false;
		}
		PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
		boolean matches = table.getVariablesSize() == node.getParents().size() + 1 && table.getVariableAt(0) == node;
		for (int i = 1; matches && i < table.getVariablesSize(); i++) {
			INode variable = table.getVariableAt(i);
			matches = node.getParents().stream().anyMatch(each -> each == variable);
		}
		return matches;
	}

	/**
	 * Adds the edges of every {@code bins { ... }} in the node's distribution. Nothing is known inside such a bin, so a child
	 * can't compare the node with a number there.
	 */
	private static void addWrittenEdges(Plan plan, List<Double> user) {
		boolean whole = plan.part.getType().isWhole();
		plan.part.getDistribution().eachBody(body -> {
			if (!(body instanceof NodeDistribution.Bins)) {
				return;
			}
			double[] written = ((NodeDistribution.Bins) body).edges.clone();
			if (whole) {
				written[written.length - 1]++; // its last bin has the last number too
			}
			TreeSet<Double> all = new TreeSet<Double>();
			for (double edge : written) {
				all.add(edge + 0.0);
				if (edge > plan.part.getType().getLow() && plan.part.getType().contains(edge)) {
					user.add(edge);
				}
			}
			for (double threshold : new TreeSet<Double>(plan.thresholds.keySet())) {
				if (threshold > all.first() && threshold < all.last() && !all.contains(threshold)) {
					throw new NumericModelException(plan.thresholds.get(threshold) + " needs an edge at " + Numbers.text(threshold)
							+ ", but nothing is known inside a bin of bins { ... }. The edges there are " + text(all) + ".",
							-1, Reason.LIMIT_IN_BIN, plan.thresholds.get(threshold), threshold);
				}
			}
		});
	}

	private static String text(Iterable<Double> numbers) {
		StringBuilder text = new StringBuilder();
		for (double number : numbers) {
			text.append(text.length() == 0 ? "" : ", ").append(Numbers.text(number));
		}
		return text.toString();
	}

	/**
	 * Shares the missing bins out among the present ones: the next one always goes where the pieces are most probable. Pieces
	 * of one bin are equally probable. Whole numbers may give fewer bins, as {@code Int[1..6]} has only 6 values.
	 * <p>
	 * Finding the edges takes long with many rows. A table that will be too large is refused before it, if every edge is
	 * certain to be a new one (#3691). If not, the size is checked when the edges are known.
	 */
	private List<Double> fill(Plan plan, Mixture distribution) {
		BinEdges present = plan.edges;
		int wanted = plan.part.getWantedBins();
		int count = present.getBinCount();
		double[] mass = new double[count];
		for (int i = 0; i < count; i++) {
			mass[i] = distribution.probability(present.getEdge(i), present.getEdge(i + 1));
		}
		int[] pieces = new int[count];
		Arrays.fill(pieces, 1);
		for (int bins = count; bins < wanted; bins++) {
			int best = -1;
			for (int i = 0; i < count; i++) {
				boolean splits = mass[i] > 0
						&& (!present.getType().isWhole() || pieces[i] < present.getEdge(i + 1) - present.getEdge(i));
				if (splits && (best < 0 || mass[i] / pieces[i] > mass[best] / pieces[best])) {
					best = i;
				}
			}
			if (best < 0) {
				break;
			}
			pieces[best]++;
		}
		double leastPiece = 1;
		for (int i = 0; i < count; i++) {
			if (pieces[i] > 1) {
				leastPiece = Math.min(leastPiece, mass[i] / pieces[i]);
			}
		}
		if (distribution.isApart(leastPiece)) {
			checkSize(plan, Arrays.stream(pieces).sum());
		}
		List<Double> edges = new ArrayList<Double>();
		for (int i = 0; i < count; i++) {
			double below = distribution.probability(Double.NEGATIVE_INFINITY, present.getEdge(i));
			for (int piece = 1; piece < pieces[i]; piece++) {
				double edge = distribution.quantile(Math.min(1, below + mass[i] * piece / pieces[i]));
				if (present.getType().isWhole()) {
					edge++; // the quantile itself belongs to the piece below the edge
				}
				if (edge > present.getEdge(i) && edge < present.getEdge(i + 1)) {
					edges.add(edge);
				}
			}
		}
		return edges;
	}

	/**
	 * Under a hand-written table the edges stay where they are, although automatic ones would now be at other places, or there
	 * would be another number of them. So another table of a node further up can still change. This holds as long as the present
	 * edges have every edge that is needed, and nobody asked for another number of bins.
	 *
	 * @return whether the present edges stay; if not, the change is refused later, with the edges it would have
	 */
	private static boolean keepPresentEdges(Plan plan, TreeSet<Double> thresholds, List<Double> user) {
		BinEdges present = plan.part.getEdges();
		BinEdges needed = BinEdges.of(present.getType(), thresholds, user, Collections.<Double>emptyList());
		for (int i = 0; i <= needed.getBinCount(); i++) {
			if (!present.isEdge(needed.getEdge(i))) {
				return false;
			}
		}
		List<Double> others = new ArrayList<Double>();
		for (int i = 1; i < present.getBinCount(); i++) {
			if (!needed.isEdge(present.getEdge(i))) {
				others.add(present.getEdge(i));
			}
		}
		plan.edges = BinEdges.of(present.getType(), thresholds, user, others);
		return true;
	}

	/** @return a child whose table someone wrote with something else for some bin than for another, or null */
	private INode handWrittenChild(Plan plan) {
		for (INode child : plan.node.getChildNodes()) {
			if (child instanceof IRandomVariable && !plans.containsKey(child) && !isSameForAllStates((Node) child, plan.node)) {
				return child;
			}
		}
		return null;
	}

	/**
	 * @return whether the table says the same whatever state the parent has, as one that nobody filled in yet after the arc was
	 *         added. It holds for any bins, so it doesn't keep the present ones
	 */
	private static boolean isSameForAllStates(Node node, Node parent) {
		if (!hasUsualTable(node)) {
			return false;
		}
		PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
		int stride = 1; // from a cell to the same one for the parent's next state
		for (int i = 0; i < table.getVariablesSize() && table.getVariableAt(i) != parent; i++) {
			stride *= table.getVariableAt(i).getStatesSize();
		}
		for (int cell = 0; cell < table.tableSize(); cell++) {
			if (table.getValue(cell) != table.getValue(cell - cell / stride % parent.getStatesSize() * stride)) {
				return false;
			}
		}
		return true;
	}

	/** A table that someone wrote has a column for each of this node's present bins, so these can't move if the columns differ. */
	private void checkHandWrittenChildren(Plan plan) {
		INode child = handWrittenChild(plan);
		if (child == null && !isHeld(plan)) {
			return;
		}
		BinEdges present = plan.part.getEdges();
		if (!plan.edges.hasSameBins(present)) {
			throw plan.refuse("its bins can't change, because the table of " + (child == null ? "a child" : child.getName()) + " was written for "
					+ (present == null ? "its present states" : "the edges " + present) + ". The new edges would be "
					+ plan.edges + ".");
		}
	}

	private int size(Node variable) {
		if (!isNumeric(variable)) {
			return variable.getStatesSize();
		}
		return plans.get(variable).hasValue() ? 2 : plans.get(variable).edges.getBinCount();
	}

	/**
	 * A table that someone wrote says the same for all values in a bin. So all parts of a split bin get its column. In a stored
	 * network the bins only move under a table that is the same for all of them; then each new bin gets that column.
	 */
	private void widen(Node node) {
		if (plans.containsKey(node) || widened.containsKey(node) || !hasUsualTable(node) || node.getParents().stream()
				.noneMatch(parent -> isNumeric(parent) && (findings != null || size(parent) != parent.getStatesSize()))) {
			return;
		}
		PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
		Map<Node, Integer> strides = new IdentityHashMap<Node, Integer>();
		double wide = node.getStatesSize();
		int cells = node.getStatesSize();
		for (int i = 1; i < table.getVariablesSize(); i++) {
			Node parent = (Node) table.getVariableAt(i);
			strides.put(parent, cells);
			cells *= parent.getStatesSize();
			wide *= size(parent);
		}
		if (wide > getMaxCells()) {
			throw new TableTooLargeException(node.getName(), String.format(Locale.ROOT, "its table would have %,.0f cells. The limit"
					+ " for one table is %,d.", wide, getMaxCells()), wide, getMaxCells());
		}
		Row row = new Row(node);
		float[] result = new float[row.cellCount()];
		do {
			int from = 0;
			for (int i = 0; i < row.parents.length; i++) {
				Plan parent = plans.get(row.parents[i]);
				int state = parent != null && parent.presentBin != null ? parent.presentBin[row.at[i]] : row.at[i];
				if (findings == null && size(row.parents[i]) != row.parents[i].getStatesSize()) {
					state = 0;
				}
				from += state * strides.get(row.parents[i]);
			}
			for (int i = 0; i < node.getStatesSize(); i++) {
				result[row.start() + i] = table.getValue(from + i);
			}
		} while (row.next());
		widened.put(node, result);
	}

	private void checkSize(Plan plan) {
		checkSize(plan, size(plan.node));
	}

	/** @param states how many states the node itself has, or would have */
	private void checkSize(Plan plan, double states) {
		PotentialTable table = plan.node.getProbabilityFunction();
		double cells = 1; // a double doesn't overflow
		StringBuilder product = new StringBuilder();
		for (int i = 0; i < table.getVariablesSize(); i++) {
			Node variable = (Node) table.getVariableAt(i);
			double count = i == 0 ? states : size(variable);
			cells *= count;
			product.append(i == 0 ? "" : " x ").append(Numbers.text(count)).append(" (").append(variable.getName()).append(")");
		}
		if (cells > getMaxCells()) {
			throw new TableTooLargeException(plan.node.getName(), String.format(Locale.ROOT,
					"its table would have %,.0f cells: %s. The limit for one table is %,d. Use fewer bins or fewer parents, or raise"
							+ " the limit with the system property %s.", cells, product, getMaxCells(), MAX_CELLS_PROPERTY),
					cells, getMaxCells());
		}
	}

	private void computeCells(Plan plan) {
		List<String> states = states(plan.node);
		Row row = new Row(plan.node);
		plan.cells = new float[row.cellCount()];
		if (plan.hasValue()) {
			plan.logDensities = logDensities(plan);
			return;
		}
		do {
			NodeDistribution written = plan.part.getDistribution();
			if (plan.part.isNumeric()) {
				NumericDistribution distribution = distribution(plan, row);
				setRow(plan, row.start(), plan.edges.probabilities(distribution), () -> plan.edges.logProbabilities(distribution));
			} else {
				try {
					setRow(plan, row.start(), written.discrete(states, row), () -> written.logDiscrete(states, row));
				} catch (NumericModelException e) {
					throw plan.refuse(e, row.explain());
				}
			}
		} while (row.next());
	}

	/**
	 * @return the logarithm of the value's density in each row. With <code>bins { ... }</code> the value counts as its bin: the
	 *         density inside isn't known, and isn't needed, as the bin is the same in all rows
	 */
	private double[] logDensities(Plan plan) {
		double value = plan.finding.getLow();
		double[] result = logDensities(plan, value);
		if (isImpossible(result) && plan.written && !plan.edges.getType().isWhole() && plan.presentBin[0] > 0
				&& plan.edges.isEdge(value)) {
			plan.presentBin[0]--; // the upper end of the last written bin belongs to that bin
			result = logDensities(plan, value);
		}
		if (isImpossible(result)) {
			throw new ImpossibleEvidenceException(plan.node.getName() + " can't be " + plan.finding + ": its distribution never gives that.",
					false);
		}
		return result;
	}

	private double[] logDensities(Plan plan, double value) {
		double low = plan.edges.getEdge(plan.presentBin[0]);
		double high = plan.edges.getEdge(plan.presentBin[0] + 1);
		Row row = new Row(plan.node);
		double[] result = new double[row.cellCount() / 2];
		int count = 0;
		boolean bin = false;
		boolean density = false;
		do {
			NumericDistribution distribution = distribution(plan, row);
			boolean written = distribution instanceof BinsDistribution;
			double each = written ? distribution.logProbability(low, high) : distribution.logDensity(value);
			result[count++] = each;
			bin |= written && each > Double.NEGATIVE_INFINITY;
			density |= !written && each > Double.NEGATIVE_INFINITY;
		} while (row.next());
		if (bin && density) {
			throw plan.refuse("its value can't be observed, because bins { ... } doesn't say how probable a value inside a bin is, and"
					+ " another case of the distribution does. Observe a range between its edges, " + plan.edges + ".");
		}
		return result;
	}

	/**
	 * Sets the cells of a row. For evidence it also keeps the logarithms, from the first row on with a number that is possible
	 * but too small for a float: findings that disagree can make it the one that counts.
	 * @param logs gives the logarithm of each probability; only asked if one of them is too small, as it takes longer
	 */
	private void setRow(Plan plan, int start, double[] probabilities, Supplier<double[]> logs) {
		boolean small = false;
		for (int i = 0; i < probabilities.length; i++) {
			plan.cells[start + i] = (float) probabilities[i];
			small |= probabilities[i] < Float.MIN_NORMAL;
		}
		if (findings == null || !small && plan.logCells == null) {
			return;
		}
		double[] row = small ? logs.get() : Arrays.stream(probabilities).map(Math::log).toArray();
		for (int i = 0; i < row.length; i++) {
			if (plan.logCells == null && row[i] > Double.NEGATIVE_INFINITY && probabilities[i] < Float.MIN_NORMAL) {
				plan.logCells = new double[plan.cells.length];
				for (int j = 0; j < plan.cells.length; j++) {
					plan.logCells[j] = Math.log(plan.cells[j]); // the cells that come later are set again
				}
			}
			if (plan.logCells != null) {
				plan.logCells[start + i] = row[i];
			}
		}
	}

	private static boolean isImpossible(double[] logDensities) {
		return Arrays.stream(logDensities).allMatch(each -> each == Double.NEGATIVE_INFINITY);
	}

	/**
	 * Turns the densities of the observed values into rows. A density can be too large or too small for a table, so the largest
	 * one becomes 1. Nodes with the same parents are added up first: two readings that disagree would otherwise cancel each
	 * other to zero.
	 */
	private void weighValues() {
		Map<TreeSet<String>, Plan> groups = new HashMap<TreeSet<String>, Plan>();
		for (Plan plan : order) {
			if (!plan.hasValue()) {
				continue;
			}
			TreeSet<String> parents = new TreeSet<String>(plan.parents.keySet());
			Plan group = groups.putIfAbsent(parents, plan);
			if (group != null) {
				for (int i = 0; i < plan.logDensities.length; i++) {
					group.logDensities[i] += plan.logDensities[i];
				}
				Arrays.fill(plan.logDensities, 0);
			}
		}
		for (Plan plan : order) {
			if (!plan.hasValue()) {
				continue;
			}
			if (isImpossible(plan.logDensities)) {
				throw new ImpossibleEvidenceException("The observed values of the nodes with the same parents as " + plan.node.getName()
						+ " can't all be true: no combination of those parents allows them together.", false);
			}
			double most = Arrays.stream(plan.logDensities).max().getAsDouble();
			logScale += most;
			int count = 0;
			plan.logCells = new double[plan.cells.length];
			Row row = new Row(plan.node);
			do {
				double log = plan.logDensities[count++] - most;
				float cell = (float) Math.exp(log);
				plan.cells[row.start()] = cell;
				plan.cells[row.start() + 1] = 1 - cell;
				plan.logCells[row.start()] = log;
				plan.logCells[row.start() + 1] = Math.log(1 - cell);
			} while (row.next());
		}
	}

	/**
	 * Goes through the rows of a node's table, and has the parents' values for each. It goes in the order of the parents' names,
	 * whatever their order in the table is: adding up in another order would change the last digits of the edges.
	 */
	private final class Row implements ParentValues {
		private final Node[] parents;
		private final int[] at;
		/** how far apart two states of this parent are in the table */
		private final int[] stride;
		private final Map<String, Integer> index = new HashMap<String, Integer>();
		private final int cellCount;

		Row(Node node) {
			PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
			Map<String, Integer> strides = new HashMap<String, Integer>();
			List<Node> sorted = new ArrayList<Node>();
			int cells = size(node);
			for (int i = 1; i < table.getVariablesSize(); i++) {
				Node parent = (Node) table.getVariableAt(i);
				sorted.add(parent);
				strides.put(parent.getName(), cells);
				cells *= size(parent);
			}
			cellCount = cells;
			sorted.sort(Comparator.comparing(Node::getName));
			parents = sorted.toArray(new Node[0]);
			at = new int[parents.length];
			stride = new int[parents.length];
			for (int i = 0; i < parents.length; i++) {
				index.put(parents[i].getName(), i);
				stride[i] = strides.get(parents[i].getName());
			}
		}

		int cellCount() {
			return cellCount;
		}

		/** @return whether there is another row */
		boolean next() {
			for (int i = 0; i < at.length; i++) {
				if (++at[i] < size(parents[i])) {
					return true;
				}
				at[i] = 0;
			}
			return false;
		}

		/** @return where the row starts in the table */
		int start() {
			int start = 0;
			for (int i = 0; i < at.length; i++) {
				start += at[i] * stride[i];
			}
			return start;
		}

		/** @return the probability of the row if the parents were independent */
		double weight() {
			double weight = 1;
			for (int i = 0; i < at.length; i++) {
				weight *= weights.get(parents[i])[at[i]];
			}
			return weight;
		}

		@Override
		public double number(ParentReference parent) {
			int i = index.get(parent.getName());
			return plans.get(parents[i]).numbers[at[i]];
		}

		@Override
		public String state(ParentReference parent) {
			int i = index.get(parent.getName());
			return parents[i].getStateAt(at[i]);
		}

		/** @return the end of a message about this row */
		String explain() {
			StringBuilder text = new StringBuilder();
			for (int i = 0; i < parents.length; i++) {
				text.append(i == 0 ? " This is for " : ", ").append(parents[i].getName()).append(" = ")
						.append(!isNumeric(parents[i]) ? parents[i].getStateAt(at[i]) : plans.get(parents[i]).hasValue()
								? plans.get(parents[i]).finding.toString() : stateName(plans.get(parents[i]).edges, at[i]));
			}
			return text.append(parents.length == 0 ? "" : ".").toString();
		}
	}

	/**
	 * @param distribution null if children only compare the node with constants. That gives the same for all values inside a bin,
	 *            so any will do
	 * @return the value that stands for each bin: its mean. It is never a real bin's lower edge, as {@code X > 3} is false at 3
	 *         itself, which has probability 0, and true in the rest
	 */
	private static double[] numbers(BinEdges edges, Mixture distribution) {
		double[] numbers = new double[edges.getBinCount()];
		boolean whole = edges.getType().isWhole();
		for (int i = 0; i < numbers.length; i++) {
			double low = edges.getEdge(i);
			double high = edges.getEdge(i + 1);
			double first = whole ? low : Math.nextUp(low);
			double last = whole ? high - 1 : Math.nextDown(high);
			double mean = distribution == null ? Double.NaN : distribution.mean(low, high);
			if (Double.isNaN(mean)) {
				mean = Double.isInfinite(low) ? Double.isInfinite(high) ? 0 : last : Double.isInfinite(high) ? first : low / 2 + high / 2;
			}
			numbers[i] = Math.max(first, Math.min(last, mean));
		}
		return numbers;
	}

	/** @return {@code 3.5..7} for a real number from 3.5 to below 7; {@code 4..6} for the whole numbers 4, 5 and 6; {@code 4} for 4 */
	static String stateName(BinEdges edges, int bin) {
		double low = edges.getEdge(bin);
		double high = edges.getEdge(bin + 1);
		if (edges.getType().isWhole()) {
			high--;
		}
		return low == high ? Numbers.text(low) : Numbers.text(low) + ".." + Numbers.text(high);
	}

	private static void apply(Plan plan) {
		List<String> names = null;
		if (plan.hasValue()) {
			plan.node.setNumericPart(null); // two states, and not bins
			names = Arrays.asList(plan.finding.toString(), "other");
		} else if (plan.part.isNumeric()) {
			names = new ArrayList<String>();
			for (int i = 0; i < plan.edges.getBinCount(); i++) {
				names.add(stateName(plan.edges, i));
			}
			if (plan.withEdges != null) {
				plan.node.setNumericPart(plan.withEdges);
			}
		}
		write(plan.node, names, plan.cells);
		plan.cells = null;
	}

	/** Gives a node its states and its table. Its children's tables aren't touched. @param states null to leave them as they are */
	static void write(ProbabilisticNode node, List<String> states, float[] cells) {
		if (states != null && !states.equals(states(node))) {
			// all at once: appendState would make every child's table larger, once for each bin
			node.setStates(new ArrayList<String>(states));
			node.atualizatamanhoinfoestados();
			node.initMarginalList();
			node.resetEvidence();
		}
		PotentialTable table = node.getProbabilityFunction();
		table.setTableSize(cells.length);
		table.setValues(cells);
		table.notifyModification();
	}

	static List<String> states(Node node) {
		List<String> states = new ArrayList<String>();
		for (int i = 0; i < node.getStatesSize(); i++) {
			states.add(node.getStateAt(i));
		}
		return states;
	}

	/** Clearing the findings after the next compilation would otherwise bring back the probabilities from before. */
	static void forgetLastCompilation(Network network) {
		if (network instanceof SingleEntityNetwork) {
			((SingleEntityNetwork) network).setFirstInitialization(true);
		}
	}
}
