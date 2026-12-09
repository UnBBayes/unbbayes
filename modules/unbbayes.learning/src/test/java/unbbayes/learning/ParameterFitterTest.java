package unbbayes.learning;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Parameter learning on a fixed structure (issue #737): Dirichlet priors from a network's tables,
 * tables from aggregate counts, and EM for rows with missing values, on data sampled from Asia.
 */
public class ParameterFitterTest {

	private static final long SEED = 737L;

	private static float[] table(ProbabilisticNetwork net, String node) {
		return ((ProbabilisticNode) net.getNode(node)).getProbabilityFunction().getValues().clone();
	}

	/** A prior that is wrong on purpose: every column of every table reversed. */
	private static ProbabilisticNetwork reversedAsia() throws Exception {
		ProbabilisticNetwork prior = KnownNetworks.load("asia");
		for (Node node : prior.getNodes()) {
			PotentialTable t = ((ProbabilisticNode) node).getProbabilityFunction();
			int states = node.getStatesSize();
			float[] values = t.getValues().clone();
			for (int start = 0; start < values.length; start += states) {
				for (int k = 0; k < states; k++) {
					t.setValue(start + k, values[start + states - 1 - k]);
				}
			}
		}
		return prior;
	}

	// ---------------------------------------------------------------- counts

	@Test
	public void tablesFromCounts() throws Exception {
		ProbabilisticNetwork net = KnownNetworks.load("asia");
		ParameterFitter fitter = new ParameterFitter(net);
		// X | E: column E = state 0, then E = state 1; X's own state fastest
		double[] counts = { 98, 2, 5, 95 };

		fitter.setUniformPrior(0).fitFromCounts("X", counts);
		assertArrayEquals(new float[] { 0.98f, 0.02f, 0.05f, 0.95f }, table(net, "X"), 1e-6f);

		fitter.setUniformPrior(1).fitFromCounts("X", counts);
		assertArrayEquals(new float[] { 99f / 102, 3f / 102, 6f / 102, 96f / 102 }, table(net, "X"), 1e-6f);

		// the same counts by column
		fitter.setUniformPrior(0).fitFromCounts("X", new double[][] { { 98, 2 }, { 5, 95 } });
		assertArrayEquals(new float[] { 0.98f, 0.02f, 0.05f, 0.95f }, table(net, "X"), 1e-6f);

		// no cases in a column: uniform without a prior
		fitter.setUniformPrior(0).fitFromCounts("X", new double[] { 0, 0, 1, 3 });
		assertArrayEquals(new float[] { 0.5f, 0.5f, 0.25f, 0.75f }, table(net, "X"), 1e-6f);

		try {
			fitter.fitFromCounts("X", new double[] { 1, 2, 3 });
			fail("wrong number of counts");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("4 cells"));
		}
	}

	@Test
	public void priorFromTheNetworkCountsAsWeightCases() throws Exception {
		ProbabilisticNetwork net = KnownNetworks.load("asia");
		float[] before = table(net, "X");
		// its own numbers as the prior, worth 100 cases per column; 100 more cases of evidence
		new ParameterFitter(net).setPrior(net, 100).fitFromCounts("X", new double[] { 50, 50, 50, 50 });
		float[] after = table(net, "X");
		for (int i = 0; i < before.length; i++) {
			assertEquals("cell " + i, (100 * before[i] + 50) / 200, after[i], 1e-6);
		}
	}

	@Test
	public void aggregateCountsGiveTheSameTablesAsTheRows() throws Exception {
		ProbabilisticNetwork truth = KnownNetworks.load("asia");
		int[][] data = KnownNetworks.sample(truth, 3000, SEED);
		// GROUP BY every column
		Map<String, int[]> groups = new LinkedHashMap<String, int[]>();
		Map<String, Integer> counts = new LinkedHashMap<String, Integer>();
		for (int[] row : data) {
			String key = Arrays.toString(row);
			groups.put(key, row);
			counts.put(key, counts.containsKey(key) ? counts.get(key) + 1 : 1);
		}
		int[][] grouped = groups.values().toArray(new int[0][]);
		int[] weights = new int[grouped.length];
		int i = 0;
		for (Integer count : counts.values()) {
			weights[i++] = count;
		}
		assertTrue(grouped.length < 100);

		ProbabilisticNetwork fromRows = KnownNetworks.load("asia");
		new ParameterFitter(fromRows).fit(KnownNetworks.columns(truth), KnownNetworks.named(truth, data), null);
		ProbabilisticNetwork fromCounts = KnownNetworks.load("asia");
		ParameterFitter.Report report = new ParameterFitter(fromCounts).fit(KnownNetworks.columns(truth),
				KnownNetworks.named(truth, grouped), weights);
		assertEquals(3000, report.getCases(), 0);
		assertEquals(grouped.length, report.getRows());
		assertEquals(0, KnownNetworks.meanTableDistance(fromRows, fromCounts), 1e-7);
	}

	// ---------------------------------------------------------------- prior against data

	@Test
	public void thePriorPullsAndTheDataWinAsRowsGrow() throws Exception {
		ProbabilisticNetwork truth = KnownNetworks.load("asia");
		ProbabilisticNetwork prior = reversedAsia();
		double weight = 50;
		int[] sizes = { 0, 50, 500, 5000, 50000 };
		double[] toTruth = new double[sizes.length];
		double[] toPrior = new double[sizes.length];
		StringBuilder report = new StringBuilder("Asia, prior = reversed tables worth " + weight
				+ " cases per column; mean table error to the truth / to the prior:");
		int[][] all = KnownNetworks.sample(truth, sizes[sizes.length - 1], SEED);
		for (int s = 0; s < sizes.length; s++) {
			ProbabilisticNetwork net = KnownNetworks.load("asia");
			new ParameterFitter(net).setPrior(prior, weight).fit(KnownNetworks.columns(truth),
					KnownNetworks.named(truth, Arrays.copyOf(all, sizes[s])), null);
			toTruth[s] = KnownNetworks.meanTableDistance(net, truth);
			toPrior[s] = KnownNetworks.meanTableDistance(net, prior);
			report.append(String.format("\n  %6d rows: %.4f / %.4f", sizes[s], toTruth[s], toPrior[s]));
		}
		System.out.println(report);
		assertEquals("no data: the prior itself", 0, toPrior[0], 1e-6);
		for (int s = 1; s < sizes.length; s++) {
			assertTrue(report.toString(), toTruth[s] < toTruth[s - 1]);
			assertTrue(report.toString(), toPrior[s] > toPrior[s - 1]);
		}
		// rare parent configurations (a visit to Asia is 1%) see few cases, so the prior lingers there
		assertTrue(report.toString(), toTruth[sizes.length - 1] < 0.1);
	}

	@Test
	public void aMismatchedPriorNodeFallsBackToUniform() throws Exception {
		ProbabilisticNetwork net = KnownNetworks.load("asia");
		ProbabilisticNetwork prior = KnownNetworks.load("asia");
		prior.removeNode(prior.getNode("E")); // X and D lose their parent E in the prior
		ParameterFitter.Report report = new ParameterFitter(net).setPrior(prior, 10)
				.fit(new String[] { "X", "E", "Unknown" }, Arrays.asList(new String[][] {
						{ net.getNode("X").getStateAt(0), net.getNode("E").getStateAt(0), "anything" } }), null);
		assertEquals(Arrays.asList("X", "E"), report.getFitted());
		assertTrue(report.toString(), report.getPriorNotes().get("X").contains("other parents"));
		assertTrue(report.toString(), report.getPriorNotes().get("E").contains("no such node"));
		assertEquals(Arrays.asList("Unknown"), report.getIgnoredColumns());
		// X | E = state 0: one case of state 0 plus 5 pseudo-cases per state
		assertEquals(6f / 11, table(net, "X")[0], 1e-6);
	}

	@Test
	public void unknownStatesAndBadRowsAreRejected() throws Exception {
		ProbabilisticNetwork net = KnownNetworks.load("asia");
		ParameterFitter fitter = new ParameterFitter(net);
		try {
			fitter.fit(new String[] { "X" }, Arrays.asList(new String[][] { { "Maybe" } }), null);
			fail("unknown state");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("no state Maybe"));
		}
		try {
			fitter.fit(new String[] { "X", "E" }, Arrays.asList(new String[][] { { "?" } }), null);
			fail("short row");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("Row 1"));
		}
	}

	// ---------------------------------------------------------------- missing values

	/** Hides each value with the given probability (missing completely at random). */
	private static int[][] hide(int[][] data, double probability, long seed) {
		Random random = new Random(seed);
		int[][] partial = new int[data.length][];
		for (int r = 0; r < data.length; r++) {
			partial[r] = data[r].clone();
			for (int c = 0; c < partial[r].length; c++) {
				if (random.nextDouble() < probability) {
					partial[r][c] = -1;
				}
			}
		}
		return partial;
	}

	@Test
	public void emOnPartialDataComesCloseToTheCompleteData() throws Exception {
		ProbabilisticNetwork truth = KnownNetworks.load("asia");
		int[][] data = KnownNetworks.sample(truth, 5000, SEED);
		int[][] partial = hide(data, 0.3, SEED);
		String[] columns = KnownNetworks.columns(truth);

		ProbabilisticNetwork complete = KnownNetworks.load("asia");
		new ParameterFitter(complete).fit(columns, KnownNetworks.named(truth, data), null);
		ProbabilisticNetwork em = KnownNetworks.load("asia");
		ParameterFitter.Report report = new ParameterFitter(em).fit(columns, KnownNetworks.named(truth, partial),
				null);

		// the per-family EM of Tools > Learning on the same partial data, for comparison
		ProbabilisticNetwork legacy = toolkitParameterLearning(truth, partial, true);

		double completeError = KnownNetworks.meanTableDistance(complete, truth);
		double emError = KnownNetworks.meanTableDistance(em, truth);
		double legacyError = KnownNetworks.meanTableDistance(legacy, truth);
		String text = String.format(
				"Asia, 5000 rows, 30%% of values hidden: %s%n  mean table error to the truth: complete data %.4f,"
						+ " EM %.4f, per-family EM of Tools > Learning %.4f",
				report, completeError, emError, legacyError);
		System.out.println(text);
		assertTrue(text, report.getRowsWithMissingValues() > 4000);
		assertTrue(text, report.isEmConverged());
		assertTrue(text, emError < completeError + 0.02);
		assertTrue(text, emError < legacyError);
	}

	@Test
	public void emCorrectsTheBiasOfValuesMissingAtRandom() throws Exception {
		ProbabilisticNetwork truth = KnownNetworks.load("asia");
		int[][] data = KnownNetworks.sample(truth, 20000, SEED);
		List<Node> nodes = truth.getNodes();
		int s = nodes.indexOf(truth.getNode("S"));
		int b = nodes.indexOf(truth.getNode("B"));
		// smoking is unrecorded for most people with bronchitis, who smoke more often: missing
		// at random given B, so the complete cases understate smoking
		Random random = new Random(SEED);
		int[][] partial = new int[data.length][];
		for (int r = 0; r < data.length; r++) {
			partial[r] = data[r].clone();
			if (data[r][b] == stateOf(truth, "B", "yes") && random.nextDouble() < 0.8) {
				partial[r][s] = -1;
			}
		}
		String[] columns = KnownNetworks.columns(truth);
		ProbabilisticNetwork complete = KnownNetworks.load("asia");
		new ParameterFitter(complete).fit(columns, KnownNetworks.named(truth, data), null);
		ProbabilisticNetwork em = KnownNetworks.load("asia");
		new ParameterFitter(em).fit(columns, KnownNetworks.named(truth, partial), null);

		int yes = stateOf(truth, "S", "yes");
		double full = table(complete, "S")[yes];
		double withEm = table(em, "S")[yes];
		double completeCases = completeCaseShare(partial, s, yes);
		String text = String.format("P(S = yes): all data %.4f, EM %.4f, complete cases only %.4f", full, withEm,
				completeCases);
		System.out.println(text);
		assertEquals(text, full, withEm, 0.01);
		assertTrue(text, Math.abs(completeCases - full) > 0.05);
	}

	@Test
	public void theNetworkIsLeftCompiledWithTheNewTables() throws Exception {
		ProbabilisticNetwork truth = KnownNetworks.load("asia");
		int[][] partial = hide(KnownNetworks.sample(truth, 1000, SEED), 0.2, SEED);
		ProbabilisticNetwork net = KnownNetworks.load("asia");
		new ParameterFitter(net).fit(KnownNetworks.columns(truth), KnownNetworks.named(truth, partial), null);
		ProbabilisticNode a = (ProbabilisticNode) net.getNode("A");
		float fitted = a.getProbabilityFunction().getValue(0);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		assertEquals(fitted, a.getMarginalAt(0), 1e-5);
	}

	// ---------------------------------------------------------------- a hidden parent

	/** P(child = yes | H = h0), P(no | h0), P(yes | h1), P(no | h1) of A, B and C in the truth. */
	private static final float[][] HIDDEN_TRUTH = { { 0.9f, 0.1f, 0.2f, 0.8f }, { 0.8f, 0.2f, 0.3f, 0.7f },
			{ 0.7f, 0.3f, 0.1f, 0.9f } };

	private static ProbabilisticNode binaryNode(ProbabilisticNetwork net, String name, String... states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (String state : states) {
			node.appendState(state);
		}
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}

	/** H (0.3 / 0.7) with children A, B and C; the children's tables are {@code children}. */
	private static ProbabilisticNetwork hiddenParentNet(float[][] children) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("hidden");
		ProbabilisticNode h = binaryNode(net, "H", "h0", "h1");
		h.getProbabilityFunction().setValues(new float[] { 0.3f, 0.7f });
		String[] names = { "A", "B", "C" };
		for (int c = 0; c < names.length; c++) {
			ProbabilisticNode child = binaryNode(net, names[c], "yes", "no");
			net.addEdge(new unbbayes.prs.Edge(h, child));
			child.getProbabilityFunction().setValues(children[c].clone());
		}
		return net;
	}

	/** Rows of A, B and C sampled from the truth; H is not a column. */
	private static List<String[]> hiddenParentRows(int count) throws Exception {
		ProbabilisticNetwork truth = hiddenParentNet(HIDDEN_TRUTH);
		int[][] data = KnownNetworks.sample(truth, count, SEED);
		List<String[]> all = KnownNetworks.named(truth, data);
		List<String[]> rows = new ArrayList<String[]>();
		for (String[] row : all) {
			rows.add(Arrays.copyOfRange(row, 1, 4)); // drop H, the first node
		}
		return rows;
	}

	@Test
	public void emFitsTheChildrenOfAHiddenParent() throws Exception {
		// a rough guess that knows which state of H is which, then maximum likelihood
		float[] guess = { 0.6f, 0.4f, 0.4f, 0.6f };
		ProbabilisticNetwork net = hiddenParentNet(new float[][] { guess, guess, guess });
		ParameterFitter.Report report = new ParameterFitter(net).setUniformPrior(0)
				.fit(new String[] { "A", "B", "C" }, hiddenParentRows(5000), null);
		StringBuilder text = new StringBuilder(report.toString());
		for (int c = 0; c < 3; c++) {
			text.append("\n  ").append("ABC".charAt(c)).append(' ')
					.append(Arrays.toString(table(net, String.valueOf("ABC".charAt(c)))));
		}
		System.out.println("Hidden parent H, 5000 rows of A, B, C: " + text);
		assertTrue(text.toString(), report.getEmIterations() > 2);
		for (int c = 0; c < 3; c++) {
			float[] fitted = table(net, String.valueOf("ABC".charAt(c)));
			assertTrue(text.toString(), fitted[0] - fitted[2] > 0.3);
			assertArrayEquals(text.toString(), HIDDEN_TRUTH[c], fitted, 0.06f);
		}
	}

	@Test
	public void anAllEqualStartForAHiddenParentIsMovedApart() throws Exception {
		float[] flat = { 0.5f, 0.5f, 0.5f, 0.5f };
		ProbabilisticNetwork net = hiddenParentNet(new float[][] { flat, flat, flat });
		ParameterFitter.Report report = new ParameterFitter(net).setUniformPrior(0)
				.fit(new String[] { "A", "B", "C" }, hiddenParentRows(5000), null);
		StringBuilder text = new StringBuilder(report.toString());
		for (int c = 0; c < 3; c++) {
			text.append("\n  ").append("ABC".charAt(c)).append(' ')
					.append(Arrays.toString(table(net, String.valueOf("ABC".charAt(c)))));
		}
		System.out.println("Hidden parent H from an all-equal start: " + text);
		// EM must leave the symmetric point; with no guess it may end in a poor local optimum
		// (H's states swapped against its fixed 0.3 / 0.7), which the Javadoc warns about
		for (int c = 0; c < 3; c++) {
			float[] fitted = table(net, String.valueOf("ABC".charAt(c)));
			assertTrue(text.toString(), Math.abs(fitted[0] - fitted[2]) > 0.3);
		}
	}

	@Test
	public void aPriorWithOtherStateNamesIsNotMatchedByPosition() throws Exception {
		ProbabilisticNetwork net = KnownNetworks.load("asia");
		ProbabilisticNetwork prior = KnownNetworks.load("asia");
		prior.getNode("A").setStateAt("visited", 0);
		ParameterFitter.Report report = new ParameterFitter(net).setPrior(prior, 10).fit(new String[] { "A" },
				Arrays.asList(new String[][] { { "yes" } }), null);
		assertTrue(report.toString(), report.getPriorNotes().get("A").contains("other states"));
		// uniform prior of weight 10: (1 + 5) / (1 + 10)
		assertEquals(6f / 11, table(net, "A")[0], 1e-6);
	}

	// ---------------------------------------------------------------- helpers

	private static int stateOf(ProbabilisticNetwork net, String node, String state) {
		Node n = net.getNode(node);
		for (int i = 0; i < n.getStatesSize(); i++) {
			if (n.getStateAt(i).equals(state)) {
				return i;
			}
		}
		throw new AssertionError(node + " has no state " + state);
	}

	private static double completeCaseShare(int[][] data, int column, int state) {
		int known = 0;
		int hits = 0;
		for (int[] row : data) {
			if (row[column] >= 0) {
				known++;
				hits += row[column] == state ? 1 : 0;
			}
		}
		return hits / (double) known;
	}

	/**
	 * Parameter learning as Tools &gt; Learning runs it ({@link TextModeLearningToolkit}), on Asia's
	 * true structure.
	 *
	 * @param legacy true for the per-family EM that Tools &gt; Learning used for missing values
	 *        before issue #803 (LearningToolkit, issue #363; see {@link LegacyEm}); false for the
	 *        network EM of {@link ParameterFitter} it uses now.
	 * @return a copy of Asia with the learned tables.
	 */
	static ProbabilisticNetwork toolkitParameterLearning(ProbabilisticNetwork truth, int[][] data, boolean legacy)
			throws Exception {
		List<Node> variables = KnownNetworks.learningVariables(truth);
		for (Node variable : variables) {
			for (Node parent : truth.getNode(variable.getName()).getParents()) {
				for (Node candidate : variables) {
					if (candidate.getName().equals(parent.getName())) {
						variable.getParents().add(candidate);
					}
				}
			}
		}
		List<unbbayes.prs.bn.LearningNode> learning = new ArrayList<unbbayes.prs.bn.LearningNode>();
		for (Node variable : variables) {
			learning.add((unbbayes.prs.bn.LearningNode) variable);
		}
		TextModeLearningToolkit learner = legacy ? new LegacyEm(learning) : new TextModeLearningToolkit(null, learning);
		learner.setData(learning, data, null, data.length, false);
		learner.buildNet(false);
		// buildNet(false) drops the learned arcs: put the true ones back before counting
		for (Node variable : variables) {
			for (Node parent : truth.getNode(variable.getName()).getParents()) {
				for (Node candidate : variables) {
					if (candidate.getName().equals(parent.getName())) {
						variable.getParents().add(candidate);
					}
				}
			}
		}
		learner.runParameterLearning(learning, data, null, data.length);
		// copy the learned tables into a network with the true variable order
		ProbabilisticNetwork result = KnownNetworks.load("asia");
		for (Node variable : variables) {
			PotentialTable learned = ((ProbabilisticNode) variable).getProbabilityFunction();
			PotentialTable target = ((ProbabilisticNode) result.getNode(variable.getName())).getProbabilityFunction();
			int[] coord = new int[target.getVariablesSize()];
			int[] learnedCoord = new int[learned.getVariablesSize()];
			for (int cell = 0; cell < target.tableSize(); cell++) {
				coord = target.getMultidimensionalCoord(cell, coord);
				for (int v = 0; v < coord.length; v++) {
					String name = target.getVariableAt(v).getName();
					for (int w = 0; w < learnedCoord.length; w++) {
						if (learned.getVariableAt(w).getName().equals(name)) {
							learnedCoord[w] = coord[v];
						}
					}
				}
				target.setValue(cell, learned.getValue(learnedCoord));
			}
		}
		return result;
	}
}
