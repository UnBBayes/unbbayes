package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import org.junit.Test;

import unbbayes.mcp.NetworkFacade.DSeparationResult;
import unbbayes.mcp.NetworkFacade.NodeInfo;

/**
 * d_separated (#186, step 2.2 of #138) on asia.net, whose edges are A -> T, S -> L, S -> B, T -> E,
 * L -> E, E -> X, E -> D and B -> D (A visit to Asia, T tuberculosis, S smoking, L lung cancer,
 * B bronchitis, E "tuberculosis or lung cancer", X positive X-ray, D dyspnoea).
 */
public class DSeparationTest {

	private final NetworkFacade facade = new NetworkFacade(ServerConfig.of(Fixtures.root()));

	private static List<String> list(String... names) {
		return Arrays.asList(names);
	}

	private DSeparationResult asia(List<String> x, List<String> y, List<String> z) throws ToolException {
		return facade.dSeparated(facade.open(Fixtures.path("asia.net")).id(), x, y, z);
	}

	private static Set<String> set(List<String> names) {
		return new TreeSet<String>(names);
	}

	/** The textbook cases; each expected answer is reasoned by hand in the comment above it. */
	@Test
	public void testAsiaTextbookCases() throws Exception {
		// No evidence: are A and S independent? Yes. The only path is A -> T -> E <- L <- S, and E is a
		// collider with no observed descendant, so it blocks. The nodes d-separated from A are those
		// connected to it only through E: S, L and B. T, E, X and D are descendants of A (open chains).
		DSeparationResult result = asia(list("A"), list("S"), list());
		assertTrue(result.dSeparated());
		assertEquals(set(list("S", "L", "B")), set(result.dSeparatedFromX()));

		// Given E: the collider E is observed, so A -> T -> E <- L <- S is open: A and S are dependent.
		// Only X stays d-separated from A: its single parent E is observed (E -> X is blocked).
		result = asia(list("A"), list("S"), list("E"));
		assertFalse(result.dSeparated());
		assertEquals(set(list("X")), set(result.dSeparatedFromX()));

		// T and L: independent a priori (T -> E <- L, unobserved collider) ...
		assertTrue(asia(list("T"), list("L"), list()).dSeparated());
		// ... but dependent given E: observing the common effect E "explains away".
		assertFalse(asia(list("T"), list("L"), list("E")).dSeparated());

		// Given X: X is a descendant of the collider E, so observing it opens T -> E <- L <- S as well:
		// T and S are NOT d-separated. Nothing is d-separated from T given X: A is its parent, E and D
		// are reached through open chains, and L, S and B through the opened collider E.
		result = asia(list("T"), list("S"), list("X"));
		assertFalse(result.dSeparated());
		assertEquals(Collections.emptyList(), result.dSeparatedFromX());

		// Given L: the chain S -> L -> E is blocked at L, and the collider E is unobserved, so T and S
		// are d-separated.
		assertTrue(asia(list("T"), list("S"), list("L")).dSeparated());

		// Given T: the chain A -> T -> E -> X is blocked at T, which is A's only child: every other node
		// is d-separated from A.
		result = asia(list("A"), list("X"), list("T"));
		assertTrue(result.dSeparated());
		assertEquals(set(list("S", "L", "B", "E", "X", "D")), set(result.dSeparatedFromX()));

		// Given L and B: S reaches D through S -> L -> E -> D (blocked at L) and S -> B -> D (blocked at
		// B), so S and D are d-separated.
		assertTrue(asia(list("S"), list("D"), list("L", "B")).dSeparated());

		// Given E: A -> T -> E <- L <- S -> B -> D is open (E is an observed collider; L, S and B are
		// unobserved chains or forks), so A and D are dependent even though E blocks A -> T -> E -> D.
		assertFalse(asia(list("A"), list("D"), list("E")).dSeparated());

		// Sets: {A, T} and {S, B} are d-separated without evidence (every path goes through the collider E).
		assertTrue(asia(list("A", "T"), list("S", "B"), list()).dSeparated());
		// ... but not given D, a descendant of E.
		assertFalse(asia(list("A", "T"), list("S", "B"), list("D")).dSeparated());

		// Without Y, only the set is returned.
		result = asia(list("A"), list(), list());
		assertNull(result.dSeparated());
		assertEquals(set(list("S", "L", "B")), set(result.dSeparatedFromX()));
	}

	/**
	 * Cross-check against an independent implementation (the "reachable" algorithm of Koller and
	 * Friedman, Probabilistic Graphical Models, algorithm 3.1) on every pair of asia.net with every Z
	 * of up to 3 nodes, and on random queries on alarm.xml (37 nodes).
	 */
	@Test
	public void testAgreesWithReachableAlgorithm() throws Exception {
		String asia = facade.open(Fixtures.path("asia.net")).id();
		List<NodeInfo> nodes = facade.listNodes(asia);
		List<String> names = new ArrayList<String>();
		nodes.forEach(n -> names.add(n.name()));
		List<List<String>> givens = new ArrayList<List<String>>();
		subsets(names, 3, 0, new ArrayList<String>(), givens);
		int checked = 0;
		for (List<String> z : givens) {
			for (String x : names) {
				if (z.contains(x)) {
					continue;
				}
				Set<String> reachable = reachable(nodes, x, z);
				DSeparationResult result = facade.dSeparated(asia, list(x), list(), z);
				Set<String> expected = new TreeSet<String>(names);
				expected.removeAll(reachable);
				expected.remove(x);
				expected.removeAll(z);
				assertEquals(x + " | " + z, expected, set(result.dSeparatedFromX()));
				for (String y : names) {
					if (!y.equals(x) && !z.contains(y)) {
						assertEquals(x + ", " + y + " | " + z, !reachable.contains(y),
								facade.dSeparated(asia, list(x), list(y), z).dSeparated());
						checked++;
					}
				}
			}
		}
		assertTrue(checked > 1000);

		String alarm = facade.open(Fixtures.path("alarm.xml")).id();
		List<NodeInfo> alarmNodes = facade.listNodes(alarm);
		Random random = new Random(138);
		for (int i = 0; i < 40; i++) {
			List<String> shuffled = new ArrayList<String>();
			alarmNodes.forEach(n -> shuffled.add(n.name()));
			Collections.shuffle(shuffled, random);
			String x = shuffled.get(0);
			List<String> z = shuffled.subList(1, 1 + random.nextInt(5));
			Set<String> expected = new TreeSet<String>(shuffled);
			expected.removeAll(reachable(alarmNodes, x, z));
			expected.remove(x);
			expected.removeAll(z);
			assertEquals(x + " | " + z, expected, set(facade.dSeparated(alarm, list(x), list(), z).dSeparatedFromX()));
		}
	}

