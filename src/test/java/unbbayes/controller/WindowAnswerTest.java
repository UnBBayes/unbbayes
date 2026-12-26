package unbbayes.controller;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;

/** The window doesn't wait for a number that another thread calculates (#4031). */
public class WindowAnswerTest {

	@Test(timeout = 20000)
	public void aSlowNumberHoldsNothingUp() throws Exception {
		Map<Node, double[]> known = Collections.synchronizedMap(new IdentityHashMap<Node, double[]>());
		Node slow = new ProbabilisticNode();
		CountDownLatch started = new CountDownLatch(1);
		CountDownLatch finish = new CountDownLatch(1);
		Thread other = new Thread(() -> WindowAnswer.usual(known, slow, () -> {
			started.countDown();
			try {
				assertTrue(finish.await(20, TimeUnit.SECONDS));
			} catch (InterruptedException e) {
				throw new IllegalStateException(e);
			}
			return new double[] { 0, 1 };
		}));
		other.setDaemon(true);
		other.start();
		started.await();
		// the slow one is still calculated; with the map locked, this would wait until the test's time is over
		assertArrayEquals(new double[] { 2, 3 }, WindowAnswer.usual(known, new ProbabilisticNode(), () -> new double[] { 2, 3 }), 0);
		finish.countDown();
		other.join();
		assertArrayEquals("it is kept", new double[] { 0, 1 }, WindowAnswer.usual(known, slow, () -> new double[0]), 0);
	}
}
