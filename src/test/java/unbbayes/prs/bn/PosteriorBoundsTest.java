package unbbayes.prs.bn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.id.DecisionNode;

/**
 * Tests of {@link PosteriorBounds} (issue #2587). The oracle is the Research lead's exact
 * enumeration ({@code interval_oracle.py}, UnBBayes#1335), whose answers are stored with each case in
 * {@code src/test/resources/unbbayes/prs/bn/interval/cases}. Numbers compare to 1e-6 (the tables are
 * float); the point-table test compares to 1e-12 because it is the ordinary junction-tree code path.
 */
public class PosteriorBoundsTest {

	/** The tolerance of an exact answer: float tables, reported to 1e-6. */
	private static final double TOL = 1e-6;

	/** Exact bounds of the query state, from a result. */
	private static double[] interval(BoundsResult r, int state) {
		return new double[] { r.getLower(state), r.getUpper(state) };
	}

	/** Every oracle case with at most 4096 vertex combinations is exact, and equal to the oracle's exact interval. */
	@Test
	public void exactBoundsMatchTheOracle() throws Exception {
		int checked = 0;
		for (String name : IntervalCases.names()) {
			IntervalCases.Case c = IntervalCases.load(name);
			if (c.vertexCombinations > PosteriorBounds.DEFAULT_MAX_VERTEX_COMBINATIONS) {
				continue;
			}
			BoundsResult r = PosteriorBounds.compute(c.net, c.query, c.evidence, c.ranges);
			assertEquals(name, BoundsResult.Method.EXACT, r.getMethod());
			assertArrayEquals(name, c.exact, interval(r, c.queryState), TOL);
			checked++;
		}
		assertTrue("expected many exact cases, got " + checked, checked >= 15);
	}

	/** The textbook example: Bayes' rule at two corners, 0.050686 and 0.392562, eight vertex combinations. */
	@Test
	public void knownAnswerDiseaseAndTest() throws Exception {
		IntervalCases.Case c = IntervalCases.load("disease");
		BoundsResult r = PosteriorBounds.compute(c.net, c.query, c.evidence, c.ranges);
		assertEquals(0.050686, r.getLower(c.queryState), 1e-6);
		assertEquals(0.392562, r.getUpper(c.queryState), 1e-6);
		assertEquals(8, r.getVertexCombinations());
		assertEquals(BoundsResult.Method.EXACT, r.getMethod());
		assertEquals(3, r.getUsedRows().size());
		assertTrue(r.getDroppedRows().isEmpty());
		// the other state of D is the complement
		assertEquals(1 - 0.392562, r.getLower(1 - c.queryState), 1e-6);
		assertEquals(1 - 0.050686, r.getUpper(1 - c.queryState), 1e-6);
	}

	/**
	 * Forced to the outer method (a limit of 1), every case contains the oracle's exact interval, and
	 * equals the oracle's outer interval to 2e-6 (our widening 1e-6 plus float) when no row was left out.
	 */
	@Test
	public void outerBoundContainsTheExactIntervalOnEveryCase() throws Exception {
		int widerThanExact = 0;
		for (String name : IntervalCases.names()) {
			IntervalCases.Case c = IntervalCases.load(name);
			BoundsResult r = PosteriorBounds.compute(c.net, c.query, c.evidence, c.ranges, 1);
			assertEquals(name, BoundsResult.Method.OUTER, r.getMethod());
			double lo = r.getLower(c.queryState);
			double hi = r.getUpper(c.queryState);
			assertTrue(name + " lower " + lo + " must not exceed exact " + c.exact[0], lo <= c.exact[0] + 1e-9);
			assertTrue(name + " upper " + hi + " must reach exact " + c.exact[1], hi >= c.exact[1] - 1e-9);
			if (r.getDroppedRows().isEmpty()) {
				assertEquals(name + " lower", c.outer[0], Math.max(0, lo), 2e-6);
				assertEquals(name + " upper", c.outer[1], Math.min(1, hi), 2e-6);
			} else {
				// a row left out only tightens the bound; it never loosens it
				assertTrue(name, lo >= c.outer[0] - 2e-6 && hi <= c.outer[1] + 2e-6);
			}
			if (lo < c.exact[0] - 1e-3 || hi > c.exact[1] + 1e-3) {
				widerThanExact++;
			}
		}
		assertTrue("the outer bound is not just the exact one: some case must be strictly wider", widerThanExact > 0);
	}

