package unbbayes.prs.bn;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import unbbayes.prs.Node;

/**
 * Lower and upper posteriors from table ranges (issue #2587; design and the maths:
 * {@code docs/design/interval-answers.md}, which follows the Research lead's spec on #1335).
 * <p>
 * Each row of a chance node's table may carry a range ({@link RowRanges}); the row then stands
 * for a set of rows, a <em>local credal set</em>, and rows vary independently of one another (the
 * <em>strong extension</em>). For a query node X and hard evidence e this class computes, for every
 * state x, {@code min} and {@code max} of {@code P(x | e)} over every choice of rows inside the sets.
 * <p>
 * <b>Exact.</b> {@code P(x | e)} is a ratio of two functions linear in one row at a time, so its
 * extremes are reached with every ranged row at a vertex of its set. If the number of vertex
 * combinations is at most {@link #DEFAULT_MAX_VERTEX_COMBINATIONS} (or the limit given), all are
 * tried and the result is labelled {@link BoundsResult.Method#EXACT}.
 * <p>
 * <b>Outer.</b> Above the limit, the joint {@code P(x, e)} is a polynomial with non-negative
 * coefficients, so it is bounded by its value at the "end tables" (every entry at its smallest, and
 * at its largest, value over its set). With {@code L} the mass at the low end and {@code U} at the
 * high end: {@code lower >= L(x,e) / (L(x,e) + U(not x,e))} and
 * {@code upper <= U(x,e) / (U(x,e) + L(not x,e))}. The masses are <em>unnormalised</em> (see
 * {@link MassEngine}); normalising the end tables and reading their posteriors is <b>not</b> a bound.
 * The result is labelled {@link BoundsResult.Method#OUTER} and widened by {@link #OUTER_WIDENING}.
 * <p>
 * <b>Which rows matter.</b> The table of a node that cannot change {@code P(x | e)} (a barren node,
 * or one cut off from X by the evidence; Bayes-Ball, Shachter 1998) is left out, and its ranged
 * rows are reported in {@link BoundsResult#getDroppedRows()}. The query node's own table is never
 * left out.
 * <p>
 * <b>Findings that can't all be true</b> are refused wherever they are in the network, also in a part whose tables are
 * left out: before anything else is computed, the probability of the evidence is checked over every table it depends
 * on (those of the observed nodes and of their ancestors). A row with a range is judged by its range, not by the numbers
 * it replaces, and the findings must be possible at every vertex of the ranged rows that are left out (the kept ones
 * are judged at their lowest values, as above), an entry of 1e-12 or less counting as 0; a row from 0 to 1 is so
 * accepted if each of its states leaves them possible. If more than {@link #DEFAULT_MAX_VERTEX_COMBINATIONS} different
 * choices of which entries are 0 would have to be tried, the request is refused without trying them.
 * <p>
 * <b>Refusals</b> ({@link BoundsRefusedException}): an empty range set, a decision or utility node,
 * evidence on the query node, evidence that may have probability 0 under some tables inside the
 * ranges, and a network too large for the engine.
 * <p>
 * The network is only read: no table, finding or marginal of it is changed. Evidence is the map
 * given here; findings already set on the network's nodes are ignored.
 * <p>
 * <b>Precision.</b> The tables are {@code float}, and "exact" means exact for the vertex rows as the
 * engine reads them; results are good to about 1e-6, the same as the float tables. When no ranged row
 * matters, the answer is the ordinary junction-tree posterior (float, bit for bit), so a network with
 * point tables or no ranges is answered by the same code as ordinary inference.
 */
public final class PosteriorBounds {

	/** The number of vertex combinations up to which the answer is exact: one propagation each. */
	public static final int DEFAULT_MAX_VERTEX_COMBINATIONS = 4096;

	/** The outer bound is widened by this on each side, so that it stays an outer bound with float tables. */
	public static final double OUTER_WIDENING = 1e-6;

	private PosteriorBounds() {
	}

	/**
	 * Same as {@link #compute(ProbabilisticNetwork, ProbabilisticNode, Map, RowRanges, int)} with
	 * {@link #DEFAULT_MAX_VERTEX_COMBINATIONS}.
	 */
	public static BoundsResult compute(ProbabilisticNetwork net, ProbabilisticNode query,
			Map<ProbabilisticNode, Integer> evidence, RowRanges ranges) {
		return compute(net, query, evidence, ranges, DEFAULT_MAX_VERTEX_COMBINATIONS);
	}

