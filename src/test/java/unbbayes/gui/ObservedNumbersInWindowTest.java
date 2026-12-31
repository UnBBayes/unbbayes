package unbbayes.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.Timer;

import org.json.JSONObject;
import org.junit.Test;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.controller.SENController;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.UShape;
import unbbayes.gui.assistant.EditorWorkspace;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.NumericEvidence;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/** A value or a range of a number is observed in a compiled window (#4031, part A2). */
public class ObservedNumbersInWindowTest extends NumbersInWindow {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	private ProbabilisticNode faulty;
	private ProbabilisticNode load;
	private ProbabilisticNode heat;
	private ProbabilisticNode alarm;
	private ProbabilisticNode stops;

	private void machine() throws Throwable {
		faulty = yesNo("Faulty", 0.1);
		load = number("Load", NumericType.real(0, 100).withUnit("kW"), "truncate(normal(60, 15), 0, 100)", 32);
		heat = number("Temperature", NumericType.real(0, 200).withUnit("\u00b0C"), "case { Faulty = yes -> truncate(normal(40 + 0.9 * Load, 8),"
				+ " 0, 200); else -> truncate(normal(40 + 0.5 * Load, 5), 0, 200) }", 32, faulty, load);
		alarm = child("Alarm", "case { Temperature >= 90 -> yes; else -> no }", heat);
		stops = add("Stops", YES_NO, alarm);
		float[] table = { 0.7f, 0.3f, 0.2f, 0.8f };
		for (int i = 0; i < table.length; i++) {
			stops.getProbabilityFunction().setValue(i, table[i]);
		}
		open();
	}

	private SENController controller() {
		return window.getController().getSENController();
	}

	private String observe(ProbabilisticNode number, NumericFinding finding) throws Throwable {
		String[] said = new String[1];
		EdtTestSupport.runOnEdt(() -> said[0] = controller().observe(number, finding));
		return said[0];
	}

	private void undo() throws Throwable {
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
	}

