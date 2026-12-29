package unbbayes.gui.assistant;

import unbbayes.actions.ActionException;
import unbbayes.prs.bn.TreeVariable;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;

import javax.swing.SwingUtilities;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;
import unbbayes.gui.NetworkWindow;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/**
 * Tests the assistant's tools on a real editor window (issue #489): reads use a copy and leave
 * the window alone; applied edits are one step in the canvas's undo history.
 */
public class EditorWorkspaceTest {

	private ProbabilisticNetwork net;
	private NetworkWindow window;
	private EditorWorkspace workspace;

	@Before
	public void setUp() throws Exception {
		net = (ProbabilisticNetwork) new NetIO().load(new File(getClass().getResource("/ChestClinic2.net").toURI()));
		SwingUtilities.invokeAndWait(() -> window = new NetworkWindow(net));
		workspace = new EditorWorkspace(window, ActionRegistry.standard());
	}

	private static JSONObject json(String s) {
		return new JSONObject(s.replace('\'', '"'));
	}

	@Test
	public void supportsBayesianNetworks() {
		assertTrue(EditorWorkspace.supports(window));
		assertFalse(EditorWorkspace.supports(null));
		assertTrue(workspace.isEditable());
	}

	/** The kinds check_network reports for {@code node}, read through the workspace. */
	private java.util.List<String> problemsOf(String node) {
		ActionResult checked = workspace.read("check_network", null);
		assertTrue(checked.toString(), checked.isOk());
		java.util.List<String> ret = new java.util.ArrayList<String>();
		JSONArray problems = checked.getData().getJSONArray("problems");
		for (int i = 0; i < problems.length(); i++) {
			if (problems.getJSONObject(i).toString().contains("\"" + node + "\"")) {
				ret.add(problems.getJSONObject(i).getString("kind"));
			}
		}
		return ret;
	}

	/**
	 * A table the assistant added and nobody filled in is a default_table in the editor too,
	 * although each call there runs on a new session (review of #774); filling it in clears it,
	 * and Undo brings it back.
	 */
	@Test
	public void defaultTablesAreRememberedAcrossCalls() throws Exception {
		ActionResult added = workspace.apply(new JSONArray()
				.put(json("{'action': 'add_node', 'args': {'name': 'Fever', 'states': ['yes', 'no']}}"))
				.put(json("{'action': 'add_edge', 'args': {'from': 'Bronchitis', 'to': 'Fever'}}")), null);
		assertTrue(added.toString(), added.isOk());
		assertTrue(problemsOf("Fever").toString(), problemsOf("Fever").contains("default_table"));
		ActionResult described = workspace.read("describe_network", null);
		assertTrue(described.toString(), described.getData().getJSONArray("defaultTables").toString().contains("Fever"));

		ActionResult set = workspace.apply(new JSONArray().put(json("{'action': 'set_cpt', 'args': {'node': 'Fever', "
				+ "'rows': [{'given': {'Bronchitis': 'no'}, 'probabilities': [0.6, 0.4]}, "
						+ "{'given': {'Bronchitis': 'light'}, 'probabilities': [0.3, 0.7]}, "
						+ "{'given': {'Bronchitis': 'heavy'}, 'probabilities': [0.1, 0.9]}]}}")), null);
		assertTrue(set.toString(), set.isOk());
		assertFalse(problemsOf("Fever").toString(), problemsOf("Fever").contains("default_table"));

		assertTrue(workspace.undo(workspace.lastApplied()));
		assertTrue("default again after Undo", problemsOf("Fever").contains("default_table"));
	}

	/**
	 * Soft evidence in the window reaches evidence_impact as a likelihood, so the explanation is
	 * about what the window shows (review of #784).
	 */
	@Test
	public void windowSoftEvidenceReachesEvidenceImpact() throws Exception {
		ActionResult shown = workspace.show(json("{'evidence': {'Dyspnoea': '" + net.getNode("Dyspnoea").getStateAt(0) + "'}}"));
		assertTrue(shown.toString(), shown.isOk());
		final int states = net.getNode("Smoker").getStatesSize();
		SwingUtilities.invokeAndWait(() -> {
			float[] weights = new float[states];
			weights[0] = 0.8f;
			for (int i = 1; i < states; i++) {
				weights[i] = 0.2f;
			}
			((TreeVariable) net.getNode("Smoker")).addLikeliHood(weights);
		});
		final JSONObject[] evidence = new JSONObject[1];
		SwingUtilities.invokeAndWait(() -> evidence[0] = workspace.windowEvidence());
		assertTrue(evidence[0].toString(), evidence[0].getJSONObject("Smoker").has("likelihood"));
		assertEquals(0.8, evidence[0].getJSONObject("Smoker").getJSONArray("likelihood").getDouble(0), 1e-6);

		ActionResult impact = workspace.read("evidence_impact", json("{'target': 'LungCancer'}"));
		assertTrue(impact.toString(), impact.isOk());
		assertTrue(impact.toString(), impact.getData().getJSONArray("impacts").toString().contains("\"Smoker\""));
		assertFalse(impact.getData().has("windowEvidenceLeftOut"));
	}

