package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.TreeMap;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;

/**
 * Round-trip tests for {@link NodeGroupSnapshot}, the model side of undo/redo for delete,
 * cut and paste (issue #12, ADR-002): remove → restore must give back exactly the network
 * there was before, and restore → remove exactly the one after.
 */
public class NodeGroupSnapshotTest {

	private static ProbabilisticNetwork load(String path) throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File(path));
	}

	private static ProbabilisticNetwork chestClinic() throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(
				new File(NodeGroupSnapshotTest.class.getResource("/ChestClinic2.net").toURI()));
	}

	/**
	 * Everything undo must preserve, as text: per node (by name) its states, position,
	 * parents in list order, table variables in order and table values; and the arcs.
	 */
	public static String signature(ProbabilisticNetwork net) {
		TreeMap<String, String> byName = new TreeMap<String, String>();
		for (Node node : net.getNodes()) {
			StringBuilder sb = new StringBuilder();
			List<String> states = new ArrayList<String>();
			for (int i = 0; i < node.getStatesSize(); i++) {
				states.add(node.getStateAt(i));
			}
			sb.append("states=").append(states);
			sb.append(" pos=").append(node.getPosition());
			List<String> parents = new ArrayList<String>();
			for (Node parent : node.getParents()) {
				parents.add(parent.getName());
			}
			sb.append(" parents=").append(parents);
			PotentialTable table = SelectionSnapshot.tableOf(node);
			if (table != null) {
				List<String> vars = new ArrayList<String>();
				for (int i = 0; i < table.variableCount(); i++) {
					vars.add(table.getVariableAt(i).getName());
				}
				float[] values = new float[table.tableSize()];
				for (int i = 0; i < values.length; i++) {
					values[i] = table.getValue(i);
				}
				sb.append(" table=").append(vars).append(Arrays.toString(values));
			}
			byName.put(node.getName(), sb.toString());
		}
		List<String> arcs = new ArrayList<String>();
		for (Edge edge : net.getEdges()) {
			arcs.add(edge.getOriginNode().getName() + "->" + edge.getDestinationNode().getName());
		}
		Collections.sort(arcs);
		return byName + " arcs=" + arcs;
	}

	/** Delete → undo → redo for one group of nodes and arcs. */
	private static void roundTrip(ProbabilisticNetwork net, List<Node> nodes, List<Edge> arcs) {
		String before = signature(net);
		NodeGroupSnapshot snapshot = NodeGroupSnapshot.capture(net, nodes, arcs);
		snapshot.removeFrom(net); // delete
		String after = signature(net);
		assertNotEquals("removing must change the network", before, after);

		snapshot.restoreInto(net); // undo
		assertEquals("undo must restore " + nodes + " " + arcs, before, signature(net));
		if (!nodes.isEmpty()) {
			assertSame("undo brings back the same node objects", nodes.get(0), net.getNode(nodes.get(0).getName()));
		}

		snapshot.removeFrom(net); // redo
		assertEquals("redo must delete again", after, signature(net));
		snapshot.restoreInto(net); // undo again
		assertEquals(before, signature(net));
	}

	/** Every single node of ChestClinic2 and of the shipped asia.net. */
	@Test
	public void deleteAndRestoreEachNode() throws Exception {
		for (ProbabilisticNetwork net : Arrays.asList(chestClinic(), load("examples/bn/net/asia.net"))) {
			for (Node node : new ArrayList<Node>(net.getNodes())) {
				roundTrip(net, Collections.singletonList(node), Collections.<Edge> emptyList());
			}
		}
	}

	/** A group with an arc inside it and arcs to parents and children outside it. */
	@Test
	public void deleteAndRestoreGroup() throws Exception {
		ProbabilisticNetwork net = chestClinic();
		roundTrip(net, Arrays.asList(net.getNode("Tuberculosis"), net.getNode("TuberculosisOrCancer")),
				Collections.<Edge> emptyList());
		roundTrip(net, new ArrayList<Node>(net.getNodes()), Collections.<Edge> emptyList());
	}

	/** Arcs deleted on their own: the child's table must come back exactly. */
	@Test
	public void deleteAndRestoreArcs() throws Exception {
		ProbabilisticNetwork net = chestClinic();
		for (Edge edge : new ArrayList<Edge>(net.getEdges())) {
			roundTrip(net, Collections.<Node> emptyList(), Collections.singletonList(edge));
		}
		roundTrip(net, Collections.<Node> emptyList(), new ArrayList<Edge>(net.getEdges()));
	}

	/** Restoring a node whose name has been taken since is refused, not silently merged. */
	@Test(expected = IllegalStateException.class)
	public void restoreRefusesTakenName() throws Exception {
		ProbabilisticNetwork net = chestClinic();
		Node asia = net.getNode("Asia");
		NodeGroupSnapshot snapshot = NodeGroupSnapshot.capture(net, Collections.singletonList(asia),
				Collections.<Edge> emptyList());
		snapshot.removeFrom(net);
		ProbabilisticNode other = new ProbabilisticNode();
		other.setName("Asia");
		net.addNode(other);
		snapshot.restoreInto(net);
	}

	/** An arc whose other end was removed later is skipped on restore, not left dangling. */
	@Test
	public void restoreSkipsArcsToNodesThatAreGone() throws Exception {
		ProbabilisticNetwork net = chestClinic();
		Node xray = net.getNode("Xray");
		NodeGroupSnapshot snapshot = NodeGroupSnapshot.capture(net, Collections.singletonList(xray),
				Collections.<Edge> emptyList());
		snapshot.removeFrom(net);
		net.removeNode(net.getNode("TuberculosisOrCancer")); // Xray's parent
		snapshot.restoreInto(net);
		assertSame(xray, net.getNode("Xray"));
		assertEquals(0, xray.getParents().size());
		for (Edge edge : net.getEdges()) {
			assertNotEquals("TuberculosisOrCancer", edge.getOriginNode().getName());
		}
	}

	/** A name conflict on one node of a group changes nothing: no node is half-restored. */
	@Test
	public void nameConflictRestoresNothing() throws Exception {
		ProbabilisticNetwork net = chestClinic();
		Node asia = net.getNode("Asia");
		Node smoker = net.getNode("Smoker");
		NodeGroupSnapshot snapshot = NodeGroupSnapshot.capture(net, Arrays.asList(asia, smoker),
				Collections.<Edge> emptyList());
		snapshot.removeFrom(net);
		ProbabilisticNode other = new ProbabilisticNode();
		other.setName("Smoker");
		net.addNode(other);
		String before = signature(net);
		try {
			snapshot.restoreInto(net);
		} catch (IllegalStateException expected) {
			// expected
		}
		assertEquals(before, signature(net));
	}

	/** A two-state root node set up the way the editor's "add node" tool makes one. */
	private static ProbabilisticNode newRoot(String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("s0");
		node.appendState("s1");
		PotentialTable table = node.getProbabilityFunction();
		table.addVariable(node);
		table.setValue(0, 0.3f);
		table.setValue(1, 0.7f);
		return node;
	}

	/** Add node → undo → redo → undo, captured right after the add as the editor does. */
	@Test
	public void addedNodeRoundTrip() throws Exception {
		ProbabilisticNetwork net = chestClinic();
		String before = signature(net);
		ProbabilisticNode added = newRoot("Added");
		net.addNode(added);
		String after = signature(net);
		NodeGroupSnapshot snapshot = NodeGroupSnapshot.capture(net,
				Collections.singletonList(added), Collections.<Edge> emptyList());

		snapshot.removeFrom(net); // undo the add
		assertEquals(before, signature(net));
		snapshot.restoreInto(net); // redo
		assertEquals(after, signature(net));
		assertSame(added, net.getNode("Added"));
	}

	/**
	 * Add arc → (edit the child's bigger table) → undo → redo, for an arc into every node.
	 * Undo must give the child's table from before the add exactly, which averaging the
	 * new parent away does not once the bigger table has been edited; so the editor saves
	 * the child's table first ({@link NodeGroupSnapshot#captureTables}).
	 */
	@Test
	public void addedArcRoundTripRestoresTheTableFromBefore() throws Exception {
		ProbabilisticNetwork net = chestClinic();
		ProbabilisticNode root = newRoot("Root");
		net.addNode(root);
		for (Node child : new ArrayList<Node>(net.getNodes())) {
			if (child == root) {
				continue;
			}
			String before = signature(net);
			NodeGroupSnapshot.TableState tablesBefore = NodeGroupSnapshot
					.captureTables(Collections.singletonList(child));
			Edge edge = new Edge(root, child);
			net.addEdge(edge);
			// the user then edits the new column of the child's table
			PotentialTable table = SelectionSnapshot.tableOf(child);
			int last = table.tableSize() - 1;
			table.setValue(last, 1 - table.getValue(last));
			String after = signature(net);
			NodeGroupSnapshot snapshot = NodeGroupSnapshot.capture(net,
					Collections.<Node> emptyList(), Collections.singletonList(edge));

			snapshot.removeFrom(net); // undo the add
			tablesBefore.restore();
			assertEquals("undo of arc into " + child, before, signature(net));
			snapshot.restoreInto(net); // redo
			assertEquals("redo of arc into " + child, after, signature(net));
			snapshot.removeFrom(net); // leave the network as it was for the next child
			tablesBefore.restore();
			assertEquals(before, signature(net));
		}
	}

	/** sameAs tells apart tables that differ in one value, and matches an unchanged copy. */
	@Test
	public void tableStateSameAs() throws Exception {
		ProbabilisticNetwork net = chestClinic();
		List<Node> owners = Arrays.asList(net.getNode("Smoker"), net.getNode("Bronchitis"));
		NodeGroupSnapshot.TableState first = NodeGroupSnapshot.captureTables(owners);
		assertTrue(first.sameAs(NodeGroupSnapshot.captureTables(owners)));
		PotentialTable table = SelectionSnapshot.tableOf(net.getNode("Bronchitis"));
		table.setValue(0, table.getValue(0) + 0.5f);
		assertFalse(first.sameAs(NodeGroupSnapshot.captureTables(owners)));
		assertFalse(first.sameAs(null));
	}

	/**
	 * A saved table is not written back over a table of another size (a state was added
	 * since): the values would land in the wrong cells, so the table is left alone.
	 */
	@Test
	public void restoreSkipsATableOfAnotherSize() throws Exception {
		ProbabilisticNetwork net = chestClinic();
		Node smoker = net.getNode("Smoker");
		NodeGroupSnapshot.TableState saved = NodeGroupSnapshot.captureTables(
				Collections.singletonList(smoker));
		smoker.appendState("sometimes");
		String grown = signature(net);
		saved.restore();
		assertEquals(grown, signature(net));
	}
}
