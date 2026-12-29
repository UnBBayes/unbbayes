package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.id.UtilityNode;

/**
 * The experimental aggressive loopy mode, alone and with split virtual node cliques (issue #3881): it gives a number for every
 * node, or it stops with a message of its own. It never gives <i>not a number</i> and never an exception from inside.
 */
public class ExperimentalLoopySettingsTest {

	/** Parents of each node: two loops. */
	private static final int[][] PARENTS = { {}, { 0 }, { 0 }, { 1, 2 }, { 3 }, { 3 }, { 4, 5 }, { 6 }, { 6 } };

	private static ProbabilisticNetwork network(Random random) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("loops");
		for (int i = 0; i < PARENTS.length; i++) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("N" + i);
			node.appendState("yes");
			node.appendState("no");
			node.getProbabilityFunction().addVariable(node);
			net.addNode(node);
			for (int parent : PARENTS[i]) {
				net.addEdge(new Edge(net.getNodes().get(parent), node));
			}
			for (int cell = 0; cell < node.getProbabilityFunction().tableSize(); cell += 2) {
				float yes = .05f + .9f * random.nextFloat();
				node.getProbabilityFunction().setValue(cell, yes);
				node.getProbabilityFunction().setValue(cell + 1, 1 - yes);
			}
		}
		return net;
	}

	private static double[] marginals(ProbabilisticNetwork net) {
		double[] ret = new double[PARENTS.length];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = ((TreeVariable) net.getNodes().get(i)).getMarginalAt(0);
		}
		return ret;
	}

	private static void assertNumbers(ProbabilisticNetwork net) {
		for (double value : marginals(net)) {
			assertFalse("not a number without a message", Double.isNaN(value));
		}
	}

	private static boolean isOurs(Throwable e) {
		return e instanceof IllegalStateException && String.valueOf(e.getMessage()).contains("#3881");
	}

	@Test
	public void aUtilityNodeDoesNotStopThePropagation() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("id");
		ProbabilisticNode cause = new ProbabilisticNode();
		cause.setName("A");
		cause.appendState("yes");
		cause.appendState("no");
		cause.getProbabilityFunction().addVariable(cause);
		cause.getProbabilityFunction().setValue(0, .3f);
		cause.getProbabilityFunction().setValue(1, .7f);
		net.addNode(cause);
		UtilityNode utility = new UtilityNode();
		utility.setName("U");
		utility.getProbabilityFunction().addVariable(utility);
		net.addNode(utility);
		net.addEdge(new Edge(cause, utility));
		IncrementalJunctionTreeAlgorithm algorithm = new IncrementalJunctionTreeAlgorithm(net);
		algorithm.setToUseAgressiveLoopyBP(true);
		algorithm.setToSplitVirtualNodeClique(true);
		algorithm.run();
		cause.addFinding(0);
		algorithm.propagate();
		assertEquals(1, cause.getMarginalAt(0), 0);
	}

	@Test
	public void theExperimentalModeGivesNumbersOrAMessage() throws Exception {
		int refused = 0;
		int answered = 0;
		for (int seed = 0; seed < 300; seed++) {
			Random random = new Random(seed);
			ProbabilisticNetwork net = network(random);
			IncrementalJunctionTreeAlgorithm algorithm = new IncrementalJunctionTreeAlgorithm(net);
			algorithm.setToCreateVirtualNode(true);
			algorithm.setLoopyBPCliqueSizeThreshold(4);
			algorithm.setToUseAgressiveLoopyBP(true);
			algorithm.setToSplitVirtualNodeClique(seed % 2 == 0);
			try {
				algorithm.run();
				assertNumbers(net);

				int node = 3 + random.nextInt(6);
				List<INode> conditions = new ArrayList<INode>();
				int count = random.nextInt(4);
				for (int i = 0; i < count; i++) {
					conditions.add(net.getNodes().get(i));
				}
				float[] values = new float[2 << count];
				for (int i = 0; i < values.length; i++) {
					values[i] = .1f + random.nextFloat();
				}
				((ProbabilisticNode) net.getNodes().get(node)).addLikeliHood(values, conditions.isEmpty() ? null : conditions);
				double[] before = marginals(net);
				try {
					algorithm.propagate();
					assertNumbers(net);
					answered++;
				} catch (IllegalStateException e) {
					if (!isOurs(e)) {
						throw e;
					}
					if (e.getMessage().contains("setToSplitVirtualNodeClique")) {
						refused++;
						assertTrue("only evidence that would be split", seed % 2 == 0 && count >= 2);
						for (int i = 0; i < before.length; i++) {
							assertEquals("nothing changed", before[i], marginals(net)[i], 0);
						}
					}
				}
			} catch (IllegalStateException e) {
				if (!isOurs(e)) {
					throw e;
				}
			}
		}
		assertTrue("evidence with several conditions was refused", refused > 0);
		assertTrue("other evidence was answered", answered > 0);
	}
}
