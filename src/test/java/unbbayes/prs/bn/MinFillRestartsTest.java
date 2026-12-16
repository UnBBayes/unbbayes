package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;

/**
 * Issue #2109, second part: after the deterministic min-fill order, a network whose largest clique is above a threshold
 * is triangulated again with seeded min-fill orders with random ties, and the order with the fewest cells is kept.
 */
public class MinFillRestartsTest {

	/** Counts the triangulations it runs. */
	static class Counting extends JunctionTreeAlgorithm {
		int runs = 0;

		Counting(ProbabilisticNetwork net) {
			super(net);
		}

		@Override
		protected List<INode> triangulateOnce(ProbabilisticNetwork net) {
			runs++;
			return super.triangulateOnce(net);
		}
	}

	/** The structure of one H9 SSBN (no tables): see testdata/triangulation/README.md. */
	private static ProbabilisticNetwork fixture() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("h9-10-case-00-q1");
		Map<String, ProbabilisticNode> byName = new HashMap<String, ProbabilisticNode>();
		Map<String, String[]> parents = new HashMap<String, String[]>();
		for (String line : Files.readAllLines(new File("testdata/triangulation/mebn-h9-10-case-00-q1-ssbn.txt").toPath(),
				StandardCharsets.UTF_8)) {
			String[] halves = line.split(" : ?", -1);
			String[] head = halves[0].split(" ");
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(head[0]);
			for (int s = 0; s < Integer.parseInt(head[1]); s++) {
				node.appendState("s" + s);
			}
			node.getProbabilityFunction().addVariable(node);
			net.addNode(node);
			byName.put(head[0], node);
			parents.put(head[0], halves[1].trim().isEmpty() ? new String[0] : halves[1].trim().split(" "));
		}
		for (Map.Entry<String, String[]> e : parents.entrySet()) {
			for (String parent : e.getValue()) {
				net.addEdge(new Edge(byName.get(parent), byName.get(e.getKey())));
			}
		}
		return net;
	}

	/** Largest clique of the elimination: each node with the adjacents after it, as the engine's cliques. */
	private static long largest(List<INode> order) {
		Map<INode, Integer> position = new HashMap<INode, Integer>();
		for (int i = 0; i < order.size(); i++) {
			position.put(order.get(i), i);
		}
		long largest = 0;
		for (int i = 0; i < order.size(); i++) {
			Node node = (Node) order.get(i);
			long cells = node.getStatesSize();
			for (Node adjacent : node.getAdjacents()) {
				Integer later = position.get(adjacent);
				if (later != null && later > i) {
					cells *= adjacent.getStatesSize();
				}
			}
			largest = Math.max(largest, cells);
		}
		return largest;
	}

	private static List<INode> triangulate(JunctionTreeAlgorithm jta, ProbabilisticNetwork net) {
		jta.moralize(net);
		return jta.triangulate(net);
	}

	private static List<String> names(List<INode> order) {
		List<String> names = new ArrayList<String>();
		for (INode node : order) {
			names.add(node.getName());
		}
		return names;
	}

	/** The SSBN of one H9 query: 143,327,232 cells without restarts (as min-weight), at most 8,388,608 with them. */
	@Test
	public void theH9FixtureGoesFrom143MCellsTo8_4M() throws Exception {
		ProbabilisticNetwork before = fixture();
		JunctionTreeAlgorithm off = new JunctionTreeAlgorithm(before);
		off.setTriangulationRestarts(0);
		assertEquals(143327232L, largest(triangulate(off, before)));

		ProbabilisticNetwork after = fixture();
		Counting on = new Counting(after);
		long cells = largest(triangulate(on, after));
		assertTrue("largest clique " + cells, cells <= 8388608L);
		assertTrue("restarts ran: " + on.runs, on.runs > 2 && on.runs <= 1 + 1 + JunctionTreeAlgorithm.DEFAULT_TRIANGULATION_RESTARTS);

		// the report has both sizes, the plain deterministic order and the kept one, and counts the restarts
		JunctionTreeAlgorithm.TriangulationReport report = on.getLastTriangulationReport();
		assertEquals(143327232L, report.getFirstLargestCliqueCells());
		assertEquals(cells, report.getChosenLargestCliqueCells());
		assertTrue(report.getChosenRestart() >= 0);
		// stopped by count: DEFAULT_TRIANGULATION_PATIENCE restarts in a row without an improvement after the last one that improved
		assertEquals(report.getChosenRestart() + 1 + JunctionTreeAlgorithm.DEFAULT_TRIANGULATION_PATIENCE, report.getRestartsRun());
		assertTrue(report.getRestartsRun() < JunctionTreeAlgorithm.DEFAULT_TRIANGULATION_RESTARTS);
		assertTrue(!report.isSafetyNetFired());
		// the settings used are in the report
		assertEquals(JunctionTreeAlgorithm.DEFAULT_TRIANGULATION_RESTARTS, report.getRestartsAllowed());
		assertEquals(JunctionTreeAlgorithm.DEFAULT_TRIANGULATION_PATIENCE, report.getPatience());
		assertEquals(JunctionTreeAlgorithm.DEFAULT_TRIANGULATION_RESTART_SEED, report.getSeed());
		assertEquals(JunctionTreeAlgorithm.DEFAULT_TRIANGULATION_RESTART_THRESHOLD_CELLS, report.getThresholdCells());
	}

	/** The restarts end when the largest clique is down to the threshold, with no more restarts than needed to get there. */
	@Test
	public void theRestartsEndOnceTheLargestCliqueIsUnderTheThreshold() throws Exception {
		ProbabilisticNetwork net = fixture();
		JunctionTreeAlgorithm jta = new JunctionTreeAlgorithm(net);
		jta.setTriangulationRestartThresholdCells(10000000L); // the fixture goes below this with the first improving restart
		long cells = largest(triangulate(jta, net));
		assertTrue("largest clique " + cells, cells <= 10000000L);
		assertEquals(jta.getLastTriangulationReport().getChosenRestart() + 1, jta.getLastTriangulationReport().getRestartsRun());
	}

	/** The wall-clock safety net, when it fires, is reported, and the order that comes out is still a valid triangulation. */
	@Test
	public void theSafetyNetIsReportedWhenItFires() throws Exception {
		ProbabilisticNetwork net = fixture();
		JunctionTreeAlgorithm jta = new JunctionTreeAlgorithm(net);
		jta.setTriangulationSafetyNetMillis(0);
		long cells = largest(triangulate(jta, net));
		assertTrue(jta.getLastTriangulationReport().isSafetyNetFired());
		assertEquals(0, jta.getLastTriangulationReport().getRestartsRun());
		assertEquals(143327232L, cells);
	}

	/**
	 * Sizing and running agree: the size that the report of the triangulation gives is the largest clique of the junction tree that
	 * {@link JunctionTreeAlgorithm#run()} compiles on the same network (a network with tables, since run() needs them). Restarts are
	 * forced on by a threshold of 0 so that the chosen order is not the first one.
	 */
	@Test
	public void theSizeReportedBeforeCompilingIsTheSizeOfTheCompiledTree() throws Exception {
		for (long seed = 1; seed <= 5; seed++) {
			ProbabilisticNetwork net = MinFillTriangulationTest.randomNet(seed, 30, 4, 4);
			JunctionTreeAlgorithm sizing = new JunctionTreeAlgorithm(net);
			sizing.setTriangulationRestartThresholdCells(0);
			triangulate(sizing, net);
			long sized = sizing.getLastTriangulationReport().getChosenLargestCliqueCells();

			ProbabilisticNetwork compiled = MinFillTriangulationTest.randomNet(seed, 30, 4, 4);
			JunctionTreeAlgorithm running = new JunctionTreeAlgorithm(compiled);
			running.setTriangulationRestartThresholdCells(0);
			running.run();
			long largest = 0;
			for (Clique clique : compiled.getJunctionTree().getCliques()) {
				largest = Math.max(largest, clique.getProbabilityFunction().tableSize());
			}
			assertEquals("random-" + seed, largest, sized);
			assertEquals(sized, running.getLastTriangulationReport().getChosenLargestCliqueCells());
		}
	}

	/** The same network gives the same elimination order and the same arcs twice. */
	@Test
	public void theSameNetworkGivesTheSameTreeTwice() throws Exception {
		List<List<String>> orders = new ArrayList<List<String>>();
		List<Integer> arcs = new ArrayList<Integer>();
		for (int i = 0; i < 2; i++) {
			ProbabilisticNetwork net = fixture();
			orders.add(names(triangulate(new JunctionTreeAlgorithm(net), net)));
			arcs.add(net.getMarkovArcs().size());
		}
		assertEquals(orders.get(0), orders.get(1));
		assertEquals(arcs.get(0), arcs.get(1));
	}

	/** Small networks (largest clique under the threshold) run one triangulation and no restarts. */
	@Test
	public void aSmallNetworkRunsNoRestarts() throws Exception {
		for (String path : new String[] { "examples/bn/net/asia.net", "examples/bn/net/alarm.net" }) {
			ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(new File(path));
			Counting jta = new Counting(net);
			jta.run();
			assertEquals(path, 1, jta.runs);
		}
	}

	/** With restarts forced on every network (threshold 0) the marginals equal those without restarts. */
	@Test
	public void restartsKeepThePosteriors() throws Exception {
		List<ProbabilisticNetwork[]> pairs = new ArrayList<ProbabilisticNetwork[]>();
		for (String path : new String[] { "examples/bn/net/asia.net", "examples/bn/net/alarm.net",
				"examples/bn/net/ChestClinic.net", "examples/bn/net/mildew3.net" }) {
			pairs.add(new ProbabilisticNetwork[] { (ProbabilisticNetwork) new NetIO().load(new File(path)),
					(ProbabilisticNetwork) new NetIO().load(new File(path)) });
		}
		for (long seed = 1; seed <= 10; seed++) {
			pairs.add(new ProbabilisticNetwork[] { MinFillTriangulationTest.randomNet(seed, 30, 4, 4),
					MinFillTriangulationTest.randomNet(seed, 30, 4, 4) });
		}
		for (ProbabilisticNetwork[] pair : pairs) {
			JunctionTreeAlgorithm off = new JunctionTreeAlgorithm(pair[0]);
			off.setTriangulationRestarts(0);
			off.run();
			Counting on = new Counting(pair[1]);
			on.setTriangulationRestartThresholdCells(0);
			on.run();
			assertTrue(pair[1].getName() + ": restarts ran", on.runs > 1);
			List<Float> a = marginals(pair[0]);
			List<Float> b = marginals(pair[1]);
			assertEquals(a.size(), b.size());
			for (int i = 0; i < a.size(); i++) {
				assertEquals(pair[1].getName() + " value " + i, a.get(i), b.get(i), 1e-6);
			}
		}
	}

	private static List<Float> marginals(ProbabilisticNetwork net) {
		List<Float> all = new ArrayList<Float>();
		for (Node node : net.getNodes()) {
			if (node instanceof TreeVariable) {
				TreeVariable variable = (TreeVariable) node;
				for (int s = 0; s < variable.getStatesSize(); s++) {
					all.add(variable.getMarginalAt(s));
				}
			}
		}
		return all;
	}
}