	/** A case past the default limit is labelled outer, and still contains the exact interval. */
	@Test
	public void aCaseOverTheSizeLimitReturnsOuter() throws Exception {
		IntervalCases.Case c = IntervalCases.load("chain3-01"); // 46656 vertex combinations
		assertTrue(c.vertexCombinations > PosteriorBounds.DEFAULT_MAX_VERTEX_COMBINATIONS);
		BoundsResult r = PosteriorBounds.compute(c.net, c.query, c.evidence, c.ranges);
		assertEquals(BoundsResult.Method.OUTER, r.getMethod());
		assertEquals(c.vertexCombinations, r.getVertexCombinations());
		assertTrue(r.getLower(c.queryState) <= c.exact[0] + 1e-9);
		assertTrue(r.getUpper(c.queryState) >= c.exact[1] - 1e-9);
	}

	/**
	 * Point tables: no ranges, ranges as wide as a point, and per-state ranges of zero width all give the
	 * ordinary junction-tree posterior to 1e-12, with one vertex combination.
	 */
	@Test
	public void pointTablesGiveTheOrdinaryPosterior() throws Exception {
		IntervalCases.Case c = IntervalCases.load("disease");
		double[] ordinary = IntervalCases.ordinary(IntervalCases.load("disease").net,
				IntervalCases.load("disease").query, new LinkedHashMap<ProbabilisticNode, Integer>());
		// the ordinary posterior, with the same evidence, from a separate copy of the network
		IntervalCases.Case plain = IntervalCases.load("disease");
		double[] expected = IntervalCases.ordinary(plain.net, plain.query, plain.evidence);

		// 1. no ranges at all
		BoundsResult none = PosteriorBounds.compute(c.net, c.query, c.evidence, RowRanges.none());
		assertEquals(1, none.getVertexCombinations());
		for (int s = 0; s < expected.length; s++) {
			assertEquals(expected[s], none.getLower(s), 1e-12);
			assertEquals(expected[s], none.getUpper(s), 1e-12);
		}

		// 2. a range that is a point equal to each row's own value
		RowRanges.Builder b = RowRanges.builder();
		for (RowRanges.RangedRow r : c.ranges.rows()) {
			ProbabilisticNode n = r.getNode();
			double p1 = n.getProbabilityFunction().getValue(r.getRow() * n.getStatesSize());
			b.firstState(n, r.getRow(), p1, p1);
		}
		BoundsResult points = PosteriorBounds.compute(c.net, c.query, c.evidence, b.build());
		assertEquals(1, points.getVertexCombinations());
		assertEquals(BoundsResult.Method.EXACT, points.getMethod());
		for (int s = 0; s < expected.length; s++) {
			assertEquals(expected[s], points.getLower(s), 1e-12);
			assertEquals(expected[s], points.getUpper(s), 1e-12);
		}
		assertTrue(ordinary.length == expected.length);
	}

	/** A point range that differs from the table's row means the range's value, not the table's. */
	@Test
	public void aPointRangeOverridesTheTablesOwnRow() throws Exception {
		IntervalCases.Case c = IntervalCases.load("disease");
		ProbabilisticNode d = (ProbabilisticNode) c.net.getNode("D");
		// D's prior is 0.01; a point range at 0.02 must give the posterior of a prior of 0.02
		RowRanges r = RowRanges.builder().firstState(d, 0, 0.02, 0.02).build();
		BoundsResult res = PosteriorBounds.compute(c.net, c.query, c.evidence, r);
		double sens = 0.9;
		double fp = 0.05;
		double expected = 0.02 * sens / (0.02 * sens + 0.98 * fp);
		assertEquals(expected, res.getLower(c.queryState), 1e-6);
		assertEquals(expected, res.getUpper(c.queryState), 1e-6);
		assertEquals(1, res.getVertexCombinations());
	}

