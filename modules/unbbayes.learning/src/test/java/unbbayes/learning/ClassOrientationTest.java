package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import org.junit.Test;

import unbbayes.learning.constraint.Pdag;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * {@link ClassOrientation}: the orientation of the edges a learner leaves undirected, shared by the Java API (#1672)
 * and Tools &gt; Learning (#1906), and the check that a DAG changed in the structure step is still in the class.
 */
public class ClassOrientationTest {

	/** Variables by name, in the order given; arcs are added with {@link #arc} and {@link #edge}. */
	private final Map<String, LearningNode> nodes = new LinkedHashMap<String, LearningNode>();

	private List<Node> variables(String... names) {
		for (String name : names) {
			nodes.put(name, new LearningNode(name, nodes.size()));
		}
		return new ArrayList<Node>(nodes.values());
	}

	/** {@code from} becomes a parent of {@code to}. */
	private void arc(String from, String to) {
		nodes.get(to).adicionaPai(nodes.get(from));
	}

	/** An undirected edge, as the learners return it: mutual parents. */
	private void edge(String a, String b) {
		arc(a, b);
		arc(b, a);
	}

	/** @return the parent links, "parent -> child", sorted */
	private TreeSet<String> arcs() {
		TreeSet<String> arcs = new TreeSet<String>();
		for (LearningNode child : nodes.values()) {
			for (Node parent : child.getParents()) {
				arcs.add(parent.getName() + " -> " + child.getName());
			}
		}
		return arcs;
	}

	private static List<String> names(List<Node[]> arcs) {
		List<String> names = new ArrayList<String>();
		for (Node[] arc : arcs) {
			names.add(arc[0].getName() + " -> " + arc[1].getName());
		}
		java.util.Collections.sort(names);
		return names;
	}

	/** Without mutual parents nothing changes and no arc is reversible. */
	@Test
	public void aDagIsLeftAsItIs() {
		List<Node> vars = variables("A", "B", "C");
		arc("A", "B");
		arc("C", "B");
		TreeSet<String> before = arcs();
		assertTrue(ClassOrientation.orientMutualParents(vars).isEmpty());
		assertEquals(before, arcs());
	}

	/**
	 * Chest_Clinic's class around Fumante: Cance - Fumante - Bronquite, undirected, with Cance -&gt; Dispneia &lt;-
	 * Bronquite. Every pair keeps exactly one parent link, the two are reported as reversible, and Fumante is not
	 * made a common effect of Cance and Bronquite (the v-structure #1672 removed).
	 */
	@Test
	public void undirectedEdgesGetOneDirectionWithoutANewVStructure() {
		List<Node> vars = variables("Fumante", "Cance", "Bronquite", "Dispneia");
		edge("Fumante", "Cance");
		edge("Fumante", "Bronquite");
		arc("Cance", "Dispneia");
		arc("Bronquite", "Dispneia");
		List<Node[]> reversible = ClassOrientation.orientMutualParents(vars);

		assertEquals(2, reversible.size());
		TreeSet<String> arcs = arcs();
		assertEquals(arcs.toString(), 4, arcs.size());
		assertTrue(arcs.containsAll(names(reversible)));
		assertTrue(arcs.contains("Cance -> Dispneia"));
		assertTrue(arcs.contains("Bronquite -> Dispneia"));
		assertTrue("Fumante has at most one parent: " + arcs, nodes.get("Fumante").getParents().size() <= 1);
		// the same class: the CPDAG of the result is the learned one
		Pdag learned = new Pdag(Arrays.asList("Fumante", "Cance", "Bronquite", "Dispneia"));
		learned.addUndirected("Fumante", "Cance");
		learned.addUndirected("Fumante", "Bronquite");
		learned.addDirected("Cance", "Dispneia");
		learned.addDirected("Bronquite", "Dispneia");
		assertEquals(learned.getEdges(), ClassOrientation.graphOf(vars).toCpdag().getEdges());
	}

	/**
	 * The cycle of #391: with A -&gt; B fixed, B - C and C - A must not close A -&gt; B -&gt; C -&gt; A. The
	 * one-way arc is kept and the result is acyclic.
	 */
	@Test
	public void theOrientationKeepsOneWayArcsAndClosesNoCycle() {
		List<Node> vars = variables("A", "B", "C");
		arc("A", "B");
		edge("B", "C");
		edge("C", "A");
		List<Node[]> reversible = ClassOrientation.orientMutualParents(vars);
		assertEquals(2, reversible.size());
		assertTrue(arcs().contains("A -> B"));
		assertEquals(3, arcs().size());
		assertFalse("acyclic: " + arcs(), ClassOrientation.graphOf(vars).hasDirectedCycle());
	}

	/** {@link ClassOrientation#graphOf}: every parent link is an arc. */
	@Test
	public void graphOfListsTheParentLinks() {
		List<Node> vars = variables("A", "B", "C");
		arc("A", "B");
		arc("B", "C");
		assertEquals(Arrays.asList("A -> B", "B -> C"), ClassOrientation.graphOf(vars).getEdges());
	}

	/** Builds a graph of named variables from "X -> Y" arcs. */
	private static Pdag dag(List<String> names, String... arcs) {
		Pdag graph = new Pdag(names);
		for (String arc : arcs) {
			String[] ends = arc.split(" -> ");
			graph.addDirected(ends[0], ends[1]);
		}
		return graph;
	}

	private static final List<String> CHEST = Arrays.asList("Fumante", "Cance", "Bronquite", "Dispneia");

	/** The DAG the window proposes on Chest_Clinic: Cance -&gt; Fumante -&gt; Bronquite. */
	private static Pdag proposed() {
		return dag(CHEST, "Cance -> Fumante", "Fumante -> Bronquite", "Cance -> Dispneia", "Bronquite -> Dispneia");
	}

	/** Reversing one dashed arc, or both away from Fumante, stays in the class: no warning. */
	@Test
	public void reversingAnArcWithinTheClassIsNotReported() {
		assertFalse(ClassOrientation.leftTheClass(proposed(), proposed()));
		assertFalse("smoking causes cancer, as in Asia", ClassOrientation.leftTheClass(proposed(),
				dag(CHEST, "Fumante -> Cance", "Fumante -> Bronquite", "Cance -> Dispneia", "Bronquite -> Dispneia")));
		assertFalse(ClassOrientation.leftTheClass(proposed(),
				dag(CHEST, "Fumante -> Cance", "Bronquite -> Fumante", "Cance -> Dispneia", "Bronquite -> Dispneia")));
	}

	/** Both dashed arcs into Fumante add a v-structure; reversing a solid arc removes one: both reported. */
	@Test
	public void leavingTheClassIsReported() {
		assertTrue("Fumante a common effect", ClassOrientation.leftTheClass(proposed(),
				dag(CHEST, "Cance -> Fumante", "Bronquite -> Fumante", "Cance -> Dispneia", "Bronquite -> Dispneia")));
		assertTrue("Dispneia no longer a common effect", ClassOrientation.leftTheClass(proposed(),
				dag(CHEST, "Cance -> Fumante", "Fumante -> Bronquite", "Cance -> Dispneia", "Dispneia -> Bronquite")));
	}

	/** An added arc changes the class on purpose, and a cycle does not compile anyway: neither is reported here. */
	@Test
	public void addedArcsAndCyclesAreNotReported() {
		assertFalse(ClassOrientation.leftTheClass(proposed(), dag(CHEST, "Cance -> Fumante", "Fumante -> Bronquite",
				"Cance -> Dispneia", "Bronquite -> Dispneia", "Cance -> Bronquite")));
		List<String> abc = Arrays.asList("A", "B", "C");
		assertFalse(ClassOrientation.leftTheClass(dag(abc, "A -> B", "B -> C", "A -> C"),
				dag(abc, "A -> B", "B -> C", "C -> A")));
	}

	@Test(expected = IllegalArgumentException.class)
	public void graphsOfOtherVariablesAreRejected() {
		ClassOrientation.leftTheClass(proposed(), dag(Arrays.asList("A", "B"), "A -> B"));
	}
}
