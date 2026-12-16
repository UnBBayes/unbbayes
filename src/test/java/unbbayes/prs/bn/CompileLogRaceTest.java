package unbbayes.prs.bn;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.INode;

/**
 * Issue #998 (follow-up of #996): the background thread that finishes the compilation log must use the
 * junction tree it was started with, not the one the network has by then. {@code run()} sets the tree on
 * the network only after {@code buildJunctionTree} returns, so a log thread that is faster reads null.
 *
 * <p>Here {@code buildJunctionTree} is made slow after the thread starts, so the thread always runs
 * first: the test fails on every run of the old code (NullPointerException in the log thread, no cliques
 * in the log) and passes with {@code makeLog(tree)}.</p>
 */
public class CompileLogRaceTest {

	/** Compiles like {@link JunctionTreeAlgorithm}, but returns the tree late. */
	private static class SlowTree extends JunctionTreeAlgorithm {
		SlowTree(ProbabilisticNetwork net) {
			super(net);
		}

		@Override
		protected IJunctionTree buildJunctionTree(ProbabilisticNetwork net, List<INode> nodeEliminationOrder)
				throws InstantiationException, IllegalAccessException {
			IJunctionTree tree = super.buildJunctionTree(net, nodeEliminationOrder);
			try {
				Thread.sleep(500); // the log thread starts inside super and finishes within this time
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			return tree;
		}
	}

	private static ProbabilisticNetwork asia(boolean writeLogToDisk) throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/asia.net"));
		net.setCreateLog(true);
		net.setWriteLogToDisk(writeLogToDisk);
		return net;
	}

	@Test
	public void theLogThreadUsesTheTreeItWasStartedWith() throws Exception {
		// log without the background thread: the part of the log before the cliques
		ProbabilisticNetwork without = asia(false);
		new JunctionTreeAlgorithm(without).run();
		int withoutCliques = without.getLog().length();

		final AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
		Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
		Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
			public void uncaughtException(Thread t, Throwable e) {
				failure.compareAndSet(null, e);
			}
		});
		ProbabilisticNetwork net = asia(true);
		try {
			new SlowTree(net).run();
			// the thread has finished by now (500 ms of delay); give it a moment more on a loaded machine
			for (int i = 0; i < 40 && net.getLog().length() <= withoutCliques && failure.get() == null; i++) {
				Thread.sleep(50);
			}
		} finally {
			Thread.setDefaultUncaughtExceptionHandler(previous);
			new File(net.getId() + ".txt").delete(); // the desktop path writes its log file
		}
		assertNull("log thread failed: " + failure.get(), failure.get());
		assertTrue("the log has no cliques: " + net.getLog().length() + " <= " + withoutCliques,
				net.getLog().length() > withoutCliques);
	}
}