	/**
	 * Bounds P(query | evidence) over every table whose rows are given a range. Findings already set on
	 * the network's nodes are ignored: only {@code evidence} is observed.
	 *
	 * @param net                  a network of chance nodes only; it is not changed
	 * @param query                the node whose states are bounded
	 * @param evidence             hard findings: node to observed state index (may be empty or null)
	 * @param ranges               the ranges (may be null or empty)
	 * @param maxVertexCombinations the largest number of vertex combinations tried one by one
	 * @return the bounds for every state of {@code query}
	 * @throws BoundsRefusedException if the request is refused, with the reason and the cause named
	 */
	public static BoundsResult compute(ProbabilisticNetwork net, ProbabilisticNode query,
			Map<ProbabilisticNode, Integer> evidence, RowRanges ranges, int maxVertexCombinations) {
		return compute(net, query, evidence, ranges, maxVertexCombinations, true);
	}

	/**
	 * As above, with a switch for the test suite: {@code dropIrrelevant = false} keeps every table,
	 * which must not change the exact bounds.
	 */
	static BoundsResult compute(ProbabilisticNetwork net, ProbabilisticNode query,
			Map<ProbabilisticNode, Integer> evidence, RowRanges ranges, int maxVertexCombinations,
			boolean dropIrrelevant) {
		Plan plan = plan(net, query, evidence, ranges, dropIrrelevant);
		MassEngine engine = plan.engine;
		int states = query.getStatesSize();
		// P(e) must be positive wherever the rows may go: test it at the low ends (a lower bound)
		double[][] lowTables = endTables(engine, plan.rowAt, plan.credal, false);
		double[] massLow = engine.masses(lowTables);
		if (!(sum(massLow) > 0)) {
			throw new BoundsRefusedException(BoundsRefusedException.Reason.EVIDENCE_PROBABILITY_ZERO,
					"the evidence has probability zero under some tables in the ranges: narrow the ranges, "
							+ "or use point tables for the rows the evidence depends on");
		}
		if (plan.combinations == 1) {
			if (singleVerticesAreTheTablesOwn(engine, plan.rowAt, plan.credal)) {
				// no ranged row that matters has room to move and each is the table's own row: this is
				// ordinary inference, and it is answered by the ordinary junction tree
				double[] post = ordinaryPosterior(net, query, evidence);
				return new BoundsResult(query, post, post, BoundsResult.Method.EXACT, 1, plan.used, plan.dropped);
			}
			// a point range that differs from the table's row: the row is the range's value
			double[] m = engine.masses(lowTables);
			double[] post = new double[states];
			for (int x = 0; x < states; x++) {
				post[x] = m[x] / sum(m);
			}
			return new BoundsResult(query, post, post, BoundsResult.Method.EXACT, 1, plan.used, plan.dropped);
		}

		double[] lower = new double[states];
		double[] upper = new double[states];
		BoundsResult.Method method;
		if (plan.combinations <= maxVertexCombinations) {
			method = BoundsResult.Method.EXACT;
			java.util.Arrays.fill(lower, 1.0);
			java.util.Arrays.fill(upper, 0.0);
			int[] pick = new int[plan.credal.size()];
			double[][] tables = new double[plan.nodes.size()][];
			boolean more = true;
			while (more) {
				// set every ranged row to its chosen vertex
				for (int i = 0; i < plan.credal.size(); i++) {
					int ni = plan.rowAt.get(i)[0];
					if (tables[ni] == null) {
						tables[ni] = engine.table(ni).clone();
					}
					writeRow(tables[ni], plan.nodes.get(ni).getStatesSize(), plan.rowAt.get(i)[1],
							plan.credal.get(i).vertex(pick[i]));
				}
				double[] m = engine.masses(tables);
				double total = sum(m);
				for (int x = 0; x < states; x++) {
					double p = m[x] / total;
					lower[x] = Math.min(lower[x], p);
					upper[x] = Math.max(upper[x], p);
				}
				// next combination (an odometer over the vertex choices)
				more = false;
				for (int i = 0; i < pick.length; i++) {
					if (++pick[i] < plan.credal.get(i).vertexCount()) {
						more = true;
						break;
					}
					pick[i] = 0;
				}
			}
		} else {
			method = BoundsResult.Method.OUTER;
			double[][] bounds = outerBounds(massLow, engine.masses(endTables(engine, plan.rowAt, plan.credal, true)));
			lower = bounds[0];
			upper = bounds[1];
		}
		return new BoundsResult(query, lower, upper, method, plan.combinations, plan.used, plan.dropped);
	}

