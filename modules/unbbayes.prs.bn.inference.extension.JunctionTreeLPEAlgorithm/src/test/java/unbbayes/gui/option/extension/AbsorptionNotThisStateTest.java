package unbbayes.gui.option.extension;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Random;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/** Absorption counted "not this state" as "this state", and deleted the node (#4296). The junction tree says what is right. */
public class AbsorptionNotThisStateTest {

	private static final int NODES = 6;

	/** Nodes X0 to X5 with two to four states, each with up to two parents among those before it. */
	private static ProbabilisticNetwork network(long seed) throws Exception {
		Random random = new Random(seed);
		ProbabilisticNetwork network = new ProbabilisticNetwork("random");
		for (int i = 0; i < NODES; i++) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("X" + i);
			int states = 2 + random.nextInt(3);
			for (int j = 0; j < states; j++) {
				node.appendState("s" + j);
			}
			node.getProbabilityFunction().addVariable(node);
			network.addNode(node);
			for (int j = Math.max(0, i - 2); j < i; j++) {
				if (random.nextInt(3) > 0) {
					network.addEdge(new Edge(network.getNode("X" + j), node));
				}
			}
			PotentialTable table = node.getProbabilityFunction();
			for (int column = 0; column < table.tableSize(); column += states) {
				float[] weights = new float[states];
				float sum = 0;
				for (int j = 0; j < states; j++) {
					sum += weights[j] = .05f + random.nextFloat();
				}
				for (int j = 0; j < states; j++) {
					table.setValue(column + j, weights[j] / sum);
				}
			}
		}
		return network;
	}

	private static ProbabilisticNode node(ProbabilisticNetwork network, int index) {
		return (ProbabilisticNode) network.getNode("X" + index);
	}

	private static ProbabilisticNetwork run(IInferenceAlgorithm algorithm, long seed) throws Exception {
		ProbabilisticNetwork network = network(seed);
		algorithm.setNetwork(network);
		algorithm.run();
		return network;
	}

	private static void assertSame(String when, ProbabilisticNetwork expected, ProbabilisticNetwork actual, int deleted) {
		for (int i = 0; i < NODES; i++) {
			if (i == deleted) {
				assertNull(when, node(actual, i));
				continue;
			}
			assertNotNull(when + ": X" + i + " was deleted", node(actual, i));
			for (int j = 0; j < node(expected, i).getStatesSize(); j++) {
				assertEquals(when + ", X" + i + ", state " + j, node(expected, i).getMarginalAt(j), node(actual, i).getMarginalAt(j), 1e-3);
			}
		}
	}

	/** One or two such findings, then a state of another node: the first ones still count, and only the last node goes. */
	@Test
	public void sameNumbersAsTheJunctionTree() throws Exception {
		int two = 0;
		for (long seed = 0; seed < 200; seed++) {
			Random random = new Random(-seed);
			JunctionTreeAlgorithm right = new JunctionTreeAlgorithm();
			IInferenceAlgorithm absorption = new AutomaticAbsortionJunctionTreeOptionPanel().getInferenceAlgorithm();
			ProbabilisticNetwork expected = run(right, seed), actual = run(absorption, seed);
			int first = random.nextInt(NODES), second = random.nextInt(NODES), last = (first + 1) % NODES;
			last = last == second ? (last + 1) % NODES : last;
			for (int index : new int[] { first, second }) {
				int state = random.nextInt(node(expected, index).getStatesSize());
				if (!node(expected, index).hasEvidence()) {
					node(expected, index).addFinding(state, true);
					node(actual, index).addFinding(state, true);
					two += node(expected, index).getStatesSize() == 2 ? 1 : 0;
				}
			}
			right.propagate();
			absorption.propagate();
			assertSame("seed " + seed, expected, actual, -1);
			int state = 0;
			while (node(expected, last).getMarginalAt(state) < .01f) {
				state++;
			}
			node(expected, last).addFinding(state);
			node(actual, last).addFinding(state);
			right.propagate();
			absorption.propagate();
			assertSame("seed " + seed + ", then a state", expected, actual, last);
			for (Node each : actual.getNodes()) {
				assertTrue(each.getName(), each.getName().startsWith("X"));
			}
		}
		assertTrue("nodes with two states too", two > 20);
	}
}
