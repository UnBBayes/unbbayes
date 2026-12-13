package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The old {@link HillClimbing} and the search of {@link LocalSearchToolkit} (hill climbing, no options) learn the
 * same networks, with each node's parents in the same order (#889): a node's parent order is the variable order of
 * its probability table, so the comparison is of ordered parent lists, not sets. So {@link AlgorithmController} runs every hill-climbing search through
 * {@code HillClimbingSearch} and the old class is deprecated.
 *
 * <p>Asia at 500 and 5,000 rows and Alarm at 1,000, on every score of the dialog; with required and forbidden arcs;
 * from a given start; and through the controller with a plain number as its parameter, as the dialog passes it. A
 * longer run before the switch (Asia and Alarm at 500 and 5,000 rows, 28 cases) found no difference either.
 */
@SuppressWarnings("deprecation") // the old class is what the search is compared with
public class HillClimbingParityTest {

	private static final String[] METRICS = { "MDL", "GH", "GHS", "BDEU", "BDEU:10", "BIC", "AIC", "K2" }; // BDEU:10: the benchmark's HC row

	private static final List<Object[]> CASES = new ArrayList<Object[]>();

	@BeforeClass
	public static void sample() throws Exception {
		ProbabilisticNetwork asia = KnownNetworks.load("asia");
		ProbabilisticNetwork alarm = KnownNetworks.load("alarm");
		CASES.add(new Object[] { "asia/500", asia, KnownNetworks.sample(asia, 500, 889L) });
		CASES.add(new Object[] { "asia/5000", asia, KnownNetworks.sample(asia, 5000, 889L) });
		CASES.add(new Object[] { "alarm/1000", alarm, KnownNetworks.sample(alarm, 1000, 889L) });
	}

	@Test
	public void oldAndNewHillClimbingLearnTheSameNetworks() {
		List<String> differ = new ArrayList<String>();
		for (Object[] c : CASES) {
			ProbabilisticNetwork net = (ProbabilisticNetwork) c[1];
			int[][] rows = (int[][]) c[2];
			for (String metric : METRICS) {
				List<Node> old = KnownNetworks.learningVariables(net);
				new HillClimbing(old, rows, null, rows.length, metric, null, false);
				List<Node> search = KnownNetworks.learningVariables(net);
				new LocalSearchToolkit(false, search, rows, null, rows.length, metric, "", false, null);
				Map<String, List<String>> a = ordered(old);
				Map<String, List<String>> b = ordered(search);
				if (!a.equals(b)) {
					differ.add(c[0] + " " + metric + ": old " + a + " new " + b);
				}
			}
		}
		for (String d : differ) {
			System.out.println("HC parity: " + d);
		}
		assertEquals("networks that differ", 0, differ.size());
	}

	/** Required and forbidden arcs: both searches keep them, and agree on the rest. */
	@Test
	public void theyAgreeUnderConstraints() {
		ProbabilisticNetwork net = (ProbabilisticNetwork) CASES.get(1)[1];
		int[][] rows = (int[][]) CASES.get(1)[2];
		StructureConstraints constraints = new StructureConstraints().require("A", "T").forbid("S", "L");
		List<Node> old = KnownNetworks.learningVariables(net);
		new HillClimbing(old, rows, null, rows.length, "BIC", null, false, constraints);
		List<Node> search = KnownNetworks.learningVariables(net);
		new LocalSearchToolkit(false, search, rows, null, rows.length, "BIC", "", false, constraints);
		assertEquals(ordered(old), ordered(search));
		assertTrue(ordered(search).get("T").contains("A"));
	}

	/** Both start from the parents the variables already have. */
	@Test
	public void theyAgreeFromAGivenStart() {
		ProbabilisticNetwork net = (ProbabilisticNetwork) CASES.get(0)[1];
		int[][] rows = (int[][]) CASES.get(0)[2];
		List<Node> old = KnownNetworks.learningVariables(net);
		List<Node> search = KnownNetworks.learningVariables(net);
		for (List<Node> variables : java.util.Arrays.asList(old, search)) {
			// a start the data don't support: X's parent is A
			Node x = find(variables, "X");
			x.getParents().add(find(variables, "A"));
			find(variables, "A").getChildren().add(x);
		}
		new HillClimbing(old, rows, null, rows.length, "MDL", null, false);
		new LocalSearchToolkit(false, search, rows, null, rows.length, "MDL", "", false, null);
		assertEquals(ordered(old), ordered(search));
	}

	/** The dialog passes the parameter box as typed, often a number: the controller's search gives the old result. */
	@Test
	public void theControllerGivesTheOldResult() {
		ProbabilisticNetwork net = (ProbabilisticNetwork) CASES.get(1)[1];
		int[][] rows = (int[][]) CASES.get(1)[2];
		for (String parameter : new String[] { "", "1", null }) {
			List<Node> old = KnownNetworks.learningVariables(net);
			new HillClimbing(old, rows, null, rows.length, "MDL", parameter, false);
			List<Node> viaController = KnownNetworks.learningVariables(net);
			new AlgorithmController(viaController, rows, null, rows.length,
					new String[] { "Scoring", "HillClimbing", "MDL", parameter }, false);
			assertEquals(String.valueOf(parameter), ordered(old), ordered(viaController));
		}
	}

	/** @return each variable's parents, in their order: the variable order of its probability table. */
	private static Map<String, List<String>> ordered(List<Node> variables) {
		Map<String, List<String>> parents = new TreeMap<String, List<String>>();
		for (Node node : variables) {
			List<String> names = new ArrayList<String>();
			for (Node parent : node.getParents()) {
				names.add(parent.getName());
			}
			parents.put(node.getName(), names);
		}
		return parents;
	}

	private static Node find(List<Node> variables, String name) {
		for (Node node : variables) {
			if (node.getName().equals(name)) {
				return node;
			}
		}
		throw new IllegalArgumentException(name);
	}
}
