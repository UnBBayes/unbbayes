package unbbayes.evaluation;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import unbbayes.evaluation.exception.EvaluationCancelledException;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.longtask.ILongTaskProgressObserver;
import unbbayes.util.longtask.LongTaskProgressChangedEvent;

/**
 * Cooperative cancellation of the evaluations (issue #121): an evaluation stops with an
 * {@link EvaluationCancelledException} when the thread that runs it is interrupted or
 * {@link IEvaluation#cancel()} is called, instead of running to the end. (The GUI used to
 * call {@code Thread.stop()}, which throws {@code UnsupportedOperationException} since
 * Java 20.)
 */
public class EvaluationCancelTest {

	private static final List<String> TARGET = Arrays.asList("D");
	private static final List<String> EVIDENCE = Arrays.asList("S", "X");

	/** What {@link #evaluateOnNewThread} saw: what the evaluation threw, if anything. */
	private static class Outcome {
		volatile Throwable thrown;
		volatile boolean returned;
	}

	private static ProbabilisticNetwork asia() throws Exception {
		File input = new File(EvaluationCancelTest.class.getResource("/testCases/asia.net").toURI());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(input);
		JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm();
		jt.setNetwork(net);
		jt.run();
		return net;
	}

	/**
	 * Runs {@code evaluation} on a new thread (so the interrupt does not leak into JUnit's
	 * thread), interrupted before it starts when {@code interruptFirst}.
	 */
	private static Outcome evaluateOnNewThread(final IEvaluation evaluation,
			final boolean interruptFirst) throws Exception {
		final ProbabilisticNetwork net = asia();
		final Outcome outcome = new Outcome();
		Thread thread = new Thread(new Runnable() {
			public void run() {
				if (interruptFirst) {
					Thread.currentThread().interrupt();
				}
				try {
					evaluation.evaluate(net, TARGET, EVIDENCE, false);
					outcome.returned = true;
				} catch (Throwable t) {
					outcome.thrown = t;
				}
			}
		}, "evaluation under test");
		thread.start();
		thread.join(120000);
		assertTrue("evaluation thread ended", !thread.isAlive());
		return outcome;
	}

	private static void assertCancelled(String what, Outcome outcome) {
		if (outcome.returned) {
			fail(what + " ran to the end although its thread was interrupted");
		}
		assertNotNull(what + " neither returned nor threw", outcome.thrown);
		if (!(outcome.thrown instanceof EvaluationCancelledException)) {
			throw new AssertionError(what + " threw " + outcome.thrown, outcome.thrown);
		}
	}

	@Test
	public void likelihoodWeightingStopsWhenInterruptedBeforeStart() throws Exception {
		assertCancelled("FastLWApproximateEvaluation",
				evaluateOnNewThread(new FastLWApproximateEvaluation(20000), true));
	}

	@Test
	public void monteCarloStopsWhenInterruptedBeforeStart() throws Exception {
		assertCancelled("FastMCApproximateEvaluation",
				evaluateOnNewThread(new FastMCApproximateEvaluation(20000), true));
	}

	@Test
	public void memoryEfficientStopsWhenInterruptedBeforeStart() throws Exception {
		assertCancelled("MemoryEfficientApproximateEvaluation",
				evaluateOnNewThread(new MemoryEfficientApproximateEvaluation(20000), true));
	}

	@Test
	public void exactStopsWhenInterruptedBeforeStart() throws Exception {
		assertCancelled("ExactEvaluation", evaluateOnNewThread(new ExactEvaluation(), true));
	}

	/**
	 * Interrupted in the middle of the run, from its own progress report (so on its own
	 * thread, at a known point): past the sampling, in the loops over the sample.
	 */
	@Test
	public void likelihoodWeightingStopsWhenInterruptedWhileRunning() throws Exception {
		final int[] reportsAfterInterrupt = new int[1];
		FastLWApproximateEvaluation evaluation = new FastLWApproximateEvaluation(200000);
		evaluation.registerObserver(new ILongTaskProgressObserver() {
			public void update(LongTaskProgressChangedEvent status) {
				if (Thread.currentThread().isInterrupted()) {
					reportsAfterInterrupt[0]++;
				} else if (status.getPercentageDone() >= 2500) {
					Thread.currentThread().interrupt();
				}
			}
		});
		assertCancelled("FastLWApproximateEvaluation", evaluateOnNewThread(evaluation, false));
		assertTrue("stopped soon after the interrupt, but reported progress "
				+ reportsAfterInterrupt[0] + " more times", reportsAfterInterrupt[0] < 5);
	}

	@Test
	public void everyEvaluationStopsWhenCancelledBeforeStart() throws Exception {
		IEvaluation[] evaluations = { new FastLWApproximateEvaluation(20000),
				new FastMCApproximateEvaluation(20000),
				new MemoryEfficientApproximateEvaluation(20000), new ExactEvaluation() };
		for (IEvaluation evaluation : evaluations) {
			evaluation.cancel();
			assertCancelled(evaluation.getClass().getSimpleName(),
					evaluateOnNewThread(evaluation, false));
		}
	}

	/** {@link IEvaluation#cancel()} from another thread (here: the progress observer's). */
	@Test
	public void likelihoodWeightingStopsWhenCancelledWhileRunning() throws Exception {
		final FastLWApproximateEvaluation evaluation = new FastLWApproximateEvaluation(200000);
		final int[] reportsAfterCancel = new int[1];
		final boolean[] cancelled = new boolean[1];
		evaluation.registerObserver(new ILongTaskProgressObserver() {
			public void update(LongTaskProgressChangedEvent status) {
				if (cancelled[0]) {
					reportsAfterCancel[0]++;
				} else if (status.getPercentageDone() >= 2500) {
					cancelled[0] = true;
					evaluation.cancel();
				}
			}
		});
		assertCancelled("FastLWApproximateEvaluation", evaluateOnNewThread(evaluation, false));
		assertTrue("stopped soon after cancel(), but reported progress "
				+ reportsAfterCancel[0] + " more times", reportsAfterCancel[0] < 5);
	}
}