	/**
	 * The outer bound from the unnormalised masses at the low-end and the high-end tables:
	 * {@code lower(x) = L(x) / (L(x) + U(not x))} and {@code upper(x) = U(x) / (U(x) + L(not x))}, each
	 * widened by {@link #OUTER_WIDENING} and clipped to [0, 1]. The ratio a / (a + b) rises with a and
	 * falls with b, so the smallest a is paired with the largest b, and the other way round.
	 *
	 * @param massLow  P(x, e) for every state x at the low-end tables
	 * @param massHigh P(x, e) for every state x at the high-end tables
	 * @return {lower per state, upper per state}
	 */
	static double[][] outerBounds(double[] massLow, double[] massHigh) {
		int states = massLow.length;
		double totalLow = sum(massLow);
		double totalHigh = sum(massHigh);
		double[] lower = new double[states];
		double[] upper = new double[states];
		for (int x = 0; x < states; x++) {
			double lowNotX = totalLow - massLow[x];
			double highNotX = totalHigh - massHigh[x];
			double denLow = massLow[x] + highNotX;
			double denHigh = massHigh[x] + lowNotX;
			lower[x] = Math.max(0.0, (denLow > 0 ? massLow[x] / denLow : 0.0) - OUTER_WIDENING);
			upper[x] = Math.min(1.0, (denHigh > 0 ? massHigh[x] / denHigh : 1.0) + OUTER_WIDENING);
		}
		return new double[][] { lower, upper };
	}

	/**
	 * The unnormalised masses P(x, e) at the low-end and at the high-end tables, for the test suite:
	 * the two inputs of {@link #outerBounds}.
	 *
	 * @return {massLow, massHigh}
	 */
	static double[][] endMasses(ProbabilisticNetwork net, ProbabilisticNode query,
			Map<ProbabilisticNode, Integer> evidence, RowRanges ranges) {
		Plan plan = plan(net, query, evidence, ranges, true);
		return new double[][] { plan.engine.masses(endTables(plan.engine, plan.rowAt, plan.credal, false)),
				plan.engine.masses(endTables(plan.engine, plan.rowAt, plan.credal, true)) };
	}

	/** What a request needs before any number is computed: the engine and the ranged rows that matter. */
	private static final class Plan {
		List<ProbabilisticNode> nodes;
		MassEngine engine;
		List<RowRanges.RangedRow> used = new ArrayList<RowRanges.RangedRow>();
		List<RowRanges.RangedRow> dropped = new ArrayList<RowRanges.RangedRow>();
		/** {node index, row} of every used ranged row. */
		List<int[]> rowAt = new ArrayList<int[]>();
		List<CredalRow> credal = new ArrayList<CredalRow>();
		long combinations = 1;
	}

