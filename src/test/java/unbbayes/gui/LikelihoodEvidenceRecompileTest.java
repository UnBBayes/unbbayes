package unbbayes.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.junit.Assume;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.EqualWeightHeuristicsJunctionTreeAlgorithm;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.extension.bn.inference.AbstractInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * Likelihood evidence, back to edit mode, compile, likelihood evidence again (issue #3938). The nodes that the first
 * evidence added stayed in the network, and the later answers were wrong, usually without a message.
 * <p>
 * Each test takes the steps of the window, in a real {@link NetworkWindow}, and compares every answer after compiling
 * with a new network that gets only the evidence entered since then.
 */
public class LikelihoodEvidenceRecompileTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	/** Nodes in each network, all with two states. */
	private static final int NODES = 5;

	/** For each test below, at least one of these networks gave a wrong answer without the repair, with and without conditions. */
	private static final long[] SEEDS = { 3, 12, 19, 36 };

	/** The texts of the message boxes since the last propagation; only used on the Swing thread. */
	private static final List<String> MESSAGES = new ArrayList<String>();

	/** What the user does in edit mode. It is done to the window's network and to the new one. */
	private interface Change {
		void in(ProbabilisticNetwork net) throws Exception;
	}

	/** One piece of likelihood evidence. */
	private static final class Evidence {
		private final int node;
		private final float[] values;
		/** the node of the condition, or -1 */
		private final int condition;

		Evidence(Random random, ProbabilisticNetwork net, List<String> own, boolean conditions) {
			node = Integer.parseInt(own.get(random.nextInt(own.size())).substring(1));
			ProbabilisticNode target = node(net, node);
			int parent = -1;
			if (conditions && !target.getParentNodes().isEmpty() && random.nextBoolean()) {
				parent = Integer.parseInt(target.getParentNodes().get(0).getName().substring(1));
			}
			condition = parent;
			values = new float[parent < 0 ? 2 : 4];
			for (int i = 0; i < values.length; i++) {
				values[i] = .1f + .8f * random.nextFloat();
			}
		}

		void enterIn(ProbabilisticNetwork net) {
			ProbabilisticNode target = node(net, node);
			if (condition < 0) {
				target.addLikeliHood(values.clone());
			} else {
				target.addLikeliHood(values.clone(), Collections.<INode>singletonList(node(net, condition)));
			}
		}
	}

	private static ProbabilisticNode node(ProbabilisticNetwork net, int index) {
		return (ProbabilisticNode) net.getNode("N" + index);
	}

	private static ProbabilisticNode addNode(ProbabilisticNetwork net, int index) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("N" + index);
		node.setDescription("N" + index);
		node.appendState("yes");
		node.appendState("no");
		PotentialTable table = node.getProbabilityFunction();
		table.addVariable(node);
		net.addNode(node);
		return node;
	}

	/** Numbers that depend only on the seed and the node. */
	private static void fillTable(ProbabilisticNode node, long seed) {
		Random random = new Random(seed * 31 + node.getName().hashCode());
		PotentialTable table = node.getProbabilityFunction();
		for (int i = 0; i < table.tableSize(); i += 2) {
			float yes = .05f + .9f * random.nextFloat();
			table.setValue(i, yes);
			table.setValue(i + 1, 1 - yes);
		}
	}

	/** A connected network: each node has the one before it as its parent, and maybe one more. */
	private static ProbabilisticNetwork network(long seed) throws Exception {
		Random random = new Random(seed);
		ProbabilisticNetwork net = new ProbabilisticNetwork("net" + seed);
		for (int i = 0; i < NODES; i++) {
			addNode(net, i);
		}
		for (int child = 1; child < NODES; child++) {
			net.addEdge(new Edge(node(net, child - 1), node(net, child)));
			if (child > 1 && random.nextBoolean()) {
				net.addEdge(new Edge(node(net, random.nextInt(child - 1)), node(net, child)));
			}
		}
		for (int i = 0; i < NODES; i++) {
			fillTable(node(net, i), seed);
		}
		return net;
	}

	private static List<String> names(ProbabilisticNetwork net) {
		return names(net.getNodes());
	}

	/** Sorted, because a node that was deleted and brought back is the last one. */
	private static List<String> names(List<Node> nodes) {
		List<String> names = new ArrayList<String>();
		for (Node node : nodes) {
			names.add(node.getName());
		}
		Collections.sort(names);
		return names;
	}

	/**
	 * Runs the code on the Swing thread, as the buttons do, and throws what it throws. A message box would wait for a click
	 * for ever, so it is closed and its text is the failure.
	 */
	private static void onEdt(Change code) throws Throwable {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
		Timer closeMessages = new Timer(50, event -> {
			for (Window window : Window.getWindows()) {
				if (window instanceof JDialog && window.isShowing()) {
					Component content = ((JDialog) window).getContentPane().getComponent(0);
					if (content instanceof JOptionPane) {
						MESSAGES.add(String.valueOf(((JOptionPane) content).getMessage()));
						window.dispose();
					}
				}
			}
		});
		closeMessages.start();
		try {
			SwingUtilities.invokeAndWait(() -> {
				try {
					code.in(null);
				} catch (Throwable t) {
					failure.set(t);
				}
			});
		} finally {
			closeMessages.stop();
		}
		if (failure.get() != null) {
			throw failure.get();
		}
	}

	/** Propagates as the window does. */
	private static void propagate(String what, NetworkWindow window) {
		MESSAGES.clear();
		window.getController().propagate();
		assertEquals(what + ": no error message", Collections.emptyList(), MESSAGES);
	}

	private static void compile(NetworkWindow window) {
		assertTrue("compiles", window.getController().compileNetwork());
		window.changeToPNCompilationPane();
	}

	/** The answers of the network's own nodes: evidence nodes may be there too. */
	private static float[] answers(ProbabilisticNetwork net, List<String> own) {
		float[] answers = new float[own.size()];
		for (int i = 0; i < answers.length; i++) {
			answers[i] = ((ProbabilisticNode) net.getNode(own.get(i))).getMarginalAt(0);
		}
		return answers;
	}

	/** Enters likelihood evidence on nodes of the window's network, one after the other. */
	private static void enterEvidence(NetworkWindow window, Random random, boolean conditions, List<String> own) {
		ProbabilisticNetwork net = (ProbabilisticNetwork) window.getNet();
		for (int i = 0; i < 3; i++) {
			new Evidence(random, net, own, conditions).enterIn(net);
			window.getController().propagate();
		}
	}

	/**
	 * Compiles, then enters evidence in the window and in the new network, one piece after the other, and compares the answers.
	 *
	 * @param fresh a network like the window's, never compiled
	 */
	private static void compareWithNewNetwork(String what, NetworkWindow window, ProbabilisticNetwork fresh, Random random,
			boolean conditions) {
		ProbabilisticNetwork net = (ProbabilisticNetwork) window.getNet();
		List<String> own = names(fresh);
		compile(window);
		List<String> compiled = names(net);
		List<String> shown = names(net.getNodesCopy()); // the evidence tree has a row for each of these
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(fresh);
		algorithm.run();
		assertArrayEquals(what + ": after compiling", answers(fresh, own), answers(net, own), 1e-4f);
		for (int step = 1; step <= 4; step++) {
			Evidence evidence = new Evidence(random, fresh, own, conditions);
			evidence.enterIn(net);
			propagate(what + ": evidence " + step + " after compiling", window);
			evidence.enterIn(fresh);
			algorithm.propagate();
			assertArrayEquals(what + ": evidence " + step + " after compiling", answers(fresh, own), answers(net, own), 1e-3f);
		}
		assertEquals(what + ": the network has only its own nodes when it is compiled", own, compiled);
		assertEquals(what + ": the evidence tree has only these too", own, shown);
	}

	/** Evidence, edit mode, the change, compile, evidence again. */
	private static void check(String what, long seed, boolean conditions, Change change) throws Exception {
		ProbabilisticNetwork net = network(seed);
		ProbabilisticNetwork fresh = network(seed);
		change.in(fresh);
		Random random = new Random(seed);
		NetworkWindow window = new NetworkWindow(net);
		try {
			compile(window);
			enterEvidence(window, random, conditions, names(net));
			window.changeToPNEditionPane();
			change.in(net);
			compareWithNewNetwork(what + ", network " + seed + (conditions ? ", conditions" : ""), window, fresh, random, conditions);
		} finally {
			window.dispose();
		}
	}

	/** {@link #check(String, long, boolean, Change)} for each network, with and without conditions. */
	private static void check(String what, Change change) throws Throwable {
		onEdt(none -> {
			for (long seed : SEEDS) {
				check(what, seed, false, change);
				check(what, seed, true, change);
			}
		});
	}

	@Test
	public void nothingChanged() throws Throwable {
		check("nothing changed", net -> { });
	}

	@Test
	public void tableChanged() throws Throwable {
		check("table changed", net -> fillTable(node(net, 2), 99));
	}

	@Test
	public void arcAdded() throws Throwable {
		check("arc added", LikelihoodEvidenceRecompileTest::addArc);
	}

	/** Adds the first arc that is missing, if any. */
	private static void addArc(ProbabilisticNetwork net) throws Exception {
		for (int child = 2; child < NODES; child++) {
			for (int parent = 0; parent < child - 1; parent++) {
				if (net.hasEdge(node(net, parent), node(net, child)) < 0) {
					net.addEdge(new Edge(node(net, parent), node(net, child)));
					fillTable(node(net, child), 98);
					return;
				}
			}
		}
	}

	@Test
	public void arcRemoved() throws Throwable {
		check("arc removed", net -> {
			net.removeEdge(net.getEdge(node(net, 2), node(net, 3)));
			fillTable(node(net, 3), 97);
		});
	}

	@Test
	public void nodeAdded() throws Throwable {
		check("node added", net -> {
			addNode(net, NODES);
			net.addEdge(new Edge(node(net, 1), node(net, NODES)));
			fillTable(node(net, NODES), 96);
		});
	}

	@Test
	public void nodeRemoved() throws Throwable {
		check("node removed", net -> {
			net.removeNode(node(net, 3));
			fillTable(node(net, 4), 95);
		});
	}

	/** The step back brings the node back, but not the evidence nodes that were its children when it was deleted. */
	@Test
	public void nodeRemovedAndBroughtBackAfterCompiling() throws Throwable {
		onEdt(none -> {
			for (long seed : SEEDS) {
				ProbabilisticNetwork net = network(seed);
				Random random = new Random(seed);
				NetworkWindow window = new NetworkWindow(net);
				try {
					compile(window);
					enterEvidence(window, random, false, names(net));
					window.changeToPNEditionPane();
					GraphPane pane = window.getGraphPane();
					pane.selectNode(node(net, 3));
					pane.deleteSelection();
					assertEquals("N3 is deleted", null, net.getNode("N3"));
					compile(window);
					enterEvidence(window, random, false, Arrays.asList("N0", "N1", "N2", "N4"));
					window.changeToPNEditionPane();
					pane.undo();
					compareWithNewNetwork("deleted and brought back, network " + seed, window, network(seed), random, true);
				} finally {
					window.dispose();
				}
			}
		});
	}

	/**
	 * Another algorithm is chosen in edit mode, and then the first one again. The options window makes a new object for each
	 * choice, also for the algorithm that is already in use, so the current one doesn't know the evidence nodes of the one before.
	 */
	@Test
	public void anotherAlgorithmChosen() throws Throwable {
		onEdt(none -> {
			for (long seed : SEEDS) {
				for (boolean conditions : new boolean[] { false, true }) {
					ProbabilisticNetwork net = network(seed);
					List<String> own = names(net);
					Random random = new Random(seed);
					NetworkWindow window = new NetworkWindow(net);
					IInferenceAlgorithm first = window.getController().getInferenceAlgorithm();
					try {
						compile(window);
						enterEvidence(window, random, conditions, own);
						for (IInferenceAlgorithm next : new IInferenceAlgorithm[] { new JunctionTreeAlgorithm(),
								new EqualWeightHeuristicsJunctionTreeAlgorithm(), first }) {
							window.changeToPNEditionPane();
							window.getController().setInferenceAlgorithm(next);
							compareWithNewNetwork(next.getName() + " chosen, network " + seed, window, network(seed), random, conditions);
						}
					} finally {
						window.dispose();
					}
				}
			}
		});
	}

	/** The same with an algorithm in between that has no junction tree, such as the sampling plug-ins. */
	@Test
	public void algorithmWithoutJunctionTreeChosen() throws Throwable {
		onEdt(none -> {
			for (long seed : SEEDS) {
				ProbabilisticNetwork net = network(seed);
				List<String> own = names(net);
				Random random = new Random(seed);
				NetworkWindow window = new NetworkWindow(net);
				IInferenceAlgorithm first = window.getController().getInferenceAlgorithm();
				try {
					compile(window);
					enterEvidence(window, random, true, own);
					window.changeToPNEditionPane();
					window.getController().setInferenceAlgorithm(new Sampling());
					compile(window);
					assertEquals("the sampling gets only the network's own nodes", own, names(net));
					window.changeToPNEditionPane();
					window.getController().setInferenceAlgorithm(first);
					compareWithNewNetwork("junction tree again, network " + seed, window, network(seed), random, true);
				} finally {
					window.dispose();
				}
			}
		});
	}

	/**
	 * A program compiled the network and entered evidence before the window opened, and OK in the options window sets a new
	 * algorithm object. No algorithm object that the window ever had knows the evidence nodes, but the network does (#3967).
	 */
	@Test
	public void openedWithEvidenceAndOptionsSet() throws Throwable {
		onEdt(none -> {
			for (long seed : SEEDS) {
				for (IInferenceAlgorithm next : new IInferenceAlgorithm[] { new JunctionTreeAlgorithm(), new Sampling() }) {
					ProbabilisticNetwork net = network(seed);
					List<String> own = names(net);
					Random random = new Random(seed);
					JunctionTreeAlgorithm program = new JunctionTreeAlgorithm(net);
					program.run();
					for (int i = 0; i < 3; i++) {
						new Evidence(random, net, own, true).enterIn(net);
						program.propagate();
					}
					assertTrue("the evidence added nodes", net.getNodeCount() > NODES);
					NetworkWindow window = new NetworkWindow(net);
					try {
						window.getController().setInferenceAlgorithm(next);
						if (next instanceof Sampling) {
							compile(window);
							assertEquals("the sampling gets only the network's own nodes", own, names(net));
						} else {
							compareWithNewNetwork("opened with evidence, network " + seed, window, network(seed), random, true);
						}
					} finally {
						window.dispose();
					}
				}
			}
		});
	}

	/** Stands for the sampling plug-ins; it calculates nothing. */
	private static final class Sampling extends AbstractInferenceAlgorithm {
		public void run() {
		}

		public void reset() {
		}

		public void propagate() {
		}

		public String getName() {
			return "sampling";
		}

		public String getDescription() {
			return "sampling";
		}
	}
}
