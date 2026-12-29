package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;

/**
 * Compiling again must give the probabilities of the network as it is now (issue #3923), also where the tree is used
 * again, and so must the next evidence and reset(). They are compared with all combinations of states.
 */
public class CompileAgainAfterAChangeTest {

	private enum Change {
		NOTHING, A_NEW_ARC, A_CHANGED_TABLE, A_NEW_NODE, A_LEAF_DELETED
	}

	private enum Before {
		NOTHING, A_FINDING, A_FINDING_FORGOTTEN, LIKELIHOOD_FORGOTTEN
	}

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name, List<ProbabilisticNode> parents, Random random)
			throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("s0");
		node.appendState("s1");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		for (ProbabilisticNode parent : parents) {
			net.addEdge(new Edge(parent, node));
		}
		fill(node, random);
		return node;
	}

	private static void fill(ProbabilisticNode node, Random random) {
		PotentialTable table = node.getProbabilityFunction();
		for (int c = 0; c < table.tableSize(); c += 2) {
			float first = .05f + .9f * random.nextFloat();
			table.setValue(c, first);
			table.setValue(c + 1, 1 - first);
		}
	}

	/** The probability of the first state of each node, without findings, from all combinations. */
	private static double[] expected(ProbabilisticNetwork net) {
		return expected(net, null, null);
	}

	/** The same, with evidence on one node: the weight of each of its states. */
	private static double[] expected(ProbabilisticNetwork net, Node evidence, float[] weight) {
		List<Node> nodes = net.getNodes();
		double[] first = new double[nodes.size()];
		for (int c = 0; c < 1 << nodes.size(); c++) {
			double product = 1;
			for (Node node : nodes) {
				PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
				int cell = 0;
				for (int v = 0, step = 1; v < table.getVariablesSize(); v++, step *= 2) {
					cell += step * (c >> nodes.indexOf(table.getVariableAt(v)) & 1);
				}
				product *= table.getValue(cell);
			}
			if (evidence != null) {
				product *= weight[c >> nodes.indexOf(evidence) & 1];
			}
			for (int n = 0; n < first.length; n++) {
				first[n] += (c >> n & 1) == 0 ? product : 0;
			}
		}
		if (evidence != null) {
			int e = nodes.indexOf(evidence);
			double total = 0;
			for (int c = 0; c < 1 << nodes.size(); c++) {
				double product = weight[c >> e & 1];
				for (Node node : nodes) {
					PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
					int cell = 0;
					for (int v = 0, step = 1; v < table.getVariablesSize(); v++, step *= 2) {
						cell += step * (c >> nodes.indexOf(table.getVariableAt(v)) & 1);
					}
					product *= table.getValue(cell);
				}
				total += product;
			}
			for (int n = 0; n < first.length; n++) {
				first[n] /= total;
			}
		}
		return first;
	}

	private static boolean differs(ProbabilisticNetwork net, double[] expected) {
		for (int n = 0; n < expected.length; n++) {
			if (Math.abs(expected[n] - ((TreeVariable) net.getNodes().get(n)).getMarginalAt(0)) > 1e-4) {
				return true;
			}
		}
		return false;
	}

	private static int wrong(int seed, Change change, Before before) throws Exception {
		Random random = new Random(seed);
		ProbabilisticNetwork net = new ProbabilisticNetwork("n");
		List<ProbabilisticNode> nodes = new ArrayList<>();
		int count = 4 + random.nextInt(3);
		for (int n = 0; n < count; n++) {
			List<ProbabilisticNode> parents = new ArrayList<>();
			if (n > 0) {
				parents.add(nodes.get(random.nextInt(n)));
			}
			nodes.add(node(net, "N" + n, parents, random));
		}
		IncrementalJunctionTreeAlgorithm algorithm = new IncrementalJunctionTreeAlgorithm(net);
		algorithm.setDynamicJunctionTreeNetSizeThreshold(0);
		algorithm.setToCreateVirtualNode(true); // as likelihood evidence needs
		algorithm.run();

		ProbabilisticNode found = nodes.get(random.nextInt(count));
		if (before != Before.NOTHING) {
			if (before == Before.LIKELIHOOD_FORGOTTEN) {
				found.addLikeliHood(new float[] { .2f, .7f });
			} else {
				found.addFinding(0);
			}
			algorithm.propagate();
			if (before != Before.A_FINDING) {
				net.resetEvidences();
			}
		}

		ProbabilisticNode last = nodes.get(count - 1);
		if (change == Change.A_NEW_ARC) {
			ProbabilisticNode first = nodes.get(0);
			if (net.hasEdge(first, last) < 0) {
				net.addEdge(new Edge(first, last));
				fill(last, random);
			}
		} else if (change == Change.A_CHANGED_TABLE) {
			fill(last, random);
		} else if (change == Change.A_NEW_NODE) {
			node(net, "M", new ArrayList<>(), random);
		} else if (change == Change.A_LEAF_DELETED) {
			net.removeNode(last); // nothing has the last node as its parent
		}
		algorithm.run();

		if (differs(net, expected(net))) {
			return 1;
		}
		// the next evidence, on any node: a finding, or likelihood evidence
		Node next = net.getNodes().get(random.nextInt(net.getNodes().size()));
		float[] weight = seed % 2 == 0 ? new float[] { 0, 1 } : new float[] { .3f, .8f };
		// worked out before: likelihood evidence puts a node of its own into the network
		double[] withEvidence = expected(net, next, weight);
		if (seed % 2 == 0) {
			((ProbabilisticNode) next).addFinding(1);
		} else {
			((ProbabilisticNode) next).addLikeliHood(weight);
		}
		algorithm.propagate();
		if (differs(net, withEvidence)) {
			return 1;
		}
		net.resetEvidences();
		algorithm.reset();
		return differs(net, expected(net)) ? 1 : 0;
	}

	@Test
	public void theProbabilitiesAreThoseOfTheNetworkAsItIs() throws Exception {
		StringBuilder all = new StringBuilder();
		int count = 0;
		for (Change change : Change.values()) {
			for (Before before : Before.values()) {
				int wrong = 0;
				for (int seed = 0; seed < 100; seed++) {
					wrong += wrong(seed, change, before);
				}
				count += wrong;
				all.append(wrong == 0 ? "" : "\n" + change + " after " + before + ": " + wrong + " of 100 wrong");
			}
		}
		assertEquals(all.toString(), 0, count);
	}
}
