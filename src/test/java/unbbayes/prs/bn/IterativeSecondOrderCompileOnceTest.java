package unbbayes.prs.bn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.apache.commons.math3.stat.descriptive.DescriptiveStatistics;
import org.apache.commons.math3.stat.descriptive.StatisticalSummary;
import org.junit.Test;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.sensitivity.SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;

/**
 * #840: {@link IterativeSecondOrderJunctionTreeAlgorithm} compiled the network in every
 * iteration, to put the sampled CPTs into a new junction tree; compilation was 40-70% of each
 * iteration. It now compiles in the first iteration of a propagation and afterwards recomputes
 * the clique tables of that tree from the sampled CPTs
 * ({@link IterativeSecondOrderJunctionTreeAlgorithm#reuseCompiledJunctionTree()}).
 * <p>
 * The results must not change: for a fixed seed every sampled marginal, hence every mean and
 * standard deviation, is compared bit for bit with the old behaviour, which
 * {@link Recompiling} restores by never reusing the tree. This includes the quasi Monte Carlo
 * subclass, hard and negative evidence, and a network with several cliques (Alarm).
 */
public class IterativeSecondOrderCompileOnceTest {

	private static final String N1N2N3 = "src/test/resources/N1N2N3_counts.net";

	private static final String ALARM = "examples/bn/net/alarm.net";

	/** One compilation per propagation (plus the one that restores the original CPTs). */
	@Test
	public void testCompilesOncePerPropagation() throws Exception {
		ProbabilisticNetwork net = loadWithCounts(N1N2N3);
		IterativeSecondOrderJunctionTreeAlgorithm alg = newAlgorithm(new IterativeSecondOrderJunctionTreeAlgorithm(), net, 50);
		alg.run();
		RunCounter counter = new RunCounter();
		alg.addInferencceAlgorithmListener(counter);

		alg.propagate();

		// was 51: one per iteration and one in postProcess
		assertEquals(2, counter.runs);
	}

	/** Same statistics as compiling in every iteration, without evidence. */
	@Test
	public void testSameStatisticsWithoutEvidence() throws Exception {
		assertSameStatistics(N1N2N3, 200, false, null);
	}

	/** Same statistics with hard evidence, also on a second propagation with the same evidence. */
	@Test
	public void testSameStatisticsWithHardEvidence() throws Exception {
		assertSameStatistics(N1N2N3, 200, false, new Evidence() {
			public void enter(ProbabilisticNetwork net) {
				((TreeVariable) net.getNode("N3")).addFinding(2);
				((TreeVariable) net.getNode("N2")).addFinding(1);
			}
		});
	}

	/** Same statistics with negative evidence (N3 is not in state 0). */
	@Test
	public void testSameStatisticsWithNegativeEvidence() throws Exception {
		assertSameStatistics(N1N2N3, 200, false, new Evidence() {
			public void enter(ProbabilisticNetwork net) {
				((TreeVariable) net.getNode("N3")).addFinding(0, true);
			}
		});
	}

	/**
	 * Likelihood evidence that rules out all states but one gives the same as the finding, in every sample. The nodes that the
	 * likelihood adds have to be in the tree of each compilation in the middle of a propagation (#3967). Here another algorithm
	 * adds them before the propagation.
	 */
	@Test
	public void testLikelihoodEvidenceIsInEverySample() throws Exception {
		for (boolean recompile : new boolean[] { false, true }) {
			List<List<double[]>> results = new ArrayList<List<double[]>>();
			for (boolean likelihood : new boolean[] { false, true }) {
				ProbabilisticNetwork net = loadWithCounts(N1N2N3);
				IterativeSecondOrderJunctionTreeAlgorithm alg = newAlgorithm(
						recompile ? new Recompiling() : new IterativeSecondOrderJunctionTreeAlgorithm(), net, 50);
				alg.run();
				List<double[]> result = new ArrayList<double[]>();
				for (String name : new String[] { "N3", "N2" }) {
					TreeVariable node = (TreeVariable) net.getNode(name);
					if (likelihood) {
						float[] onlyState1 = new float[node.getStatesSize()];
						onlyState1[1] = 1;
						node.addLikeliHood(onlyState1);
						new JunctionTreeAlgorithm(net).propagate();
					} else {
						node.addFinding(1);
					}
					alg.propagate();
					for (String each : new String[] { "N1", "N2", "N3" }) {
						for (StatisticalSummary summary : statistics(net).get(net.getNode(each))) {
							result.add(((DescriptiveStatistics) summary).getValues());
						}
					}
				}
				results.add(result);
			}
			assertEquals(results.get(0).size(), results.get(1).size());
			for (int i = 0; i < results.get(0).size(); i++) {
				assertArrayEquals("entry " + i, results.get(0).get(i), results.get(1).get(i), 1e-4);
			}
		}
	}