	private void redo() throws Throwable {
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().redo());
	}

	private Map<String, float[]> beliefs() {
		Map<String, float[]> all = new LinkedHashMap<String, float[]>();
		for (Node node : network.getOwnNodes()) {
			if (!(node instanceof TreeVariable)) {
				continue; // a utility
			}
			float[] each = new float[node.getStatesSize()];
			for (int i = 0; i < each.length; i++) {
				each[i] = ((TreeVariable) node).getMarginalAt(i);
			}
			all.put(node.getName(), each);
		}
		return all;
	}

	private static void assertBeliefs(Map<String, float[]> expected, Map<String, float[]> found) {
		assertEquals(expected.keySet(), found.keySet());
		expected.forEach((name, each) -> assertArrayEquals(name, each, found.get(name), 1e-5f));
	}

	/** What another calculation on a copy gives; made before the window changes its network. */
	private NumericEvidence apart(Map<ProbabilisticNode, NumericFinding> findings, Consumer<NumericEvidence> others) {
		NumericEvidence evidence = NumericEvidence.of(network, findings);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(evidence.getNetwork());
		algorithm.run();
		evidence.enter();
		others.accept(evidence);
		algorithm.propagate();
		return evidence;
	}

	private void assertShows(NumericEvidence expected) {
		for (Node node : network.getOwnNodes()) {
			double[] right = expected.beliefs(node);
			for (int i = 0; i < right.length; i++) {
				assertEquals(node.getName() + " " + i, right[i], ((TreeVariable) node).getMarginalAt(i), 1e-5);
			}
		}
		assertEquals(expected.summary(load).average(), answer().getNumber(load).getAverage(), 1e-4);
	}

	@Test
	public void aRange() throws Throwable {
		machine();
		NumericEvidence right = apart(Collections.singletonMap(heat, NumericFinding.range(80, 92)), none -> { });
		BinEdges steps = heat.getNumericPart().getEdges();
		assertNull(observe(heat, NumericFinding.range(80, 92)));

		assertShows(right);
		List<String> rows = rows("Temperature");
		assertEquals("observed: 80 to 92 \u00b0C", rows.get(0));
		assertTrue(rows.toString(), rows.get(1).matches("average: \u2248 8\\d\\.\\d \u00b0C"));
		assertEquals(2, rows.size());
		assertTrue(answer().isApproximate(alarm));
		assertEquals("the network has its own steps", steps, heat.getNumericPart().getEdges());
		assertFalse("and doesn't hold the finding", heat.hasEvidence());
		assertTrue(window.getEvidenceTree().hasEvidence(heat));
		String status = window.getStatus().getText();
		assertTrue(status, status.matches(".*: \u2248 1\\d\\.\\d\\d% \u00b7 \u2248 is close, not exact"));
		Locale.setDefault(new Locale("pt", "BR"));
		assertNull(observe(heat, NumericFinding.range(80, 92)));
		status = window.getStatus().getText();
		assertTrue(status, status.matches(".*: \u2248 1\\d,\\d\\d% .*"));
		assertNull(observe(heat, NumericFinding.range(199, 200)));
		status = window.getStatus().getText();
		assertTrue("a very small one keeps its size: " + status, status.matches(".*: \u2248 \\d,\\d\\dE-\\d+% .*"));
		Locale.setDefault(Locale.ENGLISH);

		EdtTestSupport.runOnEdt(() -> window.getController().removeEvidence(heat));
		assertNull(answer().getObserved(heat));
		assertEquals("average", rows("Temperature").get(0).split(":")[0]);
	}

	@Test
	public void aValue() throws Throwable {
		machine();
		NumericEvidence right = apart(Collections.singletonMap(heat, NumericFinding.value(88)), none -> { });
		assertNull(observe(heat, NumericFinding.value(88)));
		assertShows(right);
		assertEquals(Arrays.asList("observed: 88 \u00b0C"), rows("Temperature"));
		assertFalse("88 is below the limit for certain", answer().isApproximate(alarm));
		assertFalse("one exact value has no probability", window.getStatus().getText().contains("%"));

		assertNull("another one takes its place", observe(heat, NumericFinding.range(90, Double.POSITIVE_INFINITY)));
		assertEquals("observed: 90 \u00b0C or more", rows("Temperature").get(0));
		assertEquals(1, alarm.getMarginalAt(0), 1e-5);
	}

	@Test
	public void withOtherEvidence() throws Throwable {
		machine();
		NumericFinding from80 = NumericFinding.range(80, Double.POSITIVE_INFINITY);
		NumericEvidence right = apart(Collections.singletonMap(heat, from80), evidence -> {
			((TreeVariable) evidence.copyOf(faulty)).addLikeliHood(new float[] { 0.9f, 0.1f });
			((TreeVariable) evidence.copyOf(alarm)).addFinding(1);
		});
		EdtTestSupport.runOnEdt(() -> faulty.addLikeliHood(new float[] { 0.9f, 0.1f }));
		propagate();
		assertNull(observe(heat, from80));
		EdtTestSupport.runOnEdt(() -> alarm.addFinding(1));
		propagate(); // counts everything again
		assertShows(right);
	}

	/** New probabilities depend on all other evidence: they are worked out again. */
	@Test
	public void withNewProbabilities() throws Throwable {
		machine();
		EdtTestSupport.runOnEdt(() -> {
			((JunctionTreeAlgorithm) controller().getInferenceAlgorithm())
					.setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
			faulty.addLikeliHood(new float[] { 0.3f, 0.7f });
		});
		propagate();
		assertEquals(0.3, faulty.getMarginalAt(0), 1e-4);
		assertNull(observe(heat, NumericFinding.range(80, 92)));
		assertEquals("still what was given", 0.3, faulty.getMarginalAt(0), 1e-4);
		assertFalse(window.getStatus().getText().contains("%"));

		float hot = alarm.getMarginalAt(0);
		undo();
		assertNull(answer().getObserved(heat));
		assertEquals(0.3, faulty.getMarginalAt(0), 1e-4);
		redo();
		assertEquals(hot, alarm.getMarginalAt(0), 1e-5);
		assertEquals(0.3, faulty.getMarginalAt(0), 1e-4);
	}

	/** Each new probability moves the other, so they are fitted together, with the observed number. */
	@Test
	public void withNewProbabilitiesOnSeveralNodes() throws Throwable {
		machine();
		EdtTestSupport.runOnEdt(() -> {
			((JunctionTreeAlgorithm) controller().getInferenceAlgorithm())
					.setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
			faulty.addLikeliHood(new float[] { 0.3f, 0.7f });
			alarm.addLikeliHood(new float[] { 0.6f, 0.4f });
		});
		propagate();
		assertNull(observe(heat, NumericFinding.range(80, 100)));
		assertEquals(0.3, faulty.getMarginalAt(0), 1e-3);
		assertEquals(0.6, alarm.getMarginalAt(0), 1e-3);

		String refused = observe(heat, NumericFinding.range(80, 85)); // then the alarm is off for certain
		assertNotNull(refused);
		assertEquals(0.6, alarm.getMarginalAt(0), 1e-3);
		assertEquals("observed: 80 to 100 \u00b0C", rows("Temperature").get(0));
	}

	/** <i>Cancel</i> in the fit on the copy: the network's own nodes were already written, without the observed number. */
	@Test
	public void aCanceledFitChangesNothing() throws Throwable {
		machine();
		EdtTestSupport.runOnEdt(() -> {
			((JunctionTreeAlgorithm) controller().getInferenceAlgorithm())
					.setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
			faulty.addLikeliHood(new float[] { 0.3f, 0.7f });
			alarm.addLikeliHood(new float[] { 0.6f, 0.4f });
		});
		propagate();
		assertNull(observe(heat, NumericFinding.range(80, 130)));
		EdtTestSupport.runOnEdt(() -> stops.addFinding(0));
		Map<String, float[]> before = beliefs();
		String average = answer().getNumber(load).writeAverage(Locale.ENGLISH);
		Method calculate = SENController.class.getDeclaredMethod("calculate", BooleanSupplier.class);
		calculate.setAccessible(true);
		EdtTestSupport.runOnEdt(() -> {
			try {
				calculate.invoke(controller(), (BooleanSupplier) () -> true);
				fail("it wasn't canceled");
			} catch (InvocationTargetException e) {
				assertTrue(String.valueOf(e.getCause()), e.getCause() instanceof CancellationException);
			}
		});
		assertBeliefs(before, beliefs());
		assertEquals(average, answer().getNumber(load).writeAverage(Locale.ENGLISH));

		propagate(); // the next time, all of it counts
		assertEquals(1, stops.getMarginalAt(0), 1e-6);
		assertEquals(0.3, faulty.getMarginalAt(0), 1e-3);
		assertEquals(0.6, alarm.getMarginalAt(0), 1e-3);
		assertEquals("observed: 80 to 130 \u00b0C", rows("Temperature").get(0));
	}

	/** A likelihood that depends on another node's state is in a node of its own once it is propagated. */
	@Test
	public void withALikelihoodThatHasConditions() throws Throwable {
		machine();
		NumericFinding hot = NumericFinding.range(80, 92);
		float[] weights = { 0.9f, 0.1f, 0.4f, 0.6f }; // of Stops, for each state of Alarm
		NumericEvidence right = apart(Collections.singletonMap(heat, hot), evidence -> ((TreeVariable) evidence.copyOf(stops))
				.addLikeliHood(weights, new ArrayList<INode>(Arrays.asList(evidence.copyOf(alarm)))));
		EdtTestSupport.runOnEdt(() -> stops.addLikeliHood(weights.clone(), new ArrayList<INode>(Arrays.asList(alarm))));
		propagate();
		Map<String, float[]> before = beliefs();
		assertNull(observe(heat, hot));
		assertShows(right);
		undo();
		assertBeliefs(before, beliefs());
	}

	/** The button <i>Propagate</i> says it in a message; then the window shows the beliefs without any evidence. */
	@Test
	public void anotherFindingThatCannotBeTrue() throws Throwable {
		machine();
		Map<String, float[]> none = beliefs();
		List<String> rows = rows("Load");
		assertNull(observe(heat, NumericFinding.value(50)));
		Map<String, float[]> at50 = beliefs();
		String[] message = new String[1];
		Timer close = new Timer(50, e -> {
			for (Window each : Window.getWindows()) {
				if (each instanceof JDialog && each.isShowing()) {
					message[0] = textOf((JDialog) each);
					each.dispose();
				}
			}
		});
		close.start();
		try {
			EdtTestSupport.runOnEdt(() -> alarm.addFinding(0));
			propagate();
		} finally {
			close.stop();
		}
		assertTrue(message[0], message[0].startsWith("These findings can't all be true"));
		assertEquals(rows, rows("Load"));
		assertArrayEquals(none.get("Faulty"), beliefs().get("Faulty"), 1e-5f);
		undo();
		assertFalse(alarm.hasEvidence());
		assertBeliefs(at50, beliefs());
	}

	private static String textOf(Container container) {
		for (Component each : container.getComponents()) {
			String found = each instanceof JOptionPane ? String.valueOf(((JOptionPane) each).getMessage())
					: each instanceof Container ? textOf((Container) each) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	@Test
	public void whatIsRefusedChangesNothing() throws Throwable {
		machine();
		EdtTestSupport.runOnEdt(() -> alarm.addFinding(0));
		propagate();
		assertNull(observe(load, NumericFinding.range(50, 90)));
		Map<String, float[]> before = beliefs();
		List<String> rows = rows("Temperature");
		String status = window.getStatus().getText();
		String probability = answer().writeProbability(Locale.ENGLISH);
		assertNotNull(probability);

		assertEquals("This isn't used. Temperature goes from 0 to 200 \u00b0C.", observe(heat, NumericFinding.value(250)));
		assertEquals("This isn't used. Temperature goes from 0 to 200 \u00b0C.", observe(heat, NumericFinding.range(210, 220)));
		String impossible = observe(heat, NumericFinding.value(50)); // the alarm is on
		assertTrue(impossible, impossible.startsWith("These findings can't all be true"));

		assertBeliefs(before, beliefs());
		assertEquals(rows, rows("Temperature"));
		assertEquals("observed: 50 to 90 kW", rows("Load").get(0));
		assertEquals(status, window.getStatus().getText());
		assertEquals("the calculation behind the answer is there too", probability, answer().writeProbability(Locale.ENGLISH));
	}

	private DecisionNode decision(String name) {
		DecisionNode node = new DecisionNode();
		node.setName(name);
		node.setDescription(name);
		YES_NO.forEach(node::appendState);
		node.setPosition(100, 60);
		network.addNode(node);
		return node;
	}

	/** With a decision in the network, the engine has no second pass for what is too small for a float. */
	@Test
	public void tooUnlikelyAndTooLarge() throws Throwable {
		faulty = yesNo("Faulty", 0.5);
		UtilityNode cost = new UtilityNode();
		cost.setName("Cost");
		cost.setDescription("Cost");
		cost.getProbabilityFunction().addVariable(cost);
		cost.setPosition(400, 60);
		network.addNode(cost);
		network.addEdge(new Edge(decision("Act"), cost));
		network.addEdge(new Edge(faulty, cost));
		ProbabilisticNode copy = child("Copy", "case { Faulty = yes -> yes; else -> no }", faulty);
		ProbabilisticNode a = number("A", NumericType.REAL, "case { Faulty = yes -> normal(0, 1); else -> normal(100, 1) }", 4, faulty);
		ProbabilisticNode b = number("B", NumericType.REAL, "case { Copy = yes -> normal(0, 1); else -> normal(100, 1) }", 4, copy);
		open();
		assertNull(observe(a, NumericFinding.value(0)));
		Map<String, float[]> before = beliefs();
		String said = observe(b, NumericFinding.value(100));
		assertNotNull(said);
		assertTrue(said, said.startsWith("These observations are so unlikely together"));
		assertBeliefs(before, beliefs());

		String limit = System.getProperty(NumericTables.MAX_CELLS_PROPERTY);
		try {
			System.setProperty(NumericTables.MAX_CELLS_PROPERTY, "11");
			assertEquals("With ends at 0.1 and 0.2, B is too large to calculate.", observe(b, NumericFinding.range(0.1, 0.2)));
		} finally {
			if (limit == null) {
				System.clearProperty(NumericTables.MAX_CELLS_PROPERTY);
			} else {
				System.setProperty(NumericTables.MAX_CELLS_PROPERTY, limit);
			}
		}
		assertBeliefs(before, beliefs());
	}

	@Test
	public void wholeNumbersAndShares() throws Throwable {
		ProbabilisticNode stops = number("Stops", NumericType.whole(0, 8), "uniform(0, 8)", 16);
		ProbabilisticNode age = number("Age", NumericType.REAL.withUnit("years"), "bins { 0..5: 0.3, 5..10: 0.4, 10..20: 0.3 }", 32);
		open();
		assertEquals("Type a whole number.", observe(stops, NumericFinding.value(2.5)));
		assertNull(observe(stops, NumericFinding.range(3, 5)));
		assertEquals(Arrays.asList("observed: 3 to 5", "average: 4.0"), rows("Stops"));
		assertTrue("both ends count: 3 of 9", window.getStatus().getText().contains("33.3"));

		assertEquals("Age has steps that end at 0, 5, 10 and 20 only. Use one of them.", observe(age, NumericFinding.range(3, 10)));
		assertNull(observe(age, NumericFinding.range(5, 10)));
		assertNull(observe(age, NumericFinding.value(8.4)));
		assertEquals(Arrays.asList("observed: 8.4 years"), rows("Age"));
	}

	@Test
	public void whatFitsTheStepsThatWereFilledIn() throws Throwable {
		ProbabilisticNode one = number("One", NumericType.real(0, 100), "bins { 0..50: 0.3, 50..100: 0.7 }", 32);
		ProbabilisticNode none = number("None", NumericType.real(0, 100), "bins { 0..100: 1 }", 32);
		ProbabilisticNode whole = number("Whole", NumericType.whole(0, 99), "bins { 0..20: 0.1, 20..50: 0.2, 50..80: 0.3, 80..99: 0.4 }", 32);
		ProbabilisticNode two = number("Two", NumericType.whole(0, 99), "bins { 0..20: 0.1, 20..99: 0.9 }", 32);
		open();
		assertEquals("One has steps that end at 50 only. Use 50, or leave that end empty.", observe(one, NumericFinding.range(20, 50)));
		assertEquals("None has only one step, so a part of it can't be observed.", observe(none, NumericFinding.range(20, 50)));
		assertEquals("20 begins the next step", "In Whole, use from 20, 50 or 80, and to 19, 49 or 79.", observe(whole, NumericFinding.range(0, 20)));
		assertNull(observe(whole, NumericFinding.range(20, 49)));
		assertEquals("In Two, use from 20, or to 19.", observe(two, NumericFinding.range(5, 19)));
		assertNull(observe(two, NumericFinding.range(Double.NEGATIVE_INFINITY, 19)));
	}

	@Test
	public void undoTakesBackAllKindsOfEvidence() throws Throwable {
		machine();
		Map<String, float[]> none = beliefs();
		List<String> noRows = rows("Temperature");
		assertFalse(controller().canUndoEvidence());

		EdtTestSupport.runOnEdt(() -> alarm.addFinding(0));
		propagate();
		Map<String, float[]> on = beliefs();
		assertNull(observe(heat, NumericFinding.value(95)));
		Map<String, float[]> at95 = beliefs();
		assertNull(observe(heat, NumericFinding.value(95))); // the same again is no step
		EdtTestSupport.runOnEdt(() -> faulty.addLikeliHood(new float[] { 0.2f, 0.8f }));
		propagate();
		Map<String, float[]> all = beliefs();
		EdtTestSupport.runOnEdt(() -> window.getController().initialize());
		assertBeliefs(none, beliefs());

		undo();
		assertBeliefs(all, beliefs());
		assertEquals("observed: 95 \u00b0C", rows("Temperature").get(0));
		undo();
		assertBeliefs(at95, beliefs());
		undo();
		assertBeliefs(on, beliefs());
		assertTrue(alarm.hasEvidence());
		undo();
		assertBeliefs(none, beliefs());
		assertFalse(alarm.hasEvidence());
		assertEquals(noRows, rows("Temperature"));
		assertFalse(controller().canUndoEvidence());

		redo();
		redo();
		assertBeliefs(at95, beliefs());
		EdtTestSupport.runOnEdt(() -> faulty.addFinding(0)); // entered, not propagated yet
		assertFalse(controller().canRedoEvidence());
		undo();
		assertFalse("only that is taken back", faulty.hasEvidence());
		assertBeliefs(at95, beliefs());

		EdtTestSupport.runOnEdt(() -> assertTrue(window.getController().compileNetwork()));
		assertFalse("a compiled network starts again", controller().canUndoEvidence());
		assertNull(answer().getObserved(heat));
	}

	@Test
	public void aDecisionAboveComesFirst() throws Throwable {
		DecisionNode cool = decision("Cool");
		ProbabilisticNode warm = number("Warm", NumericType.REAL, "case { Cool = yes -> normal(20, 2); else -> normal(30, 2) }", 16, cool);
		ProbabilisticNode reading = number("Reading", NumericType.REAL, "normal(Warm, 1)", 16, warm);
		open();
		assertEquals("Decide Cool first.", observe(reading, NumericFinding.value(22)));
		EdtTestSupport.runOnEdt(() -> cool.addFinding(0));
		propagate();
		assertNull(observe(reading, NumericFinding.value(22)));
		assertEquals("observed: 22", rows("Reading").get(0));
	}

	@Test
	public void theAssistantSeesAndEntersNumbers() throws Throwable {
		machine();
		EditorWorkspace workspace = new EditorWorkspace(window, ActionRegistry.standard());
		ActionResult shown = workspace.show(new JSONObject("{\"evidence\": {\"Temperature\": {\"range\": [80, null]}, \"Alarm\": \"no\"}}"));
		assertTrue(shown.toString(), shown.isOk());
		assertEquals("observed: 80 \u00b0C or more", rows("Temperature").get(0));
		assertTrue(alarm.hasEvidence());
		JSONObject seen = workspace.windowState().getJSONObject("evidence");
		assertEquals("[80,null]", seen.getJSONObject("Temperature").getJSONArray("range").toString());

		ActionResult refused = workspace.show(new JSONObject("{\"evidence\": {\"Temperature\": 250}}"));
		assertFalse(refused.isOk());
		assertTrue(refused.toString(), refused.toString().contains("goes from 0 to 200"));
		assertEquals("the evidence from before stays", "observed: 80 \u00b0C or more", rows("Temperature").get(0));
		assertTrue(alarm.hasEvidence());

		assertTrue(workspace.show(new JSONObject("{\"evidence\": {\"Temperature\": 88}}")).isOk());
		assertEquals("observed: 88 \u00b0C", rows("Temperature").get(0));
		assertTrue(workspace.show(new JSONObject("{\"clear\": [\"Temperature\"]}")).isOk());
		assertNull(answer().getObserved(heat));
		assertTrue(alarm.hasEvidence());
	}

	/** The band, the line and the arrow at the edge are green; the belief is no longer blue. */
	@Test
	public void theCard() throws Throwable {
		machine();
		for (NumericFinding each : Arrays.asList(NumericFinding.range(80, 92), NumericFinding.value(88), NumericFinding.value(199))) {
			assertNull(observe(heat, each));
			EdtTestSupport.runOnEdt(() -> {
				UShape card = card(heat);
				BufferedImage image = new BufferedImage(card.getWidth(), card.getHeight(), BufferedImage.TYPE_INT_RGB);
				card.printAll(image.createGraphics());
				int green = 0;
				int blue = 0;
				for (int x = 12; x < image.getWidth() - 12; x++) {
					for (int y = 45; y < image.getHeight() - 35; y++) {
						java.awt.Color color = new java.awt.Color(image.getRGB(x, y));
						green += color.getGreen() > color.getRed() + 20 && color.getGreen() > color.getBlue() + 10 ? 1 : 0;
						blue += color.getRGB() == CanvasPalette.current().accent().getRGB() ? 1 : 0;
					}
				}
				assertTrue(each + ": " + green, green > 30);
				assertEquals(0, blue);
			});
		}
	}
}
