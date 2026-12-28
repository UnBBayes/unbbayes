package unbbayes.learning.mebn.sample;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * {@link ForwardSampler} on the ground network of Vehicle Identification for the spike's tiny population (#1911, slice 2): parents are drawn
 * before children, a seed fixes the world, and the sampled frequencies of the parentless nodes agree with their tables within sampling error.
 */
public class ForwardSamplerTest {

	private static ProbabilisticNetwork net;

	private static final Map<String, String> GIVEN = Grounder.givenStates(GrounderTest.tiny());

	@BeforeClass
	public static void ground() throws Exception {
		net = Grounder.ground(GrounderTest.vehicles(), GrounderTest.tiny());
	}

	/** Every node comes after all of its parents, and every node is visited once. */
	@Test
	public void parentsComeFirst() {
		List<Node> order = ForwardSampler.order(net);
		assertEquals(net.getNodes().size(), order.size());
		Map<Node, Integer> position = new HashMap<Node, Integer>();
		for (int i = 0; i < order.size(); i++) {
			position.put(order.get(i), i);
		}
		for (Node n : order) {
			for (INode p : n.getParentNodes()) {
				assertTrue(p.getName() + " after its child " + n.getName(), position.get(p) < position.get(n));
			}
		}
	}

	/** One world names a state of every node; the same seed gives the same world, another seed (almost surely) another one. */
	@Test
	public void aSeedFixesTheWorld() {
		Map<String, String> a = ForwardSampler.sample(net, GIVEN, new Random(7));
		Map<String, String> b = ForwardSampler.sample(net, GIVEN, new Random(7));
		assertEquals(net.getNodes().size(), a.size());
		assertEquals(a, b);
		for (Node n : net.getNodes()) {
			String state = a.get(n.getName());
			boolean known = false;
			for (int s = 0; s < n.getStatesSize(); s++) {
				known |= n.getStateAt(s).equals(state);
			}
			assertTrue(n.getName() + " drew an unknown state " + state, known);
		}
		List<Map<String, String>> many = ForwardSampler.sample(net, GIVEN, 7, 20);
		assertEquals(ForwardSampler.sample(net, GIVEN, new Random(ForwardSampler.worldSeed(7, 0))), many.get(0));
		boolean differs = false;
		for (Map<String, String> w : many) {
			differs |= !w.equals(a);
		}
		assertTrue("twenty worlds from different seeds were all the same", differs);
		assertNotEquals(ForwardSampler.sample(net, GIVEN, 7, 3), ForwardSampler.sample(net, GIVEN, 8, 3));
	}

	/**
	 * The Done-when check of #1911: the share of each state of a parentless node, over many worlds, is within 4.5 standard errors of the node's
	 * table (a false alarm about once in 150,000 cells).
	 */
	@Test
	public void parentlessFrequenciesAgreeWithTheirTables() {
		int worlds = 4000;
		List<Map<String, String>> sampled = ForwardSampler.sample(net, GIVEN, 20261223L, worlds);
		int checked = 0;
		for (Node n : net.getNodes()) {
			if (!n.getParentNodes().isEmpty() || GIVEN.keySet().stream().anyMatch(k -> k.equalsIgnoreCase(n.getName()))) {
				continue;
			}
			PotentialTable table = ((ProbabilisticNode) n).getProbabilityFunction();
			for (int s = 0; s < n.getStatesSize(); s++) {
				double p = table.getValue(s);
				int count = 0;
				for (Map<String, String> w : sampled) {
					count += w.get(n.getName()).equals(n.getStateAt(s)) ? 1 : 0;
				}
				double share = count / (double) worlds;
				double se = Math.sqrt(Math.max(p * (1 - p), 1e-12) / worlds);
				assertTrue(n.getName() + "=" + n.getStateAt(s) + ": sampled " + share + ", table " + p, Math.abs(share - p) <= 4.5 * se + 1e-9);
			}
			checked++;
		}
		assertEquals("TerrainType and Weather of r1 and r2", 4, checked);
	}