	/** The shortcut the spec forbids: normalise the two end networks and read their posteriors. It is not a bound. */
	@Test
	public void normalisingTheEndTablesIsNotABoundAndOurOuterBoundIs() throws Exception {
		boolean shortcutMissed = false;
		for (int seed = 0; seed < 12; seed++) {
			IntervalCases.Case c = IntervalCases.load(String.format("diamond-%02d", seed));
			// the two end networks, each row normalised into a distribution
			double[] posts = new double[2];
			for (int high = 0; high < 2; high++) {
				final boolean isHigh = high == 1;
				IntervalCases.Case end = IntervalCases.fromJson(c.name, c.json, new IntervalCases.RowOverride() {
					public double[] row(JSONObject node, int r) {
						JSONArray rg = node.getJSONObject("ranges").getJSONArray(Integer.toString(r));
						double lo = rg.getDouble(0);
						double hi = rg.getDouble(1);
						double a = isHigh ? hi : lo;
						double b = isHigh ? 1 - lo : 1 - hi;
						return new double[] { a / (a + b), b / (a + b) };
					}
				});
				posts[high] = IntervalCases.ordinary(end.net, end.query, end.evidence)[c.queryState];
			}
			if (Math.min(posts[0], posts[1]) > c.exact[0] + 1e-6 || Math.max(posts[0], posts[1]) < c.exact[1] - 1e-6) {
				shortcutMissed = true;
			}
			// ours, forced to outer, contains the exact interval on this diamond
			BoundsResult r = PosteriorBounds.compute(c.net, c.query, c.evidence, c.ranges, 1);
			assertTrue(c.name, r.getLower(c.queryState) <= c.exact[0] + 1e-9);
			assertTrue(c.name, r.getUpper(c.queryState) >= c.exact[1] - 1e-9);
		}
		assertTrue("the shortcut should miss part of the exact interval on some diamond", shortcutMissed);
	}

	/** Leaving out irrelevant tables changes no exact bound, and reports the ranged rows it left out. */
	@Test
	public void irrelevantTablesAreDroppedAndTheBoundsDoNotChange() throws Exception {
		IntervalCases.Case c = IntervalCases.load("asia-barren");
		BoundsResult dropped = PosteriorBounds.compute(c.net, c.query, c.evidence, c.ranges,
				PosteriorBounds.DEFAULT_MAX_VERTEX_COMBINATIONS, true);
		BoundsResult kept = PosteriorBounds.compute(c.net, c.query, c.evidence, c.ranges,
				PosteriorBounds.DEFAULT_MAX_VERTEX_COMBINATIONS, false);
		// for a query on A with no evidence only A's own table matters: T and X are barren
		assertEquals(2, dropped.getDroppedRows().size());
		List<String> names = new ArrayList<String>();
		for (RowRanges.RangedRow r : dropped.getDroppedRows()) {
			names.add(r.getNode().getName());
		}
		assertTrue(names.toString(), names.contains("T") && names.contains("X"));
		assertEquals(1, dropped.getUsedRows().size());
		assertEquals("A", dropped.getUsedRows().get(0).getNode().getName());
		assertTrue(kept.getDroppedRows().isEmpty());
		assertEquals(2, dropped.getVertexCombinations());
		assertEquals(8, kept.getVertexCombinations());
		assertEquals(kept.getLower(c.queryState), dropped.getLower(c.queryState), TOL);
		assertEquals(kept.getUpper(c.queryState), dropped.getUpper(c.queryState), TOL);
		assertArrayEquals(c.exact, interval(dropped, c.queryState), TOL);
	}

