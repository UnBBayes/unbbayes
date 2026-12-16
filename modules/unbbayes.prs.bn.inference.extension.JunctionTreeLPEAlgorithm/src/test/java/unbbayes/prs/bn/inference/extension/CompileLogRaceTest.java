package unbbayes.prs.bn.inference.extension;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.INode;
import unbbayes.prs.bn.IJunctionTree;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.UniformMarkovNetJunctionTreeAlgorithm;

/**
 * Issue #998 (as #996 in the core): the log thread of the uniform Markov network algorithm must use the tree
 * it was started with. {@code buildJunctionTree} returns late here, so the thread always runs before
 * {@code run()} sets the tree on the network: with {@code net.makeLog()} it fails with a
 * NullPointerException on every run.
 */
public class CompileLogRaceTest {

	private static class SlowTree extends UniformMarkovNetJunctionTreeAlgorithm {
		SlowTree(ProbabilisticNetwork net) {
			super(net);
		}

		@Override
		protected IJunctionTree buildJunctionTree(ProbabilisticNetwork net, List<INode> nodeEliminationOrder)
				throws InstantiationException, IllegalAccessException {
			IJunctionTree tree = super.buildJunctionTree(net, nodeEliminationOrder);
			try {
				Thread.sleep(500);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			return tree;
		}
	}

	private static ProbabilisticNetwork asia() throws Exception {
		File file = new File("../../examples/bn/net/asia.net");
		if (!file.exists()) {
			file = new File("examples/bn/net/asia.net");
		}
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
		net.setCreateLog(true);
		return net;
	}

	@Test
	public void theLogThreadUsesTheTreeItWasStartedWith() throws Exception {
		final AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
		Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
		Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
			public void uncaughtException(Thread t, Throwable e) {
				failure.compareAndSet(null, e);
			}
		});
		ProbabilisticNetwork net = asia();
		try {
			new SlowTree(net).run();
			for (int i = 0; i < 40 && !net.getLog().contains("lique") && failure.get() == null; i++) {
				Thread.sleep(50);
			}
		} finally {
			Thread.setDefaultUncaughtExceptionHandler(previous);
			new File(net.getId() + ".txt").delete(); // the log thread writes the log file
		}
		assertNull("log thread failed: " + failure.get(), failure.get());
		assertTrue("the log has no cliques", net.getLog().contains("lique"));
	}
}
