package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.concurrent.CountDownLatch;

import javax.swing.SwingUtilities;
import javax.swing.undo.UndoManager;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;
import unbbayes.controller.BeliefUpdates;
import unbbayes.controller.Observation;
import unbbayes.gui.util.SwingThreads;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;

/**
 * Undo and redo across <i>Model</i> and <i>Beliefs</i>, and the evidence kept between them (#2999), on the Asia network. The
 * window is a stand-in: it compiles when <i>Beliefs</i> shows after a change, as the real one will.
 */
public class ViewStepsTest {

	/** Shows one view, and writes down what it was told. */
	private class TestWindow implements ViewSteps.Window, BeliefUpdates.Window {
		private ViewSteps.View view = ViewSteps.View.BELIEFS;
		private NetworkContent compiled;
		private int compilations;
		private final List<String> selected = new ArrayList<String>();
		private final List<String> refused = new ArrayList<String>();
		private final List<String> dropped = new ArrayList<String>();

		@Override
		public ViewSteps.View getView() {
			return view;
		}

		@Override
		public void show(ViewSteps.View other) {
			view = other;
			if (other == ViewSteps.View.MODEL) {
				for (Node node : new ArrayList<Node>(net.getNodesCopy())) {
					algorithm.removeVirtualNodes(node);
				}
				return;
			}
			dropped.clear();
			if (content().equals(compiled) && net.getJunctionTree() != null) { // an edit that is undone drops the tree
				updates.observeOnly(steps.getObservations());
			} else {
				compilations++;
				net.setFirstInitialization(true); // as the program does before it compiles
				net.resetNodesCopy();
				net.resetEvidences();
				algorithm.run();
				compiled = content();
				updates.compiled(milliseconds, steps.getObservations());
			}
			dropped.addAll(steps.takeDropped().keySet());
		}

		@Override
		public void select(List<Node> nodes) {
			nodes.forEach(node -> selected.add(node.getName()));
		}

		@Override
		public void refused(TreeVariable node, Observation observation, ImpossibleEvidenceException why) {
			refused.add(node.getName());
		}

		@Override
		public void failed(Throwable why) {
			throw new AssertionError(why);
		}

		@Override
		public void setClosedToInput(boolean closed) {
		}

		@Override
		public void showWait(BeliefUpdates.Wait wait) {
		}

		@Override
		public void beliefsChanged() {
		}
	}

	private ProbabilisticNetwork net;
	private volatile CountDownLatch release = new CountDownLatch(0);
	private JunctionTreeAlgorithm algorithm;
	private BeliefUpdates updates;
	private ViewSteps steps;
	private TestWindow window;
	private NetworkSession session;
	private long milliseconds = 10;