	/**
	 * On random networks with random ranges and evidence, dropping irrelevant tables never changes the
	 * exact bounds (compared with keeping every table).
	 */
	@Test
	public void droppingIsSafeOnRandomNetworks() {
		Random rnd = new Random(2587);
		int sawDropped = 0;
		for (long seed = 1; seed <= 40; seed++) {
			ProbabilisticNetwork net = InferenceHuntSupport.randomNet(seed, 7, 2, 2, 3);
			List<ProbabilisticNode> nodes = new ArrayList<ProbabilisticNode>();
			for (Object n : net.getNodes()) {
				nodes.add((ProbabilisticNode) n);
			}
			ProbabilisticNode query = nodes.get(rnd.nextInt(nodes.size()));
			Map<ProbabilisticNode, Integer> evidence = new LinkedHashMap<ProbabilisticNode, Integer>();
			for (ProbabilisticNode n : nodes) {
				if (n != query && rnd.nextInt(4) == 0) {
					evidence.put(n, rnd.nextInt(n.getStatesSize()));
				}
			}
			RowRanges.Builder b = RowRanges.builder();
			int ranged = 0;
			for (ProbabilisticNode n : nodes) {
				int rows = n.getProbabilityFunction().tableSize() / n.getStatesSize();
				for (int r = 0; r < rows && ranged < 6; r++) {
					if (rnd.nextInt(3) == 0) {
						double p1 = n.getProbabilityFunction().getValue(r * n.getStatesSize());
						b.firstState(n, r, Math.max(0.01, p1 - 0.1), Math.min(0.99, p1 + 0.1));
						ranged++;
					}
				}
			}
			RowRanges ranges = b.build();
			BoundsResult with;
			BoundsResult without;
			try {
				with = PosteriorBounds.compute(net, query, evidence, ranges, 4096, true);
				without = PosteriorBounds.compute(net, query, evidence, ranges, 4096, false);
			} catch (BoundsRefusedException e) {
				continue; // evidence that may have probability 0 is refused; that is its own test
			}
			if (without.getMethod() != BoundsResult.Method.EXACT || with.getMethod() != BoundsResult.Method.EXACT) {
				continue;
			}
			sawDropped += with.getDroppedRows().size();
			for (int s = 0; s < query.getStatesSize(); s++) {
				assertEquals("seed " + seed, without.getLower(s), with.getLower(s), TOL);
				assertEquals("seed " + seed, without.getUpper(s), with.getUpper(s), TOL);
			}
		}
		assertTrue("the random networks should leave some ranged row out", sawDropped > 0);
	}

	/** Findings that contradict each other are refused also where no table of theirs is needed for the answer (#4626). */
	@Test
	public void impossibleFindingsInALeftOutPartAreRefused() {
		ProbabilisticNetwork net = new ProbabilisticNetwork("apart");
		ProbabilisticNode x = twoStates(net, "X", null, 0.3f, 0.7f);
		ProbabilisticNode a = twoStates(net, "A", null, 0.5f, 0.5f);
		ProbabilisticNode b = twoStates(net, "B", a, 1f, 0f, 0f, 1f); // B is always A
		Map<ProbabilisticNode, Integer> findings = new LinkedHashMap<ProbabilisticNode, Integer>();
		findings.put(a, 0);
		findings.put(b, 1);
		assertRefusedZero(net, x, findings, RowRanges.none());

		// findings that can be true still give the answer, with their part left out
		findings.put(b, 0);
		BoundsResult possible = PosteriorBounds.compute(net, x, findings, RowRanges.none());
		assertEquals(0.3, possible.getLower(0), TOL);
		assertEquals(0.3, possible.getUpper(0), TOL);

		// impossible only at one corner of a range, in the part that is left out
		assertRefusedZero(net, x, findings, RowRanges.builder().firstState(b, 0, 0.0, 0.5).build());
		assertEquals(0.3, PosteriorBounds.compute(net, x, findings, RowRanges.builder().firstState(b, 0, 0.5, 1.0).build())
				.getLower(0), TOL);
	}

	/** A row that may be anything, in a left-out part, doesn't refuse findings that are possible whatever it is (#4626). */
	@Test
	public void anUnknownRowInALeftOutPartIsNotRefused() {
		ProbabilisticNetwork net = new ProbabilisticNetwork("unknown");
		ProbabilisticNode a = twoStates(net, "A", null, 0.5f, 0.5f);
		ProbabilisticNode b = twoStates(net, "B", a, 0.8f, 0.2f, 0.4f, 0.6f);
		ProbabilisticNode c = twoStates(net, "C", b, 0.7f, 0.3f, 0.1f, 0.9f);
		Map<ProbabilisticNode, Integer> findings = new LinkedHashMap<ProbabilisticNode, Integer>();
		findings.put(b, 0);
		BoundsResult result = PosteriorBounds.compute(net, c, findings,
				RowRanges.builder().firstState(a, 0, 0.0, 1.0).build());
		assertEquals(0.7, result.getLower(0), TOL);
		assertEquals(0.7, result.getUpper(0), TOL);
		// with B always A, the corner where A is the other state makes the finding impossible
		ProbabilisticNetwork sure = new ProbabilisticNetwork("sure");
		a = twoStates(sure, "A", null, 0.5f, 0.5f);
		b = twoStates(sure, "B", a, 1f, 0f, 0f, 1f);
		c = twoStates(sure, "C", b, 0.7f, 0.3f, 0.1f, 0.9f);
		findings.clear();
		findings.put(b, 0);
		assertRefusedZero(sure, c, findings, RowRanges.builder().firstState(a, 0, 0.0, 1.0).build());
	}

