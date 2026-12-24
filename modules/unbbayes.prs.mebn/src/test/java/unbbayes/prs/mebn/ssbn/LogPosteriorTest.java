package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.Test;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** {@link LogPosterior} against the closed form, on core networks only, so that the MEBN plug-in can take the test over with the class (#2712, #2926). */
public class LogPosteriorTest {

	private static final double[][] TWO = { { .75, .25 }, { .01, .89, .1 }, { .89, .01, .1 } };
	private static final double[][] THREE = { { .5, .25, .25 }, { .8, .05, .15 }, { .05, .8, .15 }, { .2, .2, .6 } };

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name, int states) {
		ProbabilisticNode n = new ProbabilisticNode();
		n.setName(name);
		for (int i = 0; i < states; i++) {
			n.appendState("s" + i);
		}
		n.getProbabilityFunction().addVariable(n);
		net.addNode(n);
		return n;
	}

	/** A cause with prior {@code model[0]}, and one effect per finding, whose distribution given state k is {@code model[k + 1]}. */
	private static ProbabilisticNetwork observed(double[][] model, int... findings) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("star");
		ProbabilisticNode cause = node(net, "Cause", model[0].length);
		for (int k = 0; k < model[0].length; k++) {
			cause.getProbabilityFunction().setValue(k, (float) model[0][k]);
		}
		List<ProbabilisticNode> effects = new ArrayList<ProbabilisticNode>();
		for (int i = 0; i < findings.length; i++) {
			ProbabilisticNode e = node(net, "E" + i, model[1].length);
			net.addEdge(new Edge(cause, e));
			PotentialTable t = e.getProbabilityFunction();
			for (int lin = 0; lin < t.tableSize(); lin++) {
				int[] coord = t.getMultidimensionalCoord(lin);
				t.setValue(lin, (float) model[coord[1] + 1][coord[0]]);
			}
			effects.add(e);
		}
		net.compile();
		for (int i = 0; i < findings.length; i++) {
			effects.get(i).addFinding(findings[i]);
		}
		return net;
	}

	private static int[][] orders(int n) {
		int[] zerosFirst = new int[2 * n], onesFirst = new int[2 * n], alternating = new int[2 * n];
		for (int i = 0; i < 2 * n; i++) {
			zerosFirst[i] = i < n ? 0 : 1;
			onesFirst[i] = i < n ? 1 : 0;
			alternating[i] = i % 2;
		}
		return new int[][] { zerosFirst, onesFirst, alternating };
	}

	@Test
	public void contradictingFindingsMatchTheClosedFormInEveryStateAndOrder() throws Exception {
		for (double[][] model : new double[][][] { TWO, THREE }) {
			int states = model[0].length;
			for (int n : new int[] { 5, 35, 60, 158, 170, 200, 400 }) {
				double[] logs = new double[states]; // from the floats that the network holds
				double max = Double.NEGATIVE_INFINITY, sum = 0;
				for (int k = 0; k < states; k++) {
					logs[k] = Math.log((float) model[0][k]) + n * (Math.log((float) model[k + 1][0]) + Math.log((float) model[k + 1][1]));
					max = Math.max(max, logs[k]);
				}
				for (double d : logs) {
					sum += Math.exp(d - max);
				}
				for (int[] findings : orders(n)) {
					ProbabilisticNetwork net = observed(model, findings);
					LogPosterior p = LogPosterior.of(net, (ProbabilisticNode) net.getNode("Cause"));
					assertEquals(max + Math.log(sum), p.logWeight, 1e-8);
					for (int k = 0; k < states; k++) {
						assertEquals(states + " states, n = " + n + ", state " + k, Math.exp(logs[k] - max) / sum, p.posterior[k], 1e-9);
					}
				}
			}
		}
	}

	@Test
	public void theWeightIsTheEnginesWhereItsFloatsHoldIt() throws Exception {
		ProbabilisticNetwork net = observed(THREE, 0, 1, 1);
		net.updateEvidences();
		LogPosterior p = LogPosterior.of(net, (ProbabilisticNode) net.getNode("Cause"));
		assertEquals(net.getJunctionTree().getN(), Math.exp(p.logWeight), 1e-6);
	}

	@Test
	public void impossibleFindingsWeighNothing() throws Exception {
		ProbabilisticNetwork net = observed(new double[][] { { .75, .25 }, { 0, .9, .1 }, { 0, .1, .9 } }, 1, 0, 1);
		LogPosterior p = LogPosterior.of(net, (ProbabilisticNode) net.getNode("Cause"));
		assertEquals(Double.NEGATIVE_INFINITY, p.logWeight, 0);
		assertTrue(Double.isNaN(p.posterior[0]) && Double.isNaN(p.posterior[1]));
	}

	@Test
	public void aPartOfTheNetworkWithNoLinkToTheQueryStillWeighs() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("two parts");
		ProbabilisticNode a = node(net, "A", 2), b = node(net, "B", 2);
		for (int k = 0; k < 2; k++) {
			a.getProbabilityFunction().setValue(k, k == 0 ? .25f : .75f);
			b.getProbabilityFunction().setValue(k, k == 0 ? .125f : .875f);
		}
		net.compile();
		b.addFinding(0);
		LogPosterior p = LogPosterior.of(net, a);
		assertEquals(.25, p.posterior[0], 1e-15);
		assertEquals(Math.log(.125), p.logWeight, 1e-15);
	}

	@Test
	public void softEvidenceIsRefused() throws Exception {
		ProbabilisticNetwork net = observed(TWO);
		ProbabilisticNode cause = (ProbabilisticNode) net.getNode("Cause");
		cause.addLikeliHood(new float[] { .5f, 1f });
		try {
			LogPosterior.of(net, cause);
			org.junit.Assert.fail("read a likelihood");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("soft evidence"));
		}
	}

	/**
	 * Random networks against the sum over every combination of states. The nodes have 2 to 4 states and up to 3 parents, so a wrong step
	 * through a table shows, and every fifth number is a true zero (#3628).
	 */
	@Test
	public void randomNetworksMatchTheSumOverAllCombinations() throws Exception {
		Random random = new Random(3628);
		int possible = 0;
		for (int k = 0; k < 150; k++) {
			ProbabilisticNetwork net = randomNetwork(random, 6);
			for (Node n : net.getNodes()) {
				if (random.nextInt(4) == 0) {
					((ProbabilisticNode) n).addFinding(random.nextInt(n.getStatesSize()));
				}
			}
			ProbabilisticNode query = (ProbabilisticNode) net.getNodeAt(random.nextInt(net.getNodeCount()));
			double[] sums = sums(net, query);
			double weight = 0;
			for (double d : sums) {
				weight += d;
			}
			LogPosterior found = LogPosterior.of(net, query);
			if (weight == 0) {
				assertEquals(Double.NEGATIVE_INFINITY, found.logWeight, 0);
				continue;
			}
			possible++;
			assertEquals(Math.log(weight), found.logWeight, 1e-9);
			for (int s = 0; s < sums.length; s++) {
				assertEquals("network " + k + ", state " + s, sums[s] / weight, found.posterior[s], 1e-9);
			}
		}
		assertTrue(possible + " with possible findings", possible > 100);
	}

	private static ProbabilisticNetwork randomNetwork(Random random, int size) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("random");
		for (int i = 0; i < size; i++) {
			ProbabilisticNode n = node(net, "N" + i, 2 + random.nextInt(3));
			for (int parent = 0, left = 3; parent < i && left > 0; parent++) {
				if (random.nextInt(2) == 0) {
					net.addEdge(new Edge(net.getNodeAt(parent), n));
					left--;
				}
			}
			PotentialTable t = n.getProbabilityFunction();
			for (int column = 0; column < t.tableSize(); column += n.getStatesSize()) {
				float[] weights = new float[n.getStatesSize()];
				float sum = 0;
				for (int s = 0; s < weights.length; s++) {
					sum += weights[s] = s > 0 && random.nextInt(5) == 0 ? 0 : 0.01f + random.nextFloat();
				}
				for (int s = 0; s < weights.length; s++) {
					t.setValue(column + s, weights[s] / sum);
				}
			}
		}
		net.compile();
		return net;
	}

	/** For each state of the node, the sum of the products of all combinations that fit the findings. */
	private static double[] sums(ProbabilisticNetwork net, ProbabilisticNode query) {
		List<Node> nodes = net.getNodes();
		int[] state = new int[nodes.size()];
		double[] ret = new double[query.getStatesSize()];
		for (boolean more = true; more;) {
			double product = 1;
			for (int i = 0; i < state.length; i++) {
				ProbabilisticNode n = (ProbabilisticNode) nodes.get(i);
				PotentialTable t = n.getProbabilityFunction();
				int[] coord = new int[t.variableCount()];
				for (int v = 0; v < coord.length; v++) {
					coord[v] = state[nodes.indexOf(t.getVariableAt(v))];
				}
				product *= n.hasEvidence() && n.getEvidence() != state[i] ? 0 : t.getValue(coord);
			}
			ret[state[nodes.indexOf(query)]] += product;
			more = false;
			for (int i = 0; i < state.length && !more; i++) {
				state[i] = (state[i] + 1) % nodes.get(i).getStatesSize();
				more = state[i] != 0;
			}
		}
		return ret;
	}
}
