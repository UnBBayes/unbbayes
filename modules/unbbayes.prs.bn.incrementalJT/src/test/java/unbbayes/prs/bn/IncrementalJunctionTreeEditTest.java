package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Collection;
import java.util.Map;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.exception.InvalidParentException;

/**
 * Recompiling with {@link IncrementalJunctionTreeAlgorithm} after an edit gives the same probabilities as
 * compiling the edited network from scratch (issue #578). The editor compiles by calling
 * {@link IncrementalJunctionTreeAlgorithm#setNetwork(unbbayes.prs.Graph)} and
 * {@link IncrementalJunctionTreeAlgorithm#run()} on the same instance, so the second compile may reuse the
 * junction tree of the first ({@code runDynamicJunctionTreeCompilation}). That reuse used to keep the old
 * probabilities when a node's table changed.
 * <p>
 * The network is {@code examples/bn/net/asia.net} (8 nodes, yes/no each), with the size threshold lowered to 2
 * so that it counts as large.
 */
public class IncrementalJunctionTreeEditTest {

	/** The network, from the repository folder; the tests run in the module's folder. */
	private static final File ASIA = new File("../../examples/bn/net/asia.net");

	/** Largest difference allowed between a marginal and the one compiled from scratch. */
	private static final float TOLERANCE = 1e-5f;

	/** An edit of the network, done once on the incremental network and once on the reference. */
	private interface Edit {
		void apply(ProbabilisticNetwork net) throws Exception;
	}

	/** The incremental junction tree, counting how often it reuses the previous junction tree. */
	private static final class CountingIncrementalJunctionTree extends IncrementalJunctionTreeAlgorithm {
		int dynamicCompilations;

		@Override
		protected void runDynamicJunctionTreeCompilation() throws InvalidParentException {
			dynamicCompilations++;
			super.runDynamicJunctionTreeCompilation();
		}
	}

	/** Changing a probability table, and nothing else, changes the probabilities. */
	@Test
	public void aChangedTableIsUsed() throws Exception {
		CountingIncrementalJunctionTree algorithm = compileEditAndCompare(new Edit() {
			public void apply(ProbabilisticNetwork net) {
				// A = yes becomes certain
				PotentialTable table = ((ProbabilisticNode) net.getNode("A")).getProbabilityFunction();
				table.setValue(0, 1f);
				table.setValue(1, 0f);
			}
		});
		assertEquals("A after the edit", 1f, marginal(algorithm.getNet(), "A", 0), TOLERANCE);
	}

	/** A new arc between existing nodes changes the child's table, and the new table is used. */
	@Test
	public void aNewArcIsUsed() throws Exception {
		compileEditAndCompare(new Edit() {
			public void apply(ProbabilisticNetwork net) throws Exception {
				// visit to Asia -> dyspnoea, far apart in the junction tree
				Node child = net.getNode("D");
				net.addEdge(new Edge(net.getNode("A"), child));
				fill(((ProbabilisticNode) child).getProbabilityFunction(), 0.5f);
			}
		});
	}

	/** A new node with a parent: its table depends on the parent, and the probabilities are right. */
	@Test
	public void aNewChildIsRight() throws Exception {
		compileEditAndCompare(new Edit() {
			public void apply(ProbabilisticNetwork net) throws Exception {
				addChildOfD(net);
			}
		});
	}

	/**
	 * A node removed from a network that keeps its cliques leaves the tree. The algorithm learns which one from the previous network,
	 * whose node is another object with the same name (issue #37). The reused tree can't be left with an empty clique, so the whole
	 * network is then compiled.
	 */
	@Test
	public void aRemovedNodeLeavesTheTree() throws Exception {
		ProbabilisticNetwork net = asia();
		net.addNode(node("Alone"));
		fill(((ProbabilisticNode) net.getNode("Alone")).getProbabilityFunction(), 0.5f);
		CountingIncrementalJunctionTree algorithm = new CountingIncrementalJunctionTree();
		algorithm.setDynamicJunctionTreeNetSizeThreshold(2);
		compile(algorithm, net);
		net.removeNode(net.getNode("Alone"), false);
		compile(algorithm, net);
		assertEquals("the incremental compile was tried", 1, algorithm.dynamicCompilations);
		for (Clique clique : algorithm.getJunctionTree().getCliques()) {
			for (Node node : clique.getNodesList()) {
				assertFalse("the removed node is still in " + clique, "Alone".equals(node.getName()));
			}
		}
		assertSameAsFullCompile(net);
	}

