package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * CBL-B never returns a directed cycle (issue #391).
 * <p>
 * CBL-B orients edges from its v-structures (findVStructures) and then by its rule CBL1, each arc
 * on its own. When its independence tests disagree, those arcs can close a directed cycle: with no
 * variable order, on {@code examples/contact-lenses.txt} (the module's copy of the sample) it learned age -&gt; contact -&gt;
 * astigmatism -&gt; age, and compiling the network failed with "Network with cicle". CBL-B now places
 * its arcs as PC-stable does (#1444): an arc whose head already reaches its tail stays an undirected
 * edge (mutual parents, CBL-B's form for an edge it cannot orient).
 * <p>
 * "Directed cycle" here means a cycle of one-way arcs. Mutual parents are CBL-B's undirected edges
 * (the CPDAG convention of {@link AlgorithmController#INDEPENDENCE_ALGORITHM_PC_STABLE}), not a cycle.
 */
public class CblBNoCycleTest {

	/** The data file of the report: 24 cases, five columns, no variable order given. */
	private static final String DATA = "examples/contact-lenses.txt";

	/** Learns with CBL-B through the text-mode toolkit, as the API does, with no variable order. */
	private static ProbabilisticNetwork learnCblB(String data, String threshold) throws Exception {
		TextModeConstructionController controller = new TextModeConstructionController(new File(data), null);
		TextModeLearningToolkit kit = new TextModeLearningToolkit(null, controller.getVariablesList());
		kit.setData(controller.getVariablesList(), controller.getMatrix(), controller.getRepeatingRows(),
				controller.getCaseNumber(), controller.isCompacted());
		kit.setParadigmAlgorithmMetricParam(new String[] { "IC", AlgorithmController.INDEPENDENCE_ALGORITHM_CBLB, "", threshold });
		kit.setClassVariableIndex(-1);
		kit.buildNet(true);
		return kit.getLearnedNet();
	}

	/**
	 * The one-way arcs of the network: parent -&gt; child where the child is not also a parent of the
	 * parent. Mutual parents (an undirected edge) are left out.
	 */
	private static Map<String, Set<String>> oneWayArcs(ProbabilisticNetwork net) {
		Map<String, Set<String>> children = new HashMap<String, Set<String>>();
		for (Node child : net.getNodes()) {
			children.putIfAbsent(child.getName(), new HashSet<String>());
			for (Node parent : child.getParents()) {
				if (!parent.getParents().contains(child)) {
					children.computeIfAbsent(parent.getName(), k -> new HashSet<String>()).add(child.getName());
				}
			}
		}
		return children;
	}

	/** A directed cycle of one-way arcs, as a list of names (first repeated at the end), or null. */
	private static List<String> findCycle(Map<String, Set<String>> children) {
		Map<String, Integer> state = new HashMap<String, Integer>(); // 1 on the path, 2 done
		for (String start : children.keySet()) {
			List<String> path = new ArrayList<String>();
			List<String> cycle = visit(start, children, state, path);
			if (cycle != null) {
				return cycle;
			}
		}
		return null;
	}

	private static List<String> visit(String node, Map<String, Set<String>> children, Map<String, Integer> state,
			List<String> path) {
		Integer s = state.get(node);
		if (s != null && s == 2) {
			return null;
		}
		if (s != null && s == 1) {
			List<String> cycle = new ArrayList<String>(path.subList(path.indexOf(node), path.size()));
			cycle.add(node);
			return cycle;
		}
		state.put(node, 1);
		path.add(node);
		for (String child : children.getOrDefault(node, new HashSet<String>())) {
			List<String> cycle = visit(child, children, state, path);
			if (cycle != null) {
				return cycle;
			}
		}
		path.remove(path.size() - 1);
		state.put(node, 2);
		return null;
	}

	/** The report: CBL-B with no order on contact-lenses, at the default threshold and at 0.01. */
	@Test
	public void contactLensesHasNoDirectedCycle() throws Exception {
		for (String threshold : new String[] { "", "0.01", "0.05" }) {
			ProbabilisticNetwork net = learnCblB(DATA, threshold);
			assertEquals(5, net.getNodeCount());
			List<String> cycle = findCycle(oneWayArcs(net));
			assertTrue("threshold '" + threshold + "': directed cycle " + cycle, cycle == null);
		}
	}

	/** The helper itself: a three-arc cycle is found, mutual parents are not one. */
	@Test
	public void theCycleCheckFindsThreeArcCyclesOnly() {
		Map<String, Set<String>> g = new HashMap<String, Set<String>>();
		g.put("a", new HashSet<String>(java.util.Arrays.asList("b")));
		g.put("b", new HashSet<String>(java.util.Arrays.asList("c")));
		g.put("c", new HashSet<String>());
		assertEquals(null, findCycle(g));
		g.get("c").add("a");
		assertEquals(4, findCycle(g).size());
	}
}
