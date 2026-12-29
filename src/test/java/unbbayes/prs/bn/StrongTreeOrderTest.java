package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.util.Debug;
import unbbayes.util.SetToolkit;

/**
 * Issue #2617: the strong tree method finds a node's position in the elimination order in a map, and intersects long
 * lists of neighbours through a set. Both are a speed-up only.
 *
 * <p>{@link Legacy} keeps the code as it was before, so each test compiles the same network with both and compares the
 * junction trees: the same cliques in the same order, with the same indexes, and the same separators.</p>
 */
public class StrongTreeOrderTest {

	/** The junction tree algorithm with getCliqueIndexFromAlphaOrder as it was before #2617. */
	static class Legacy extends JunctionTreeAlgorithm {
		Legacy(ProbabilisticNetwork net) {
			super(net);
		}

		@Override
		protected int getCliqueIndexFromAlphaOrder(List<Node> nodesInClique, List<Node> ordering) {
			ordering = new ArrayList<Node>(ordering);	// a plain list, searched from its start
			int maxIndex = -1;
			Node nodeWithMaxIndex = null;
			for (Node node : nodesInClique) {
				int currentIndex = ordering.indexOf(node);
				if (maxIndex < currentIndex) {
					maxIndex = currentIndex;
					nodeWithMaxIndex = node;
				}
			}
			nodesInClique.remove(nodeWithMaxIndex);
			if (nodesInClique.isEmpty()) {
				return maxIndex;
			}
			List<Node> neighbors = SetToolkit.clone(nodesInClique.get(0).getAdjacents());
			int numNodes = nodesInClique.size();
			for (int i = 1; i < numNodes; i++) {
				neighbors = SetToolkit.intersection(neighbors, nodesInClique.get(i).getAdjacents());
			}
			neighbors.remove(nodeWithMaxIndex);
			int neighborIndex = 0;
			for (Node neighbor : neighbors) {
				if (nodesInClique.contains(neighbor) || (ordering.indexOf(neighbor) > maxIndex)) {
					continue;
				}
				neighborIndex = maxIndex;
				break;
			}
			return neighborIndex;
		}
	}

	private static final String[] NETS = { "examples/bn/net/asia.net", "examples/bn/net/alarm.net",
			"examples/bn/net/car_buyer.net", "examples/bn/net/mildew3.net", "examples/bn/net/oil-wildcatter.net",
			"src/test/resources/RegularID.net", "testdata/parity/networks/two-components.net" };

	private static ProbabilisticNetwork load(String path) throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File(new File("."), path));
	}

	/** One parent with many children, each pair of neighbouring children linked: the parent has a long list of neighbours. */
	private static ProbabilisticNetwork wide(int children) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("wide");
		ProbabilisticNode parent = node(net, "parent");
		ProbabilisticNode previous = null;
		for (int i = 0; i < children; i++) {
			ProbabilisticNode child = node(net, "child" + i);
			net.addEdge(new unbbayes.prs.Edge(parent, child));
			if (previous != null) {
				net.addEdge(new unbbayes.prs.Edge(previous, child));
			}
			previous = child;
		}
		for (Node n : net.getNodes()) {
			PotentialTable table = ((ProbabilisticNode) n).getProbabilityFunction();
			for (int i = 0; i < table.tableSize(); i++) {
				table.setValue(i, 0.5f);
			}
		}
		return net;
	}

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}

	private static String names(List<? extends INode> nodes) {
		StringBuilder names = new StringBuilder();
		for (INode node : nodes) {
			names.append(node.getName()).append(' ');
		}
		return names.toString();
	}

	private static List<String> shape(ProbabilisticNetwork net) {
		List<String> out = new ArrayList<String>();
		List<Clique> cliques = net.getJunctionTree().getCliques();
		for (Clique clique : cliques) {
			out.add("clique " + clique.getIndex() + ": " + names(clique.getNodesList()));
		}
		for (Separator separator : net.getJunctionTree().getSeparators()) {
			out.add("separator " + cliques.indexOf(separator.getClique1()) + "-" + cliques.indexOf(separator.getClique2()) + ": "
					+ names(separator.getNodesList()));
		}
		return out;
	}

	private static void assertSameTree(String label, ProbabilisticNetwork old, ProbabilisticNetwork now) throws Exception {
		new Legacy(old).run();
		new JunctionTreeAlgorithm(now).run();
		List<String> expected = shape(old);
		assertTrue(label + ": has cliques", !expected.isEmpty());
		assertEquals(label, expected, shape(now));
	}

	@Test
	public void theJunctionTreesAreTheSameAsBefore() throws Exception {
		boolean debug = Debug.isDebugMode();
		Debug.setDebug(false);
		try {
			for (String path : NETS) {
				assertSameTree(path, load(path), load(path));
			}
			for (long seed = 1; seed <= 30; seed++) {
				int nodes = 5 + (int) (seed * 37 % 100);
				int maxParents = 1 + (int) (seed % 2);
				assertSameTree("seed " + seed, MinFillTriangulationTest.randomNet(seed, nodes, maxParents, 3),
						MinFillTriangulationTest.randomNet(seed, nodes, maxParents, 3));
			}
			ProbabilisticNetwork wide = wide(60);
			assertTrue("the parent's neighbours are searched as a set", wide.getNode("parent").getChildren().size() > 16);
			assertSameTree("wide", wide(60), wide);
		} finally {
			Debug.setDebug(debug);
		}
	}

	@Test
	public void theOrderFindsTheSamePositionsAsAList() {
		List<INode> nodes = new ArrayList<INode>();
		for (String name : new String[] { "a", "b", "c", "d" }) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(name);
			nodes.add(node);
		}
		nodes.add(nodes.get(1));	// the same node twice: the first position counts
		List<INode> order = new JunctionTreeAlgorithm.IndexedOrder(nodes);
		assertEquals(nodes, order);
		for (INode node : nodes) {
			assertEquals(node.getName(), nodes.indexOf(node), order.indexOf(node));
		}
		ProbabilisticNode other = new ProbabilisticNode();
		other.setName("other");
		assertEquals(-1, order.indexOf(other));
	}
}