	/** Validates the request, finds the tables that matter and builds the engine and the credal rows. */
	private static Plan plan(ProbabilisticNetwork net, ProbabilisticNode query,
			Map<ProbabilisticNode, Integer> evidence, RowRanges ranges, boolean dropIrrelevant) {
		if (ranges == null) {
			ranges = RowRanges.none();
		}
		if (evidence == null) {
			evidence = new LinkedHashMap<ProbabilisticNode, Integer>();
		}
		Plan plan = new Plan();
		// the nodes, all of them chance nodes
		List<ProbabilisticNode> nodes = new ArrayList<ProbabilisticNode>();
		Map<ProbabilisticNode, Integer> index = new IdentityHashMap<ProbabilisticNode, Integer>();
		for (Node n : net.getNodes()) {
			if (!(n instanceof ProbabilisticNode) || n.getType() != Node.PROBABILISTIC_NODE_TYPE) {
				throw new BoundsRefusedException(BoundsRefusedException.Reason.UNSUPPORTED_NODE,
						n.getName() + " is not a chance node: interval answers are for Bayesian networks only");
			}
			index.put((ProbabilisticNode) n, nodes.size());
			nodes.add((ProbabilisticNode) n);
		}
		plan.nodes = nodes;
		Integer q = index.get(query);
		if (q == null) {
			throw new BoundsRefusedException(BoundsRefusedException.Reason.BAD_ARGUMENT,
					"the query node is not in the network");
		}
		int[] observed = new int[nodes.size()];
		java.util.Arrays.fill(observed, -1);
		for (Map.Entry<ProbabilisticNode, Integer> e : evidence.entrySet()) {
			Integer i = index.get(e.getKey());
			if (i == null) {
				throw new BoundsRefusedException(BoundsRefusedException.Reason.BAD_ARGUMENT,
						"the evidence names a node that is not in the network");
			}
			if (i.intValue() == q.intValue()) {
				throw new BoundsRefusedException(BoundsRefusedException.Reason.BAD_ARGUMENT,
						"the query node " + query.getName() + " has evidence: ask about another node");
			}
			int s = e.getValue();
			if (s < 0 || s >= e.getKey().getStatesSize()) {
				throw new BoundsRefusedException(BoundsRefusedException.Reason.BAD_ARGUMENT,
						"state " + s + " is outside the states of " + e.getKey().getName());
			}
			observed[i] = s;
		}
		// every ranged row must belong to a node of this network and make a non-empty set
		List<RowRanges.RangedRow> allRows = ranges.rows();
		for (RowRanges.RangedRow r : allRows) {
			if (!index.containsKey(r.getNode())) {
				throw new BoundsRefusedException(BoundsRefusedException.Reason.BAD_ARGUMENT,
						"a range names " + r.getNode().getName() + ", which is not in the network");
			}
		}

		// which tables can change the answer
		boolean[] kept = new boolean[nodes.size()];
		if (dropIrrelevant) {
			requisite(nodes, index, q, observed, kept);
		} else {
			java.util.Arrays.fill(kept, true);
		}
		plan.engine = new MassEngine(nodes, q, observed, kept);

		for (RowRanges.RangedRow r : allRows) {
			int ni = index.get(r.getNode());
			// build the set first: an empty one is refused even if the table would be left out
			CredalRow c = new CredalRow(pointRow(plan.engine, r.getNode(), ni, r.getRow()),
					ranges.get(r.getNode(), r.getRow()), r.toString());
			if (!kept[ni]) {
				plan.dropped.add(r);
				continue;
			}
			plan.used.add(r);
			plan.rowAt.add(new int[] { ni, r.getRow() });
			plan.credal.add(c);
			// a one-vertex set is a point and multiplies the combinations by 1
			plan.combinations = saturatingMultiply(plan.combinations, c.vertexCount());
		}
		checkFindingsLeftOut(nodes, index, q, observed, kept, allRows, ranges, plan.engine);
		return plan;
	}

	/**
	 * Refuses findings whose probability may be 0 because of tables that are left out of the calculation (issue #4626).
	 * The probability of the evidence depends on the tables of the observed nodes and of their ancestors, and on no
	 * other. When one of those is left out, the check on the kept tables doesn't see it, so this one is made over all of
	 * them.
	 */
	private static void checkFindingsLeftOut(List<ProbabilisticNode> nodes, Map<ProbabilisticNode, Integer> index, int query,
			int[] observed, boolean[] kept, List<RowRanges.RangedRow> rows, RowRanges ranges, MassEngine reduced) {
		boolean[] behind = new boolean[nodes.size()]; // the observed nodes and their ancestors
		java.util.ArrayDeque<Integer> pending = new java.util.ArrayDeque<Integer>();
		for (int i = 0; i < observed.length; i++) {
			if (observed[i] >= 0) {
				pending.add(i);
			}
		}
		boolean leftOut = false;
		while (!pending.isEmpty()) {
			int v = pending.poll();
			if (!behind[v]) {
				behind[v] = true;
				leftOut |= !kept[v];
				for (int p = 1; p < reduced.scope(v).length; p++) {
					pending.add(reduced.scope(v)[p]);
				}
			}
		}
		if (!leftOut) {
			return;
		}
		MassEngine engine = new MassEngine(nodes, query, observed, behind);
		List<int[]> rowAt = new ArrayList<int[]>();
		List<CredalRow> credal = new ArrayList<CredalRow>();
		for (RowRanges.RangedRow r : rows) {
			int ni = index.get(r.getNode());
			if (behind[ni]) {
				rowAt.add(new int[] { ni, r.getRow() });
				credal.add(new CredalRow(pointRow(engine, r.getNode(), ni, r.getRow()),
						ranges.get(r.getNode(), r.getRow()), r.toString()));
			}
		}
		if (!possibleAtEveryVertex(engine, rowAt, credal, kept)) {
			throw new BoundsRefusedException(BoundsRefusedException.Reason.EVIDENCE_PROBABILITY_ZERO,
					credal.isEmpty() ? "the evidence has probability zero: these findings can't all be true in this network"
							: "the evidence has probability zero under some tables in the ranges: narrow the ranges, "
									+ "or use point tables for the rows the evidence depends on");
		}
	}

