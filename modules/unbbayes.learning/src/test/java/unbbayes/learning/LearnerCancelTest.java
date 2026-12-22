package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * {@link HillClimbing} and {@link K2} can be cancelled (issue #1687): a {@link CancelFlag} or an
 * interrupt stops them within about one score, the constructor throws {@link LearningCancelledException},
 * and the variables' parent lists are back to the start, so no half-learned network is left behind.
 */
public class LearnerCancelTest {

	/** Large enough that either learner runs for many seconds: it can only end early by being cancelled. */
	private static final int VARIABLES = 70;
	private static final int ROWS = 30000;
	/** How long after the cancel the learner may still run: generous, a score on this data takes a millisecond or two. */
	private static final long STOP_BOUND_MS = 5000;

	private static LearningNode binary(String name, int pos) {
		LearningNode node = new LearningNode(name, pos);
		node.setPos(pos);
		node.setParticipa(true);
		node.adicionaEstado("s0");
		node.adicionaEstado("s1");
		return node;
	}

	private static List<Node> variables() {
		List<Node> nodes = new ArrayList<Node>();
		for (int i = 0; i < VARIABLES; i++) {
			nodes.add(binary("V" + i, i));
		}
		return nodes;
	}

	/** A chain of noisy copies, so every variable has real structure to find. */
	private static int[][] data() {
		Random random = new Random(1687);
		int[][] rows = new int[ROWS][VARIABLES];
		for (int[] row : rows) {
			row[0] = random.nextInt(2);
			for (int i = 1; i < VARIABLES; i++) {
				row[i] = random.nextDouble() < 0.8 ? row[i - 1] : 1 - row[i - 1];
			}
		}
		return rows;
	}

	/** The parent lists as text, to compare before and after. */
	private static String parents(List<Node> nodes) {
		StringBuilder text = new StringBuilder();
		for (Node node : nodes) {
			text.append(node.getName()).append(node.getParents()).append(';');
		}
		return text.toString();
	}

	private interface Learner {
		void run(List<Node> nodes, int[][] data, CancelFlag flag);
	}

	private static final Learner HILL_CLIMBING = new Learner() {
		public void run(List<Node> nodes, int[][] data, CancelFlag flag) {
			new HillClimbing(nodes, data, null, data.length, "BDEU", null, false, null, flag);
		}
	};

	private static final Learner K2_LEARNER = new Learner() {
		public void run(List<Node> nodes, int[][] data, CancelFlag flag) {
			new K2(nodes, data, null, data.length, "MDL", "", false, null, flag);
		}
	};

	/** Runs the learner on a worker, cancels it after 150 ms, and returns how long it took to stop. */
	private static long cancelAfterAWhile(final Learner learner, final boolean byInterrupt) throws Exception {
		final List<Node> nodes = variables();
		final int[][] data = data();
		nodes.get(2).getParents().add(nodes.get(1)); // a start arc that must still be there afterwards
		final String before = parents(nodes);
		final CancelFlag flag = new CancelFlag();
		final AtomicReference<Throwable> outcome = new AtomicReference<Throwable>();
		Thread worker = new Thread(new Runnable() {
			public void run() {
				try {
					learner.run(nodes, data, byInterrupt ? null : flag);
					outcome.set(new AssertionError("the learner finished: the data is too small to test a cancel"));
				} catch (Throwable thrown) {
					outcome.set(thrown);
				}
			}
		});
		worker.start();
		Thread.sleep(150);
		long cancelledAt = System.nanoTime();
		if (byInterrupt) {
			worker.interrupt();
		} else {
			flag.cancel();
		}
		worker.join(STOP_BOUND_MS);
		long stopped = (System.nanoTime() - cancelledAt) / 1000000;
		assertFalse("still running " + stopped + " ms after the cancel", worker.isAlive());
		assertTrue("expected a cancel, got " + outcome.get(), outcome.get() instanceof LearningCancelledException);
		assertEquals("no half-learned network is left", before, parents(nodes));
		return stopped;
	}

	@Test
	public void hillClimbingStopsWhenTheFlagIsSet() throws Exception {
		assertTrue(cancelAfterAWhile(HILL_CLIMBING, false) < STOP_BOUND_MS);
	}

	@Test
	public void hillClimbingStopsWhenItsThreadIsInterrupted() throws Exception {
		assertTrue(cancelAfterAWhile(HILL_CLIMBING, true) < STOP_BOUND_MS);
	}

	@Test
	public void k2StopsWhenTheFlagIsSet() throws Exception {
		assertTrue(cancelAfterAWhile(K2_LEARNER, false) < STOP_BOUND_MS);
	}

	@Test
	public void k2StopsWhenItsThreadIsInterrupted() throws Exception {
		assertTrue(cancelAfterAWhile(K2_LEARNER, true) < STOP_BOUND_MS);
	}

	/** A flag set before the run stops it at its first score, with the start untouched. */
	@Test
	public void aFlagSetBeforeTheRunStopsItAtOnce() {
		for (Learner learner : new Learner[] { HILL_CLIMBING, K2_LEARNER }) {
			List<Node> nodes = variables();
			nodes.get(3).getParents().add(nodes.get(0));
			String before = parents(nodes);
			CancelFlag flag = new CancelFlag();
			flag.cancel();
			try {
				learner.run(nodes, data(), flag);
				fail("a cancelled run must not return");
			} catch (LearningCancelledException expected) {
				assertEquals(before, parents(nodes));
			}
		}
	}

	/** An interrupt is a cancel, but the interrupt status is left for the caller to see. */
	@Test
	public void theInterruptStatusIsKept() {
		List<Node> nodes = variables();
		Thread.currentThread().interrupt();
		try {
			HILL_CLIMBING.run(nodes, data(), null);
			fail("an interrupted run must not return");
		} catch (LearningCancelledException expected) {
			assertTrue(Thread.currentThread().isInterrupted());
		} finally {
			Thread.interrupted(); // clear it for the other tests
		}
	}

	/** With no cancel, a flag that is never set changes nothing: the same network as without one. */
	@Test
	public void anUnsetFlagChangesNothing() {
		int[][] rows = new int[2000][4];
		Random random = new Random(7);
		for (int[] row : rows) {
			row[0] = random.nextInt(2);
			row[1] = random.nextDouble() < 0.9 ? row[0] : 1 - row[0];
			row[2] = random.nextInt(2);
			row[3] = random.nextDouble() < 0.9 ? row[2] : 1 - row[2];
		}
		for (String learner : new String[] { "HillClimbing", "K2" }) {
			List<Node> plain = new ArrayList<Node>();
			List<Node> flagged = new ArrayList<Node>();
			for (int i = 0; i < 4; i++) {
				plain.add(binary("V" + i, i));
				flagged.add(binary("V" + i, i));
			}
			if (learner.equals("K2")) {
				new K2(plain, rows, null, rows.length, "MDL", "", false);
				new K2(flagged, rows, null, rows.length, "MDL", "", false, null, new CancelFlag());
			} else {
				new HillClimbing(plain, rows, null, rows.length, "BDEU", null, false);
				new HillClimbing(flagged, rows, null, rows.length, "BDEU", null, false, null, new CancelFlag());
			}
			assertEquals(learner, parents(plain), parents(flagged));
			assertTrue(learner + " learned nothing", parents(plain).contains("[V"));
		}
	}
}
