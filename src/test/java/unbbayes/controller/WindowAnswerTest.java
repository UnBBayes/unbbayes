package unbbayes.controller;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.swing.SwingUtilities;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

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

	// ---- a sum of two numbers, with 2,500 combinations: more than are calculated at once

	private final ProbabilisticNetwork network = new ProbabilisticNetwork("sum");
	private final WindowAnswer answer = new WindowAnswer();

	private ProbabilisticNode number(String name, String text, int steps, ProbabilisticNode... parents) throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("not computed");
		node.getProbabilityFunction().addVariable(node);
		network.addNode(node);
		Map<String, NumericType> types = new HashMap<String, NumericType>();
		for (ProbabilisticNode parent : parents) {
			network.addEdge(new Edge(parent, node));
			types.put(parent.getName(), NumericType.REAL);
		}
		node.setNumericPart(NumericPart.numeric(NumericType.REAL, NumericParser.numeric(text, NumericType.REAL,
				ParentTypes.of(types, Collections.<String, List<String>>emptyMap())), Collections.<Double>emptyList(), steps));
		return node;
	}

	private ProbabilisticNode compiledSum() throws Exception {
		ProbabilisticNode sum = number("Sum", "normal(A + B + 10, 1)", 32, number("A", "normal(0, 1)", 50), number("B", "normal(0, 1)", 50));
		NumericTables.compute(network);
		new JunctionTreeAlgorithm(network).run();
		answer.compiled(network);
		return sum;
	}

	/** However fast the other thread is, what it calculated counts (#4089). Else the window would show "..." until the next evidence. */
	@Test
	public void theOtherThreadCanBeFaster() throws Exception {
		answer.setThread(Runnable::run); // it is done before the next line of the window's thread
		ProbabilisticNode sum = compiledSum();
		assertNotNull("it was dropped", answer.getNumber(sum));
		assertTrue(answer.getNumber(sum).isComplete());
		assertEquals(10, answer.getNumber(sum).getAverage(), 0.01);
		assertSame(answer.getNumber(sum), answer.getNumberBefore(sum));
	}

	/** The picture of a number that was observed shows the curve from before, so the window has to hear when that one is ready (#4089). */
	@Test
	public void observedBeforeTheFirstCurveIsReady() throws Exception {
		List<Runnable> waiting = new ArrayList<Runnable>();
		answer.setThread(waiting::add);
		int[] told = { 0 };
		answer.setListener(() -> told[0]++);
		ProbabilisticNode sum = compiledSum();
		assertNull("it isn't calculated yet", answer.getNumberBefore(sum));
		answer.observe(Collections.singletonMap(sum, NumericFinding.value(12)));
		answer.renew(network, true);
		SwingUtilities.invokeAndWait(() -> assertEquals(0, told[0]));

		waiting.forEach(Runnable::run);
		assertTrue(answer.getNumberBefore(sum).isComplete());
		SwingUtilities.invokeAndWait(() -> assertEquals("for the average and for the curve", 2, told[0]));
	}

	/** An answer that no picture shows any more isn't calculated. */
	@Test
	public void anOldAnswerIsNotCalculated() throws Exception {
		List<Runnable> waiting = new ArrayList<Runnable>();
		answer.setThread(waiting::add);
		int[] told = { 0 };
		answer.setListener(() -> told[0]++);
		ProbabilisticNode sum = compiledSum();
		waiting.clear(); // those of the compilation
		answer.renew(network, true);
		List<Runnable> old = new ArrayList<Runnable>(waiting);
		answer.renew(network, true);
		old.forEach(Runnable::run);
		assertNull(answer.getNumber(sum));
		SwingUtilities.invokeAndWait(() -> assertEquals(0, told[0]));
	}
}
