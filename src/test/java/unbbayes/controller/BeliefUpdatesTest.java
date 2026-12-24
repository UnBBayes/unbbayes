package unbbayes.controller;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.gui.util.SwingThreads;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;

/**
 * Updates of the beliefs in the background (#2988), with the asia network: E ("tuberculosis or cancer") is yes whenever L
 * (lung cancer) is. It needs no screen.
 */
public class BeliefUpdatesTest {

	private static final float TOLERANCE = 1e-3f;

	/** Core's junction tree that waits for the test in the middle of an update, or fails. */
	private static class HeldAlgorithm extends JunctionTreeAlgorithm {
		volatile CountDownLatch release = new CountDownLatch(0);
		volatile RuntimeException failure;
		volatile boolean onInterfaceThread;

		HeldAlgorithm(ProbabilisticNetwork net) {
			super(net);
		}

		@Override
		public void propagate() {
			onInterfaceThread |= SwingUtilities.isEventDispatchThread();
			try {
				release.await();
			} catch (InterruptedException e) {
				throw new IllegalStateException(e);
			}
			if (failure != null) {
				RuntimeException once = failure;
				failure = null;
				throw once;
			}
			super.propagate();
		}
	}

	/** Writes down what the window is told. */
	private static class Log implements BeliefUpdates.Window {
		final List<String> events = Collections.synchronizedList(new ArrayList<String>());

		private void add(String event) {
			events.add(SwingUtilities.isEventDispatchThread() ? event : event + " on the wrong thread");
		}

		public void setClosedToInput(boolean closed) {
			add(closed ? "closed" : "open");
		}

		public void showWait(BeliefUpdates.Wait wait) {
			add("wait " + wait);
		}

		public void beliefsChanged() {
			add("changed");
		}

		public void refused(TreeVariable node, Observation observation, ImpossibleEvidenceException why) {
			add("refused " + node.getName() + " " + observation + (why.isTooImprobable() ? " too improbable" : ""));
		}

		public void failed(Throwable why) {
			add("failed " + why.getMessage());
		}

		/** @return what happened since the last call */
		String take() {
			String all = events.toString();
			events.clear();
			return all;
		}
	}

	private ProbabilisticNetwork net;
	private JunctionTreeAlgorithm algorithm;
	private final Log log = new Log();
	private BeliefUpdates updates;
	private HeldAlgorithm held;