	/** Same statistics on a network with many cliques, with evidence. */
	@Test
	public void testSameStatisticsOnAlarm() throws Exception {
		assertSameStatistics(ALARM, 20, false, new Evidence() {
			public void enter(ProbabilisticNetwork net) {
				((TreeVariable) net.getNode("Hypovolemia")).addFinding(0);
				((TreeVariable) net.getNode("HR")).addFinding(2);
			}
		});
	}

	/** Same statistics for the quasi Monte Carlo subclass, which calls resampleCPTs itself. */
	@Test
	public void testSameStatisticsQuasiMonteCarlo() throws Exception {
		assertSameStatistics(N1N2N3, 50, true, null);
		assertSameStatistics(ALARM, 5, true, null);
	}

	/**
	 * A propagation after the structure changed compiles again: the tree of an earlier
	 * propagation is never reused.
	 */
	@Test
	public void testNewStructureIsCompiled() throws Exception {
		ProbabilisticNetwork net = loadWithCounts(N1N2N3);
		IterativeSecondOrderJunctionTreeAlgorithm alg = newAlgorithm(new IterativeSecondOrderJunctionTreeAlgorithm(), net, 20);
		alg.run();
		alg.propagate();
		IJunctionTree first = net.getJunctionTree();

		// a new child of N1, with counts
		ProbabilisticNode n4 = new ProbabilisticNode();
		n4.setName("N4");
		n4.appendState("a");
		n4.appendState("b");
		n4.getProbabilityFunction().addVariable(n4);
		net.addNode(n4);
		net.addEdge(new Edge(net.getNode("N1"), n4));
		PotentialTable cpt = n4.getProbabilityFunction();
		PotentialTable counts = (PotentialTable) cpt.clone();
		float[] values = { 3, 1, 1, 3 };
		for (int i = 0; i < values.length; i++) {
			cpt.setValue(i, values[i] / 4);
			counts.setValue(i, values[i]);
		}
		net.addProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + "N4", counts);

		RunCounter counter = new RunCounter();
		alg.addInferencceAlgorithmListener(counter);
		alg.propagate();

