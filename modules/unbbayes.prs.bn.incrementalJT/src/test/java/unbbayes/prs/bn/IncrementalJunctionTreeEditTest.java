package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;

import java.io.File;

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
		});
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
