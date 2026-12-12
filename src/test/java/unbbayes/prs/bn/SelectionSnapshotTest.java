package unbbayes.prs.bn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;

/** Tests for {@link SelectionSnapshot}: the table arithmetic and what a capture freezes. */
public class SelectionSnapshotTest {

	/**
	 * P(X | A, B) with X, A, B binary; X varies fastest, then A, then B.
	 * Removing B with weights (0.25, 0.75) must give 0.25 * P(X|A,b0) + 0.75 * P(X|A,b1).
	 */
	@Test
	public void marginalizeOutLastVariable() {
		int[] sizes = { 2, 2, 2 };
		float[] values = {
				0.9f, 0.1f, 0.6f, 0.4f, // b0: (a0: x0 x1), (a1: x0 x1)
				0.5f, 0.5f, 0.2f, 0.8f }; // b1
		float[] out = SelectionSnapshot.marginalizeOut(sizes, values, 2, new float[] { 0.25f, 0.75f });
		assertArrayEquals(new float[] {
				0.25f * 0.9f + 0.75f * 0.5f, 0.25f * 0.1f + 0.75f * 0.5f,
				0.25f * 0.6f + 0.75f * 0.2f, 0.25f * 0.4f + 0.75f * 0.8f }, out, 1e-6f);
	}

	/** Removing a middle variable keeps the order of the others. */
	@Test
	public void marginalizeOutMiddleVariable() {
		int[] sizes = { 2, 3, 2 };
		float[] values = new float[12];
		for (int i = 0; i < values.length; i++) {
			values[i] = i;
		}
		float[] out = SelectionSnapshot.marginalizeOut(sizes, values, 1, SelectionSnapshot.uniform(3));
		// out[x + 2*b] = mean over a of values[x + 2*a + 6*b]
		float[] expected = new float[4];
		for (int b = 0; b < 2; b++) {
			for (int x = 0; x < 2; x++) {
				expected[x + 2 * b] = (values[x + 6 * b] + values[x + 2 + 6 * b] + values[x + 4 + 6 * b]) / 3f;
			}
		}
		assertArrayEquals(expected, out, 1e-5f);
		assertArrayEquals(new int[] { 2, 2 }, SelectionSnapshot.without(sizes, 1));
	}

	/** Columns of a conditional table still sum to 1 after averaging out a parent. */
	@Test
	public void marginalizeOutKeepsColumnsNormalised() {
		int[] sizes = { 3, 2 };
		float[] values = { 0.2f, 0.3f, 0.5f, 0.7f, 0.2f, 0.1f };
		float[] out = SelectionSnapshot.marginalizeOut(sizes, values, 1, new float[] { 0.4f, 0.6f });
		assertEquals(1f, out[0] + out[1] + out[2], 1e-6f);
	}

	@Test(expected = IllegalArgumentException.class)
	public void marginalizeOutRejectsWrongTableSize() {
		SelectionSnapshot.marginalizeOut(new int[] { 2, 2 }, new float[3], 1, SelectionSnapshot.uniform(2));
	}

	@Test(expected = IllegalArgumentException.class)
	public void marginalizeOutRejectsWrongWeightCount() {
		SelectionSnapshot.marginalizeOut(new int[] { 2, 2 }, new float[4], 1, SelectionSnapshot.uniform(3));
	}

	@Test
	public void uniformWeightsSumToOne() {
		float[] w = SelectionSnapshot.uniform(3);
		assertEquals(1f, w[0] + w[1] + w[2], 1e-6f);
		assertEquals(w[0], w[2], 0f);
	}

	/**
	 * Capture freezes parents (in table order) and values: removing the parent afterwards,
	 * as a cut does, must not change the snapshot.
	 */
	@Test
	public void captureIsNotChangedByLaterEdits() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(
				new File(getClass().getResource("/ChestClinic2.net").toURI()));
		Node dyspnoea = net.getNode("Dyspnoea");
		PotentialTable table = SelectionSnapshot.tableOf(dyspnoea);
		float[] before = new float[table.tableSize()];
		for (int i = 0; i < before.length; i++) {
			before[i] = table.getValue(i);
		}

		// expected parents and sizes, in the order the table lists them
		java.util.List<String> parentNames = new java.util.ArrayList<String>();
		int[] sizes = new int[table.variableCount()];
		sizes[0] = dyspnoea.getStatesSize();
		for (int i = 1; i < table.variableCount(); i++) {
			parentNames.add(table.getVariableAt(i).getName());
			sizes[i] = table.getVariableAt(i).getStatesSize();
		}
		assertEquals(2, parentNames.size());
		SelectionSnapshot snapshot = SelectionSnapshot.capture(net, Arrays.asList(dyspnoea));
		net.removeNode(net.getNode("Bronchitis")); // shrinks Dyspnoea's table

		SelectionSnapshot.Entry entry = snapshot.getEntries().get(0);
		assertSame(net, snapshot.getSource());
		assertSame(dyspnoea, entry.getNode());
		assertEquals(parentNames,
				Arrays.asList(entry.getParents().get(0).getName(), entry.getParents().get(1).getName()));
		assertArrayEquals(sizes, entry.getTableSizes());
		assertArrayEquals(before, entry.getTableValues(), 0f);
	}

	/** Nulls in the selection are skipped; an empty capture is empty. */
	@Test
	public void captureSkipsNulls() {
		assertTrue(SelectionSnapshot.capture(null, Arrays.<Node> asList((Node) null)).isEmpty());
		assertTrue(SelectionSnapshot.capture(null, null).isEmpty());
	}

	/** A node without a table is captured with its parents but no values. */
	@Test
	public void captureNodeWithoutTable() {
		Node plain = new unbbayes.prs.bn.ProbabilisticNode() {
			@Override
			public PotentialTable getProbabilityFunction() {
				return null;
			}
		};
		SelectionSnapshot.Entry entry = SelectionSnapshot.capture(null, Arrays.asList(plain)).getEntries().get(0);
		assertNull(entry.getTableValues());
		assertNull(entry.getTableSizes());
		assertTrue(entry.getParents().isEmpty());
	}

	/** A node whose marginal is not a distribution (never compiled) gets uniform weights. */
	@Test
	public void parentWeightsFallBackToUniform() {
		ProbabilisticNode node = new ProbabilisticNode();
		node.appendState("a");
		node.appendState("b");
		node.appendState("c");
		assertArrayEquals(SelectionSnapshot.uniform(3), SelectionSnapshot.parentWeights(node), 1e-6f);
	}
}
