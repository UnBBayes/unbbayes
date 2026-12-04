package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeSet;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.simulation.montecarlo.sampling.MatrixMonteCarloSampling;

/**
 * The BDeu metric and the hill-climbing search (issue #377). The structural Hamming distance (SHD)
 * of each search on data sampled from Asia (Chest Clinic) is printed and bounded.
 */
public class HillClimbingBDeuTest {

	private static final long SEED = 377L;
	private static final int ROWS = 5000;

	/** Asia's variables in a topological order, which K2 needs. */
	private static final String[] ASIA_ORDER = { "A", "S", "T", "L", "B", "E", "X", "D" };

	/** A minimal concrete toolkit, to call the metrics directly. */
	private static class Scorer extends ScoringToolkit {
		Scorer(int[][] data, String metric) {
			this.dataBase = data;
			this.caseNumber = data.length;
			this.compacted = false;
			setMetric(metric);
		}

		double family(LearningNode child, Node... parents) {
			return getG(child, new ArrayList<Node>(Arrays.asList(parents)));
		}
	}

	private static LearningNode binary(String name, int pos) {
		LearningNode node = new LearningNode(name, pos);
		node.setPos(pos);
		node.setParticipa(true);
		node.adicionaEstado("s0");
		node.adicionaEstado("s1");
		return node;
	}

	// ---------------------------------------------------------------- data

	/** Samples Asia with a fixed seed; columns follow {@link #ASIA_ORDER}. */
	private static int[][] sampleAsia(Map<String, TreeSet<String>> trueParents) throws Exception {
		File file = new File("../../examples/bn/net/asia.net");
		assertTrue("missing " + file.getAbsolutePath(), file.isFile());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
		for (String name : ASIA_ORDER) {
			TreeSet<String> parents = new TreeSet<String>();
			for (Node parent : net.getNode(name).getParents()) {
				parents.add(parent.getName());
			}
			trueParents.put(name, parents);
		}
		MatrixMonteCarloSampling sampler = new MatrixMonteCarloSampling();
		sampler.setRandom(new Random(SEED));
		sampler.start(net, ROWS, Long.MAX_VALUE);
		byte[][] sampled = sampler.getSampledStatesMatrix();
		List<Node> queue = sampler.getSamplingNodeOrderQueue();
		int[][] data = new int[ROWS][ASIA_ORDER.length];
		for (int c = 0; c < ASIA_ORDER.length; c++) {
			int column = queue.indexOf(net.getNode(ASIA_ORDER[c]));
			for (int r = 0; r < ROWS; r++) {
				data[r][c] = sampled[r][column] & 0xFF;
			}
		}
		return data;
	}

	private static List<Node> asiaVariables() {
		List<Node> list = new ArrayList<Node>();
		for (int i = 0; i < ASIA_ORDER.length; i++) {
			list.add(binary(ASIA_ORDER[i], i));
		}
		return list;
	}

	private static Map<String, TreeSet<String>> structure(List<Node> nodes) {
		Map<String, TreeSet<String>> map = new HashMap<String, TreeSet<String>>();
		for (Node node : nodes) {
			TreeSet<String> parents = new TreeSet<String>();
			for (Node parent : node.getParents()) {
				parents.add(parent.getName());
			}
			map.put(node.getName(), parents);
		}
		return map;
	}

	/**
	 * Structural Hamming distance between two DAGs over the same variables: the number of variable
	 * pairs whose arc differs (missing, extra, or reversed). With {@code skeleton}, direction is
	 * ignored.
	 */
	static int shd(Map<String, TreeSet<String>> a, Map<String, TreeSet<String>> b, boolean skeleton) {
		int distance = 0;
		List<String> names = new ArrayList<String>(a.keySet());
		for (int i = 0; i < names.size(); i++) {
			for (int j = i + 1; j < names.size(); j++) {
				String x = names.get(i);
				String y = names.get(j);
				int arcA = arc(a, x, y);
				int arcB = arc(b, x, y);
				if (skeleton ? (arcA != 0) != (arcB != 0) : arcA != arcB) {
					distance++;
				}
			}
		}
		return distance;
	}

	/** 1 for x -> y, -1 for y -> x, 0 for no arc. */
	private static int arc(Map<String, TreeSet<String>> dag, String x, String y) {
		if (dag.get(y).contains(x)) {
			return 1;
		}
		return dag.get(x).contains(y) ? -1 : 0;
	}

	private static boolean isAcyclic(List<Node> nodes) {
		Map<String, TreeSet<String>> dag = structure(nodes);
		List<String> remaining = new ArrayList<String>(dag.keySet());
		boolean removed = true;
		while (removed) {
			removed = false;
			for (String name : new ArrayList<String>(remaining)) {
				boolean hasRemainingParent = false;
				for (String parent : dag.get(name)) {
					hasRemainingParent |= remaining.contains(parent);
				}
				if (!hasRemainingParent) {
					remaining.remove(name);
					removed = true;
				}
			}
		}
		return remaining.isEmpty();
	}

	// ---------------------------------------------------------------- metric

	@Test
	public void lnGammaMatchesKnownValues() {
		assertEquals(Math.log(24), ScoringToolkit.lnGamma(5), 1e-12);
		assertEquals(0.5 * Math.log(Math.PI), ScoringToolkit.lnGamma(0.5), 1e-12);
		assertEquals(Math.log(Math.sqrt(Math.PI) / 2), ScoringToolkit.lnGamma(1.5), 1e-12);
		assertEquals(0, ScoringToolkit.lnGamma(1), 1e-12);
		assertEquals(Math.log(6.0 * 5 * 4 * 3 * 2 * 1 * 1e0) + Math.log(7) + Math.log(8) + Math.log(9),
				ScoringToolkit.lnGamma(10), 1e-10);
	}

