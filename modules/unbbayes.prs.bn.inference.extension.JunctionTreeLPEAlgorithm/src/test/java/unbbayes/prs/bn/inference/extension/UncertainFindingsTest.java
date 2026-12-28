package unbbayes.prs.bn.inference.extension;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Random;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.inference.extension.edge.BayesFactorEdgeStrengthAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/** Uncertain findings, and what is left of them after a reset (issues #4285 and #4286). */
public class UncertainFindingsTest {

	/** A chain: the first node has three states, the others two. */
	private static ProbabilisticNetwork chain(float[]... tables) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("chain");
		for (int n = 0; n < tables.length; n++) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("N" + n);
			for (int s = 0; s < (n == 0 ? 3 : 2); s++) {
				node.appendState("s" + s);
			}
			PotentialTable table = node.getProbabilityFunction();
			table.addVariable(node);
			net.addNode(node);
			if (n > 0) {
				net.addEdge(new Edge(net.getNodeAt(n - 1), node));
			}
			for (int i = 0; i < tables[n].length; i++) {
				table.setValue(i, tables[n][i]);
			}
		}
		return net;
	}

	private static ProbabilisticNetwork ofTheIssue() throws Exception {
		return chain(new float[] { .38f, .42f, .20f }, new float[] { .5f, .5f, .6f, .4f, .7f, .3f });
	}

	private static ProbabilisticNode node(ProbabilisticNetwork net, int n) {
		return (ProbabilisticNode) net.getNode("N" + n);
	}

	private static float[] beliefs(ProbabilisticNetwork net) {
		float[] all = new float[3 * net.getNodeCount()];
		for (int i = 0; i < all.length; i++) {
			ProbabilisticNode node = node(net, i / 3);
			all[i] = i % 3 < node.getStatesSize() ? node.getMarginalAt(i % 3) : 0;
		}
		return all;
	}

	private static float[] compiled(IInferenceAlgorithm algorithm, ProbabilisticNetwork net) {
		algorithm.setNetwork(net);
		algorithm.run();
		algorithm.propagate();
		return beliefs(net);
	}

	@Test
	public void theNumbersOfTheIssueComeBack() throws Exception {
		ProbabilisticNetwork net = ofTheIssue();
		JunctionTreeMAPAlgorithm algorithm = new JunctionTreeMAPAlgorithm();
		compiled(algorithm, net);
		node(net, 0).addLikeliHood(new float[] { 0, .9f, .1f });
		algorithm.propagate();
		assertEquals("with the finding", 0, node(net, 0).getMarginalAt(0), 1e-6);
		algorithm.reset();
		assertEquals(2, net.getNodeCount());
		algorithm.propagate();
		assertEquals(.38 * .5 / (.42 * .6), node(net, 0).getMarginalAt(0), 1e-5);
		assertEquals(1, node(net, 0).getMarginalAt(1), 1e-6);
	}

	/** Random chains and findings of both kinds, also several: after a reset both explanations are those of a new network. */
	@Test
	public void afterAResetNothingIsLeft() throws Exception {
		for (int seed = 0; seed < 300; seed++) {
			for (int which = 0; which < 2; which++) {
				Random random = new Random(seed);
				float[][] tables = new float[2 + random.nextInt(3)][];
				for (int n = 0; n < tables.length; n++) {
					int states = n == 0 ? 3 : 2;
					tables[n] = new float[n == 0 ? 3 : n == 1 ? 6 : 4];
					for (int c = 0; c < tables[n].length; c += states) {
						float sum = 0;
						for (int s = 0; s < states; s++) {
							tables[n][c + s] = .1f + random.nextFloat();
							sum += tables[n][c + s];
						}
						for (int s = 0; s < states; s++) {
							tables[n][c + s] /= sum;
						}
					}
				}
				float[] expected = compiled(create(which), chain(tables));
				ProbabilisticNetwork net = chain(tables);
				IInferenceAlgorithm algorithm = create(which);
				compiled(algorithm, net);
				for (int round = 0; round < 2; round++) {
					node(net, 0).addLikeliHood(new float[] { 0, .1f + random.nextFloat(), .1f + random.nextFloat() });
					for (int n = 1; n < tables.length; n++) {
						if (random.nextBoolean()) {
							node(net, n).addLikeliHood(new float[] { .1f + random.nextFloat(), .1f + random.nextFloat() });
						} else if (random.nextBoolean()) {
							node(net, n).addFinding(random.nextInt(2));
						}
					}
					algorithm.propagate();
					algorithm.reset();
					assertEquals("nodes", tables.length, net.getNodeCount());
					algorithm.propagate();
					assertArrayEquals("network " + seed + ", algorithm " + which + ", round " + round, expected, beliefs(net), 1e-4f);
				}
			}
		}
	}

	private static IInferenceAlgorithm create(int which) {
		return which == 0 ? new JunctionTreeMAPAlgorithm() : new JunctionTreeLPEAlgorithm();
	}

	@Test
	public void theBayesFactorRefusesThem() throws Exception {
		ProbabilisticNetwork net = ofTheIssue();
		BayesFactorEdgeStrengthAlgorithm algorithm = new BayesFactorEdgeStrengthAlgorithm(new JunctionTreeAlgorithm());
		algorithm.setNetwork(net);
		algorithm.run();
		algorithm.setMainVariable(net.getNode("N1"));
		node(net, 0).addLikeliHood(new float[] { 0, .9f, .1f });
		try {
			algorithm.propagate();
			fail("no message");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("can't be calculated") && e.getMessage().contains("(N0)"));
		}
		assertTrue(algorithm.getAllStrength().isEmpty());

		algorithm.reset();
		assertArrayEquals(new float[] { .38f, .42f, .20f }, new float[] { node(net, 0).getMarginalAt(0), node(net, 0).getMarginalAt(1),
				node(net, 0).getMarginalAt(2) }, 1e-5f);
		node(net, 0).addFinding(1);
		algorithm.propagate();
		assertEquals(.6, node(net, 1).getMarginalAt(0), 1e-5);
		assertEquals(1, algorithm.getAllStrength().size());
	}
}
