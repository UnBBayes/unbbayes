package unbbayes.prs.bn.numeric;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.numeric.BinEdges.Origin;

/**
 * Chooses the bins of a network's numeric nodes and computes the tables of all nodes with a {@link NumericPart}. Only a call of
 * {@link #compute(Network)} does this: no table is computed again by itself when an arc, a state or a distribution changes.
 * <p>
 * <b>Not finished (issue #2803):</b> a distribution may compare a numeric parent with constants, and nothing else; and only a
 * node without parents gets automatic edges. Anything else is refused with a message.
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
		int cellCount;
		float[] cells;

		Plan(ProbabilisticNode node) {
			this.node = node;
			this.part = node.getNumericPart();
		}

		NumericModelException refuse(String why) {
			return new NumericModelException(node.getName() + ": " + why);
		}
	}

	private final Map<Node, Plan> plans = new IdentityHashMap<Node, Plan>();
	/** the same plans, in the order of the network */
	private final List<Plan> order = new ArrayList<Plan>();

	private NumericTables() {
	}

	/** @return the largest number of cells that one table may have, from {@link #MAX_CELLS_PROPERTY} if that is above 0 */
	public static int getMaxCells() {
		long cells = Long.getLong(MAX_CELLS_PROPERTY, DEFAULT_MAX_CELLS);
		return cells <= 0 ? DEFAULT_MAX_CELLS : (int) Math.min(cells, Integer.MAX_VALUE - 8); // the longest array
	}

	/**
	 * Chooses the bins and computes the tables. A numeric node's states become its bins. Findings of a node whose bins change
	 * are removed. Compile the network afterwards. A network without a {@link NumericPart} isn't touched.
	 * <p>
	 * A table that fits {@link #getMaxCells()} can still belong to a network that is too large to compile.
	 * @throws NumericModelException if something can't be computed; the message starts with the node's name, and the network is
	 *             as it was
	 */
	public static void compute(Network network) {
		NumericTables tables = new NumericTables();
		for (Node node : network.getNodes()) {
			if (node instanceof ProbabilisticNode && ((ProbabilisticNode) node).getNumericPart() != null) {
				Plan plan = new Plan((ProbabilisticNode) node);
				tables.plans.put(node, plan);
				tables.order.add(plan);
			}
		}
		tables.order.forEach(tables::readParents);
		tables.order.forEach(tables::chooseEdges);
		tables.order.forEach(tables::checkSize);
		tables.order.forEach(tables::computeCells);
		// nothing is refused from here on
		tables.order.forEach(NumericTables::apply);
		if (!tables.order.isEmpty() && network instanceof SingleEntityNetwork) {
			// or clearing the findings after the next compilation would bring back the probabilities from before
			((SingleEntityNetwork) network).setFirstInitialization(true);
		}
	}

	/** Checks what the distribution says about each parent, and tells the numeric ones which edges it needs. */
	private void readParents(Plan plan) {
		if (!(plan.node.getProbabilityFunction() instanceof PotentialTable)) {
			throw plan.refuse("its probability function isn't a table.");
		}
		PotentialTable table = plan.node.getProbabilityFunction();
		boolean matches = table.getVariablesSize() == plan.node.getParents().size() + 1 && table.getVariableAt(0) == plan.node;
		for (int i = 1; matches && i < table.getVariablesSize(); i++) {
			Node parent = (Node) table.getVariableAt(i);
			matches = plan.node.getParents().stream().anyMatch(each -> each == parent);
			plan.parents.put(parent.getName(), parent);
		}
		if (!matches) {
			throw plan.refuse("its table doesn't have the node and its parents as variables.");
		}
		if (plan.part.isNumeric() && plan.part.getEdges() != null
				&& plan.part.getEdges().getBinCount() != plan.node.getStatesSize()) {
			throw plan.refuse("it has " + plan.node.getStatesSize() + " states, but " + plan.part.getEdges().getBinCount()
					+ " bins. A numeric node's states can't be edited.");
		}
		plan.part.getDistribution().eachBody(body -> {
			if (body instanceof NodeDistribution.Formula) {
				throw plan.refuse(((NodeDistribution.Formula) body).refusal().getMessage());
			}
		});
		plan.part.getDistribution().eachUse(new ParentUses() {
			@Override
			public void threshold(ParentReference parent, Comparison comparison, double constant) {
				Plan numeric = numericParent(plan, parent);
				try {
					for (double edge : BinEdges.thresholds(numeric.part.getType(), comparison, constant)) {
						numeric.thresholds.putIfAbsent(edge + 0.0, plan.node.getName()); // + 0.0: -0.0 is the same edge
					}
				} catch (NumericModelException e) {
					throw plan.refuse(e.getMessage());
				}
			}

			@Override
			public void value(ParentReference parent) {
				numericParent(plan, parent);
				throw plan.refuse("it uses the value of " + parent + ". For now, a numeric parent can only be compared with a"
						+ " constant (#2803).");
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
		NumericType type = plan.part.getType();
		try {
			List<Double> user = new ArrayList<Double>(plan.part.getUserEdges());
			boolean onlyWritten = addWrittenEdges(plan, user);
			plan.edges = BinEdges.of(type, new TreeSet<Double>(plan.thresholds.keySet()), user, Collections.<Double>emptyList());
			if (!onlyWritten && plan.edges.getBinCount() < plan.part.getWantedBins()) {
				if (!plan.parents.isEmpty()) {
					throw new NumericModelException("it has parents, so its bins can't be chosen automatically yet (#2803). Give it"
							+ " edges for " + plan.part.getWantedBins() + " bins, or ask for fewer.");
				}
				NumericDistribution own = plan.part.getDistribution().numeric(type, null);
				plan.edges = BinEdges.of(type, new TreeSet<Double>(plan.thresholds.keySet()), user,
						fill(plan.edges, own, plan.part.getWantedBins()));
			}
			plan.withEdges = plan.part.withEdges(plan.edges);
		} catch (NumericModelException e) {
			throw plan.refuse(e.getMessage());
		}
		checkHandWrittenChildren(plan);
	}

	/**
	 * Adds the edges of every {@code bins { ... }} in the node's distribution. Nothing is known inside such a bin, so a child
	 * can't compare the node with a number there.
	 * @return whether there is one; the node then gets no automatic edges
	 */
	private static boolean addWrittenEdges(Plan plan, List<Double> user) {
		boolean[] found = { false };
		boolean whole = plan.part.getType().isWhole();
		plan.part.getDistribution().eachBody(body -> {
			if (!(body instanceof NodeDistribution.Bins)) {
				return;
			}
			found[0] = true;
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
							+ ", but nothing is known inside a bin of bins { ... }. The edges there are " + text(all) + ".");
				}
			}
		});
		return found[0];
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
	 */
	private static List<Double> fill(BinEdges present, NumericDistribution distribution, int wanted) {
		int count = present.getBinCount();
		double[] mass = present.probabilities(distribution);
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

	/** A table that someone wrote has a column for each of this node's present bins, so these can't move. */
	private void checkHandWrittenChildren(Plan plan) {
		for (INode child : plan.node.getChildNodes()) {
			if (!(child instanceof IRandomVariable) || plans.containsKey(child)) {
				continue;
			}
			BinEdges present = plan.part.getEdges();
			boolean same = present != null && present.getBinCount() == plan.edges.getBinCount();
			for (int i = 0; same && i <= present.getBinCount(); i++) {
				same = present.getEdge(i) == plan.edges.getEdge(i);
			}
			if (!same) {
				throw plan.refuse("its bins can't change, because the table of " + child.getName() + " was written for "
						+ (present == null ? "its present states" : "the edges " + present) + ". The new edges would be "
						+ plan.edges + ".");
			}
		}
	}

	private int size(Node variable) {
		return isNumeric(variable) ? plans.get(variable).edges.getBinCount() : variable.getStatesSize();
	}

	private void checkSize(Plan plan) {
		PotentialTable table = plan.node.getProbabilityFunction();
		double cells = 1; // a double doesn't overflow
		StringBuilder product = new StringBuilder();
		for (int i = 0; i < table.getVariablesSize(); i++) {
			Node variable = (Node) table.getVariableAt(i);
			cells *= size(variable);
			product.append(i == 0 ? "" : " x ").append(size(variable)).append(" (").append(variable.getName()).append(")");
		}
		if (cells > getMaxCells()) {
			throw plan.refuse(String.format(Locale.ROOT,
					"its table would have %,.0f cells: %s. The limit for one table is %,d. Use fewer bins or fewer parents, or raise"
							+ " the limit with the system property %s.", cells, product, getMaxCells(), MAX_CELLS_PROPERTY));
		}
		plan.cellCount = (int) cells;
	}

	private void computeCells(Plan plan) {
		PotentialTable table = plan.node.getProbabilityFunction();
		int parentCount = table.getVariablesSize() - 1;
		Row row = new Row(plan, table);
		List<String> states = new ArrayList<String>();
		for (int i = 0; i < plan.node.getStatesSize(); i++) {
			states.add(plan.node.getStateAt(i));
		}
		int size = size(plan.node);
		plan.cells = new float[plan.cellCount];
		for (int start = 0; start < plan.cells.length; start += size) {
			double[] probabilities;
			try {
				NodeDistribution distribution = plan.part.getDistribution();
				probabilities = plan.part.isNumeric() ? plan.edges.probabilities(distribution.numeric(plan.part.getType(), row))
						: distribution.discrete(states, row);
			} catch (NumericModelException e) {
				throw plan.refuse(e.getMessage() + (parentCount == 0 ? "" : " This is for " + row + "."));
			}
			for (int i = 0; i < size; i++) {
				plan.cells[start + i] = (float) probabilities[i];
			}
			row.next();
		}
	}

	/** The parents' values for one row of a table. The first parent changes fastest, as in {@link PotentialTable}. */
	private final class Row implements ParentValues {
		private final Node[] parents;
		private final int[] at;
		private final double[][] numbers;
		private final Map<String, Integer> index = new HashMap<String, Integer>();

		Row(Plan plan, PotentialTable table) {
			parents = new Node[table.getVariablesSize() - 1];
			at = new int[parents.length];
			numbers = new double[parents.length][];
			for (int i = 0; i < parents.length; i++) {
				parents[i] = (Node) table.getVariableAt(i + 1);
				index.put(parents[i].getName(), i);
				if (isNumeric(parents[i])) {
					numbers[i] = numbers(plans.get(parents[i]).edges);
				}
			}
		}

		void next() {
			for (int i = 0; i < at.length && ++at[i] == size(parents[i]); i++) {
				at[i] = 0;
			}
		}

		@Override
		public double number(ParentReference parent) {
			int i = index.get(parent.getName());
			return numbers[i][at[i]];
		}

		@Override
		public String state(ParentReference parent) {
			int i = index.get(parent.getName());
			return parents[i].getStateAt(at[i]);
		}

		@Override
		public String toString() {
			StringBuilder text = new StringBuilder();
			for (int i = 0; i < parents.length; i++) {
				text.append(i == 0 ? "" : ", ").append(parents[i].getName()).append(" = ")
						.append(isNumeric(parents[i]) ? stateName(plans.get(parents[i]).edges, at[i]) : parents[i].getStateAt(at[i]));
			}
			return text.toString();
		}
	}

	/**
	 * @return a value inside each bin. Every comparison with a constant is the same for all values inside a bin, so any will do.
	 *         A real bin's lower edge won't: {@code X > 3} is false at 3 itself, which has probability 0, and true in the rest
	 */
	private static double[] numbers(BinEdges edges) {
		double[] numbers = new double[edges.getBinCount()];
		for (int i = 0; i < numbers.length; i++) {
			double low = edges.getEdge(i);
			double high = edges.getEdge(i + 1);
			boolean whole = edges.getType().isWhole();
			if (!Double.isInfinite(low)) {
				numbers[i] = whole ? low : Math.nextUp(low);
			} else {
				numbers[i] = Double.isInfinite(high) ? 0 : whole ? high - 1 : Math.nextDown(high);
			}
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
		ProbabilisticNode node = plan.node;
		if (plan.part.isNumeric()) {
			List<String> names = new ArrayList<String>();
			for (int i = 0; i < plan.edges.getBinCount(); i++) {
				names.add(stateName(plan.edges, i));
			}
			boolean same = names.size() == node.getStatesSize();
			for (int i = 0; same && i < names.size(); i++) {
				same = names.get(i).equals(node.getStateAt(i));
			}
			if (!same) {
				// all at once: appendState would make every child's table larger, once for each bin
				node.setStates(names);
				node.atualizatamanhoinfoestados();
				node.initMarginalList();
				node.resetEvidence();
			}
			node.setNumericPart(plan.withEdges);
		}
		PotentialTable table = node.getProbabilityFunction();
		table.setTableSize(plan.cells.length);
		table.setValues(plan.cells);
		table.notifyModification();
		plan.cells = null;
	}
}