	/**
	 * Once it is propagated, likelihood evidence lives in a node of its own. evidence_impact gets it as a likelihood all the same,
	 * so its posterior is the one that the window shows (#3972, #4361).
	 */
	@Test
	public void propagatedLikelihoodReachesEvidenceImpact() throws Exception {
		ActionResult shown = workspace.show(json("{'evidence': {'Dyspnoea': '" + net.getNode("Dyspnoea").getStateAt(0) + "'}}"));
		assertTrue(shown.toString(), shown.isOk());
		SwingUtilities.invokeAndWait(() -> {
			TreeVariable smoker = (TreeVariable) net.getNode("Smoker");
			float[] weights = new float[smoker.getStatesSize()];
			java.util.Arrays.fill(weights, .1f);
			weights[0] = .9f;
			smoker.addLikeliHood(weights);
			window.getController().propagate();
		});
		TreeVariable target = (TreeVariable) net.getNode("LungCancer");
		ActionResult impact = workspace.read("evidence_impact", json("{'target': 'LungCancer'}"));
		assertTrue(impact.toString(), impact.isOk());
		int state = 0;
		while (!target.getStateAt(state).equals(impact.getData().getString("state"))) {
			state++;
		}
		assertEquals(impact.toString(), target.getMarginalAt(state), impact.getData().getDouble("with"), 1e-4);
	}

	/** The posterior of a node's first state in a show or query result. */
	private static double first(ActionResult result, String node) {
		JSONArray posteriors = result.getData().getJSONArray("posteriors");
		for (int i = 0; i < posteriors.length(); i++) {
			if (posteriors.getJSONObject(i).getString("node").equals(node)) {
				return posteriors.getJSONObject(i).getJSONArray("probabilities").getDouble(0);
			}
		}
		throw new AssertionError(node + " not in " + posteriors);
	}

	/**
	 * Hands-on (#711): show compiles the window, enters the evidence in it and propagates, with
	 * the same numbers as a query; evidence stays until cleared; clear_all goes back to the priors.
	 */
	@Test
	public void showWorksInTheWindow() throws Exception {
		String a = net.getNodes().get(0).getName();
		String b = net.getNodes().get(net.getNodeCount() - 1).getName();
		String state = net.getNodes().get(net.getNodeCount() - 1).getStateAt(0);
		ActionResult expected = workspace.read("query", new JSONObject().put("targets", new JSONArray().put(a))
				.put("evidence", new JSONObject().put(b, state)));
		ActionResult shown = workspace.show(new JSONObject().put("evidence", new JSONObject().put(b, state.toUpperCase())));
		assertTrue(shown.toString(), shown.isOk());
		assertTrue("the window is in run mode", window.isCompiled());
		assertTrue(shown.getData().getBoolean("compiledNow"));
		assertEquals(first(expected, a), first(shown, a), 1e-4);
		assertEquals(state, shown.getData().getJSONObject("evidence").getString(b));
		assertTrue("the finding is in the window's node", ((TreeVariable) net.getNode(b)).hasEvidence());

		// no new evidence: it stays, and no second compilation
		ActionResult again = workspace.show(new JSONObject());
		assertFalse(again.getData().getBoolean("compiledNow"));
		assertEquals(state, again.getData().getJSONObject("evidence").getString(b));

		ActionResult cleared = workspace.show(new JSONObject().put("clear_all", true));
		assertEquals(0, cleared.getData().getJSONObject("evidence").length());
		assertEquals("[\"" + b + "\"]", cleared.getData().getJSONArray("cleared").toString());
		ActionResult prior = workspace.read("query", new JSONObject().put("targets", new JSONArray().put(a)));
		assertEquals(first(prior, a), first(cleared, a), 1e-4);
	}

