package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.exception.InvalidParentException;

/**
 * With {@link IncrementalJunctionTreeAlgorithm#setToCompileNormallyWhenTablesChange(boolean)} off, an edit of the arcs of a random
 * network, with a new table for each node whose parents changed, gives the same probabilities as a full compile (issue #4470).
 */
public class EditWithoutTableCheckTest {

	private enum Edit {
		NEW_ARC, REMOVED_ARC, ONLY_ARC_OF_A_LEAF, REMOVED_NODE, NEW_NODE, NEW_PARENT_NODE
	}

	@Test
	public void eachEditGivesWhatAFullCompileGives() throws Exception {
		List<String> wrong = new ArrayList<String>();
		int reused = 0;
		for (Edit edit : Edit.values()) {
			for (int seed = 0; seed < 100; seed++) {
				Random random = new Random(seed);
				ProbabilisticNetwork net = network(random);
				Counting algorithm = new Counting();
				compile(algorithm, net);
				if (!apply(edit, net, random)) {
					continue;
				}
				compile(algorithm, net);
				reused += algorithm.dynamic;
				float[][] found = marginals(net);
				new JunctionTreeAlgorithm(net).run();
				float[][] expected = marginals(net);
				for (int i = 0; i < found.length; i++) {
					for (int state = 0; state < found[i].length; state++) {
						if (Math.abs(found[i][state] - expected[i][state]) > 1e-4) {
							wrong.add(edit + " " + seed + " node " + net.getNodeAt(i).getName());
						}
					}
				}
			}
		}
		assertEquals(wrong.size() + " wrong: " + wrong.subList(0, Math.min(10, wrong.size())), 0, wrong.size());
		assertTrue("some edits still reuse the junction tree", reused > 0);
	}

	/** A resolved question with a child is absorbed, not removed: the next arc still reuses the junction tree. */
	@Test
	public void aResolvedNodeDoesNotStopTheReuse() throws Exception {
		Random random = new Random(1);
		ProbabilisticNetwork net = new ProbabilisticNetwork("resolved");
		ProbabilisticNode[] nodes = new ProbabilisticNode[5];
		for (int i = 0; i < nodes.length; i++) {
			nodes[i] = node("N" + i);
			net.addNode(nodes[i]);
		}
		net.addEdge(new Edge(nodes[0], nodes[1]));
		net.addEdge(new Edge(nodes[1], nodes[2]));
		net.addEdge(new Edge(nodes[2], nodes[3]));
		for (ProbabilisticNode node : nodes) {
			fill(node, random);
		}
		Counting algorithm = new Counting();
		compile(algorithm, net);
		Map<INode, List<Float>> resolved = new HashMap<INode, List<Float>>();
		resolved.put(nodes[1], Arrays.asList(1f, 0f));
		algorithm.setAsPermanentEvidence(resolved, true);
		assertEquals("absorbed", null, net.getNode("N1"));
		assertFalse(algorithm.isAnyArcChangeSincePreviousRunNotReusable());
	}

	private static boolean apply(Edit edit, ProbabilisticNetwork net, Random random) throws Exception {
		List<Node> nodes = new ArrayList<Node>(net.getNodes());
		Node node = nodes.get(random.nextInt(nodes.size()));
		if (edit == Edit.NEW_PARENT_NODE) {
			ProbabilisticNode added = node("New");
			net.addNode(added);
			net.addEdge(new Edge(added, node));
			fill(added, random);
			fill((ProbabilisticNode) node, random);
		} else if (edit == Edit.NEW_NODE) {
			ProbabilisticNode added = node("New");
			net.addNode(added);
			if (random.nextBoolean()) {
				net.addEdge(new Edge(node, added));
			}
			fill(added, random);
		} else if (edit == Edit.NEW_ARC) {
			Node child = nodes.get(random.nextInt(nodes.size()));
			if (node == child || net.hasEdge(node, child) >= 0) {
				return false;
			}
			Edge arc = new Edge(node, child);
			net.addEdge(arc);
			if (net.hasCycle()) {
				return false;
			}
			fill((ProbabilisticNode) child, random);
		} else if (edit == Edit.REMOVED_ARC) {
			if (node.getChildNodes().isEmpty()) {
				return false;
			}
			Node child = (Node) node.getChildNodes().get(0);
			for (Edge arc : new ArrayList<Edge>(net.getEdges())) {
				if (arc.getOriginNode() == node && arc.getDestinationNode() == child) {
					net.removeEdge(arc);
				}
			}
			fill((ProbabilisticNode) child, random);
		} else if (edit == Edit.ONLY_ARC_OF_A_LEAF) {
			// as the Markov Engine removes an arc: the child's new table is the probabilities it had
			for (Node child : nodes) {
				if (child.getChildNodes().isEmpty() && child.getParentNodes().size() == 1) {
					Node parent = (Node) child.getParentNodes().get(0);
					for (Edge arc : new ArrayList<Edge>(net.getEdges())) {
						if (arc.getOriginNode() == parent && arc.getDestinationNode() == child) {
							net.removeEdge(arc);
						}
					}
					PotentialTable table = ((ProbabilisticNode) child).getProbabilityFunction();
					for (int state = 0; state < table.tableSize(); state++) {
						table.setValue(state, ((ProbabilisticNode) child).getMarginalAt(state));
					}
					return true;
				}
			}
			return false;
		} else {
			List<INode> children = new ArrayList<INode>(node.getChildNodes());
			net.removeNode(node);
			for (INode child : children) {
				fill((ProbabilisticNode) child, random);
			}
		}
		return true;
	}

	private static ProbabilisticNetwork network(Random random) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("random");
		int size = 6 + random.nextInt(7);
		List<ProbabilisticNode> nodes = new ArrayList<ProbabilisticNode>();
		for (int i = 0; i < size; i++) {
			ProbabilisticNode node = node("N" + i);
			net.addNode(node);
			for (int j = 0; j < i && node.getParentNodes().size() < 3; j++) {
				if (random.nextInt(4) == 0) {
					net.addEdge(new Edge(nodes.get(j), node));
				}
			}
			nodes.add(node);
		}
		for (ProbabilisticNode node : nodes) {
			fill(node, random);
		}
		return net;
	}

	private static ProbabilisticNode node(String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		return node;
	}

	private static void fill(ProbabilisticNode node, Random random) {
		PotentialTable table = node.getProbabilityFunction();
		for (int cell = 0; cell < table.tableSize(); cell += 2) {
			float yes = 0.05f + 0.9f * random.nextFloat();
			table.setValue(cell, yes);
			table.setValue(cell + 1, 1 - yes);
		}
	}

	private static void compile(IncrementalJunctionTreeAlgorithm algorithm, ProbabilisticNetwork net) {
		net.resetEvidences();
		algorithm.setNetwork(net);
		algorithm.run();
	}

	private static float[][] marginals(ProbabilisticNetwork net) {
		float[][] ret = new float[net.getNodeCount()][2];
		for (int i = 0; i < ret.length; i++) {
			for (int state = 0; state < 2; state++) {
				ret[i][state] = ((ProbabilisticNode) net.getNodeAt(i)).getMarginalAt(state);
			}
		}
		return ret;
	}

	/** Counts the full compiles. */
	private static class Counting extends IncrementalJunctionTreeAlgorithm {
		int dynamic;

		Counting() {
			setDynamicJunctionTreeNetSizeThreshold(2);
			setToCompileNormallyWhenTablesChange(false);
		}

		@Override
		protected void runDynamicJunctionTreeCompilation() throws InvalidParentException {
			dynamic++;
			super.runDynamicJunctionTreeCompilation();
		}
	}
}