	private static void subsets(List<String> names, int max, int from, List<String> current, List<List<String>> out) {
		out.add(new ArrayList<String>(current));
		if (current.size() == max) {
			return;
		}
		for (int i = from; i < names.size(); i++) {
			current.add(names.get(i));
			subsets(names, max, i + 1, current, out);
			current.remove(current.size() - 1);
		}
	}

	/** Koller and Friedman, algorithm 3.1: the nodes reachable from x via active trails given z. */
	private static Set<String> reachable(List<NodeInfo> nodes, String x, List<String> z) {
		Map<String, NodeInfo> byName = new HashMap<String, NodeInfo>();
		nodes.forEach(n -> byName.put(n.name(), n));
		// phase 1: z and its ancestors
		Set<String> ancestorsOfZ = new HashSet<String>();
		Deque<String> toVisit = new ArrayDeque<String>(z);
		while (!toVisit.isEmpty()) {
			String node = toVisit.pop();
			if (ancestorsOfZ.add(node)) {
				toVisit.addAll(byName.get(node).parents());
			}
		}
		// phase 2: traverse (node, direction) pairs; true = arrived from a child ("up")
		Set<String> visited = new HashSet<String>();
		Set<String> reachable = new HashSet<String>();
		Deque<Object[]> queue = new ArrayDeque<Object[]>();
		queue.add(new Object[] {x, Boolean.TRUE});
		while (!queue.isEmpty()) {
			Object[] entry = queue.pop();
			String node = (String) entry[0];
			boolean up = (Boolean) entry[1];
			if (!visited.add(node + (up ? "^" : "v"))) {
				continue;
			}
			if (!z.contains(node)) {
				reachable.add(node);
			}
			NodeInfo info = byName.get(node);
			if (up && !z.contains(node)) {
				info.parents().forEach(p -> queue.add(new Object[] {p, Boolean.TRUE}));
				info.children().forEach(c -> queue.add(new Object[] {c, Boolean.FALSE}));
			} else if (!up) {
				if (!z.contains(node)) {
					info.children().forEach(c -> queue.add(new Object[] {c, Boolean.FALSE}));
				}
				if (ancestorsOfZ.contains(node)) {
					info.parents().forEach(p -> queue.add(new Object[] {p, Boolean.TRUE}));
				}
			}
		}
		reachable.remove(x);
		return reachable;
	}

	@Test
	public void testInvalidArguments() throws Exception {
		String id = facade.open(Fixtures.path("asia.net")).id();
		assertFails(ToolException.UNKNOWN_NETWORK, () -> facade.dSeparated("net-999", list("A"), list("S"), list()));
		assertFails(ToolException.UNKNOWN_NODE, () -> facade.dSeparated(id, list("Nope"), list("S"), list()));
		assertFails(ToolException.UNKNOWN_NODE, () -> facade.dSeparated(id, list("A"), list("Nope"), list()));
		assertFails(ToolException.UNKNOWN_NODE, () -> facade.dSeparated(id, list("A"), list("S"), list("Nope")));
		// X in Z, Y in Z, X and Y sharing a node, no X
		assertFails(ToolException.INVALID_ARGUMENTS, () -> facade.dSeparated(id, list("A"), list("S"), list("A")));
		assertFails(ToolException.INVALID_ARGUMENTS, () -> facade.dSeparated(id, list("A", "T"), list("S"), list("E", "T")));
		assertFails(ToolException.INVALID_ARGUMENTS, () -> facade.dSeparated(id, list("A"), list("S"), list("S")));
		assertFails(ToolException.INVALID_ARGUMENTS, () -> facade.dSeparated(id, list("A"), list("A"), list()));
		assertFails(ToolException.INVALID_ARGUMENTS, () -> facade.dSeparated(id, list(), list("S"), list()));
	}

	/** Decision and utility nodes are part of the graph of an influence diagram. */
	@Test
	public void testInfluenceDiagram() throws Exception {
		String id = facade.open(Fixtures.path("oil-wildcatter.dne")).id();
		// Oil -> Seismic <- Test: Oil and Test are d-separated without evidence, not given Seismic
		assertTrue(facade.dSeparated(id, list("Oil"), list("Test"), list()).dSeparated());
		assertFalse(facade.dSeparated(id, list("Oil"), list("Test"), list("Seismic")).dSeparated());
	}

	private static void assertFails(String code, NetworkFacadeTest.ThrowingRunnable call) {
		try {
			call.run();
			fail("expected " + code);
		} catch (ToolException e) {
			assertEquals(e.getMessage(), code, e.getCode());
		}
	}
}