	/** Enters "not the first state" as the window's Ctrl or Command + double-click does, and propagates. */
	private void ruleOutFirstState(String node) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			((TreeVariable) net.getNode(node)).addFinding(0, true);
			window.getController().propagate();
		});
	}

	/** "Not this state" in the window is told as "not", and stays one when the assistant enters or clears something else (#3775). */
	@Test
	public void notThisStateStaysNot() throws Exception {
		assertTrue(workspace.show(new JSONObject()).isOk());
		String ruledOut = net.getNode("Smoker").getStateAt(0);
		String seen = net.getNode("Dyspnoea").getStateAt(0);
		ruleOutFirstState("Smoker");
		assertEquals(ruledOut, workspace.windowState().getJSONObject("evidence").getJSONObject("Smoker").getString("not"));

		ActionResult shown = workspace.show(new JSONObject().put("evidence", new JSONObject().put("Dyspnoea", seen)));
		assertTrue(shown.toString(), shown.isOk());
		assertTrue(((TreeVariable) net.getNode("Smoker")).isNegativeFinding());
		assertEquals(0, first(shown, "Smoker"), 0);
		assertEquals(ruledOut, shown.getData().getJSONObject("evidence").getJSONObject("Smoker").getString("not"));
		assertTrue(shown.getSummary(), shown.getSummary().contains("Smoker is not " + ruledOut));
		JSONObject both = new JSONObject().put("Dyspnoea", seen).put("Smoker", new JSONObject().put("not", ruledOut));
		ActionResult expected = workspace.read("query", new JSONObject().put("targets", new JSONArray().put("LungCancer")).put("evidence", both));
		assertEquals(first(expected, "LungCancer"), first(shown, "LungCancer"), 1e-4);

		ActionResult cleared = workspace.show(json("{'clear': ['Dyspnoea']}"));
		assertTrue(((TreeVariable) net.getNode("Smoker")).isNegativeFinding());
		assertEquals(0, first(cleared, "Smoker"), 0);
	}

	/** The explanation is about "not this state" too, with the numbers of the window (#3775). */
	@Test
	public void evidenceImpactGetsNotThisState() throws Exception {
		assertTrue(workspace.show(new JSONObject()).isOk());
		ruleOutFirstState("Smoker");
		ActionResult impact = workspace.read("evidence_impact", json("{'target': 'LungCancer'}"));
		assertTrue(impact.toString(), impact.isOk());
		TreeVariable target = (TreeVariable) net.getNode("LungCancer");
		int state = NetworkSession.states(target).indexOf(impact.getData().getString("state"));
		assertEquals(impact.toString(), target.getMarginalAt(state), impact.getData().getDouble("with"), 1e-4);
	}

	/** The assistant can enter "not this state" itself, in any case, as it is told about it (#3775). */
	@Test
	public void showEntersNotThisState() throws Exception {
		String state = net.getNode("Smoker").getStateAt(0);
		ActionResult shown = workspace.show(new JSONObject().put("evidence",
				new JSONObject().put("Smoker", new JSONObject().put("not", state.toUpperCase()))));
		assertTrue(shown.toString(), shown.isOk());
		assertTrue(((TreeVariable) net.getNode("Smoker")).isNegativeFinding());
		assertEquals(0, first(shown, "Smoker"), 0);
	}

	/** The card in the chat needs the unit of an observed number, also when the node is gone later (#3775). */
	@Test
	public void showGivesTheUnitOfANumber() throws Exception {
		assertTrue(workspace.apply(new JSONArray()
				.put(json("{'action': 'add_node', 'args': {'name': 'Heat', 'states': ['low', 'high']}}"))
				.put(json("{'action': 'set_distribution', 'args': {'node': 'Heat', 'distribution': 'uniform(0, 100)', "
						+ "'type': 'Real[0..100]', 'unit': 'F'}}")), null).isOk());
		ActionResult shown = workspace.show(json("{'evidence': {'Heat': {'range': [80, null]}}}"));
		assertTrue(shown.toString(), shown.isOk());
		assertEquals("F", shown.getData().getJSONObject("units").getString("Heat"));
		assertFalse(workspace.show(json("{'clear_all': true}")).getData().has("units"));
	}

	/** A step of a number can be ruled out too, and the assistant can send back what it was told (#3775). */
	@Test
	public void ruledOutStepOfANumberCanBeSentBack() throws Exception {
		assertTrue(workspace.apply(new JSONArray()
				.put(json("{'action': 'add_node', 'args': {'name': 'Heat', 'states': ['low', 'high']}}"))
				.put(json("{'action': 'set_distribution', 'args': {'node': 'Heat', 'distribution': 'uniform(0, 100)', 'type': 'Real[0..100]'}}")),
				null).isOk());
		assertTrue(workspace.show(new JSONObject()).isOk());
		ruleOutFirstState("Heat");
		JSONObject told = workspace.windowState().getJSONObject("evidence");
		assertEquals(net.getNode("Heat").getStateAt(0), told.getJSONObject("Heat").getString("not"));
		ActionResult again = workspace.show(new JSONObject().put("clear_all", true).put("evidence", told));
		assertTrue(again.toString(), again.isOk());
		assertTrue(((TreeVariable) net.getNode("Heat")).isNegativeFinding());
		assertEquals(0, first(again, "Heat"), 0);
	}

	/** Ruling out one option of a decision leaves the others open, also after the assistant enters a finding (#3775). */
	@Test
	public void ruledOutOptionOfADecisionStaysRuledOut() throws Exception {
		assertTrue(workspace.apply(new JSONArray()
				.put(json("{'action': 'add_node', 'args': {'name': 'D', 'type': 'decision', 'states': ['a', 'b', 'c']}}"))
				.put(json("{'action': 'add_node', 'args': {'name': 'U', 'type': 'utility'}}"))
				.put(json("{'action': 'add_edge', 'args': {'from': 'D', 'to': 'U'}}")), null).isOk());
		ActionResult compiled = workspace.show(new JSONObject());
		assertTrue(compiled.toString(), compiled.isOk());
		ruleOutFirstState("D");
		assertEquals("a", workspace.windowState().getJSONObject("evidence").getJSONObject("D").getString("not"));
		ActionResult shown = workspace.show(new JSONObject().put("evidence",
				new JSONObject().put("Smoker", net.getNode("Smoker").getStateAt(0))));
		assertTrue(shown.toString(), shown.isOk());
		assertTrue(((TreeVariable) net.getNode("D")).isNegativeFinding());
		assertEquals("a", shown.getData().getJSONObject("evidence").getJSONObject("D").getString("not"));
	}

	/** Enters uncertain evidence as the window's dialog does. */
	private void enterUncertain(String node, float[] numbers, String... conditions) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			java.util.List<unbbayes.prs.INode> others = new java.util.ArrayList<unbbayes.prs.INode>();
			for (String name : conditions) {
				others.add(net.getNode(name));
			}
			((TreeVariable) net.getNode(node)).addLikeliHood(numbers, others);
		});
	}

	private void propagate() throws Exception {
		SwingUtilities.invokeAndWait(() -> window.getController().propagate());
	}

	private double belief(String node) {
		return ((TreeVariable) net.getNode(node)).getMarginalAt(0);
	}

	private JSONObject dyspnoea() {
		return new JSONObject().put("evidence", new JSONObject().put("Dyspnoea", net.getNode("Dyspnoea").getStateAt(0)));
	}

	/** Uncertain evidence that the user entered stays when the assistant enters or clears something else (#4361). */
	@Test
	public void uncertainEvidenceStays() throws Exception {
		assertTrue(workspace.show(new JSONObject()).isOk());
		enterUncertain("Smoker", new float[] { .9f, .1f, .1f });
		propagate();
		double before = belief("Smoker");
		assertEquals(.818, before, .001);

		ActionResult shown = workspace.show(dyspnoea());
		assertTrue(shown.toString(), shown.isOk());
		ActionResult expected = workspace.read("query", new JSONObject().put("targets", new JSONArray().put("LungCancer").put("Smoker"))
				.put("evidence", dyspnoea().getJSONObject("evidence").put("Smoker", json("{'likelihood': [0.9, 0.1, 0.1]}"))));
		assertEquals(first(expected, "Smoker"), first(shown, "Smoker"), 1e-4);
		assertEquals(first(expected, "LungCancer"), first(shown, "LungCancer"), 1e-4);

		assertTrue(workspace.show(json("{'clear': ['Dyspnoea']}")).isOk());
		assertEquals(before, belief("Smoker"), 1e-6);
	}

	/** Also with several nodes, and when the numbers depend on another node (#4361). */
	@Test
	public void severalAndConditionalUncertainEvidenceStay() throws Exception {
		assertTrue(workspace.show(new JSONObject()).isOk());
		enterUncertain("Smoker", new float[] { .9f, .1f, .1f });
		enterUncertain("Bronchitis", new float[] { .8f, .3f, .2f });
		enterUncertain("LungCancer", new float[] { .9f, .2f, .3f, .5f, .5f, .1f, .1f, .6f, .8f }, "Smoker");
		propagate();
		double[] before = { belief("Smoker"), belief("Bronchitis"), belief("LungCancer") };
		ActionResult shown = workspace.show(dyspnoea());
		assertTrue(shown.toString(), shown.isOk());
		JSONObject told = shown.getData().getJSONObject("evidence");
		assertEquals(told.toString(), 3, told.getJSONObject("LungCancer").getJSONArray("conditional").length());
		assertTrue(Math.abs(before[1] - belief("Bronchitis")) > .01);
		assertTrue(workspace.show(json("{'clear': ['Dyspnoea']}")).isOk());
		assertEquals(before[0], belief("Smoker"), 1e-6);
		assertEquals(before[1], belief("Bronchitis"), 1e-6);
		assertEquals(before[2], belief("LungCancer"), 1e-6);
	}

	/** The assistant is told about uncertain evidence by the node's own name; the node that the algorithm added is never named (#4361). */
	@Test
	public void uncertainEvidenceIsToldByTheNodesName() throws Exception {
		assertTrue(workspace.show(new JSONObject()).isOk());
		enterUncertain("Smoker", new float[] { .9f, .1f, .1f });
		propagate();
		JSONObject told = workspace.windowState().getJSONObject("evidence");
		assertEquals(told.toString(), Collections.singleton("Smoker"), told.keySet());
		assertEquals(.9, told.getJSONObject("Smoker").getJSONArray("likelihood").getDouble(0), 0);
		ActionResult shown = workspace.show(dyspnoea());
		assertTrue(shown.getSummary(), shown.getSummary().contains("uncertain evidence on Smoker"));
		for (ActionResult each : new ActionResult[] { shown, workspace.read("describe_network", null), workspace.read("check_network", null),
				workspace.read("evidence_impact", json("{'target': 'LungCancer'}")) }) {
			assertTrue(each.toString(), each.isOk());
			assertFalse(each.toString(), each.toJSON().toString().contains("V_"));
			assertFalse(each.toString(), each.toJSON().toString().contains("VirtualEvidence"));
		}
	}

	/** What the assistant was told can be sent back, and changes nothing (#4361). */
	@Test
	public void uncertainEvidenceCanBeSentBack() throws Exception {
		assertTrue(workspace.show(new JSONObject()).isOk());
		enterUncertain("Smoker", new float[] { .9f, .1f, .1f });
		enterUncertain("LungCancer", new float[] { .9f, .2f, .3f, .5f, .5f, .1f, .1f, .6f, .8f }, "Smoker");
		propagate();
		double[] before = { belief("Smoker"), belief("LungCancer") };
		JSONObject told = workspace.windowState().getJSONObject("evidence");
		ActionResult again = workspace.show(new JSONObject().put("clear_all", true).put("evidence", new JSONObject(told.toString())));
		assertTrue(again.toString(), again.isOk());
		assertEquals(before[0], belief("Smoker"), 1e-6);
		assertEquals(before[1], belief("LungCancer"), 1e-6);

		ActionResult other = workspace.show(json("{'evidence': {'Smoker': {'likelihood': [0.1, 0.9, 0.9]}}}"));
		assertFalse(other.isOk());
		assertTrue(other.toString(), other.toString().contains("uncertain evidence"));
		assertEquals(before[0], belief("Smoker"), 1e-6);
	}

	/** Clearing the node, or everything, removes it (#4361). */
	@Test
	public void uncertainEvidenceCanBeCleared() throws Exception {
		assertTrue(workspace.show(new JSONObject()).isOk());
		double prior = belief("Smoker");
		for (String clear : new String[] { "{'clear': ['Smoker']}", "{'clear_all': true}" }) {
			enterUncertain("Smoker", new float[] { .9f, .1f, .1f });
			propagate();
			ActionResult cleared = workspace.show(json(clear));
			assertTrue(cleared.toString(), cleared.isOk());
			assertEquals(clear, prior, belief("Smoker"), 1e-6);
			assertEquals("[\"Smoker\"]", cleared.getData().getJSONArray("cleared").toString());
			assertEquals(0, workspace.windowState().getJSONObject("evidence").length());
		}
	}

	/** Uncertain evidence that waits for Propagate counts, as other waiting evidence does (#4361). */
	@Test
	public void waitingUncertainEvidenceCounts() throws Exception {
		assertTrue(workspace.show(new JSONObject()).isOk());
		enterUncertain("Smoker", new float[] { .9f, .1f, .1f });
		ActionResult shown = workspace.show(new JSONObject());
		assertTrue(shown.toString(), shown.isOk());
		assertEquals(.818, belief("Smoker"), .001);
	}

	/** With the option for soft evidence, the numbers are new probabilities, and stay what they are (#4361). */
	@Test
	public void newProbabilitiesStay() throws Exception {
		assertTrue(workspace.show(new JSONObject()).isOk());
		unbbayes.prs.bn.JunctionTreeAlgorithm algorithm = (unbbayes.prs.bn.JunctionTreeAlgorithm) window.getController().getInferenceAlgorithm();
		algorithm.setLikelihoodExtractor(unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor.newInstance());
		SwingUtilities.invokeAndWait(() -> window.getController().setInferenceAlgorithm(algorithm));
		enterUncertain("Smoker", new float[] { .7f, .2f, .1f });
		propagate();
		assertEquals(.7, belief("Smoker"), 1e-4);
		ActionResult shown = workspace.show(dyspnoea());
		assertTrue(shown.toString(), shown.isOk());
		assertEquals(.7, first(shown, "Smoker"), 1e-4);
		assertEquals(.7, shown.getData().getJSONObject("evidence").getJSONObject("Smoker").getJSONArray("soft").getDouble(0), 0);
		assertTrue(workspace.show(json("{'clear': ['Dyspnoea']}")).isOk());
		assertEquals(.7, belief("Smoker"), 1e-4);
	}

	/** If the findings can't all be true, the window keeps what it had, and the assistant says so (#4361). */
	@Test
	public void impossibleEvidenceChangesNothing() throws Exception {
		assertTrue(workspace.apply(new JSONArray().put(json("{'action': 'add_node', 'args': {'name': 'Never', 'states': ['y', 'n']}}"))
				.put(json("{'action': 'set_cpt', 'args': {'node': 'Never', 'probabilities': [0, 1]}}")), null).isOk());
		assertTrue(workspace.show(dyspnoea()).isOk());
		enterUncertain("Smoker", new float[] { .9f, .1f, .1f });
		propagate();
		double[] before = { belief("Smoker"), belief("LungCancer"), belief("Dyspnoea") };
		String told = workspace.windowState().toString();
		ActionResult refused = workspace.show(json("{'evidence': {'Never': 'y'}, 'clear': ['Dyspnoea']}"));
		assertFalse(refused.isOk());
		assertTrue(refused.toString(), refused.getError().getHint().contains("The window shows the evidence from before"));
		assertEquals(before[0], belief("Smoker"), 1e-6);
		assertEquals(before[1], belief("LungCancer"), 1e-6);
		assertEquals(before[2], belief("Dyspnoea"), 1e-6);
		assertEquals(told, workspace.windowState().toString());
	}

	/** An unknown state is refused with the node's states; the window keeps its evidence. */
	@Test
	public void showRefusesAnUnknownState() throws Exception {
		String b = net.getNodes().get(0).getName();
		ActionResult r = workspace.show(new JSONObject().put("evidence", new JSONObject().put(b, "nonsense")));
		assertFalse(r.isOk());
		assertEquals(ActionException.UNKNOWN_STATE, r.getError().getCode());
	}

	/** Possible findings that floats can't hold get an answer; findings with a real 0 are called impossible (#2923). */
	@Test
	public void showTellsImprobableFromImpossible() throws Exception {
		JSONArray actions = new JSONArray().put(json("{'action': 'add_node', 'args': {'name': 'T', 'states': ['a', 'b']}}"))
				.put(json("{'action': 'set_cpt', 'args': {'node': 'T', 'probabilities': [0.5, 0.5]}}"));
		JSONObject improbable = new JSONObject();
		for (int i = 0; i < 8; i++) {
			String[] p = i < 4 ? new String[] { "[0.98, 0.02]", "[1e-12, 1]" } : new String[] { "[1e-12, 1]", "[0.98, 0.02]" };
			String rows = "[{'given': {'T': 'a'}, 'probabilities': " + p[0] + "}, {'given': {'T': 'b'}, 'probabilities': " + p[1] + "}]";
			actions.put(json("{'action': 'add_node', 'args': {'name': 'R" + i + "', 'states': ['y', 'n']}}"))
					.put(json("{'action': 'add_edge', 'args': {'from': 'T', 'to': 'R" + i + "'}}"))
					.put(json("{'action': 'set_cpt', 'args': {'node': 'R" + i + "', 'rows': " + rows + "}}"));
			improbable.put("R" + i, "y");
		}
		actions.put(json("{'action': 'add_node', 'args': {'name': 'Never', 'states': ['y', 'n']}}"))
				.put(json("{'action': 'set_cpt', 'args': {'node': 'Never', 'probabilities': [0, 1]}}"));
		ActionResult built = workspace.apply(actions, null);
		assertTrue(built.toString(), built.isOk());

		ActionResult r = workspace.show(new JSONObject().put("evidence", improbable));
		assertTrue(r.toString(), r.isOk());
		assertEquals("four findings for each state", .5, ((TreeVariable) window.getNet().getNode("T")).getMarginalAt(0), 1e-4);
		r = workspace.show(json("{'evidence': {'Never': 'y'}}"));
		assertFalse(r.toString(), r.isOk());
		assertTrue(r.toString(), r.toString().contains("impossible"));
	}

	/** An edit after a walkthrough takes the window back to edit mode, and works. */
	@Test
	public void anEditInRunModeGoesBackToEditMode() throws Exception {
		workspace.show(new JSONObject());
		assertTrue(window.isCompiled());
		ActionResult r = workspace.apply(new JSONArray().put(json("{'action': 'add_node', 'args': {'name': 'Fever', 'states': ['yes', 'no']}}")), null);
		assertTrue(r.toString(), r.isOk());
		assertFalse(window.isCompiled());
		assertNotNull(net.getNode("Fever"));
	}

	@Test
	public void theCopyHasTheSameNodesAndTables() throws Exception {
		ProbabilisticNetwork copy = EditorWorkspace.copy(net);
		assertEquals(net.getNodeCount(), copy.getNodeCount());
		ProbabilisticNode original = (ProbabilisticNode) net.getNodes().get(0);
		ProbabilisticNode copied = (ProbabilisticNode) copy.getNode(original.getName());
		assertEquals(original.getProbabilityFunction().tableSize(), copied.getProbabilityFunction().tableSize());
		for (int i = 0; i < original.getProbabilityFunction().tableSize(); i++) {
			assertEquals(original.getProbabilityFunction().getValue(i), copied.getProbabilityFunction().getValue(i),
					1e-6);
		}
	}

	/** A number and its calculated table are still that in the copy (#2803, part 6). */
	@Test
	public void theCopyKeepsANumber() throws Exception {
		ProbabilisticNetwork numbers = new ProbabilisticNetwork("numbers");
		ProbabilisticNode size = new ProbabilisticNode();
		size.setName("Size");
		size.appendState("?");
		size.getProbabilityFunction().addVariable(size);
		numbers.addNode(size);
		size.setNumericPart(NumericPart.numeric(NumericType.REAL,
				NumericParser.numeric("normal(3, 2)", NumericType.REAL, ParentTypes.of(Collections.emptyMap(), Collections.emptyMap())), Arrays.asList(4.5), 6));
		NumericTables.compute(numbers);

		ProbabilisticNode copied = (ProbabilisticNode) EditorWorkspace.copy(numbers).getNode("Size");
		assertNotNull(copied.getNumericPart());
		assertEquals(size.getNumericPart(), copied.getNumericPart());
		assertEquals(size.getStatesSize(), copied.getStatesSize());
	}

	@Test
	public void readsDoNotTouchTheWindow() {
		String target = net.getNodes().get(0).getName();
		ActionResult result = workspace.read("query", json("{'targets': ['" + target + "']}"));
		assertTrue(result.toString(), result.isOk());
		assertFalse("the window is still in edit mode", window.isCompiled());
		assertFalse(window.getGraphPane().getUndoManager().canUndo());
	}

	@Test
	public void appliedEditsAreOneUndoStepOnTheCanvas() throws Exception {
		String parent = net.getNodes().get(0).getName();
		int before = net.getNodeCount();
		JSONArray calls = new JSONArray()
				.put(json("{'action': 'add_node', 'args': {'name': 'Fever', 'states': ['yes', 'no']}}"))
				.put(json("{'action': 'add_edge', 'args': {'from': '" + parent + "', 'to': 'Fever'}}"));
		ActionResult result = workspace.apply(calls, null);
		assertTrue(result.toString(), result.isOk());
		assertEquals(before + 1, net.getNodeCount());
		SwingUtilities.invokeAndWait(() -> {
			assertNotNull("the canvas shows the new node", window.getGraphPane().getNodeUShape(net.getNode("Fever")));
			assertTrue(window.getGraphPane().getUndoManager().canUndo());
			window.getGraphPane().getUndoManager().undo();
		});
		assertNull(net.getNode("Fever"));
		assertEquals(before, net.getNodeCount());
	}

	@Test
	public void aFailingApplyChangesNothing() {
		int before = net.getNodeCount();
		ActionResult result = workspace.apply(new JSONArray()
				.put(json("{'action': 'add_node', 'args': {'name': 'Fever', 'states': ['yes', 'no']}}"))
				.put(json("{'action': 'add_edge', 'args': {'from': 'Nope', 'to': 'Fever'}}")), null);
		assertFalse(result.isOk());
		assertEquals(before, net.getNodeCount());
		assertFalse(window.getGraphPane().getUndoManager().canUndo());
	}

	/** Live edits (#702): the changed nodes are selected, and the card's undo works on the canvas history. */
	@Test
	public void changedNodesAreSelectedAndTheStepUndoes() throws Exception {
		String parent = net.getNodes().get(0).getName();
		ActionResult result = workspace.apply(new JSONArray()
				.put(json("{'action': 'add_node', 'args': {'name': 'Fever', 'states': ['yes', 'no']}}"))
				.put(json("{'action': 'add_edge', 'args': {'from': '" + parent + "', 'to': 'Fever'}}")),
				"Assistant change");
		assertTrue(result.toString(), result.isOk());
		assertEquals(new java.util.LinkedHashSet<String>(java.util.Arrays.asList("Fever", parent)),
				EditorWorkspace.touchedNodes(result));
		SwingUtilities.invokeAndWait(() -> {
			assertEquals(unbbayes.draw.UShape.STATE_SELECTED,
					window.getGraphPane().getNodeUShape(net.getNode("Fever")).getState());
			assertEquals(unbbayes.draw.UShape.STATE_SELECTED,
					window.getGraphPane().getNodeUShape(net.getNode(parent)).getState());
		});
		javax.swing.undo.UndoableEdit step = workspace.lastApplied();
		assertNotNull(step);
		assertTrue(workspace.undo(step));
		assertNull(net.getNode("Fever"));
		assertTrue(workspace.redo(step));
		assertNotNull(net.getNode("Fever"));
	}

	/**
	 * Issue #1175: after the assistant fills in a table, the editor shows that node's name and
	 * table, as a click would, so "check the table" has something to check.
	 */
	@Test
	public void aChangedTableIsShownInTheEditor() throws Exception {
		String parent = net.getNodes().get(0).getName();
		ActionResult result = workspace.apply(new JSONArray()
				.put(json("{'action': 'add_node', 'args': {'name': 'Fever', 'states': ['yes', 'no']}}"))
				.put(json("{'action': 'add_edge', 'args': {'from': '" + parent + "', 'to': 'Fever'}}")),
				"Assistant change");
		assertTrue(result.toString(), result.isOk());
		assertEquals("Fever", EditorWorkspace.tableNode(result));
		SwingUtilities.invokeAndWait(() -> {
			assertSame(net.getNode("Fever"), window.getTableOwner());
			assertEquals("Fever", window.getTxtName().getText());
		});
	}

	/** The user's own edit came after: the card's undo refuses and leaves both. */
	@Test
	public void theStepDoesNotUndoTheUsersLaterEdit() throws Exception {
		workspace.apply(new JSONArray()
				.put(json("{'action': 'add_node', 'args': {'name': 'Fever', 'states': ['yes', 'no']}}")), null);
		javax.swing.undo.UndoableEdit step = workspace.lastApplied();
		workspace.apply(new JSONArray()
				.put(json("{'action': 'add_node', 'args': {'name': 'Cough', 'states': ['yes', 'no']}}")), null);
		assertFalse(workspace.undo(step));
		assertNotNull(net.getNode("Fever"));
		assertNotNull(net.getNode("Cough"));
	}

	/**
	 * Evidence impact (#722): after a walkthrough, the read sees the window's evidence (the copy
	 * has none), gives query's numbers, selects the biggest mover's path on the canvas, and
	 * leaves the window's evidence as it was.
	 */
	@Test
	public void evidenceImpactUsesTheWindowsEvidenceAndSelectsThePath() throws Exception {
		JSONObject evidence = json("{'Smoker': 'heavy', 'Xray': 'big', 'Dyspnoea': 'heavy'}");
		assertTrue(workspace.show(new JSONObject().put("evidence", evidence)).isOk());
		ActionResult r = workspace.read("evidence_impact", json("{'target': 'LungCancer', 'state': 'heavy'}"));
		assertTrue(r.toString(), r.isOk());
		assertEquals(3, r.getData().getJSONArray("impacts").length());
		ActionResult expected = workspace.read("query", new JSONObject().put("targets", new JSONArray().put("LungCancer"))
				.put("evidence", evidence));
		double heavy = expected.getData().getJSONArray("posteriors").getJSONObject(0).getJSONArray("probabilities").getDouble(2);
		assertEquals(heavy, r.getData().getDouble("with"), 1e-6);
		JSONArray path = r.getData().getJSONArray("pathNodes");
		assertTrue(path.toString(), path.length() >= 2);
		SwingUtilities.invokeAndWait(() -> {
			for (int i = 0; i < path.length(); i++) {
				assertEquals(path.getString(i), unbbayes.draw.UShape.STATE_SELECTED,
						window.getGraphPane().getNodeUShape(net.getNode(path.getString(i))).getState());
			}
			assertTrue("still in run mode", window.isCompiled());
			assertTrue(((TreeVariable) net.getNode("Xray")).hasEvidence());
			assertFalse(((TreeVariable) net.getNode("LungCancer")).hasEvidence());
		});
		// the window's evidence plus a what-if given in the call
		ActionResult whatIf = workspace.read("evidence_impact", json("{'target': 'LungCancer', 'evidence': {'Asia': 'recent'}}"));
		assertEquals(4, whatIf.getData().getJSONArray("impacts").length());
	}

	/** A lesson's checkpoints read the window (#914): not compiled, then compiled with the evidence shown. */
	@Test
	public void windowStateIsWhatTheWindowShows() throws Exception {
		assertFalse(workspace.windowState().getBoolean("compiled"));
		String state = net.getNode("Dyspnoea").getStateAt(0);
		ActionResult shown = workspace.show(json("{'evidence': {'Dyspnoea': '" + state + "'}}"));
		assertTrue(shown.toString(), shown.isOk());
		JSONObject window = workspace.windowState();
		assertTrue(window.getBoolean("compiled"));
		assertEquals(state, window.getJSONObject("evidence").get("Dyspnoea"));
	}

	/**
	 * Issue #1683: right after the assistant colours a node, the node is selected (#702) and
	 * shows its new colour, with no click. Before the fix the red fill was mapped to the accent
	 * blue, so a coloured, selected node looked like a selection fill. Paints the node with
	 * printAll and counts its pixels.
	 */
	@Test
	public void aColouredNodeShowsItsColourWhileSelected() throws Exception {
		ActionResult coloured = workspace.apply(new JSONArray()
				.put(json("{'action': 'set_node_color', 'args': {'name': 'Bronchitis', 'color': '#ff0000'}}")), null);
		assertTrue(coloured.toString(), coloured.isOk());
		final int[] counts = new int[2];
		final boolean[] selected = new boolean[1];
		SwingUtilities.invokeAndWait(() -> {
			unbbayes.draw.UShape shape = window.getGraphPane().getNodeUShape(net.getNode("Bronchitis"));
			selected[0] = unbbayes.draw.UShape.STATE_SELECTED.equals(shape.getState());
			java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(shape.getWidth(), shape.getHeight(),
					java.awt.image.BufferedImage.TYPE_INT_RGB);
			java.awt.Graphics2D g = image.createGraphics();
			shape.printAll(g);
			g.dispose();
			int accent = unbbayes.draw.CanvasPalette.current().accent().getRGB() & 0xffffff;
			for (int x = 0; x < image.getWidth(); x++) {
				for (int y = 0; y < image.getHeight(); y++) {
					int rgb = image.getRGB(x, y) & 0xffffff;
					if (rgb == 0xff0000) {
						counts[0]++;
					} else if (rgb == accent) {
						counts[1]++;
					}
				}
			}
		});
		assertTrue("selected, as #702 wants", selected[0]);
		// the body is red (before the fix it was all accent: 2218 accent pixels, no red); the
		// accent is left for the selection border and the eight resize handles
		String counted = "red " + counts[0] + ", accent " + counts[1];
		assertTrue(counted, counts[0] > 1000);
		assertTrue(counted, counts[1] > 0 && counts[1] < counts[0] / 2);
	}
}