	/**
	 * Whether the evidence is possible whatever vertex each left-out ranged row is at, with the kept ones at their lows.
	 * Only which entries are above 0 matters, and it is asked as possible or not: with many findings their probability
	 * itself rounds to 0.
	 */
	private static boolean possibleAtEveryVertex(MassEngine engine, List<int[]> rowAt, List<CredalRow> credal,
			boolean[] kept) {
		double[][] tables = new double[engine.nodeCount()][];
		// enough, and quick: possible with every entry that can be 0 taken as 0
		for (int i = 0; i < credal.size(); i++) {
			writeMarks(engine, tables, rowAt.get(i), marks(credal.get(i).entryLow()));
		}
		if (engine.possible(tables)) {
			return true;
		}
		// but no table need have all those zeros at once: try each row's vertices
		List<List<double[]>> choices = new ArrayList<List<double[]>>();
		long combinations = 1;
		for (int i = 0; i < credal.size(); i++) {
			CredalRow row = credal.get(i);
			List<double[]> choice = new ArrayList<double[]>();
			if (kept[rowAt.get(i)[0]]) {
				choice.add(marks(row.entryLow())); // the check on the kept tables asks the same of it
			}
			for (int v = 0; choice.isEmpty() || !kept[rowAt.get(i)[0]] && v < row.vertexCount(); v++) {
				double[] marks = marks(row.vertex(v));
				if (choice.stream().noneMatch(other -> java.util.Arrays.equals(other, marks))) {
					choice.add(marks);
				}
			}
			choices.add(choice);
			combinations = saturatingMultiply(combinations, choice.size());
		}
		if (combinations > DEFAULT_MAX_VERTEX_COMBINATIONS) {
			return false;
		}
		int[] pick = new int[credal.size()];
		while (true) {
			for (int i = 0; i < pick.length; i++) {
				writeMarks(engine, tables, rowAt.get(i), choices.get(i).get(pick[i]));
			}
			if (!engine.possible(tables)) {
				return false;
			}
			int i = 0;
			while (i < pick.length && ++pick[i] == choices.get(i).size()) {
				pick[i++] = 0;
			}
			if (i == pick.length) {
				return true;
			}
		}
	}

	/** 1 where a ranged row's entry is above 0 and 0 where it isn't; what rounding leaves of 0 counts as 0. */
	private static double[] marks(double[] row) {
		double[] marks = new double[row.length];
		for (int k = 0; k < row.length; k++) {
			marks[k] = row[k] > 1e-12 ? 1 : 0;
		}
		return marks;
	}

	private static void writeMarks(MassEngine engine, double[][] tables, int[] rowAt, double[] marks) {
		if (tables[rowAt[0]] == null) {
			tables[rowAt[0]] = engine.table(rowAt[0]).clone();
		}
		writeRow(tables[rowAt[0]], engine.states(rowAt[0]), rowAt[1], marks);
	}

	/** The ordinary posterior of every state of the query node, from the junction tree on a copy. */
	private static double[] ordinaryPosterior(ProbabilisticNetwork net, ProbabilisticNode query,
			Map<ProbabilisticNode, Integer> evidence) {
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm();
		ProbabilisticNetwork copy = algorithm.cloneProbabilisticNetwork(net);
		algorithm.setNetwork(copy);
		algorithm.run();
		for (Map.Entry<ProbabilisticNode, Integer> e : evidence.entrySet()) {
			((ProbabilisticNode) copy.getNode(e.getKey().getName())).addFinding(e.getValue());
		}
		algorithm.propagate();
		ProbabilisticNode q = (ProbabilisticNode) copy.getNode(query.getName());
		double[] out = new double[q.getStatesSize()];
		for (int i = 0; i < out.length; i++) {
			out[i] = q.getMarginalAt(i);
		}
		return out;
	}

	/** The end tables: each ranged row's entries at their smallest (or largest) value; other rows as they are. */
	private static double[][] endTables(MassEngine engine, List<int[]> rowAt, List<CredalRow> credal, boolean high) {
		double[][] tables = new double[engine.nodeCount()][];
		for (int i = 0; i < credal.size(); i++) {
			int ni = rowAt.get(i)[0];
			if (tables[ni] == null) {
				tables[ni] = engine.table(ni).clone();
			}
			writeRow(tables[ni], engine.states(ni), rowAt.get(i)[1],
					high ? credal.get(i).entryHigh() : credal.get(i).entryLow());
		}
		return tables;
	}