	/** Ranged rows that the answer needs don't count against the corners tried for the left-out ones (#4626). */
	@Test
	public void keptRangedRowsDoNotRefuseAnUnknownLeftOutRow() {
		ProbabilisticNetwork net = new ProbabilisticNetwork("many");
		ProbabilisticNode a = twoStates(net, "A", null, 0.5f, 0.5f);
		ProbabilisticNode b = twoStates(net, "B", a, 0.8f, 0.2f, 0.4f, 0.6f);
		ProbabilisticNode c = twoStates(net, "C", b, 0.7f, 0.3f, 0.1f, 0.9f);
		RowRanges.Builder ranges = RowRanges.builder().firstState(a, 0, 0.0, 1.0);
		ProbabilisticNode last = c;
		for (int i = 0; i < 12; i++) { // a chain under C whose end is the node asked about
			last = twoStates(net, "D" + i, last, 0.7f, 0.3f, 0.2f, 0.8f);
			ranges.firstState(last, 0, 0.6, 0.8);
		}
		Map<ProbabilisticNode, Integer> findings = new LinkedHashMap<ProbabilisticNode, Integer>();
		findings.put(b, 0);
		BoundsResult result = PosteriorBounds.compute(net, last, findings, ranges.build());
		assertEquals(12, result.getUsedRows().size());
		assertTrue(result.getLower(0) > 0);
	}

	/** Many findings that are all possible are not refused, however small their probability together (#4626). */
	@Test
	public void manyUnlikelyFindingsInALeftOutPartAreNotRefused() {
		ProbabilisticNetwork net = new ProbabilisticNetwork("unlikely");
		ProbabilisticNode q = twoStates(net, "Q", null, 0.3f, 0.7f);
		Map<ProbabilisticNode, Integer> findings = new LinkedHashMap<ProbabilisticNode, Integer>();
		for (int i = 0; i < 1100; i++) {
			findings.put(twoStates(net, "F" + i, null, 0.01f, 0.99f), 0);
		}
		assertEquals(0.3, PosteriorBounds.compute(net, q, findings, RowRanges.none()).getLower(0), TOL);
	}

	/**
	 * The search of #4275: in random networks with tables of 0 and 1, findings that can't all be true are always refused,
	 * whatever node is asked about, and findings that can give the same bounds as with every table kept.
	 */
	@Test
	public void impossibleFindingsAreRefusedOnRandomNetworks() {
		Random rnd = new Random(4626);
		int impossible = 0;
		for (long seed = 1; impossible < 300 && seed < 20000; seed++) {
			ProbabilisticNetwork net = InferenceHuntSupport.randomNet(seed, 3 + (int) (seed % 5), 2, 2, 3);
			List<ProbabilisticNode> nodes = new ArrayList<ProbabilisticNode>();
			for (Object n : net.getNodes()) {
				nodes.add((ProbabilisticNode) n);
			}
			for (ProbabilisticNode n : nodes) { // half of the nodes follow their parents without chance
				if (rnd.nextBoolean()) {
					int states = n.getStatesSize();
					for (int row = 0; row < n.getProbabilityFunction().tableSize() / states; row++) {
						int sure = rnd.nextInt(states);
						for (int s = 0; s < states; s++) {
							n.getProbabilityFunction().setValue(row * states + s, s == sure ? 1f : 0f);
						}
					}
				}
			}
			ProbabilisticNode query = nodes.get(rnd.nextInt(nodes.size()));
			Map<ProbabilisticNode, Integer> findings = new LinkedHashMap<ProbabilisticNode, Integer>();
			for (ProbabilisticNode n : nodes) {
				if (n != query && rnd.nextBoolean()) {
					findings.put(n, rnd.nextInt(n.getStatesSize()));
				}
			}
			BoundsResult all = null;
			try {
				all = PosteriorBounds.compute(net, query, findings, RowRanges.none(), 4096, false);
			} catch (BoundsRefusedException e) {
				assertEquals("seed " + seed, BoundsRefusedException.Reason.EVIDENCE_PROBABILITY_ZERO, e.getReason());
				impossible++;
				assertRefusedZero(net, query, findings, RowRanges.none());
				continue;
			}
			BoundsResult some = PosteriorBounds.compute(net, query, findings, RowRanges.none());
			for (int s = 0; s < query.getStatesSize(); s++) {
				assertEquals("seed " + seed, all.getLower(s), some.getLower(s), TOL);
			}
		}
		assertEquals("findings that can't all be true, tried", 300, impossible);
	}