	@Before
	public void showBeliefs() throws Exception {
		net = (ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/asia.net"));
		algorithm = new JunctionTreeAlgorithm(net) {
			@Override
			public void propagate() {
				try {
					release.await();
				} catch (InterruptedException e) {
					throw new IllegalStateException(e);
				}
				super.propagate();
			}
		};
		steps = new ViewSteps(() -> net);
		window = new TestWindow();
		updates = new BeliefUpdates(net, () -> algorithm, steps.listenFor(window));
		steps.connect(window, updates);
		session = new NetworkSession(net, steps, null);
		onEdt(() -> {
			window.show(ViewSteps.View.BELIEFS);
			updates.setAtOnce(true);
		});
		window.compilations = 0;
	}

	private void onEdt(Runnable step) {
		SwingThreads.runAndWait(step);
		await();
	}

	/** An update that takes longer than 0.2 seconds ends by itself. */
	private void await() {
		long deadline = System.currentTimeMillis() + 60000;
		while (release.getCount() == 0 && SwingThreads.callAndWait(updates::isRunning)) {
			assertTrue("the update ends", System.currentTimeMillis() < deadline);
			Thread.yield();
		}
	}

	/** Without the nodes that the engine adds for uncertain evidence, as in the program. */
	private NetworkContent content() {
		return NetworkContent.of(net, algorithm.getVirtualNodesToCliquesAndSeparatorsMap().keySet());
	}

	private TreeVariable node(String name) {
		return (TreeVariable) net.getNode(name);
	}

	private void observe(String name, Observation observation) {
		onEdt(() -> steps.observe(node(name), observation));
	}

	/** Edits the network in <i>Model</i>. */
	private void edit(String action, String arguments) {
		onEdt(() -> {
			if (window.view != ViewSteps.View.MODEL) {
				window.show(ViewSteps.View.MODEL);
			}
			ActionResult result = ActionRegistry.standard().run(session, action, new JSONObject(arguments));
			assertTrue(result.toString(), result.isOk());
		});
	}

	/** Gives a node without parents two or three states, and a table in which each is possible, in one step. */
	private void editStates(String name, int size) {
		SwingThreads.runAndWait(() -> session.beginGroup("Change the states"));
		edit("set_states", "{'name': '" + name + "', 'states': ['yes', 'no'" + (size == 3 ? ", 'other'" : "") + "]}");
		edit("set_cpt", "{'node': '" + name + "', 'probabilities': [" + (size == 3 ? "0.5, 0.3, 0.2" : "0.4, 0.6") + "]}");
		SwingThreads.runAndWait(() -> assertTrue(session.endGroup()));
	}

	private void showView(ViewSteps.View view) {
		onEdt(() -> window.show(view));
	}

	private void undo() {
		onEdt(steps::undoWhereMade);
	}

	private void redo() {
		onEdt(steps::redoWhereMade);
	}

	private String observed() {
		return SwingThreads.callAndWait(() -> {
			StringBuilder all = new StringBuilder();
			updates.getObservations().forEach((node, observation) -> all.append(node.getName()).append(": ")
					.append(new KeptObservation(node, observation)).append("; "));
			return all.toString().trim();
		});
	}

	private float belief(String name) {
		return updates.getBeliefs(node(name))[0];
	}

	/** The designer's test, in the comment on #2999. */
	@Test
	public void undoGoesToWhereTheStepWasMade() {
		float before = belief("L");
		observe("D", Observation.is(0));
		float observed = belief("L");
		NetworkContent oldTables = content();
		edit("set_cpt", "{'node': 'S', 'probabilities': [[0.9, 0.1]]}");
		NetworkContent newTables = content();
		showView(ViewSteps.View.BELIEFS);
		assertEquals("D: yes;", observed());
		float both = belief("L");
		assertTrue(both > observed);
		window.compilations = 0;
		assertTrue(steps.getUndoTip(), steps.getUndoTip().startsWith("Undo in Model: "));

		undo();
		assertSame(ViewSteps.View.MODEL, window.view);
		assertEquals(Arrays.asList("S"), window.selected);
		assertEquals(Collections.emptySet(), content().differences(oldTables));
		assertEquals("nothing compiles", 0, window.compilations);
		assertEquals("Undo in Beliefs: observe Dyspnoea? = yes", steps.getUndoTip());

		undo();
		assertSame(ViewSteps.View.BELIEFS, window.view);
		assertEquals("", observed());
		assertEquals(before, belief("L"), 1e-6f);
		assertEquals(1, window.compilations);
		assertNull(steps.getUndoTip());
		assertEquals("Redo: observe Dyspnoea? = yes", steps.getRedoTip());

		redo();
		assertSame(ViewSteps.View.BELIEFS, window.view);
		assertEquals("D: yes;", observed());
		assertEquals(observed, belief("L"), 1e-6f);
		redo();
		assertSame(ViewSteps.View.MODEL, window.view);
		assertEquals(Collections.emptySet(), content().differences(newTables));
		showView(ViewSteps.View.BELIEFS);
		assertEquals("D: yes;", observed());
		assertEquals(both, belief("L"), 1e-6f);
	}

	@Test
	public void everyKindOfEvidenceFollowsTheNamesOfTheStates() {
		observe("S", Observation.isNot(1));
		observe("X", Observation.uncertain(.8f, .3f));
		observe("B", Observation.is(1));
		edit("set_states", "{'name': 'S', 'states': ['no', 'yes']}");
		edit("set_states", "{'name': 'X', 'states': ['no', 'yes']}");
		showView(ViewSteps.View.BELIEFS);
		assertEquals("S: not no; X: {no=0.3, yes=0.8}; B: no;", observed());
		assertEquals(Observation.isNot(0), updates.getObservations().get(node("S")));
		assertEquals(Observation.uncertain(.3f, .8f), updates.getObservations().get(node("X")));
		assertTrue(window.dropped.isEmpty());
	}

	@Test
	public void anEditAndTheObservationsItDroppedAreOneStep() {
		editStates("S", 3);
		showView(ViewSteps.View.BELIEFS);
		observe("S", Observation.is(2));
		observe("B", Observation.is(0));
		NetworkContent three = content();
		edit("set_states", "{'name': 'S', 'states': ['yes', 'no']}");
		showView(ViewSteps.View.BELIEFS);
		assertEquals("B: yes;", observed());
		assertEquals("the lost one is named", Arrays.asList("S"), window.dropped);

		undo();
		assertEquals(Arrays.asList("S"), window.selected);
		assertEquals(Collections.emptySet(), content().differences(three));
		showView(ViewSteps.View.BELIEFS);
		assertEquals("S: other; B: yes;", observed());
		assertTrue(window.dropped.isEmpty());
		redo();
		showView(ViewSteps.View.BELIEFS);
		assertEquals("B: yes;", observed());
	}

	@Test
	public void uncertainEvidenceNeedsANumberForEveryState() {
		observe("S", Observation.uncertain(.8f, .3f));
		edit("set_states", "{'name': 'S', 'states': ['yes', 'no', 'former']}");
		showView(ViewSteps.View.BELIEFS);
		assertEquals("", observed());
		assertEquals(Arrays.asList("S"), window.dropped);
	}

	@Test
	public void clearEvidenceIsOneStep() {
		observe("X", Observation.is(0));
		observe("A", Observation.isNot(0));
		observe("X", Observation.is(1));
		observe("A", null);
		assertEquals("Undo: take back the observation of Visit to Asia?", steps.getUndoTip());
		undo();
		onEdt(() -> assertTrue(steps.clear()));
		assertEquals("", observed());
		assertEquals("Undo: clear evidence", steps.getUndoTip());
		undo();
		assertEquals("all of it, in the same order", "A: not yes; X: no;", observed());
		undo();
		assertEquals("X: yes; A: not yes;", observed());
		onEdt(() -> steps.observe(node("X"), Observation.is(0)));
		assertEquals("the same again is no step", "Undo: observe that Visit to Asia? is not yes", steps.getUndoTip());
	}

	@Test
	public void withoutUpdatesAtOnceUndoLeavesTheOldBeliefs() {
		observe("D", Observation.is(0));
		float observed = belief("L");
		onEdt(() -> updates.setAtOnce(false));
		undo();
		assertEquals("", observed());
		assertTrue(updates.isOutOfDate());
		assertEquals(observed, belief("L"), 0);
		redo();
		assertFalse(updates.isOutOfDate());
	}

	/** E is <i>T or L</i>, so L = yes and E = no have no answer together. */
	@Test
	public void aRefusedObservationIsNoStep() {
		observe("L", Observation.is(0));
		observe("E", Observation.is(1));
		assertEquals(Arrays.asList("E"), window.refused);
		assertEquals("Undo: observe Has lung cancer = yes", steps.getUndoTip());

		onEdt(() -> updates.setAtOnce(false));
		observe("E", Observation.is(0));
		observe("E", Observation.is(1));
		observe("B", Observation.is(0));
		onEdt(updates::update);
		assertEquals(Arrays.asList("E", "E"), window.refused);
		String rest = observed();
		undo();
		onEdt(updates::update);
		assertEquals("B is taken back, and nothing impossible comes with it", 2, window.refused.size());
		assertFalse(rest.equals(observed()));
		assertFalse(observed(), observed().contains("E: no") || observed().contains("B:"));
		while (steps.canUndo()) {
			String before = observed();
			undo();
			assertFalse("each step changes something", before.equals(observed()));
			onEdt(updates::update);
		}
		assertEquals(2, window.refused.size());
		assertEquals("", observed());
	}

	/** The observation that a refused one should replace stays, also after a visit to <i>Model</i> (review of #3813). */
	@Test
	public void theObservationThatStaysAfterARefusalIsKept() {
		onEdt(() -> updates.setAtOnce(false));
		observe("E", Observation.is(0));
		observe("L", Observation.is(0));
		onEdt(updates::update);
		observe("E", Observation.is(1));
		onEdt(updates::update);
		assertEquals(Arrays.asList("E"), window.refused);
		assertEquals("E: yes; L: yes;", observed());
		showView(ViewSteps.View.MODEL);
		showView(ViewSteps.View.BELIEFS);
		assertEquals("E: yes; L: yes;", observed());
		assertTrue("no edit removed one", window.dropped.isEmpty());
		assertEquals("Undo: observe Has lung cancer = yes", steps.getUndoTip());
	}

	/** One undo takes back one step, also when an earlier one was refused later (review of #3813). */
	@Test
	public void anUndoAfterALateRefusalChangesOneObservation() {
		onEdt(() -> updates.setAtOnce(false));
		observe("T", Observation.is(0));
		observe("E", Observation.is(0));
		observe("E", Observation.is(1));
		observe("B", Observation.is(0));
		observe("B", null);
		onEdt(updates::update);
		assertEquals(Arrays.asList("E"), window.refused);
		assertEquals("T: yes;", observed());
		undo();
		assertEquals("T: yes; B: yes;", observed());
		undo();
		assertEquals("T: yes;", observed());
		undo();
		assertEquals("T: yes; E: yes;", observed());
		redo();
		redo();
		assertEquals("T: yes; B: yes;", observed());
	}

	/** A refused observation leaves everything as it was, in the same order and with the same step to redo (review of #3813). */
	@Test
	public void aRefusedReplacementIsNoStep() {
		observe("E", Observation.is(0));
		observe("L", Observation.is(0));
		observe("B", Observation.is(0));
		undo();
		observe("E", Observation.is(1));
		assertEquals(Arrays.asList("E"), window.refused);
		assertEquals("E: yes; L: yes;", observed());
		assertEquals("Undo: observe Has lung cancer = yes", steps.getUndoTip());
		assertEquals("Redo: observe Has bronchitis = yes", steps.getRedoTip());
	}

	/** An observation that an edit made impossible comes back when the edit is undone. */
	@Test
	public void anEditThatMakesAnObservationImpossibleTakesItAlong() {
		String exact = new JSONObject(ActionRegistry.standard().run(session, "get_cpt", new JSONObject("{'node': 'E'}"))
				.getData().toString()).toString();
		assertTrue(exact, exact.contains("L"));
		edit("set_cpt", "{'node': 'E', 'probabilities': [[0.9, 0.1], [0.9, 0.1], [0.9, 0.1], [0.1, 0.9]]}");
		showView(ViewSteps.View.BELIEFS);
		observe("L", Observation.is(0));
		observe("E", Observation.is(1));
		assertEquals("L: yes; E: no;", observed());
		edit("set_cpt", "{'node': 'E', 'probabilities': [[1, 0], [1, 0], [1, 0], [0, 1]]}");
		showView(ViewSteps.View.BELIEFS);
		assertEquals("L: yes;", observed());
		assertEquals(Arrays.asList("E"), window.refused);
		observe("B", Observation.is(0));
		undo();
		assertEquals("L: yes;", observed());
		undo();
		assertSame(ViewSteps.View.MODEL, window.view);
		showView(ViewSteps.View.BELIEFS);
		assertEquals("L: yes; E: no;", observed());
		assertEquals(Arrays.asList("E"), window.refused);
	}

	/** Until an update ends, nothing is taken back, and its step is there afterwards. */
	@Test
	public void aLongUpdateIsAStepWhenItEnds() {
		observe("A", Observation.is(0));
		release = new CountDownLatch(1);
		SwingThreads.runAndWait(() -> assertTrue(steps.observe(node("D"), Observation.is(0))));
		SwingThreads.runAndWait(() -> {
			assertTrue(updates.isRunning());
			steps.undoWhereMade();
			assertFalse(steps.clear());
			assertFalse("not by the canvas or the Assistant either", steps.canUndo());
			assertEquals("Undo: observe Visit to Asia? = yes", steps.getUndoTip());
		});
		release.countDown();
		await();
		assertEquals("A: yes; D: yes;", observed());
		assertEquals("Undo: observe Dyspnoea? = yes", steps.getUndoTip());
	}

	/** Random work in both views: undoing all of it and doing it again goes through the same networks and observations. */
	@Test
	public void undoAndRedoGoThroughTheSameStates() {
		for (int seed = 0; seed < 20; seed++) {
			Random random = new Random(seed);
			onEdt(() -> {
				window.show(ViewSteps.View.MODEL);
				steps.discardAllEdits();
				window.show(ViewSteps.View.BELIEFS);
				steps.clear();
				steps.discardAllEdits();
			});
			List<NetworkContent> networks = new ArrayList<NetworkContent>();
			List<String> observations = new ArrayList<String>();
			networks.add(content());
			observations.add(observed());
			String[] names = { "A", "S", "D", "X", "B" };
			for (int i = 0; i < 12; i++) {
				boolean inModel = random.nextInt(3) == 0;
				String name = names[random.nextInt(inModel ? 2 : names.length)]; // A and S have no parents
				int size = net.getNode(name).getStatesSize();
				if (inModel) {
					editStates(name, 5 - size);
					showView(ViewSteps.View.BELIEFS);
				} else {
					int state = random.nextInt(size);
					float[] numbers = new float[size];
					Arrays.fill(numbers, .3f);
					numbers[state] = .9f;
					int kind = random.nextInt(5);
					onEdt(() -> {
						if (kind == 4) {
							steps.clear();
						} else {
							steps.observe(node(name), kind == 0 ? null : kind == 1 ? Observation.isNot(state)
									: kind == 2 ? Observation.uncertain(numbers) : Observation.is(state));
						}
					});
				}
				if (inModel || !observations.get(observations.size() - 1).equals(observed())) {
					networks.add(content());
					observations.add(observed());
				}
			}
			assertTrue("no refusal here", window.refused.isEmpty());
			for (int i = networks.size() - 2; i >= 0; i--) {
				undo();
				assertStateIs(seed, i, networks, observations);
			}
			assertFalse(steps.canUndo());
			for (int i = 1; i < networks.size(); i++) {
				redo();
				assertStateIs(seed, i, networks, observations);
			}
			assertFalse(steps.canRedo());
		}
	}

	private void assertStateIs(int seed, int step, List<NetworkContent> networks, List<String> observations) {
		String where = "seed " + seed + ", step " + step;
		showView(ViewSteps.View.BELIEFS);
		assertEquals(where, Collections.emptySet(), content().differences(networks.get(step)));
		assertEquals(where, observations.get(step), observed());
	}

	@Test
	public void theStepsFollowWhatTheBeliefsRefuse() {
		undoAndRedoWithRefusals(true);
	}

	@Test
	public void theStepsFollowWhatAWaitingUpdateRefuses() {
		undoAndRedoWithRefusals(false);
	}

	/**
	 * Random work on E = <i>T or L</i> with impossible evidence, and edits that make evidence impossible. What is kept is always
	 * what is observed, and as long as nothing new is refused, each undo changes something and redo brings it back.
	 */
	private void undoAndRedoWithRefusals(boolean atOnce) {
		String[] names = { "E", "L", "T", "E", "B" };
		int refusals = 0;
		for (int seed = 0; seed < 60; seed++) {
			Random random = new Random(seed);
			boolean[] exact = { true };
			onEdt(() -> {
				updates.setAtOnce(atOnce);
				window.refused.clear();
			});
			for (int i = 0; i < 14; i++) {
				String name = names[random.nextInt(names.length)];
				int state = random.nextInt(2), kind = random.nextInt(6), action = random.nextInt(12);
				if (action < 7) {
					showView(ViewSteps.View.BELIEFS);
					observe(name, kind == 0 ? null : kind == 1 ? Observation.isNot(state) : Observation.is(state));
				} else if (action < 9) {
					exact[0] = !exact[0];
					edit("set_cpt", exact[0] ? "{'node': 'E', 'probabilities': [[1, 0], [1, 0], [1, 0], [0, 1]]}"
							: "{'node': 'E', 'probabilities': [[0.9, 0.1], [0.8, 0.2], [0.7, 0.3], [0.1, 0.9]]}");
				} else if (action == 9) {
					undo();
				} else if (action == 10) {
					redo();
				} else {
					showView(ViewSteps.View.BELIEFS);
					onEdt(updates::update);
				}
				if (window.view == ViewSteps.View.BELIEFS) {
					assertKeptIsObserved(atOnce, seed);
				}
			}
			showView(ViewSteps.View.BELIEFS);
			onEdt(updates::update);
			while (steps.canUndo()) {
				Map<String, String> before = kept();
				NetworkContent network = content();
				int refused = window.refused.size();
				undo();
				if (window.refused.size() == refused) {
					String where = "at once " + atOnce + ", seed " + seed + ": " + before;
					assertFalse(where, before.equals(kept()) && content().differences(network).isEmpty());
					redo();
					if (window.refused.size() == refused) {
						assertEquals(where, before, kept());
						assertEquals(where, Collections.emptySet(), content().differences(network));
					}
					undo();
				}
			}
			showView(ViewSteps.View.BELIEFS);
			assertEquals("", observed());
			refusals += window.refused.size();
			onEdt(steps::discardAllEdits);
		}
		assertTrue("refused " + refusals, refusals > 5);
	}

	private void assertKeptIsObserved(boolean atOnce, int seed) {
		Map<String, String> observed = SwingThreads.callAndWait(() -> {
			Map<String, String> all = new TreeMap<String, String>();
			updates.getObservations().forEach((node, observation) -> all.put(node.getName(),
					new KeptObservation(node, observation).toString()));
			return all;
		});
		assertEquals("at once " + atOnce + ", seed " + seed, observed, kept());
	}

	/** @return what the steps remember, in any order */
	private Map<String, String> kept() {
		return SwingThreads.callAndWait(() -> {
			Map<String, String> all = new TreeMap<String, String>();
			steps.getKept().forEach((name, observation) -> all.put(name, observation.toString()));
			return all;
		});
	}

	/** With the setting off, the canvas has the undo manager of today. */
	@Test
	public void onlyTheNewWindowHasOneListForBothViews() throws Throwable {
		String before = System.getProperty(WindowStyle.PROPERTY);
		try {
			System.clearProperty(WindowStyle.PROPERTY);
			assertSame(UndoManager.class, undoManagerOfAWindow().getClass());
			System.setProperty(WindowStyle.PROPERTY, "new");
			assertSame(ViewSteps.class, undoManagerOfAWindow().getClass());
		} finally {
			if (before == null) {
				System.clearProperty(WindowStyle.PROPERTY);
			} else {
				System.setProperty(WindowStyle.PROPERTY, before);
			}
		}
	}

	private UndoManager undoManagerOfAWindow() throws Throwable {
		NetworkWindow[] opened = new NetworkWindow[1];
		SwingUtilities.invokeAndWait(() -> opened[0] = new NetworkWindow(net));
		UndoManager manager = opened[0].getGraphPane().getUndoManager();
		EdtTestSupport.disposeAndSettle(opened[0]);
		assertEquals(GraphPane.UNDO_LIMIT, manager.getLimit());
		return manager;
	}
}
