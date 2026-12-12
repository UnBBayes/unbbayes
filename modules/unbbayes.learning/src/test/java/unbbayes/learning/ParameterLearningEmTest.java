package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Parameter learning as Tools &gt; Learning runs it ({@link TextModeLearningToolkit}), with missing
 * values: the counts now come from the network EM of {@link ParameterFitter} (issue #803) instead of
 * the per-family EM of issue #363 ({@link LegacyEm}).
 */
public class ParameterLearningEmTest {

	private static final int MISSING = -1;

	/** A network A -> B of two binary learning nodes. */
	private static class Fixture {
		final LearningNode a = node("A", 0);
		final LearningNode b = node("B", 1);
		final List<LearningNode> variables = new ArrayList<LearningNode>();
		final TextModeLearningToolkit kit;

		Fixture(boolean legacy) throws Exception {
			variables.add(a);
			variables.add(b);
			kit = legacy ? new LegacyEm(variables) : new TextModeLearningToolkit(null, variables);
			ProbabilisticNetwork net = new ProbabilisticNetwork("learned");
			net.addNode(a);
			net.addNode(b);
			kit.setLearnedNet(net);
			b.addParent(a);
			a.addChild(b);
		}

		Fixture learn(int[][] data, int[] repeat) {
			if (repeat == null) {
				kit.runParameterLearning(variables, data, null, data.length);
			} else {
				kit.setData(variables, data, repeat, data.length, true);
				kit.forceParameterLearning();
			}
			return this;
		}

		/** P(A = s0). */
		double pA0() {
			return a.getProbabilityFunction().getValue(0);
		}

		/** P(B = s0 | A = a). */
		double pB0given(int stateOfA) {
			// B's table: B changes fastest, then A
			return b.getProbabilityFunction().getValue(2 * stateOfA);
		}

		float[] counts(LearningNode node) {
			PotentialTable table = kit.getCountTable(kit.getLearnedNet(), node);
			return table.getValues().clone();
		}
	}

	private static LearningNode node(String name, int pos) {
		LearningNode node = new LearningNode(name, pos);
		node.appendState("s0");
		node.appendState("s1");
		node.getProbabilityFunction().addVariable(node);
		return node;
	}

	/** Rows (A, B) repeated: {@code rows[i]} appears {@code repeat[i]} times. */
	private static int[][] expand(int[][] rows, int[] repeat) {
		List<int[]> all = new ArrayList<int[]>();
		for (int r = 0; r < rows.length; r++) {
			for (int i = 0; i < repeat[r]; i++) {
				all.add(rows[r].clone());
			}
		}
		return all.toArray(new int[all.size()][]);
	}

	/** (A, B) rows where only B, the child, is sometimes missing. */
	private static final int[][] CHILD_MISSING = { { 0, 0 }, { 0, 1 }, { 1, 0 }, { 1, 1 }, { 0, MISSING },
			{ 1, MISSING } };
	private static final int[] CHILD_MISSING_REPEAT = { 30, 10, 5, 15, 12, 8 };

	/** (A, B) rows where only A, the parent, is sometimes missing. */
	private static final int[][] PARENT_MISSING = { { 0, 0 }, { 0, 1 }, { 1, 0 }, { 1, 1 }, { MISSING, 0 },
			{ MISSING, 1 } };
	private static final int[] PARENT_MISSING_REPEAT = { 30, 10, 5, 15, 16, 4 };

	@Test
	public void aMissingChildGivesTheKnownAnswer() throws Exception {
		Fixture fixture = new Fixture(false).learn(expand(CHILD_MISSING, CHILD_MISSING_REPEAT), null);

		// With add-one smoothing, EM's fixed point for B is the estimate from the rows where B is
		// known, (1 + n(a, b)) / (2 + n(a)); A is known in every row.
		assertEquals(31.0 / 42, fixture.pB0given(0), 1e-4);
		assertEquals(6.0 / 22, fixture.pB0given(1), 1e-4);
		assertEquals(53.0 / 82, fixture.pA0(), 1e-4);

		// the count tables Tools > Learning saves hold every case: the expected counts of the rows
		// where B is missing are spread with P(B | A)
		float[] countsOfB = fixture.counts(fixture.b);
		assertEquals(30 + 12 * 31.0 / 42, countsOfB[0], 1e-2);
		assertEquals(10 + 12 * 11.0 / 42, countsOfB[1], 1e-2);
		assertEquals(5 + 8 * 6.0 / 22, countsOfB[2], 1e-2);
		assertEquals(15 + 8 * 16.0 / 22, countsOfB[3], 1e-2);
	}

	@Test
	public void aMissingParentGivesTheKnownAnswer() throws Exception {
		Fixture fixture = new Fixture(false).learn(expand(PARENT_MISSING, PARENT_MISSING_REPEAT), null);

		// EM for A -> B written out: a row with A missing and B = b counts for A = a with weight
		// P(a | b), proportional to P(a) P(b | a); every table has add-one smoothing.
		double pA0 = 0.5;
		double[] pB0 = { 0.5, 0.5 }; // P(B = s0 | A = a)
		for (int iteration = 0; iteration < 100000; iteration++) {
			double[] w0 = new double[2]; // P(A = a | B = s0)
			double[] w1 = new double[2]; // P(A = a | B = s1)
			double[] pA = { pA0, 1 - pA0 };
			double z0 = 0;
			double z1 = 0;
			for (int a = 0; a < 2; a++) {
				w0[a] = pA[a] * pB0[a];
				w1[a] = pA[a] * (1 - pB0[a]);
				z0 += w0[a];
				z1 += w1[a];
			}
			double[][] n = { { 30, 10 }, { 5, 15 } }; // n[a][b], complete rows
			for (int a = 0; a < 2; a++) {
				n[a][0] += 16 * w0[a] / z0;
				n[a][1] += 4 * w1[a] / z1;
			}
			double newPA0 = (1 + n[0][0] + n[0][1]) / (2 + 80);
			double[] newPB0 = { (1 + n[0][0]) / (2 + n[0][0] + n[0][1]), (1 + n[1][0]) / (2 + n[1][0] + n[1][1]) };
			double change = Math.max(Math.abs(newPA0 - pA0),
					Math.max(Math.abs(newPB0[0] - pB0[0]), Math.abs(newPB0[1] - pB0[1])));
			pA0 = newPA0;
			pB0 = newPB0;
			if (change < 1e-12) {
				break;
			}
		}

		assertEquals(pA0, fixture.pA0(), 5e-4);
		assertEquals(pB0[0], fixture.pB0given(0), 5e-4);
		assertEquals(pB0[1], fixture.pB0given(1), 5e-4);
		// the rows with A missing are mostly B = s0, which A = s0 explains best: P(A = s0) is above
		// the estimate from the complete rows alone (40 of 60)
		assertTrue("P(A = s0) " + pA0, pA0 > 41.0 / 62);
	}

	@Test
	public void compactedRowsGiveTheSameTablesAsRepeatedRows() throws Exception {
		Fixture repeated = new Fixture(false).learn(expand(PARENT_MISSING, PARENT_MISSING_REPEAT), null);
		Fixture compacted = new Fixture(false).learn(PARENT_MISSING, PARENT_MISSING_REPEAT);

		assertEquals(repeated.pA0(), compacted.pA0(), 1e-5);
		assertEquals(repeated.pB0given(0), compacted.pB0given(0), 1e-5);
		assertEquals(repeated.pB0given(1), compacted.pB0given(1), 1e-5);
	}

	@Test
	public void aMissingChildGivesWhatThePerFamilyEmGave() throws Exception {
		// with only the child missing, the per-family EM had the right answer too
		int[][] data = expand(CHILD_MISSING, CHILD_MISSING_REPEAT);
		Fixture network = new Fixture(false).learn(data, null);
		Fixture perFamily = new Fixture(true).learn(data, null);

		assertEquals(perFamily.pA0(), network.pA0(), 1e-3);
		assertEquals(perFamily.pB0given(0), network.pB0given(0), 1e-3);
		assertEquals(perFamily.pB0given(1), network.pB0given(1), 1e-3);
	}

	@Test
	public void completeDataGiveWhatPlainCountingGave() throws Exception {
		ProbabilisticNetwork truth = KnownNetworks.load("asia");
		int[][] data = KnownNetworks.sample(truth, 2000, 803L);

		TextModeLearningToolkit kit = new TextModeLearningToolkit(null, new ArrayList<LearningNode>());
		kit.setData(new ArrayList<LearningNode>(), data, null, data.length, false);
		assertNull("no EM without missing values", kit.getExpectedCounts(KnownNetworks.learningVariables(truth)));

		ProbabilisticNetwork network = ParameterFitterTest.toolkitParameterLearning(truth, data, false);
		ProbabilisticNetwork plain = ParameterFitterTest.toolkitParameterLearning(truth, data, true);
		assertEquals(0, KnownNetworks.meanTableDistance(network, plain), 1e-7);
	}

	@Test
	public void asiaWithMissingValuesComesCloseToParameterFitter() throws Exception {
		ProbabilisticNetwork truth = KnownNetworks.load("asia");
		int[][] data = KnownNetworks.sample(truth, 5000, 803L);
		int[][] partial = new int[data.length][];
		java.util.Random random = new java.util.Random(803L);
		for (int r = 0; r < data.length; r++) {
			partial[r] = data[r].clone();
			for (int c = 0; c < partial[r].length; c++) {
				if (random.nextDouble() < 0.3) {
					partial[r][c] = MISSING;
				}
			}
		}

		ProbabilisticNetwork network = ParameterFitterTest.toolkitParameterLearning(truth, partial, false);
		ProbabilisticNetwork perFamily = ParameterFitterTest.toolkitParameterLearning(truth, partial, true);
		ProbabilisticNetwork fitted = KnownNetworks.load("asia");
		new ParameterFitter(fitted).fit(KnownNetworks.columns(truth), KnownNetworks.named(truth, partial), null);

		double networkError = KnownNetworks.meanTableDistance(network, truth);
		double perFamilyError = KnownNetworks.meanTableDistance(perFamily, truth);
		double toFitter = KnownNetworks.meanTableDistance(network, fitted);
		String text = String.format("Asia, 5000 rows, 30%% hidden: mean table error %.4f now, %.4f with the"
				+ " per-family EM; %.5f from ParameterFitter", networkError, perFamilyError, toFitter);
		System.out.println(text);
		assertTrue(text, toFitter < 0.002);
		assertTrue(text, networkError < perFamilyError);
	}

	@Test
	public void childrenOfAParentWithoutDataAreLearned() throws Exception {
		// H has no column: it is a node of the template network, not a learning node
		ProbabilisticNetwork truth = new ProbabilisticNetwork("truth");
		ProbabilisticNode hidden = binary(truth, "H");
		hidden.getProbabilityFunction().setValues(new float[] { 0.3f, 0.7f });
		float[][] childTables = { { 0.9f, 0.1f, 0.2f, 0.8f }, { 0.8f, 0.2f, 0.3f, 0.7f }, { 0.7f, 0.3f, 0.1f, 0.9f } };
		String[] names = { "A", "B", "C" };
		for (int c = 0; c < names.length; c++) {
			ProbabilisticNode child = binary(truth, names[c]);
			truth.addEdge(new unbbayes.prs.Edge(hidden, child));
			child.getProbabilityFunction().setValues(childTables[c].clone());
		}
		int[][] sampled = KnownNetworks.sample(truth, 4000, 803L);
		int[][] data = new int[sampled.length][];
		for (int r = 0; r < sampled.length; r++) {
			data[r] = java.util.Arrays.copyOfRange(sampled[r], 1, 4); // drop H
		}

		ProbabilisticNode h = binary(null, "H");
		h.getProbabilityFunction().setValues(new float[] { 0.3f, 0.7f });
		List<LearningNode> variables = new ArrayList<LearningNode>();
		ProbabilisticNetwork learned = new ProbabilisticNetwork("learned");
		learned.addNode(h);
		for (int c = 0; c < names.length; c++) {
			LearningNode child = new LearningNode(names[c], c);
			child.appendState("s0");
			child.appendState("s1");
			child.getProbabilityFunction().addVariable(child);
			child.addParent(h);
			h.addChild(child);
			// a rough start that tells H's states apart
			child.getProbabilityFunction().addVariable(h);
			child.getProbabilityFunction().setValues(new float[] { 0.6f, 0.4f, 0.4f, 0.6f });
			learned.addNode(child);
			variables.add(child);
		}
		TextModeLearningToolkit kit = new TextModeLearningToolkit(null, variables);
		kit.setLearnedNet(learned);
		kit.runParameterLearning(variables, data, null, data.length);

		for (int c = 0; c < names.length; c++) {
			PotentialTable table = variables.get(c).getProbabilityFunction();
			for (int cell = 0; cell < 4; cell++) {
				assertEquals(names[c] + " cell " + cell, childTables[c][cell], table.getValue(cell), 0.06);
			}
		}
	}

	private static ProbabilisticNode binary(ProbabilisticNetwork net, String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("s0");
		node.appendState("s1");
		node.getProbabilityFunction().addVariable(node);
		if (net != null) {
			net.addNode(node);
		}
		return node;
	}
}