	/** Writes a row (one value per state of the node) into a table: the row's cells are consecutive. */
	private static void writeRow(double[] table, int states, int row, double[] values) {
		System.arraycopy(values, 0, table, row * states, states);
	}

	/** True if every ranged row (each has one vertex here) equals the table's own row to 1e-6. */
	private static boolean singleVerticesAreTheTablesOwn(MassEngine engine, List<int[]> rowAt, List<CredalRow> credal) {
		for (int i = 0; i < credal.size(); i++) {
			int ni = rowAt.get(i)[0];
			int states = engine.states(ni);
			for (int k = 0; k < states; k++) {
				if (Math.abs(credal.get(i).vertex(0)[k] - engine.table(ni)[rowAt.get(i)[1] * states + k]) > 1e-6) {
					return false;
				}
			}
		}
		return true;
	}

	private static double[] pointRow(MassEngine engine, ProbabilisticNode node, int ni, int row) {
		int states = node.getStatesSize();
		double[] out = new double[states];
		System.arraycopy(engine.table(ni), row * states, out, 0, states);
		return out;
	}

	private static double sum(double[] a) {
		double s = 0;
		for (double v : a) {
			s += v;
		}
		return s;
	}

	private static long saturatingMultiply(long a, long b) {
		return a > Long.MAX_VALUE / b ? Long.MAX_VALUE : a * b;
	}

	/**
	 * Bayes-Ball (Shachter 1998): marks in {@code kept} the nodes whose tables are requisite for
	 * P(query | observed), which are the nodes whose top the ball marks. The other tables (a barren node,
	 * or one cut off from the query by the evidence) cannot change the answer. A table that sums to 1 in
	 * every row can be left out of the sum without changing it; the rows of a credal set do too.
	 */
	private static void requisite(List<ProbabilisticNode> nodes, Map<ProbabilisticNode, Integer> index, int query,
			int[] observed, boolean[] kept) {
		int n = nodes.size();
		List<List<Integer>> parents = new ArrayList<List<Integer>>();
		List<List<Integer>> children = new ArrayList<List<Integer>>();
		for (int i = 0; i < n; i++) {
			parents.add(new ArrayList<Integer>());
			children.add(new ArrayList<Integer>());
		}
		for (int i = 0; i < n; i++) {
			PotentialTable t = nodes.get(i).getProbabilityFunction();
			for (int v = 1; v < t.variableCount(); v++) {
				int p = index.get(t.getVariableAt(v));
				parents.get(i).add(p);
				children.get(p).add(i);
			}
		}
		boolean[] onTop = new boolean[n];
		boolean[] onBottom = new boolean[n];
		// each pending visit: {node, 1 if the ball came from a child, 0 if from a parent}
		java.util.ArrayDeque<int[]> pending = new java.util.ArrayDeque<int[]>();
		pending.add(new int[] { query, 1 });
		while (!pending.isEmpty()) {
			int[] visit = pending.poll();
			int v = visit[0];
			boolean fromChild = visit[1] == 1;
			boolean isObserved = observed[v] >= 0;
			if (!isObserved && fromChild) {
				// an unobserved node asked by a child: its parents and its children matter
				if (!onTop[v]) {
					onTop[v] = true;
					for (int p : parents.get(v)) {
						pending.add(new int[] { p, 1 });
					}
				}
				if (!onBottom[v]) {
					onBottom[v] = true;
					for (int c : children.get(v)) {
						pending.add(new int[] { c, 0 });
					}
				}
			}
			if (!fromChild) {
				if (isObserved) {
					// an observed node reached from a parent is a likelihood: its table matters
					if (!onTop[v]) {
						onTop[v] = true;
						for (int p : parents.get(v)) {
							pending.add(new int[] { p, 1 });
						}
					}
				} else if (!onBottom[v]) {
					// an unobserved node reached from a parent passes the ball on to its children
					onBottom[v] = true;
					for (int c : children.get(v)) {
						pending.add(new int[] { c, 0 });
					}
				}
			}
		}
		// the tables of the nodes marked on top are the requisite ones; the query's own is always kept
		for (int i = 0; i < n; i++) {
			kept[i] = onTop[i];
		}
		kept[query] = true;
	}
}