		assertEquals(2, counter.runs);
		assertNotNull(statistics(net).get(n4));
		assertEquals(20, ((DescriptiveStatistics) statistics(net).get(n4).get(0)).getN());
		assertNotSame(first, net.getJunctionTree());
	}

	private interface Evidence {
		void enter(ProbabilisticNetwork net);
	}

	/**
	 * Runs the algorithm (or the quasi Monte Carlo subclass) with a fixed seed on two copies of
	 * the network, once as it is and once with {@link Recompiling}, and compares every sampled
	 * marginal and the final means and standard deviations, bit for bit.
	 */
	private static void assertSameStatistics(String file, int iterations, boolean quasiMonteCarlo, Evidence evidence)
			throws Exception {
		List<List<double[]>> results = new ArrayList<List<double[]>>();
		for (int recompile = 0; recompile < 2; recompile++) {
			ProbabilisticNetwork net = file.equals(ALARM) ? loadAlarmWithCounts() : loadWithCounts(file);
			IterativeSecondOrderJunctionTreeAlgorithm alg;
			if (quasiMonteCarlo) {
				alg = recompile == 1 ? new RecompilingQuasiMonteCarlo() : new SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithm();
			} else {
				alg = recompile == 1 ? new Recompiling() : new IterativeSecondOrderJunctionTreeAlgorithm();
			}
			newAlgorithm(alg, net, iterations);
			List<double[]> result = new ArrayList<double[]>();
			alg.run();
			alg.propagate(); // seeded, without evidence
			collect(net, result);
			if (quasiMonteCarlo) {
				// a uniform likelihood selects the node for the sensitivity analysis. The
				// subclass does not reseed: it goes on with the generator the propagation above
				// left, which is the same in both runs.
				Node selected = net.getNodes().get(1);
				float[] uniform = new float[selected.getStatesSize()];
				Arrays.fill(uniform, 1f);
				((ProbabilisticNode) selected).addLikeliHood(uniform);
				alg.propagate();
				collect(net, result);
			} else if (evidence != null) {
				evidence.enter(net);
				alg.propagate();
				collect(net, result);
				alg.propagate();
				collect(net, result);
			}
			results.add(result);
		}
		assertEquals(results.get(1).size(), results.get(0).size());
		for (int i = 0; i < results.get(0).size(); i++) {
			// assertArrayEquals with delta 0 compares the values exactly
			assertArrayEquals("entry " + i, results.get(1).get(i), results.get(0).get(i), 0d);
		}
	}

	/** Adds every sampled marginal, mean, standard deviation and final marginal, in node name order. */
	private static void collect(ProbabilisticNetwork net, List<double[]> result) {
		List<Node> nodes = new ArrayList<Node>(net.getNodes());
		java.util.Collections.sort(nodes, new java.util.Comparator<Node>() {
			public int compare(Node a, Node b) {
				return a.getName().compareTo(b.getName());
			}
		});
		Map<ProbabilisticNode, List<StatisticalSummary>> statistics = statistics(net);
		for (Node node : nodes) {
			for (StatisticalSummary summary : statistics.get(node)) {
				result.add(((DescriptiveStatistics) summary).getValues());
			}
			result.add(node.getMean());
			result.add(node.getStandardDeviation());
			double[] marginals = new double[node.getStatesSize()];
			for (int state = 0; state < marginals.length; state++) {
				marginals[state] = ((TreeVariable) node).getMarginalAt(state);
			}
			result.add(marginals);
		}
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	private static Map<ProbabilisticNode, List<StatisticalSummary>> statistics(ProbabilisticNetwork net) {
		return (Map) net.getProperty(IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME);
	}

	private static IterativeSecondOrderJunctionTreeAlgorithm newAlgorithm(
			IterativeSecondOrderJunctionTreeAlgorithm alg, ProbabilisticNetwork net, int iterations) {
		alg.setNet(net);
		alg.setMaxIterations(iterations);
		alg.setMaxTimeMillis(Long.MAX_VALUE);
		alg.setSeed(3);
		return alg;
	}

	private static ProbabilisticNetwork loadWithCounts(String file) throws Exception {
		return (ProbabilisticNetwork) new CountCompatibleNetIO().load(new File(file));
	}

	/** Alarm, with count tables of 20 times its CPTs (rounded), so that every CPT is sampled. */
	private static ProbabilisticNetwork loadAlarmWithCounts() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(new File(ALARM));
		for (Node node : net.getNodes()) {
			PotentialTable cpt = ((ProbabilisticNode) node).getProbabilityFunction();
			PotentialTable counts = (PotentialTable) cpt.clone();
			for (int i = 0; i < counts.tableSize(); i++) {
				counts.setValue(i, Math.round(cpt.getValue(i) * 20));
			}
			net.addProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + node.getName(), counts);
		}
		return net;
	}

	/** The behaviour before #840: compile in every iteration. */
	private static class Recompiling extends IterativeSecondOrderJunctionTreeAlgorithm {
		@Override
		protected boolean reuseCompiledJunctionTree() {
			return false;
		}
	}

	/** The quasi Monte Carlo subclass as before #840: compile in every iteration. */
	private static class RecompilingQuasiMonteCarlo extends SecondOrderJunctionTreeQuasiMonteCarloSensitivityAlgorithm {
		@Override
		protected boolean reuseCompiledJunctionTree() {
			return false;
		}
	}

	/** Counts the compilations ({@link JunctionTreeAlgorithm#run()} notifies its listeners). */
	private static class RunCounter implements IInferenceAlgorithmListener {
		int runs;

		public void onBeforeRun(IInferenceAlgorithm algorithm) {
			runs++;
		}

		public void onAfterRun(IInferenceAlgorithm algorithm) {
		}

		public void onBeforeReset(IInferenceAlgorithm algorithm) {
		}

		public void onAfterReset(IInferenceAlgorithm algorithm) {
		}

		public void onBeforePropagate(IInferenceAlgorithm algorithm) {
		}

		public void onAfterPropagate(IInferenceAlgorithm algorithm) {
		}
	}
}
