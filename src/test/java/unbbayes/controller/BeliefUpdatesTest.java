package unbbayes.controller;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.gui.util.SwingThreads;
import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.NumericEvidence;
import unbbayes.prs.bn.numeric.NumericFinding;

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
		/** Enters more into the engine. */
		volatile Runnable contradiction;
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
			if (contradiction != null) {
				contradiction.run();
			}
			super.propagate();
		}
	}

	/** Writes down what the window is told. */
	private static class Log implements BeliefUpdates.Window {
		final List<String> events = Collections.synchronizedList(new ArrayList<String>());
		/** The nodes and the observations. */
		final List<Object[]> refused = Collections.synchronizedList(new ArrayList<Object[]>());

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

		@Override
		public void refusedTogether(Map<TreeVariable, Observation> all, ImpossibleEvidenceException why) {
			all.keySet().forEach(node -> refused.add(new Object[] { node, all.get(node), "together" }));
			add("refused together " + all.keySet().stream().map(TreeVariable::getName).sorted().collect(java.util.stream.Collectors.joining(" ")));
		}

		public void refused(TreeVariable node, Observation observation, ImpossibleEvidenceException why) {
			refused.add(new Object[] { node, observation });
			add("refused " + node.getName() + " " + observation + (why.isTooImprobable() ? " too improbable" : ""));
		}

		@Override
		public void unusable(TreeVariable node, Observation observation, RuntimeException why) {
			refused.add(new Object[] { node, observation });
			add("refused " + node.getName() + " " + observation + " " + BeliefUpdates.getReason(node, observation, why));
		}

		public void failed(Throwable why) {
			add("failed " + why.getMessage());
		}

		/** @return the events about refused observations since the last {@link #take()} */
		List<String> refusals() {
			List<String> all = new ArrayList<String>(events);
			all.removeIf(event -> !event.startsWith("refused"));
			return all;
		}

		/** @return what happened since the last call */
		String take() {
			refused.clear();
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
		SwingThreads.runAndWait(updates::update);
		waitUntilOver();
		log.take();

		observe("E", Observation.is(1)); // impossible with L
		observe("S", Observation.is(0));
		SwingThreads.runAndWait(updates::update);
		waitUntilOver();
		assertFalse(updates.isOutOfDate());
		assertTrue("what waited is checked together, and all of it is taken back", log.take().endsWith("changed, refused together E S]"));
		assertEquals("[" + node("L") + "]", updates.getObservations().keySet().toString());
		assertEquals(1, updates.getBeliefs(node("L"))[0], TOLERANCE);

		observe("E", Observation.is(1)); // alone, it is named
		SwingThreads.runAndWait(updates::update);
		waitUntilOver();
		assertTrue(log.take().endsWith("changed, refused E 1]"));
		observe("S", Observation.is(0));
		SwingThreads.runAndWait(updates::update);
		waitUntilOver();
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

	/** What the window works out from the beliefs, such as the best plan, can take seconds: the interface thread doesn't do it (#2993). */
	@Test
	public void theWindowsOwnCalculationRunsWithTheUpdate() throws Exception {
		boolean[] due = { true };
		List<String> calculated = Collections.synchronizedList(new ArrayList<String>());
		updates = new BeliefUpdates(net, () -> algorithm, new Log() {
			@Override
			public boolean isCalculationDue() {
				return due[0];
			}

			@Override
			public Runnable calculate(Map<TreeVariable, Observation> counted) {
				calculated.add("counts " + counted.size() + (BeliefUpdates.isUpdateThread() ? " off" : " on") + " the interface thread");
				return () -> {
					due[0] = false;
					calculated.add(SwingUtilities.isEventDispatchThread() ? "taken over" : "taken over on the wrong thread");
				};
			}
		});
		compiled(10);
		onEdt(() -> {
			updates.update(); // the beliefs are up to date: it runs for the calculation
			return null;
		});
		waitUntilOver();
		assertEquals("[counts 0 off the interface thread, taken over]", calculated.toString());
		onEdt(() -> {
			updates.update(); // nothing is due any more
			return null;
		});
		waitUntilOver();
		assertEquals(2, calculated.size());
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

	/** Its numbers must never be shown as beliefs. */
	@Test
	public void anEngineWithoutAnAnswerIsAFailure() throws Exception {
		hold();
		held.release.countDown();
		held.contradiction = () -> {
			node("L").addFinding(0);
			node("E").addFinding(1);
		};
		observe("S", Observation.is(0));
		waitUntilOver();
		assertEquals("nothing is wrong with the observation", "[]", log.refusals().toString());
		assertTrue(log.events.toString(), log.take().contains("changed, failed "));
		assertTrue(updates.isOutOfDate());
		assertFirstStates(.055, .0648, .1103, .45);
		assertEquals(.5, updates.getBeliefs(node("S"))[0], TOLERANCE);

		held.contradiction = null;
		SwingThreads.runAndWait(updates::update);
		waitUntilOver();
		assertFalse(updates.isOutOfDate());
		assertEquals(.1, updates.getBeliefs(node("L"))[0], TOLERANCE);
	}

	/** A network that is compiled with evidence: nothing starts before update(), and a failure leaves the beliefs without it unknown. */
	@Test
	public void compiledWithEvidence() throws Exception {
		hold();
		held.release.countDown();
		held.contradiction = () -> {
			node("L").addFinding(0);
			node("E").addFinding(1);
		};
		SwingThreads.runAndWait(() -> updates.compiled(10, java.util.Collections.<TreeVariable, Observation>emptyMap(), true));
		observe("S", Observation.is(0));
		assertFalse("it waits for update()", updates.isRunning());
		SwingThreads.runAndWait(updates::update);
		waitUntilOver();
		assertTrue(log.events.toString(), log.take().contains("changed, failed "));
		assertFalse(updates.isBeforeEvidenceKnown());

		held.contradiction = null;
		observe("A", Observation.is(0)); // at once again
		waitUntilOver();
		assertTrue(updates.isBeforeEvidenceKnown());
		assertFalse(updates.isOutOfDate());
		assertEquals(.055, updates.getBeliefsBeforeEvidence(node("L"))[0], TOLERANCE);
		assertEquals(.1, updates.getBeliefs(node("L"))[0], TOLERANCE);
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

	/** The beliefs before evidence are a copy: no update and no caller writes to it (#2999). */
	@Test
	public void theBeliefsBeforeEvidenceStay() throws Exception {
		Map<String, float[]> before = new LinkedHashMap<String, float[]>();
		net.getNodesCopy().forEach(node -> before.put(node.getName(), updates.getBeliefs(node(node.getName()))));
		Observation[] kinds = { Observation.is(1), Observation.isNot(1), Observation.uncertain(.2f, .9f), null };
		for (Observation kind : kinds) {
			observe("D", kind);
			observe("L", Observation.is(0));
			waitUntilOver();
			for (Map.Entry<String, float[]> each : before.entrySet()) {
				updates.getBeliefsBeforeEvidence(node(each.getKey()))[0] = 7;
				assertArrayEquals(each.getKey(), each.getValue(), updates.getBeliefsBeforeEvidence(node(each.getKey())), 0);
			}
		}
		assertEquals(1, updates.getBeliefs(node("L"))[0], TOLERANCE);
	}

	/** A refusal must not make the uncertain evidence of another node stop counting (review of #3673; engine: #3686). */
	@Test
	public void aRefusalKeepsTheUncertainEvidenceOfOtherNodes() throws Exception {
		open(network(new float[][] { { .3f }, { 1, .4f } }));
		observe("n1", Observation.uncertain(.8f, .4f));
		observe("n0", Observation.uncertain(.5f, 0));
		waitUntilOver();
		observe("n1", Observation.uncertain(0, .5f)); // impossible with n0
		waitUntilOver();
		assertEquals("[refused n1 uncertain [0.0, 0.5]]", log.refusals().toString());
		assertEquals(2, updates.getObservations().size());
		assertEquals(1, updates.getBeliefs(node("n0"))[0], TOLERANCE);
		assertEquals(1, updates.getBeliefs(node("n1"))[0], TOLERANCE);
	}

	/** Also what would fit, and what replaced an older observation: the old one stays. L and E can be "no" only together. */
	@Test
	public void whatWaitedIsTakenBackAlsoWhereItReplaced() throws Exception {
		observe("L", Observation.is(0));
		waitUntilOver();
		SwingThreads.runAndWait(() -> updates.setAtOnce(false));
		observe("E", Observation.is(1)); // fits only the new observation of L
		observe("L", Observation.is(1));
		observe("T", Observation.is(0)); // impossible with E
		log.take();
		SwingThreads.runAndWait(updates::update);
		waitUntilOver();
		assertEquals("[refused together E L T]", log.refusals().toString());
		assertEquals("{" + node("L") + "=0}", updates.getObservations().toString());
		assertEquals(1, updates.getBeliefs(node("L"))[0], TOLERANCE);
	}

	/** The same observation in other words is a new one: it goes with the others that waited, and the old one stays. */
	@Test
	public void theOldObservationStaysWhenWhatWaitedIsTakenBack() throws Exception {
		observe("L", Observation.is(0));
		waitUntilOver();
		SwingThreads.runAndWait(() -> updates.setAtOnce(false));
		observe("E", Observation.is(1)); // not with the old L
		observe("L", Observation.uncertain(1, 0)); // the same in other words
		log.take();
		SwingThreads.runAndWait(updates::update);
		waitUntilOver();
		assertEquals("[refused together E L]", log.refusals().toString());
		assertEquals("{" + node("L") + "=0}", updates.getObservations().toString());
		assertEquals(1, updates.getBeliefs(node("L"))[0], TOLERANCE);
	}

	/**
	 * Random observations in random networks, one at a time and several at once, against adding up all combinations of
	 * states. Many contradict each other.
	 */
	@Test
	public void theBeliefsAreThoseOfTheObservations() throws Exception {
		int refused = 0, checks = 0;
		for (int seed = 0; seed < 150; seed++) {
			Random random = new Random(seed);
			int size = 2 + random.nextInt(4);
			float[][] tables = new float[size][];
			for (int i = 0; i < size; i++) {
				tables[i] = new float[random.nextInt(4) == 0 ? 1 : 1 << Math.min(i, 2)]; // its parents are the ones before
				for (int j = 0; j < tables[i].length; j++) {
					tables[i][j] = random.nextInt(4) == 0 ? random.nextInt(2) : .1f + .1f * random.nextInt(9);
				}
			}
			open(network(tables));
			boolean atOnce = seed % 2 == 0;
			SwingThreads.runAndWait(() -> updates.setAtOnce(atOnce));
			for (int step = 0; step < 8; step++) {
				for (int i = atOnce ? 1 : 1 + random.nextInt(3); i > 0; i--) {
					observe("n" + random.nextInt(size), randomObservation(random));
				}
				SwingThreads.runAndWait(updates::update);
				waitUntilOver();
				String where = "seed " + seed + " step " + step + " " + updates.getObservations() + " " + log.events;
				assertFalse(where, updates.isOutOfDate());
				double[] expected = addUp(tables, updates.getObservations());
				for (int i = 0; i < size; i++) {
					assertEquals(where + " n" + i, expected[i], updates.getBeliefs(node("n" + i))[0], TOLERANCE);
				}
				Map<TreeVariable, Observation> together = new LinkedHashMap<>(updates.getObservations());
				for (Object[] each : log.refused) {
					Map<TreeVariable, Observation> with = each.length > 2 ? together : new LinkedHashMap<>(updates.getObservations());
					with.put((TreeVariable) each[0], (Observation) each[1]);
					if (each.length == 2) {
						assertTrue(where + " refused without need", Double.isNaN(addUp(tables, with)[0]));
					}
					refused++;
				}
				if (log.refused.stream().anyMatch(each -> each.length > 2)) {
					assertTrue(where + " refused without need", Double.isNaN(addUp(tables, together)[0]));
				}
				log.take();
				checks++;
			}
		}
		assertTrue(refused + " refused in " + checks, refused > 75 && refused < checks);
	}

	private static Observation randomObservation(Random random) {
		switch (random.nextInt(5)) {
		case 0:
			return null;
		case 1:
			return Observation.is(random.nextInt(2));
		case 2:
			return Observation.isNot(random.nextInt(2));
		default:
			float some = .1f + .1f * random.nextInt(9);
			return random.nextInt(4) == 0 ? Observation.uncertain(0, some) : random.nextInt(3) == 0
					? Observation.uncertain(some, 0) : Observation.uncertain(some, .1f + .1f * random.nextInt(9));
		}
	}

	/** Nodes n0, n1... with two states. Each table has the probability of the first state for the states of the 0 to 2 nodes before. */
	private static ProbabilisticNetwork network(float[][] tables) throws Exception {
		ProbabilisticNetwork result = new ProbabilisticNetwork("random");
		for (int i = 0; i < tables.length; i++) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("n" + i);
			node.appendState("yes");
			node.appendState("no");
			PotentialTable table = node.getProbabilityFunction();
			table.addVariable(node);
			result.addNode(node);
			for (int parent = 1; 1 << parent <= tables[i].length; parent++) {
				result.addEdge(new Edge(result.getNode("n" + (i - parent)), node));
			}
			for (int j = 0; j < tables[i].length; j++) {
				table.setValue(2 * j, tables[i][j]);
				table.setValue(2 * j + 1, 1 - tables[i][j]);
			}
		}
		return result;
	}

	private void open(ProbabilisticNetwork network) {
		net = network;
		algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		updates = new BeliefUpdates(net, () -> algorithm, log);
		compiled(10);
		log.take();
	}

	/** @return the probability of the first state of each node; NaN if the observations contradict each other */
	private static double[] addUp(float[][] tables, Map<TreeVariable, Observation> observations) {
		double[] first = new double[tables.length];
		double all = 0;
		for (int states = 0; states < 1 << tables.length; states++) {
			double p = 1;
			for (int i = 0; i < tables.length; i++) {
				int state = states >> i & 1, column = 0;
				for (int parent = 1; 1 << parent <= tables[i].length; parent++) {
					column |= (states >> i - parent & 1) << parent - 1;
				}
				p *= state == 0 ? tables[i][column] : 1 - tables[i][column];
				for (Map.Entry<TreeVariable, Observation> each : observations.entrySet()) {
					if (each.getKey().getName().equals("n" + i)) {
						Observation o = each.getValue();
						p *= o.getLikelihood() != null ? o.getLikelihood()[state] : (o.getState() == state) != o.isNot() ? 1 : 0;
					}
				}
			}
			all += p;
			for (int i = 0; i < tables.length; i++) {
				first[i] += (states >> i & 1) == 0 ? p : 0;
			}
		}
		for (int i = 0; i < first.length; i++) {
			first[i] /= all;
		}
		return first;
	}

	/** As the Assistant or a plug-in does; then Beliefs takes it over. */
	private void somebodyElsePropagates(String name, float... numbers) {
		SwingThreads.runAndWait(() -> {
			node(name).addLikeliHood(numbers);
			algorithm.propagate();
			Map<TreeVariable, Observation> all = new LinkedHashMap<TreeVariable, Observation>(updates.getObservations());
			all.put(node(name), Observation.uncertain(numbers));
			assertTrue(updates.enterCountedAgain());
			updates.observeOnly(all);
		});
	}

	/** Three nodes with four states, each with the one before as its parent. @param tables for each node and each state of its parent */
	private void openChain(float[][][] tables) throws Exception {
		ProbabilisticNetwork chain = new ProbabilisticNetwork("chain");
		for (int i = 0; i < tables.length; i++) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("n" + i);
			for (int state = 0; state < 4; state++) {
				node.appendState("s" + state);
			}
			PotentialTable table = node.getProbabilityFunction();
			table.addVariable(node);
			chain.addNode(node);
			if (i > 0) {
				chain.addEdge(new Edge(chain.getNode("n" + (i - 1)), node));
			}
			for (int cell = 0; cell < table.tableSize(); cell++) {
				table.setValue(cell, tables[i][cell / 4][cell % 4]);
			}
		}
		open(chain);
	}

	/** <i>Not this state</i> for one to three states of a node, among other evidence: the numbers are those of adding up all cases. */
	@Test
	public void severalStatesCanBeRuledOut() throws Exception {
		int several = 0, refused = 0;
		for (int seed = 0; seed < 12; seed++) {
			Random random = new Random(seed);
			float[][][] tables = new float[3][][];
			for (int i = 0; i < 3; i++) {
				tables[i] = new float[i == 0 ? 1 : 4][4];
				for (float[] column : tables[i]) {
					float sum = 0;
					for (int state = 0; state < 4; state++) {
						column[state] = random.nextInt(4) == 0 && state < 3 ? 0 : .1f + random.nextFloat();
						sum += column[state];
					}
					for (int state = 0; state < 4; state++) {
						column[state] /= sum;
					}
				}
			}
			openChain(tables);
			for (int step = 0; step < 25; step++) {
				boolean atOnce = random.nextInt(3) > 0;
				SwingThreads.runAndWait(() -> updates.setAtOnce(atOnce));
				waitUntilOver();
				Observation observation;
				int kind = random.nextInt(6);
				if (kind < 4) {
					List<Integer> states = new ArrayList<Integer>();
					for (int count = 1 + random.nextInt(3); count > 0; count--) {
						states.add(random.nextInt(4));
					}
					observation = Observation.isNoneOf(states);
					several += observation.getExcluded().size() > 1 ? 1 : 0;
				} else {
					observation = kind == 4 ? null : Observation.is(random.nextInt(4));
				}
				observe("n" + random.nextInt(3), observation);
				waitUntilOver();
				SwingThreads.runAndWait(updates::update);
				waitUntilOver();
				refused += log.refusals().size();
				String where = "seed " + seed + ", step " + step + " " + updates.getCounted();
				assertEquals(where, updates.getObservations(), updates.getCounted());
				assertEquals(where, updates.getCounted(), updates.getHeld());
				assertFalse(where, onEdt(updates::enterCountedAgain));
				double[][] expected = addUpChain(tables, updates.getCounted());
				for (int i = 0; i < 3; i++) {
					float[] beliefs = updates.getBeliefs(node("n" + i));
					for (int state = 0; state < 4; state++) {
						assertEquals(where, expected[i][state], beliefs[state], TOLERANCE);
					}
				}
				log.take();
			}
		}
		assertTrue(several + " several, " + refused + " refused", several > 60 && refused > 5);
	}

	private double[][] addUpChain(float[][][] tables, Map<TreeVariable, Observation> observations) {
		double[][] sums = new double[3][4];
		double all = 0;
		for (int each = 0; each < 64; each++) {
			int[] states = {each % 4, each / 4 % 4, each / 16};
			double p = tables[0][0][states[0]] * tables[1][states[0]][states[1]] * tables[2][states[1]][states[2]];
			for (int i = 0; i < 3; i++) {
				Observation o = observations.get(node("n" + i));
				p *= o == null ? 1 : o.isNot() ? o.getExcluded().contains(states[i]) ? 0 : 1 : o.getState() == states[i] ? 1 : 0;
			}
			all += p;
			for (int i = 0; i < 3; i++) {
				sums[i][states[i]] += p;
			}
		}
		for (double[] node : sums) {
			for (int state = 0; state < 4; state++) {
				node[state] /= all;
			}
		}
		return sums;
	}

	@Test
	public void aNodeHasToBeInOneOfItsStates() throws Exception {
		float[][] same = {{.25f, .25f, .25f, .25f}, {.25f, .25f, .25f, .25f}, {.25f, .25f, .25f, .25f}, {.25f, .25f, .25f, .25f}};
		openChain(new float[][][] {same, same, same});
		observe("n0", Observation.isNoneOf(Arrays.asList(0, 1, 2)));
		waitUntilOver();
		assertEquals(1, updates.getBeliefs(node("n0"))[3], TOLERANCE);
		observe("n0", Observation.isNoneOf(Arrays.asList(3, 2, 1, 0)));
		waitUntilOver();
		assertEquals("[refused n0 not [0, 1, 2, 3]]", log.refusals().toString());
		assertEquals("the one before stays", Observation.isNoneOf(Arrays.asList(0, 1, 2)), updates.getObservations().get(node("n0")));
	}

	@Test
	public void weightsThatRuleOutStatesSaySo() {
		assertEquals(Observation.isNoneOf(Arrays.asList(1, 2)), Observation.ofWeights(.4f, 0, 0, .4f));
		assertEquals(Arrays.asList(1, 2), Observation.isNoneOf(Arrays.asList(2, 1, 2)).getExcluded());
		assertEquals("one state is a finding", Observation.isNot(1), Observation.isNoneOf(Arrays.asList(1)));
		for (float[] weights : new float[][] {{1, 0}, {1, 0, 1}}) {
			Observation one = Observation.ofWeights(weights);
			assertEquals("one zero rules its state out too", Arrays.asList(1), one.getExcluded());
			assertEquals(1, one.getState());
			assertTrue(one.isNot());
			assertNull(one.getLikelihood());
			assertTrue("and they stay the weights that the node holds", one.hasProportionsOf(weights));
		}
		for (float[] weights : new float[][] {{.4f, 0, .5f}, {.4f, 0, 0, .5f}, {1, 1, 1}, {0, 0}}) {
			assertEquals(Observation.uncertain(weights), Observation.ofWeights(weights));
		}
	}

	/** Its numbers are those that still count, so only the node that the algorithm added tells that it is new. */
	@Test
	public void uncertainEvidenceThatAnotherPropagatesAgainIsNoticed() throws Exception {
		observe("X", Observation.uncertain(.8f, .2f));
		waitUntilOver();
		SwingThreads.runAndWait(() -> updates.setAtOnce(false));
		observe("X", null);
		assertFalse(onEdt(() -> updates.isPropagatedAgain(node("X"))));
		SwingThreads.runAndWait(() -> { // about something else
			node("S").addFinding(0);
			algorithm.propagate();
		});
		assertFalse("the same added node", onEdt(() -> updates.isPropagatedAgain(node("X"))));
		SwingThreads.runAndWait(() -> {
			node("X").addLikeliHood(new float[] {.8f, .2f});
			algorithm.propagate();
		});
		assertTrue(onEdt(() -> updates.isPropagatedAgain(node("X"))));
	}

	private int addedNodes() {
		return EnteredEvidence.addedNodes(net).size();
	}

	@Test
	public void replacedUncertainEvidenceIsNotHeldAgain() throws Exception {
		observe("X", Observation.uncertain(.8f, .2f));
		waitUntilOver();
		assertEquals(Collections.singleton(node("X")), updates.getHeld().keySet());
		SwingThreads.runAndWait(() -> updates.setAtOnce(false));
		somebodyElsePropagates("X", .3f, .7f);
		assertEquals(Collections.emptyMap(), updates.getHeld());
		observe("S", Observation.is(0));
		assertEquals("the network still doesn't have it", Collections.emptyMap(), updates.getHeld());
		assertEquals(0, addedNodes());
		SwingThreads.runAndWait(updates::update);
		waitUntilOver();
		assertEquals(updates.getObservations(), updates.getHeld());
		assertEquals(Observation.uncertain(.3f, .7f), updates.getCounted().get(node("X")));
		assertEquals(1, addedNodes());
	}

	/** Nothing is out of date then, but a copy of the network would be without the evidence. */
	@Test
	public void goingBackToWhatIsCountedPutsItIntoTheNetworkAgain() throws Exception {
		observe("X", Observation.uncertain(.8f, .2f));
		waitUntilOver();
		float[] before = updates.getBeliefs(node("L"));
		SwingThreads.runAndWait(() -> updates.setAtOnce(false));
		somebodyElsePropagates("X", .3f, .7f);
		observe("S", Observation.is(0));
		observe("S", null);
		assertEquals("this alone runs no update", 0, addedNodes());
		observe("X", Observation.uncertain(.8f, .2f));
		waitUntilOver();
		assertFalse(updates.isOutOfDate());
		assertEquals(1, addedNodes());
		assertEquals(updates.getCounted(), updates.getHeld());
		assertArrayEquals(before, updates.getBeliefs(node("L")), TOLERANCE);
	}

	@Test
	public void aFailedUpdateLeavesNothingInTheNetworkThatIsNotHeld() throws Exception {
		hold();
		held.release.countDown();
		observe("X", Observation.uncertain(.8f, .2f));
		waitUntilOver();
		held.failure = new IllegalStateException("on purpose");
		observe("S", Observation.is(0));
		waitUntilOver();
		assertEquals("the update had taken the node out", 0, addedNodes());
		assertEquals(Collections.emptyMap(), updates.getHeld());
		assertFalse("it isn't counted", node("S").hasEvidence());
		assertEquals(2, updates.getObservations().size());
		observe("S", null);
		waitUntilOver();
		assertEquals("back to what is counted", 1, addedNodes());
		assertEquals(updates.getCounted(), updates.getHeld());
	}

	/** What is given out is a copy. */
	// ---- numbers

	private WindowAnswer answer;

	/** The machine of the tutorial: Load and Temperature are numbers. */
	private void machine() throws Exception {
		net = (ProbabilisticNetwork) new NetIO().load(new File("release-examples/bn/net/machine.net"));
		algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		answer = new WindowAnswer();
		answer.compiled(net);
		updates = new BeliefUpdates(net, () -> algorithm, log, answer);
		compiled(10);
		log.take();
	}

	private static Observation value(double value) {
		return Observation.ofNumber(NumericFinding.value(value));
	}

	private static Observation range(double low, double high) {
		return Observation.ofNumber(NumericFinding.range(low, high));
	}

	/** The beliefs and the average are those of a calculation apart from this one. */
	private void assertNumbers(Map<ProbabilisticNode, NumericFinding> findings, Consumer<NumericEvidence> others) throws Exception {
		NumericEvidence right = NumericEvidence.of(net, findings);
		JunctionTreeAlgorithm apart = new JunctionTreeAlgorithm(right.getNetwork());
		apart.run();
		right.enter();
		others.accept(right);
		apart.propagate();
		for (Node each : net.getNodes()) {
			double[] beliefs = right.beliefs(each);
			for (int i = 0; i < beliefs.length; i++) {
				assertEquals(each + " " + i, beliefs[i], updates.getBeliefs((TreeVariable) each)[i], 1e-5);
			}
		}
		ProbabilisticNode load = (ProbabilisticNode) node("Load");
		assertEquals(right.summary(load).average(), answer.getNumber(load).getAverage(), 1e-4);
	}

	@Test
	public void aNumberIsObservedLikeAnyOther() throws Exception {
		machine();
		ProbabilisticNode heat = (ProbabilisticNode) node("Temperature");
		double before = answer.getNumber(node("Load")).getAverage();

		assertTrue(observe("Temperature", range(80, 92)));
		waitUntilOver();
		assertNumbers(Collections.singletonMap(heat, NumericFinding.range(80, 92)), others -> { });
		assertTrue(updates.isCounted(heat));

		assertTrue(observe("Faulty", Observation.is(0)));
		waitUntilOver();
		assertNumbers(Collections.singletonMap(heat, NumericFinding.range(80, 92)),
				others -> ((TreeVariable) others.copyOf(net.getNode("Faulty"))).addFinding(0));

		assertTrue("a value takes the place of the range", observe("Temperature", value(88)));
		waitUntilOver();
		assertFalse("the same again", observe("Temperature", value(88)));
		assertEquals(88, answer.getObserved(heat).getLow(), 0);

		assertTrue(onEdt(updates::clear));
		waitUntilOver();
		assertNull(answer.getObserved(heat));
		assertEquals(before, answer.getNumber(node("Load")).getAverage(), 1e-9);
	}

	@Test
	public void aNumberThatCannotBeUsedIsNotAdded() throws Exception {
		machine();
		observe("Temperature", range(80, 92));
		waitUntilOver();
		float[] stops = updates.getBeliefs(node("Stops"));
		log.take();

		observe("Temperature", value(5000)); // outside the scale
		waitUntilOver();
		assertEquals(log.events.toString(), 1, log.refusals().size());
		assertEquals("the old one stays", range(80, 92), updates.getObservations().get(node("Temperature")));
		assertArrayEquals(stops, updates.getBeliefs(node("Stops")), 0);
		assertEquals(80, answer.getObserved(node("Temperature")).getLow(), 0);

		log.take();
		observe("Alarm", Observation.is(0)); // on, from 90 on
		waitUntilOver();
		assertEquals("[]", log.refusals().toString());
		observe("Temperature", range(20, 60));
		waitUntilOver();
		assertEquals("[refused Temperature 20..60]", log.refusals().toString());
		assertEquals(range(80, 92), updates.getObservations().get(node("Temperature")));
	}

	@Test
	public void aNumberWaitsForUpdateToo() throws Exception {
		machine();
		SwingThreads.runAndWait(() -> updates.setAtOnce(false));
		double before = answer.getNumber(node("Load")).getAverage();
		observe("Temperature", value(88));
		assertTrue(updates.isOutOfDate());
		assertNull("not counted yet", answer.getObserved(node("Temperature")));
		assertEquals(before, answer.getNumber(node("Load")).getAverage(), 0);
		SwingThreads.runAndWait(updates::update);
		waitUntilOver();
		assertEquals(88, answer.getObserved(node("Temperature")).getLow(), 0);

		observe("Temperature", null);
		assertEquals("counted until the next update", 88, answer.getObserved(node("Temperature")).getLow(), 0);
	}

	/** The Assistant or the tree calculates by itself. With updates that wait, the window goes back to what is counted. */
	@Test
	public void aNumberThatAnotherObservesIsNoticed() throws Exception {
		machine();
		SwingThreads.runAndWait(() -> updates.setAtOnce(false));
		observe("Temperature", value(88));
		SwingThreads.runAndWait(updates::update);
		waitUntilOver();
		double counted = answer.getNumber(node("Load")).getAverage();
		assertFalse(updates.isPropagatedAgain(node("Temperature")));
		assertFalse("nothing changed", onEdt(updates::enterCountedAgain));

		SwingThreads.runAndWait(() -> {
			answer.observe(Collections.singletonMap((ProbabilisticNode) node("Temperature"), NumericFinding.value(88)));
			answer.calculate(net, algorithm, () -> false);
			answer.renew(net, true);
		});
		assertTrue("the same value, but entered again", updates.isPropagatedAgain(node("Temperature")));
		SwingThreads.runAndWait(() -> {
			answer.observe(Collections.<ProbabilisticNode, NumericFinding>emptyMap());
			answer.renew(net, true);
		});
		assertTrue(onEdt(updates::enterCountedAgain));
		assertEquals(88, answer.getObserved(node("Temperature")).getLow(), 0);
		assertEquals(counted, answer.getNumber(node("Load")).getAverage(), 0);
		assertFalse(updates.isPropagatedAgain(node("Temperature")));
	}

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
		assertNull(updates.getBeliefs(new ProbabilisticNode()));
	}
}
