package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;

/**
 * Propagations on different networks running at the same time in one JVM (#816).
 * <p>
 * Propagation reuses temporary objects to avoid garbage: two temporary clones of clique tables
 * ({@link ProbabilisticTable#getTemporaryClone()}), the list of nodes to sum out in
 * {@link JunctionTree#absorb(Clique, Clique)} and the array {@link PotentialTable#sum(int)} uses to
 * mark removed cells. They used to be static, so two threads propagating different networks
 * overwrote each other's temporaries: the performance study (#807) measured marginals up to 6.95
 * and exceptions with 8 threads on Alarm. Now the tables and the array are per thread and the
 * list is per tree, with the default switches. These tests run the same evidence cases on
 * several threads at once and compare every marginal with a single-thread run.
 */
public class ConcurrentPropagationTest {

	/** Networks propagated at the same time: different sizes, so their tables differ. */
	private static final String[] NETWORKS = { "examples/bn/net/alarm.net", "examples/bn/net/asia.net" };

	/** Threads per network. */
	private static final int THREADS_PER_NETWORK = 2;

	/** How many times each thread runs its whole list of cases. */
	private static final int ROUNDS = 40;

	/**
	 * Largest difference accepted from the single-thread run. The same operations run in the same
	 * order, so results should be identical; the margin only absorbs a different (but equally
	 * valid) traversal order between two compilations. Corruption gives errors of 0.1 and more.
	 */
	private static final float TOLERANCE = 1e-5f;

	/** A compiled copy of a network, ready to run cases. */
	private static final class CompiledNetwork {
		private final ProbabilisticNetwork net;
		private final JunctionTreeAlgorithm algorithm;

		CompiledNetwork(String path) throws Exception {
			net = (ProbabilisticNetwork) new NetIO().load(new File(path));
			algorithm = new JunctionTreeAlgorithm(net);
			algorithm.run();
		}

		/**
		 * Resets the tree, enters one finding (or none when node is negative), propagates and
		 * returns the marginals of every node, in the network's node order.
		 */
		float[][] run(int node, int state) {
			algorithm.reset();
			if (node >= 0) {
				((TreeVariable) net.getNodeAt(node)).addFinding(state);
				algorithm.propagate();
			}
			float[][] marginals = new float[net.getNodeCount()][];
			for (int i = 0; i < marginals.length; i++) {
				Node n = net.getNodeAt(i);
				marginals[i] = new float[n.getStatesSize()];
				for (int s = 0; s < marginals[i].length; s++) {
					marginals[i][s] = ((TreeVariable) n).getMarginalAt(s);
				}
			}
			return marginals;
		}
	}

	/**
	 * The evidence cases of a network: no evidence, then, for every node, a finding on its most
	 * likely state (never impossible).
	 * @return pairs {node index, state}; node -1 means no evidence
	 */
	private static int[][] cases(CompiledNetwork compiled) {
		float[][] prior = compiled.run(-1, 0);
		int[][] cases = new int[prior.length + 1][];
		cases[0] = new int[] { -1, 0 };
		for (int i = 0; i < prior.length; i++) {
			int best = 0;
			for (int s = 1; s < prior[i].length; s++) {
				if (prior[i][s] > prior[i][best]) {
					best = s;
				}
			}
			cases[i + 1] = new int[] { i, best };
		}
		return cases;
	}