	/** A row with no mass is refused with the node's name instead of drawing a state at random. */
	@Test
	public void aRowWithNoMassIsRefused() throws Exception {
		ProbabilisticNetwork copy = Grounder.ground(GrounderTest.vehicles(), GrounderTest.tiny());
		ProbabilisticNode root = null;
		for (Node n : ForwardSampler.order(copy)) {
			if (n.getName().startsWith("TerrainType")) { // a parentless node with a real table
				root = (ProbabilisticNode) n;
				break;
			}
		}
		PotentialTable table = root.getProbabilityFunction();
		for (int i = 0; i < table.tableSize(); i++) {
			table.setValue(i, 0f);
		}
		try {
			ForwardSampler.sample(copy, GIVEN, new Random(1));
			throw new AssertionError("a row with no mass was sampled");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains(root.getName()));
			assertFalse(e.getMessage().isEmpty());
		}
	}

	/** A given relation keeps the population's value in every world: Location(o1) = r1 is data, not a coin flip. */
	@Test
	public void givenRelationsKeepTheirValues() {
		for (Map<String, String> w : ForwardSampler.sample(net, GIVEN, 3, 50)) {
			assertEquals("r1", state(w, "Location__O1"));
			assertEquals("r2", state(w, "Location__O3"));
			assertEquals("o2", state(w, "ReportedObject__P2"));
		}
	}

	/** A node's state in a world, its name compared without case (a node made from a finding keeps the population's spelling). */
	private static String state(Map<String, String> world, String node) {
		for (Map.Entry<String, String> e : world.entrySet()) {
			if (e.getKey().equalsIgnoreCase(node)) {
				return e.getValue();
			}
		}
		return null;
	}

	/** A given value that is not a state of its node is refused with both names. */
	@Test
	public void anUnknownGivenStateIsRefused() {
		Map<String, String> wrong = new HashMap<String, String>(GIVEN);
		wrong.put("Location__o1", "r9");
		try {
			ForwardSampler.sample(net, wrong, new Random(1));
			throw new AssertionError("an unknown given state was accepted");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("r9") && e.getMessage().toUpperCase().contains("LOCATION__O1"));
		}
	}

	/** Nearby seeds give unrelated worlds: the share of one fair choice over worlds 0..3999 of one run is near one half. */
	@Test
	public void worldSeedsAreScrambled() {
		assertNotEquals(ForwardSampler.worldSeed(1, 0), ForwardSampler.worldSeed(1, 1));
		assertNotEquals(ForwardSampler.worldSeed(1, 1), ForwardSampler.worldSeed(2, 0));
		int heads = 0;
		for (int k = 0; k < 4000; k++) {
			heads += new Random(ForwardSampler.worldSeed(42, k)).nextDouble() < 0.5 ? 1 : 0;
		}
		assertEquals(0.5, heads / 4000.0, 4.5 * Math.sqrt(0.25 / 4000));
	}

	/** A two-state node with a uniform table over itself and its parents (added later by edges). */
	private static ProbabilisticNode twoStates(ProbabilisticNetwork n, String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("x");
		node.appendState("y");
		node.getProbabilityFunction().addVariable(node);
		n.addNode(node);
		return node;
	}

	/** A -> B, every cell 0.5. */
	private static ProbabilisticNetwork chain() throws Exception {
		ProbabilisticNetwork n = new ProbabilisticNetwork("chain");
		ProbabilisticNode a = twoStates(n, "A");
		ProbabilisticNode b = twoStates(n, "B");
		n.addEdge(new Edge(a, b));
		for (ProbabilisticNode node : new ProbabilisticNode[] { a, b }) {
			PotentialTable t = node.getProbabilityFunction();
			for (int i = 0; i < t.tableSize(); i++) {
				t.setValue(i, 0.5f);
			}
		}
		return n;
	}

	/**
	 * A given node whose parent is drawn is refused, by name: keeping it would sample do(B), not the world given B, and B's table would generate
	 * no data (reviewer finding 1 and the TL on #2608). When its parent is given too, the world is the condition, and sampling goes on.
	 */
	@Test
	public void aKeptNodeWithADrawnParentIsRefused() throws Exception {
		ProbabilisticNetwork n = chain();
		Map<String, String> onlyB = new HashMap<String, String>();
		onlyB.put("B", "y");
		try {
			ForwardSampler.sample(n, onlyB, new Random(1));
			fail("B is kept while its parent A is drawn");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().startsWith("B is given or has evidence, but its parent A is drawn"));
		}
		Map<String, String> both = new HashMap<String, String>(onlyB);
		both.put("a", "x"); // names are compared without case
		Map<String, String> world = ForwardSampler.sample(n, both, new Random(1));
		assertEquals("x", world.get("A"));
		assertEquals("y", world.get("B"));
	}

	/** Checks that sampling is refused with a message that names {@code node} and the kind of evidence, also when the node is given by name. */
	private static void assertNotOneState(ProbabilisticNetwork n, String node) {
		Map<String, String> given = new HashMap<String, String>();
		for (int i = 0; i < 2; i++) {
			try {
				ForwardSampler.sample(n, given, new Random(1));
				fail("the evidence of " + node + " was taken for one observed state");
			} catch (IllegalArgumentException e) {
				assertTrue(e.getMessage(), e.getMessage().startsWith(node + " has evidence that isn't one observed state"));
			}
			given.put(node, "x");
		}
	}

	/** "Not x" is refused: it was taken for x (#4288). With three states two stay open; with two, the finding says "y", and is refused as well. */
	@Test
	public void notThisStateIsRefused() throws Exception {
		ProbabilisticNetwork two = chain();
		((ProbabilisticNode) two.getNode("A")).addFinding(0, true);
		assertNotOneState(two, "A");

		ProbabilisticNetwork three = new ProbabilisticNetwork("three");
		ProbabilisticNode c = twoStates(three, "C");
		c.appendState("z");
		for (int s = 0; s < 3; s++) {
			c.addFinding(s, true);
			assertNotOneState(three, "C");
		}
	}

	/** A number for each state is refused, also in a compiled network, where every state has a marginal: it was taken for the first state (#4288). */
	@Test
	public void uncertainEvidenceIsRefused() throws Exception {
		for (boolean compiled : new boolean[] { false, true }) {
			ProbabilisticNetwork n = chain();
			if (compiled) {
				new JunctionTreeAlgorithm(n).run();
			}
			((ProbabilisticNode) n.getNode("A")).addLikeliHood(new float[] { 0.2f, 0.8f });
			assertNotOneState(n, "A");
		}
	}

	/** The same after a propagation, which replaces the marginals: "not x" is refused and an observed state is kept (#4288). */
	@Test
	public void afterAPropagationTheKindIsStillKnown() throws Exception {
		for (boolean not : new boolean[] { true, false }) {
			ProbabilisticNetwork n = chain();
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(n);
			algorithm.run();
			((ProbabilisticNode) n.getNode("A")).addFinding(1, not);
			algorithm.propagate();
			if (not) {
				assertNotOneState(n, "A");
			} else {
				assertEquals("y", ForwardSampler.sample(n, new HashMap<String, String>(), new Random(1)).get("A"));
			}
		}
	}

	/**
	 * A finding that contradicts the network leaves 0 for every state after the propagation, so "not x" can't be told from x: both are refused,
	 * since there is no such world (#4288, the reviewer on #4314).
	 */
	@Test
	public void anImpossibleFindingIsRefusedAfterAPropagation() throws Exception {
		for (boolean not : new boolean[] { true, false }) {
			ProbabilisticNetwork n = chain();
			ProbabilisticNode a = (ProbabilisticNode) n.getNode("A");
			a.getProbabilityFunction().setValue(0, 1f); // x is certain
			a.getProbabilityFunction().setValue(1, 0f);
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(n);
			algorithm.run();
			a.addFinding(not ? 0 : 1, not);
			algorithm.propagate();
			assertEquals("the propagation leaves nothing", 0f, a.getMarginalAt(0) + a.getMarginalAt(1), 0f);
			assertNotOneState(n, "A");
		}
	}

	/** One observed state is still kept, whichever it is, and the nodes below it are drawn. */
	@Test
	public void anObservedStateIsKept() throws Exception {
		ProbabilisticNetwork n = chain();
		ProbabilisticNode a = (ProbabilisticNode) n.getNode("A");
		for (int s = 0; s < 2; s++) {
			a.addFinding(s);
			java.util.Set<String> below = new java.util.HashSet<String>();
			for (Map<String, String> w : ForwardSampler.sample(n, new HashMap<String, String>(), 5, 50)) {
				assertEquals(a.getStateAt(s), w.get("A"));
				below.add(w.get("B"));
			}
			assertEquals("B is drawn", 2, below.size());
		}
	}

	/** The grounding enters no evidence, although the population gives relations, so the command can't meet evidence that is refused (#4288). */
	@Test
	public void aGroundNetworkHasNoEvidence() {
		assertFalse(GIVEN.isEmpty());
		for (Node n : net.getNodes()) {
			assertFalse(n.getName(), ((ProbabilisticNode) n).hasEvidence());
		}
	}

	/** The row of a node is its table's row for the states its parents have in the world, in state order. */
	@Test
	public void aRowIsReadForTheParentsStates() throws Exception {
		ProbabilisticNetwork n = chain();
		ProbabilisticNode b = (ProbabilisticNode) n.getNode("B");
		PotentialTable t = b.getProbabilityFunction();
		int[] coord = new int[2];
		int self = t.getVariableAt(0) == b ? 0 : 1;
		coord[1 - self] = 1; // A = y
		coord[self] = 0;
		t.setValue(t.getLinearCoord(coord), 0.2f);
		coord[self] = 1;
		t.setValue(t.getLinearCoord(coord), 0.8f);
		Map<String, String> world = new HashMap<String, String>();
		world.put("A", "y");
		world.put("B", "x");
		double[] row = ForwardSampler.row(b, world);
		assertEquals(2, row.length);
		assertEquals(0.2, row[0], 1e-6);
		assertEquals(0.8, row[1], 1e-6);
	}
}