	@Test
	public void bdeuIsScoreEquivalent() {
		// X -> Y and Y -> X are Markov equivalent, so BDeu gives them the same total score
		Random random = new Random(SEED);
		int[][] data = new int[500][2];
		for (int[] row : data) {
			row[0] = random.nextInt(2);
			row[1] = random.nextDouble() < 0.8 ? row[0] : 1 - row[0];
		}
		LearningNode x = binary("X", 0);
		LearningNode y = binary("Y", 1);
		for (String metric : new String[] { "BDEU", "BDEU:10" }) {
			Scorer scorer = new Scorer(data, metric);
			double xToY = scorer.family(x) + scorer.family(y, x);
			double yToX = scorer.family(y) + scorer.family(x, y);
			assertEquals(metric, xToY, yToX, 1e-9);
			assertTrue(metric + ": the dependent pair should score better with the arc",
					xToY > scorer.family(x) + scorer.family(y));
		}
	}

	@Test
	public void metricNameCarriesTheEquivalentSampleSize() {
		int[][] data = { { 0 } };
		assertEquals(ScoringToolkit.DEFAULT_EQUIVALENT_SAMPLE_SIZE,
				new Scorer(data, "BDEU").getEquivalentSampleSize(), 0);
		assertEquals(10, new Scorer(data, "bdeu:10").getEquivalentSampleSize(), 0);
		assertEquals(0.5, new Scorer(data, "BDEU : 0.5").getEquivalentSampleSize(), 0);
		try {
			new Scorer(data, "BDEU:0");
			throw new AssertionError("a zero equivalent sample size should be rejected");
		} catch (IllegalArgumentException expected) {
			// ok
		}
	}

	// ---------------------------------------------------------------- search

	@Test
	public void hillClimbingDeletesAnArcBetweenIndependentVariables() {
		Random random = new Random(SEED);
		int[][] data = new int[2000][3];
		for (int[] row : data) {
			row[0] = random.nextInt(2);
			row[1] = random.nextDouble() < 0.9 ? row[0] : 1 - row[0];
			row[2] = random.nextInt(2); // independent of both
		}
		List<Node> nodes = new ArrayList<Node>();
		for (int i = 0; i < 3; i++) {
			nodes.add(binary("V" + i, i));
		}
		nodes.get(2).getParents().add(nodes.get(0)); // a wrong start arc V0 -> V2
		HillClimbing search = new HillClimbing(nodes, data, null, data.length, "BDEU", null, false);
		Map<String, TreeSet<String>> learned = structure(nodes);
		assertTrue(learned.toString(), learned.get("V2").isEmpty());
		assertEquals(learned.toString(), 1, learned.get("V0").size() + learned.get("V1").size());
		assertTrue(search.getSteps() >= 2);
	}

	@Test
	public void hillClimbingRespectsTheParentLimit() throws Exception {
		int[][] data = sampleAsia(new HashMap<String, TreeSet<String>>());
		List<Node> nodes = asiaVariables();
		for (Node node : nodes) {
			((LearningNode) node).setNumMaxParents(1);
		}
		new HillClimbing(nodes, data, null, ROWS, "BDEU", null, false);
		for (Node node : nodes) {
			assertTrue(node.getName() + " " + node.getParents(), node.getParents().size() <= 1);
		}
		assertTrue(isAcyclic(nodes));
	}

	@Test
	public void structuralHammingDistanceOnAsia() throws Exception {
		Map<String, TreeSet<String>> truth = new HashMap<String, TreeSet<String>>();
		int[][] data = sampleAsia(truth);

		String[][] runs = {
				{ "K2", "GH" }, { "K2", "MDL" }, { "K2", "BDEU" },
				{ "HillClimbing", "BDEU" }, { "HillClimbing", "BDEU:10" }, { "HillClimbing", "MDL" } };
		Map<String, int[]> results = new HashMap<String, int[]>();
		StringBuilder report = new StringBuilder("Asia, " + ROWS + " cases, seed " + SEED
				+ " (8 true arcs); SHD directed / skeleton:");
		for (String[] run : runs) {
			List<Node> nodes = asiaVariables();
			new AlgorithmController(nodes, data, null, ROWS,
					new String[] { AlgorithmController.PARADIGMS.Scoring.name(), run[0], run[1], "" }, false);
			assertTrue(run[0] + "/" + run[1] + " made a cycle", isAcyclic(nodes));
			Map<String, TreeSet<String>> learned = structure(nodes);
			int[] distance = { shd(truth, learned, false), shd(truth, learned, true) };
			results.put(run[0] + "/" + run[1], distance);
			report.append("\n  ").append(run[0]).append('/').append(run[1]).append(": ")
					.append(distance[0]).append(" / ").append(distance[1]).append("  ").append(learned);
		}
		System.out.println(report);

		// Hill climbing has no order to start from, so it may orient arcs within the equivalence
		// class differently; its skeleton must still be close to the truth.
		assertTrue(report.toString(), results.get("HillClimbing/BDEU")[1] <= 2);
		assertTrue(report.toString(), results.get("HillClimbing/MDL")[1] <= 3);
		// K2 is given the true order, which is a strong hint; hill climbing's skeleton should not be
		// much worse.
		assertFalse(report.toString(),
				results.get("HillClimbing/BDEU")[1] > results.get("K2/GH")[1] + 2);
	}
}
