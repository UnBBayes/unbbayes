package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;

/**
 * {@link JunctionTree#absorb(Clique, Clique)} when a separator lists its variables in another order
 * than the clique it receives a message from (#815).
 * <p>
 * With {@link JunctionTree#isUsingSafeOrdering()} false, absorb checks the order of the variables.
 * When the orders differed it used to copy the clique's marginal into the separator and divide by
 * the old separator with {@code directOpTab}, which pairs cells by position, so the cells of
 * different states were mixed up. These tests reverse the variable order of every separator with
 * two or more variables and compare the marginals with an untouched compilation of the same
 * network.
 */
public class JunctionTreeVariableOrderTest {

	/** Largest difference accepted; a mix-up of cells gives errors of 0.01 and more. */
	private static final float TOLERANCE = 1e-5f;

	/**
	 * Alarm, with reversed separators and safe ordering off, gives the same marginals as with its
	 * separators untouched, with no evidence and with a finding on each node. Fails before #815.
	 * @throws Exception if the network cannot be loaded or compiled
	 */
	@Test
	public void reversedSeparatorsGiveTheSameMarginalsOnAlarm() throws Exception {
		checkReversedSeparators("examples/bn/net/alarm.net");
	}

	/**
	 * Same check on Asia, whose separators are small (the hard findings set separator cells to 0,
	 * which exercises the division by zero).
	 * @throws Exception if the network cannot be loaded or compiled
	 */
	@Test
	public void reversedSeparatorsGiveTheSameMarginalsOnAsia() throws Exception {
		checkReversedSeparators("examples/bn/net/asia.net");
	}

	/**
	 * With safe ordering off but separators in the clique's order, absorb takes the fast path and
	 * the results do not change.
	 * @throws Exception if the network cannot be loaded or compiled
	 */
	@Test
	public void unsafeOrderingWithSameOrderGivesTheSameMarginals() throws Exception {
		String path = "examples/bn/net/alarm.net";
		Compiled reference = new Compiled(path);
		Compiled unsafe = new Compiled(path);
		unsafe.tree().setUsingSafeOrdering(false);
		compareAllCases(reference, unsafe);
	}

	/**
	 * Compiles the network twice, reverses the separators of the second copy, turns its safe
	 * ordering off, and compares the marginals of both copies on every case.
	 */
	private static void checkReversedSeparators(String path) throws Exception {
		Compiled reference = new Compiled(path);
		Compiled reversed = new Compiled(path);
		JunctionTree tree = reversed.tree();
		tree.setUsingSafeOrdering(false);
		int count = 0;
		for (Separator separator : tree.getSeparators()) {
			PotentialTable table = separator.getProbabilityFunction();
			if (table.variableCount() >= 2) {
				reverseVariableOrder(table);
				// reset() restores the separator from this copy, so it must be in the new order too
				table.copyData();
				count++;
			}
		}
		assertTrue("the network should have a separator with two or more variables", count > 0);
		compareAllCases(reference, reversed);
	}

	/** Compares the marginals of two compilations on no evidence and on a finding per node. */
	private static void compareAllCases(Compiled reference, Compiled other) {
		int nodes = reference.net.getNodeCount();
		float[][] prior = reference.run(-1, 0);
		for (int node = -1; node < nodes; node++) {
			int state = 0;
			if (node >= 0) {
				// the most likely state: never an impossible finding
				for (int s = 1; s < prior[node].length; s++) {
					if (prior[node][s] > prior[node][state]) {
						state = s;
					}
				}
			}
			float[][] expected = reference.run(node, state);
			float[][] got = other.run(node, state);
			for (int i = 0; i < nodes; i++) {
				for (int s = 0; s < expected[i].length; s++) {
					assertFalse("NaN for node " + i + " (finding on node " + node + ")", Float.isNaN(got[i][s]));
					assertEquals("node " + i + " state " + s + " with a finding on node " + node,
							expected[i][s], got[i][s], TOLERANCE);
				}
			}
		}
	}

	/**
	 * Reverses the order of the table's variables in place and moves every value to its new cell,
	 * so that the table represents the same function.
	 */
	private static void reverseVariableOrder(PotentialTable table) {
		PotentialTable original = (PotentialTable) table.clone();
		List<Node> reversed = new ArrayList<Node>(table.variableList);
		Collections.reverse(reversed);
		table.variableList.clear();
		table.variableList.addAll(reversed);
		table.setModified(true); // the factors must be computed again
		int count = table.variableCount();
		for (int cell = 0; cell < table.tableSize(); cell++) {
			int[] coord = table.getMultidimensionalCoord(cell);
			int[] originalCoord = new int[count];
			for (int v = 0; v < count; v++) {
				originalCoord[count - 1 - v] = coord[v];
			}
			table.setValue(cell, original.getValue(original.getLinearCoord(originalCoord)));
		}
		assertTrue(table.getVariableAt(0) == original.getVariableAt(count - 1));
	}

	/** A compiled copy of a network. */
	private static final class Compiled {
		private final ProbabilisticNetwork net;
		private final JunctionTreeAlgorithm algorithm;

		Compiled(String path) throws Exception {
			net = (ProbabilisticNetwork) new NetIO().load(new File(path));
			algorithm = new JunctionTreeAlgorithm(net);
			algorithm.run();
		}

		JunctionTree tree() {
			return (JunctionTree) net.getJunctionTree();
		}

		/** Reset, one finding (none if node is negative), propagate; all marginals. */
		float[][] run(int node, int state) {
			algorithm.reset();
			if (node >= 0) {
				((TreeVariable) net.getNodeAt(node)).addFinding(state);
				algorithm.propagate();
			}
			float[][] marginals = new float[net.getNodeCount()][];
			for (int i = 0; i < marginals.length; i++) {
				Node n = net.getNodeAt(i);
				marginals[i] = new float[n.getStatesSize()];
				for (int s = 0; s < marginals[i].length; s++) {
					marginals[i][s] = ((TreeVariable) n).getMarginalAt(s);
				}
			}
			return marginals;
		}
	}
}