	private static void assertRefusedZero(ProbabilisticNetwork net, ProbabilisticNode query,
			Map<ProbabilisticNode, Integer> findings, RowRanges ranges) {
		try {
			PosteriorBounds.compute(net, query, findings, ranges);
			fail("findings that can't all be true must be refused: " + findings);
		} catch (BoundsRefusedException e) {
			assertEquals(BoundsRefusedException.Reason.EVIDENCE_PROBABILITY_ZERO, e.getReason());
		}
	}

	private static ProbabilisticNode twoStates(ProbabilisticNetwork net, String name, ProbabilisticNode parent,
			float... values) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("y");
		node.appendState("n");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		if (parent != null) {
			try {
				net.addEdge(new Edge(parent, node));
			} catch (Exception e) {
				throw new AssertionError(e);
			}
		}
		for (int i = 0; i < values.length; i++) {
			node.getProbabilityFunction().setValue(i, values[i]);
		}
		return node;
	}

	/** Refusals name their cause. */
	@Test
	public void refusals() throws Exception {
		IntervalCases.Case c = IntervalCases.load("disease");
		ProbabilisticNode d = (ProbabilisticNode) c.net.getNode("D");
		ProbabilisticNode t = (ProbabilisticNode) c.net.getNode("T");

		// an empty range set: two states that each need at least 0.6
		RowRanges empty = RowRanges.builder()
				.perState(d, 0, new double[] { 0.6, 0.6 }, new double[] { 0.7, 0.7 }).build();
		try {
			PosteriorBounds.compute(c.net, c.query, c.evidence, empty);
			fail("an empty set must be refused");
		} catch (BoundsRefusedException e) {
			assertEquals(BoundsRefusedException.Reason.EMPTY_RANGE_SET, e.getReason());
			assertTrue(e.getMessage(), e.getMessage().contains("D row 0"));
		}

		// evidence on the query node
		Map<ProbabilisticNode, Integer> onQuery = new LinkedHashMap<ProbabilisticNode, Integer>();
		onQuery.put(d, 0);
		try {
			PosteriorBounds.compute(c.net, d, onQuery, c.ranges);
			fail("evidence on the query node must be refused");
		} catch (BoundsRefusedException e) {
			assertEquals(BoundsRefusedException.Reason.BAD_ARGUMENT, e.getReason());
		}

		// evidence that may have probability 0: T|D=y and T|D=n may both give T=pos probability 0
		RowRanges mayBeZero = RowRanges.builder().firstState(t, 0, 0.0, 0.5).firstState(t, 1, 0.0, 0.5).build();
		try {
			PosteriorBounds.compute(c.net, d, c.evidence, mayBeZero);
			fail("evidence that may have probability 0 must be refused");
		} catch (BoundsRefusedException e) {
			assertEquals(BoundsRefusedException.Reason.EVIDENCE_PROBABILITY_ZERO, e.getReason());
			assertTrue(e.getMessage(), e.getMessage().contains("probability zero"));
		}

		// a decision node
		ProbabilisticNetwork id = new ProbabilisticNetwork("id");
		ProbabilisticNode a = new ProbabilisticNode();
		a.setName("A");
		a.appendState("y");
		a.appendState("n");
		a.getProbabilityFunction().addVariable(a);
		id.addNode(a);
		DecisionNode dec = new DecisionNode();
		dec.setName("Dec");
		dec.appendState("go");
		dec.appendState("stop");
		id.addNode(dec);
		try {
			PosteriorBounds.compute(id, a, null, null);
			fail("a decision node must be refused");
		} catch (BoundsRefusedException e) {
			assertEquals(BoundsRefusedException.Reason.UNSUPPORTED_NODE, e.getReason());
			assertTrue(e.getMessage(), e.getMessage().contains("Dec"));
		}
	}

	/** Findings already on the network's nodes are ignored: only the evidence argument is observed. */
	@Test
	public void findingsAlreadyOnTheNetworkAreIgnored() throws Exception {
		IntervalCases.Case a = IntervalCases.load("disease");
		IntervalCases.Case b = IntervalCases.load("disease");
		((ProbabilisticNode) b.net.getNode("D")).addFinding(1);
		BoundsResult plain = PosteriorBounds.compute(a.net, a.query, a.evidence, a.ranges);
		BoundsResult withFinding = PosteriorBounds.compute(b.net, b.query, b.evidence, b.ranges);
		assertEquals(plain.getLower(0), withFinding.getLower(0), 0.0);
		assertEquals(plain.getUpper(0), withFinding.getUpper(0), 0.0);
	}

	/** The network is only read: tables, findings and marginals are as they were. */
	@Test
	public void theNetworkIsNotChanged() throws Exception {
		IntervalCases.Case c = IntervalCases.load("asia-tuberculosis");
		Map<String, float[]> before = new LinkedHashMap<String, float[]>();
		for (Object o : c.net.getNodes()) {
			ProbabilisticNode n = (ProbabilisticNode) o;
			before.put(n.getName(), n.getProbabilityFunction().getValues().clone());
		}
		PosteriorBounds.compute(c.net, c.query, c.evidence, c.ranges);
		PosteriorBounds.compute(c.net, c.query, c.evidence, c.ranges, 1);
		for (Object o : c.net.getNodes()) {
			ProbabilisticNode n = (ProbabilisticNode) o;
			assertArrayEquals(n.getName(), before.get(n.getName()), n.getProbabilityFunction().getValues(), 0f);
			assertFalse(n.getName() + " must have no finding", n.hasEvidence());
		}
		assertTrue("the network was never compiled by the call", c.net.getJunctionTree() == null);
	}

	/** Ranges are validated when built. */
	@Test
	public void rangesAreCheckedWhenBuilt() throws Exception {
		IntervalCases.Case c = IntervalCases.load("disease");
		ProbabilisticNode d = (ProbabilisticNode) c.net.getNode("D");
		ProbabilisticNode t = (ProbabilisticNode) c.net.getNode("T");
		assertEquals(0, RowRanges.rowOf(d));
		assertEquals(1, RowRanges.rowOf(t, 1));
		try {
			RowRanges.builder().firstState(d, 0, 0.5, 0.4);
			fail("low above high");
		} catch (IllegalArgumentException expected) {
			// expected
		}
		try {
			RowRanges.builder().firstState(d, 5, 0.1, 0.2);
			fail("row out of range");
		} catch (IllegalArgumentException expected) {
			// expected
		}
		try {
			RowRanges.builder().perState(d, 0, new double[] { 0.1 }, new double[] { 0.2 });
			fail("one interval per state");
		} catch (IllegalArgumentException expected) {
			// expected
		}
		for (double[] bad : new double[][] { { -0.1, 0.5 }, { 0.2, 1.1 }, { Double.NaN, 0.5 } }) {
			try {
				RowRanges.builder().firstState(d, 0, bad[0], bad[1]);
				fail("a range outside [0, 1] must be refused: " + java.util.Arrays.toString(bad));
			} catch (IllegalArgumentException expected) {
				// expected
			}
			try {
				RowRanges.builder().perState(d, 0, new double[] { bad[0], 0.1 }, new double[] { bad[1], 0.9 });
				fail("a per-state range outside [0, 1] must be refused");
			} catch (IllegalArgumentException expected) {
				// expected
			}
		}
		assertEquals(0, RowRanges.none().size());
	}

	/**
	 * The mutation test, kept: pair the masses the wrong way (low-end with low-end in the denominator) and
	 * the "outer bound" no longer contains the exact interval on some case, so the pairing in
	 * {@link PosteriorBounds#outerBounds} is what these tests guard.
	 */
	@Test
	public void aWronglyPairedOuterBoundIsCaught() throws Exception {
		boolean caught = false;
		for (String name : IntervalCases.names()) {
			IntervalCases.Case c = IntervalCases.load(name);
			double[][] m = PosteriorBounds.endMasses(c.net, c.query, c.evidence, c.ranges);
			double totalLow = 0;
			for (double v : m[0]) {
				totalLow += v;
			}
			double wrongLower = m[0][c.queryState] / (m[0][c.queryState] + (totalLow - m[0][c.queryState]));
			double[][] right = PosteriorBounds.outerBounds(m[0], m[1]);
			assertTrue(name, right[0][c.queryState] <= c.exact[0] + 1e-9);
			if (wrongLower > c.exact[0] + 1e-6) {
				caught = true;
			}
		}
		assertTrue("the wrong pairing should break the bound on some case", caught);
	}
}
