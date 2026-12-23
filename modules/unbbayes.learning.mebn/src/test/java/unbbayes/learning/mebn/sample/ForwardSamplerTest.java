package unbbayes.learning.mebn.sample;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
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
			assertEquals("r1", w.get("Location__O1"));
			assertEquals("r2", w.get("Location__O3"));
			assertEquals("o2", w.get("ReportedObject__P2"));
		}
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
}