	/**
	 * Several threads propagate Alarm and Asia at the same time, each on its own compiled copy,
	 * with the default (reused) temporaries; every marginal of every case must equal the
	 * single-thread result. Fails on the code before #816, where the temporaries were static.
	 * @throws Exception if a network cannot be loaded or a thread fails
	 */
	@Test
	public void concurrentPropagationsGiveSingleThreadMarginals() throws Exception {
		// single-thread reference, before any other thread starts
		final int[][][] cases = new int[NETWORKS.length][][];
		final float[][][][] expected = new float[NETWORKS.length][][][];
		for (int n = 0; n < NETWORKS.length; n++) {
			CompiledNetwork reference = new CompiledNetwork(NETWORKS[n]);
			cases[n] = cases(reference);
			expected[n] = new float[cases[n].length][][];
			for (int c = 0; c < cases[n].length; c++) {
				expected[n][c] = reference.run(cases[n][c][0], cases[n][c][1]);
			}
		}

		int threads = NETWORKS.length * THREADS_PER_NETWORK;
		final CompiledNetwork[] copies = new CompiledNetwork[threads];
		for (int t = 0; t < threads; t++) {
			copies[t] = new CompiledNetwork(NETWORKS[t % NETWORKS.length]);
		}
		final CyclicBarrier start = new CyclicBarrier(threads);
		ExecutorService pool = Executors.newFixedThreadPool(threads);
		try {
			List<Future<String>> results = new ArrayList<Future<String>>();
			for (int t = 0; t < threads; t++) {
				final int thread = t;
				results.add(pool.submit(new Callable<String>() {
					public String call() throws Exception {
						int n = thread % NETWORKS.length;
						start.await(); // all threads propagate at the same time
						for (int round = 0; round < ROUNDS; round++) {
							for (int c = 0; c < cases[n].length; c++) {
								float[][] got = copies[thread].run(cases[n][c][0], cases[n][c][1]);
								String mismatch = firstMismatch(expected[n][c], got);
								if (mismatch != null) {
									return NETWORKS[n] + " case " + c + " round " + round + ": " + mismatch;
								}
							}
						}
						return null;
					}
				}));
			}
			for (Future<String> result : results) {
				String mismatch;
				try {
					mismatch = result.get(5, TimeUnit.MINUTES);
				} catch (java.util.concurrent.ExecutionException e) {
					throw new AssertionError("a propagation threw " + e.getCause(), e.getCause());
				}
				if (mismatch != null) {
					fail(mismatch);
				}
			}
		} finally {
			pool.shutdownNow();
		}
	}

	/**
	 * @return a description of the first marginal further than {@link #TOLERANCE} from the
	 * expected one, or null if all match
	 */
	private static String firstMismatch(float[][] expected, float[][] got) {
		for (int i = 0; i < expected.length; i++) {
			for (int s = 0; s < expected[i].length; s++) {
				if (!(Math.abs(expected[i][s] - got[i][s]) <= TOLERANCE)) { // also catches NaN
					return "node " + i + " state " + s + ": expected " + expected[i][s] + " got " + got[i][s];
				}
			}
		}
		return null;
	}

	/**
	 * On one thread, {@link ProbabilisticTable#getTemporaryClone()} still alternates between two
	 * reused instances, as {@link JunctionTree#absorb(Clique, Clique)} expects; another thread
	 * gets its own two.
	 * @throws Exception if the other thread fails
	 */
	@Test
	public void temporaryClonesAreReusedPerThread() throws Exception {
		if (!ProbabilisticTable.isToUseSingletonInstanceAsTemporaryClone()) {
			return; // another test switched reuse off; nothing to check
		}
		final ProbabilisticTable table = new ProbabilisticTable();
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("A");
		node.appendState("a0");
		node.appendState("a1");
		table.addVariable(node);

		PotentialTable first = table.getTemporaryClone();
		PotentialTable second = table.getTemporaryClone();
		assertNotSame("two consecutive calls must return different objects", first, second);
		assertSame("the third call reuses the first object", first, table.getTemporaryClone());
		assertSame("the fourth call reuses the second object", second, table.getTemporaryClone());

		ExecutorService other = Executors.newSingleThreadExecutor();
		try {
			List<PotentialTable> otherClones = other.submit(new Callable<List<PotentialTable>>() {
				public List<PotentialTable> call() {
					List<PotentialTable> clones = new ArrayList<PotentialTable>();
					clones.add(table.getTemporaryClone());
					clones.add(table.getTemporaryClone());
					return clones;
				}
			}).get(1, TimeUnit.MINUTES);
			for (PotentialTable clone : otherClones) {
				assertNotSame(first, clone);
				assertNotSame(second, clone);
			}

			// a clone taken on another thread is still recognised and released here (#53)
			PotentialTable fromOtherThread = otherClones.get(0);
			assertEquals(1, fromOtherThread.variableCount());
			ProbabilisticTable.releaseTemporaryClone(fromOtherThread);
			assertEquals(0, fromOtherThread.variableCount());
		} finally {
			other.shutdownNow();
		}

		// an ordinary clone is not a reused instance: releasing it must not touch it
		PotentialTable ordinary = (PotentialTable) table.clone();
		ProbabilisticTable.releaseTemporaryClone(ordinary);
		assertNotNull(ordinary.getVariableAt(0));
		assertTrue(ordinary.variableCount() == 1);
	}
}