	@Before
	public void compileAsia() throws Exception {
		net = (ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/asia.net"));
		algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		updates = new BeliefUpdates(net, () -> algorithm, log);
		compiled(10);
		log.take();
	}

	@After
	public void letItEnd() throws Exception {
		if (held != null) {
			held.release.countDown();
			waitUntilOver();
		}
	}

	private TreeVariable node(String name) {
		return (TreeVariable) net.getNode(name);
	}

	private void compiled(long milliseconds) {
		SwingThreads.runAndWait(() -> updates.compiled(milliseconds));
	}

	private boolean observe(String name, Observation observation) {
		return onEdt(() -> updates.observe(node(name), observation));
	}

	private static <T> T onEdt(Callable<T> step) {
		return SwingThreads.callAndWait(step);
	}

	private void waitUntilOver() throws Exception {
		long deadline = System.currentTimeMillis() + 60000;
		while (onEdt(updates::isRunning)) {
			assertTrue("the update ends", System.currentTimeMillis() < deadline);
			Thread.sleep(5);
		}
	}

	private void waitFor(String event) throws Exception {
		long deadline = System.currentTimeMillis() + 60000;
		while (!log.events.contains(event)) {
			assertTrue(event + " in " + log.events, System.currentTimeMillis() < deadline);
			Thread.sleep(5);
		}
	}

	/** Compiles again with an algorithm that the test can hold; updates at once stay on. */
	private void hold() {
		held = new HeldAlgorithm(net);
		algorithm = held;
		held.run();
		compiled(10);
		SwingThreads.runAndWait(() -> updates.setAtOnce(true));
		held.release = new CountDownLatch(1);
		log.take();
	}

	private void assertFirstStates(double l, double e, double x, double b) {
		assertEquals("L", l, updates.getBeliefs(node("L"))[0], TOLERANCE);
		assertEquals("E", e, updates.getBeliefs(node("E"))[0], TOLERANCE);
		assertEquals("X", x, updates.getBeliefs(node("X"))[0], TOLERANCE);
		assertEquals("B", b, updates.getBeliefs(node("B"))[0], TOLERANCE);
	}

	@Test
	public void anObservationChangesTheBeliefs() throws Exception {
		assertFirstStates(.055, .0648, .1103, .45);
		assertTrue(observe("L", Observation.is(0)));
		waitUntilOver();
		assertFirstStates(1, 1, .98, .573);
		assertTrue(updates.isCounted(node("L")));
		assertFalse("the same again is nothing new", observe("L", Observation.is(0)));

		assertTrue(observe("L", null));
		waitUntilOver();
		assertFirstStates(.055, .0648, .1103, .45);
		assertFalse("nothing to take back", observe("L", null));
	}

	/** Uncertain evidence is a virtual node after an update, so it has to go another way than the others. */
	@Test
	public void everyKindCanBeReplacedAndTakenBack() throws Exception {
		Observation[] kinds = { Observation.is(0), Observation.isNot(0), Observation.uncertain(.8f, .2f),
				Observation.uncertain(.1f, .9f), Observation.is(1), Observation.uncertain(.8f, .2f), Observation.isNot(1) };
		double odds = .055 / .945;
		double[] expected = { 1, 0, 4 * odds / (1 + 4 * odds), odds / 9 / (1 + odds / 9), 0, 4 * odds / (1 + 4 * odds), 1 };
		for (int i = 0; i < kinds.length; i++) {
			observe("L", kinds[i]);
			waitUntilOver();
			assertEquals(kinds[i].toString(), expected[i], updates.getBeliefs(node("L"))[0], TOLERANCE);
		}
		assertTrue(onEdt(updates::clear));
		waitUntilOver();
		assertFirstStates(.055, .0648, .1103, .45);
		assertFalse("nothing to clear", onEdt(updates::clear));
	}

	@Test
	public void anImpossibleObservationIsNotAdded() throws Exception {
		observe("L", Observation.is(0));
		waitUntilOver();
		for (Observation impossible : new Observation[] { Observation.is(1), Observation.isNot(0),
				Observation.uncertain(0, 1) }) {
			log.take();
			observe("E", impossible);
			waitUntilOver();
			assertTrue(log.events.toString(), log.take().endsWith("changed, refused E " + impossible + "]"));
			assertFirstStates(1, 1, .98, .573);
			assertEquals("{" + node("L") + "=0}", updates.getObservations().toString());
			assertFalse(updates.isOutOfDate());
			assertFalse("the engine has it no more", node("E").hasEvidence());
		}
		observe("L", null); // the engine is as before, too
		waitUntilOver();
		assertFirstStates(.055, .0648, .1103, .45);
	}

	/** A refused change of an observation leaves the one of before. */
	@Test
	public void anImpossibleChangeKeepsTheOldObservation() throws Exception {
		observe("E", Observation.uncertain(.5f, .1f));
		observe("L", Observation.is(0));
		waitUntilOver();
		float[] before = updates.getBeliefs(node("X"));
		observe("E", Observation.is(1));
		waitUntilOver();
		assertEquals(Observation.uncertain(.5f, .1f), updates.getObservations().get(node("E")));
		observe("L", null);
		waitUntilOver();
		double odds = 5 * .064828 / (1 - .064828);
		assertEquals("the uncertain evidence still counts", odds / (1 + odds), updates.getBeliefs(node("E"))[0], TOLERANCE);
		assertEquals(.98, before[0], TOLERANCE);
	}

	@Test
	public void observationsWaitForUpdateWhenItIsNotAtOnce() throws Exception {
		SwingThreads.runAndWait(() -> updates.setAtOnce(false));
		observe("L", Observation.is(0));
		assertFalse(updates.isRunning());
		assertTrue(updates.isOutOfDate());
		assertFalse(updates.isCounted(node("L")));
		assertFirstStates(.055, .0648, .1103, .45);

		observe("E", Observation.is(1)); // impossible with L
		observe("S", Observation.is(0));
		SwingThreads.runAndWait(updates::update);
		waitUntilOver();
		assertFalse(updates.isOutOfDate());
		assertTrue("only the one that has no answer is left out", log.take().endsWith("changed, refused E 1]"));
		assertEquals("[" + node("L") + ", " + node("S") + "]", updates.getObservations().keySet().toString());
		assertEquals(1, updates.getBeliefs(node("L"))[0], TOLERANCE);
		assertEquals(1, updates.getBeliefs(node("S"))[0], TOLERANCE);

		observe("L", null);
		assertFalse("it is still counted", updates.isCounted(node("L")));
		observe("L", Observation.is(0));
		assertTrue(updates.isCounted(node("L")));
		observe("S", null);
		SwingThreads.runAndWait(() -> updates.setAtOnce(true));
		waitUntilOver();
		assertFalse("turning it on updates", updates.isOutOfDate());
		assertFirstStates(1, 1, .98, .573);
	}

	@Test
	public void atOnceOnlyForCoresJunctionTreeAndAQuickCompile() {
		compiled(2000);
		assertTrue(updates.isAtOnce());
		compiled(2001);
		assertFalse(updates.isAtOnce());
		compiled(10);
		algorithm = new JunctionTreeAlgorithm(net) { }; // a plug-in's own
		assertFalse(updates.isAtOnce());
		algorithm = null;
		assertFalse(updates.isAtOnce());

		SwingThreads.runAndWait(() -> updates.setAtOnce(true));
		compiled(2001);
		assertTrue("the user's choice stays", updates.isAtOnce());
	}

	@Test
	public void aQuickUpdateShowsNoWait() throws Exception {
		hold();
		held.release.countDown();
		observe("L", Observation.is(0));
		waitUntilOver();
		assertFalse("off the interface thread", held.onInterfaceThread);
		// on a machine under load it can take more than 0.2 seconds; then it must show the wait
		String events = log.take();
		assertTrue(events, events.equals("[changed]")
				|| events.equals("[closed, wait STATUS_LINE, wait NONE, open, changed]"));
	}

	@Test
	public void aLongUpdateClosesTheWindowAndShowsTheWait() throws Exception {
		hold();
		long start = System.nanoTime();
		observe("L", Observation.is(0));
		long waited = (System.nanoTime() - start) / 1000000;
		assertTrue("not before 0.2 seconds: " + waited, waited >= 195);
		assertEquals("[closed, wait STATUS_LINE]", log.events.subList(0, 2).toString());
		assertTrue(onEdt(updates::isRunning));
		assertFalse("no input", observe("S", Observation.is(0)));
		assertFalse(onEdt(updates::clear));
		assertFirstStates(.055, .0648, .1103, .45);

		waitFor("wait CANVAS");
		assertTrue("after 1 second", (System.nanoTime() - start) / 1000000 >= 990);
		held.release.countDown();
		waitUntilOver();
		assertEquals("[closed, wait STATUS_LINE, wait CANVAS, wait NONE, open, changed]", log.take());
		assertFalse(held.onInterfaceThread);
		assertFirstStates(1, 1, .98, .573);
	}

	@Test
	public void aFailedUpdateKeepsTheBeliefsAndCanBeTriedAgain() throws Exception {
		hold();
		held.release.countDown();
		held.failure = new IllegalStateException("on purpose");
		observe("L", Observation.is(0));
		waitUntilOver();
		assertTrue(log.events.toString(), log.take().endsWith("changed, failed on purpose]"));
		assertTrue(updates.isOutOfDate());
		assertFirstStates(.055, .0648, .1103, .45);
		SwingThreads.runAndWait(updates::update);
		waitUntilOver();
		assertFalse(updates.isOutOfDate());
		assertFirstStates(1, 1, .98, .573);
	}

	@Test
	public void compilingStartsAgain() throws Exception {
		observe("L", Observation.is(0));
		waitUntilOver();
		algorithm.run();
		compiled(10);
		assertTrue(updates.getObservations().isEmpty());
		assertFalse(updates.isOutOfDate());
		assertFirstStates(.055, .0648, .1103, .45);
	}

	/** What is given out is a copy. */
	@Test
	public void nobodyElseCanChangeTheBeliefs() {
		updates.getBeliefs(node("L"))[0] = 7;
		assertFirstStates(.055, .0648, .1103, .45);
		float[] numbers = { .8f, .2f };
		Observation uncertain = Observation.uncertain(numbers);
		numbers[0] = 7;
		uncertain.getLikelihood()[0] = 7;
		assertArrayEquals(new float[] { .8f, .2f }, uncertain.getLikelihood(), 0);
		assertNotNull(updates.getBeliefs(node("S")));
		assertNull(updates.getBeliefs(new unbbayes.prs.bn.ProbabilisticNode()));
	}
}