	/** A removed node with arcs, here a leaf with several parents, means a full compile, and the probabilities are right. */
	@Test
	public void aRemovedLeafWithSeveralParentsIsRight() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("leaf");
		add(net, "A", new float[] { .7f });
		add(net, "B", new float[] { .2f });
		add(net, "C", new float[] { .3f, .4f }, "B");
		add(net, "D", new float[] { .6f, .9f }, "B");
		add(net, "E", new float[] { .4f, .5f, .6f, .7f }, "C", "D");
		ProbabilisticNode leaf = add(net, "L", new float[] { .2f, .6f, .8f, .7f, .1f, .4f, .4f, .4f }, "A", "B", "D");
		CountingIncrementalJunctionTree algorithm = new CountingIncrementalJunctionTree();
		algorithm.setDynamicJunctionTreeNetSizeThreshold(2);
		compile(algorithm, net);
		net.removeNode(leaf, false);
		compile(algorithm, net);
		assertEquals("the incremental compile was tried", 1, algorithm.dynamicCompilations);
		assertSameAsFullCompile(net);
	}

	/** Adds a node with the states yes and no, its parents, and the probability of yes for each of their configurations. */
	private static ProbabilisticNode add(ProbabilisticNetwork net, String name, float[] yes, String... parents) throws Exception {
		ProbabilisticNode node = node(name);
		net.addNode(node);
		for (String parent : parents) {
			net.addEdge(new Edge(net.getNode(parent), node));
		}
		PotentialTable table = node.getProbabilityFunction();
		for (int i = 0; i < yes.length; i++) {
			table.setValue(2 * i, yes[i]);
			table.setValue(2 * i + 1, 1 - yes[i]);
		}
		return node;
	}

	private static void addChildOfD(ProbabilisticNetwork net) throws Exception {
		ProbabilisticNode node = node("New");
		net.addNode(node);
		net.addEdge(new Edge(net.getNode("D"), node));
		// P(New = yes) is 0.9 if D = yes, 0.2 if D = no
		PotentialTable table = node.getProbabilityFunction();
		float[] values = { 0.9f, 0.1f, 0.2f, 0.8f };
		for (int i = 0; i < table.tableSize(); i++) {
			table.setValue(i, values[i]);
		}
	}

	/**
	 * The same without the protection of #578, as the Markov Engine sets it. The clique that the dynamic compilation makes for a
	 * new node has no place for the node's parents, so the whole network is compiled (issue #37).
	 */
	@Test
	public void aNewChildIsRightWithoutTheProtection() throws Exception {
		ProbabilisticNetwork net = asia();
		PartsJunctionTree algorithm = new PartsJunctionTree();
		compile(algorithm, net);
		addChildOfD(net);
		compile(algorithm, net);
		assertSameAsFullCompile(net);
		assertEquals("parts compiled", 0, algorithm.parts + algorithm.refused);
	}

	/**
	 * A part of the network whose nodes have parents outside of it isn't compiled alone, because its tables would lose those
	 * parents (issue #37). Each arc that can be added to asia is tried, without the protection of #578.
	 */
	@Test
	public void aPartWithParentsOutsideIsNotCompiledAlone() throws Exception {
		int refused = 0;
		int size = asia().getNodeCount();
		for (int from = 0; from < size; from++) {
			for (int to = 0; to < size; to++) {
				ProbabilisticNetwork net = asia();
				Node parent = net.getNodeAt(from);
				Node child = net.getNodeAt(to);
				if (from == to || net.hasEdge(parent, child) >= 0) {
					continue;
				}
				PartsJunctionTree algorithm = new PartsJunctionTree();
				compile(algorithm, net);
				net.addEdge(new Edge(parent, child));
				if (net.hasCycle()) {
					continue;
				}
				fill(((ProbabilisticNode) child).getProbabilityFunction(), 0.5f);
				compile(algorithm, net);
				if (algorithm.refused > 0) {
					refused++;
					assertSameAsFullCompile(net);
				}
			}
		}
		assertTrue("no arc made such a part, so this test shows nothing", refused > 0);
	}

	/** A new node without parents still reuses the previous junction tree, and its probabilities are right. */
	@Test
	public void aNewRootReusesTheJunctionTree() throws Exception {
		CountingIncrementalJunctionTree algorithm = compileEditAndCompare(new Edit() {
			public void apply(ProbabilisticNetwork net) throws Exception {
				ProbabilisticNode node = node("New");
				net.addNode(node);
				PotentialTable table = node.getProbabilityFunction();
				table.setValue(0, 0.3f);
				table.setValue(1, 0.7f);
			}
		});
		assertEquals("dynamic compilations", 1, algorithm.dynamicCompilations);
	}

	/**
	 * Compiles the network incrementally, applies the edit, compiles again with the same instance as the editor
	 * does, and compares every marginal with the edited network compiled from scratch.
	 *
	 * @return the incremental algorithm, after both compilations
	 */
	private static CountingIncrementalJunctionTree compileEditAndCompare(Edit edit) throws Exception {
		ProbabilisticNetwork net = asia();
		CountingIncrementalJunctionTree algorithm = new CountingIncrementalJunctionTree();
		algorithm.setToHaltOnDynamicJunctionTreeFailure(true);
		algorithm.setDynamicJunctionTreeNetSizeThreshold(2);
		compile(algorithm, net);
		edit.apply(net);
		compile(algorithm, net);

		ProbabilisticNetwork reference = asia();
		edit.apply(reference);
		new JunctionTreeAlgorithm(reference).run();
		for (Node expected : reference.getNodes()) {
			for (int state = 0; state < expected.getStatesSize(); state++) {
				assertEquals(expected.getName() + " = " + expected.getStateAt(state),
						marginal(reference, expected.getName(), state), marginal(net, expected.getName(), state),
						TOLERANCE);
			}
		}
		return algorithm;
	}

	/** Compiles incrementally whatever changed, stops on any error, and counts the parts it compiled or refused to compile. */
	private static class PartsJunctionTree extends IncrementalJunctionTreeAlgorithm {
		int parts;
		int refused;

		PartsJunctionTree() {
			setToHaltOnDynamicJunctionTreeFailure(true);
			setDynamicJunctionTreeNetSizeThreshold(2);
			setToCompileNormallyWhenTablesChange(false);
		}

		@Override
		protected Map<IJunctionTree, Collection<Clique>> getCompiledPrimeDecompositionSubnets(Collection<Clique> clusters,
				IJunctionTree decompositionTree, Map<Clique, Clique> cliqueToCluster) throws InvalidParentException {
			Map<IJunctionTree, Collection<Clique>> compiled =
					super.getCompiledPrimeDecompositionSubnets(clusters, decompositionTree, cliqueToCluster);
			if (compiled == null) {
				refused++;
			} else {
				parts += compiled.size();
			}
			return compiled;
		}
	}

	/** Compares every probability of the compiled network with a full compile of a copy of it. */
	private static void assertSameAsFullCompile(ProbabilisticNetwork net) throws Exception {
		float[][] found = new float[net.getNodeCount()][];
		for (int i = 0; i < found.length; i++) {
			ProbabilisticNode node = (ProbabilisticNode) net.getNodeAt(i);
			found[i] = new float[node.getStatesSize()];
			for (int state = 0; state < found[i].length; state++) {
				found[i][state] = node.getMarginalAt(state);
			}
		}
		new JunctionTreeAlgorithm(net).run();
		for (int i = 0; i < found.length; i++) {
			ProbabilisticNode node = (ProbabilisticNode) net.getNodeAt(i);
			for (int state = 0; state < found[i].length; state++) {
				assertEquals(node.getName() + " = " + node.getStateAt(state), node.getMarginalAt(state), found[i][state], TOLERANCE);
			}
		}
	}

	/** What the editor's compile does: reset the evidence, set the network, run. */
	private static void compile(IncrementalJunctionTreeAlgorithm algorithm, ProbabilisticNetwork net) {
		net.resetEvidences();
		algorithm.setNetwork(net);
		algorithm.run();
	}

	/** @return {@code asia.net}, as File &gt; Open reads it */
	private static ProbabilisticNetwork asia() throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(ASIA);
	}

	/** @return a new node with the states yes and no */
	private static ProbabilisticNode node(String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		return node;
	}

	private static void fill(PotentialTable table, float value) {
		for (int i = 0; i < table.tableSize(); i++) {
			table.setValue(i, value);
		}
	}

	private static float marginal(ProbabilisticNetwork net, String name, int state) {
		return ((ProbabilisticNode) net.getNode(name)).getMarginalAt(state);
	}
}
