package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * Tests of compile, set_evidence, clear_evidence and query (issue #486). The numbers are
 * checked against hand-computed Bayes' rule and against the asia network's known values.
 */
public class InferenceActionsTest extends ActionTestSupport {

	private static final double EPS = 1e-5;

	/** Without evidence, the prior of Test is 0.01*0.9 + 0.99*0.05 = 0.0585. */
	@Test
	public void queryWithoutEvidenceGivesPriors() {
		buildDiseaseTest();
		JSONObject q = ok("query", null);
		assertEquals(0.01, posterior(q, "Disease")[0], EPS);
		assertEquals(0.0585, posterior(q, "Test")[0], EPS);
		assertEquals(1.0, q.getDouble("probabilityOfEvidence"), EPS);
		assertTrue("the first query compiles", q.getBoolean("compiledNow"));
		assertEquals("junction tree", q.getString("algorithm"));
	}

	/** The base-rate example: a positive test raises P(Disease) to 0.1538, not 0.9. */
	@Test
	public void evidenceGivesBayesRule() {
		buildDiseaseTest();
		JSONObject e = ok("set_evidence", "{'evidence': {'Test': 'positive'}}");
		assertEquals(0.0585, e.getDouble("probabilityOfEvidence"), EPS);
		JSONObject q = ok("query", "{'targets': ['Disease']}");
		assertEquals(0.009 / 0.0585, posterior(q, "Disease")[0], EPS);
		assertEquals(1, q.getJSONArray("posteriors").length());
		assertEquals("positive", q.getJSONObject("evidence").getString("Test"));
		assertFalse("the second query reuses the tree", ok("query", null).getBoolean("compiledNow"));
	}

	/** Evidence set in the session stays for later queries; what-if evidence does not. */
	@Test
	public void whatIfEvidenceIsNotKept() {
		buildDiseaseTest();
		JSONObject q = ok("query", "{'evidence': {'Test': 'negative'}}");
		assertEquals(0.001 / 0.9415, posterior(q, "Disease")[0], EPS);
		assertEquals(0, session.getEvidence().size());
		assertEquals(0.01, posterior(ok("query", null), "Disease")[0], EPS);
	}

	/** {"not": state} and likelihood findings. */
	@Test
	public void negativeAndLikelihoodEvidence() {
		buildDiseaseTest();
		// not negative = positive, for a two-state node
		JSONObject q = ok("query", "{'evidence': {'Test': {'not': 'negative'}}}");
		assertEquals(0.009 / 0.0585, posterior(q, "Disease")[0], EPS);
		// a likelihood of [1, 0] is hard evidence too
		q = ok("query", "{'evidence': {'Test': {'likelihood': [1, 0]}}}");
		assertEquals(0.009 / 0.0585, posterior(q, "Disease")[0], EPS);
		// and the virtual node of the likelihood is gone afterwards
		assertEquals(0.01, posterior(ok("query", null), "Disease")[0], EPS);
		assertEquals(2, session.getNetwork().getNodeCount());
	}

	/** Impossible evidence is refused and not kept. */
	@Test
	public void impossibleEvidenceIsRefused() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0, 1]}");
		ok("set_cpt", "{'node': 'Test', 'probabilities': [[1, 0], [0, 1]]}");
		fails(ActionException.IMPOSSIBLE_EVIDENCE, "set_evidence", "{'evidence': {'Test': 'positive'}}");
		assertTrue(session.getEvidence().isEmpty());
		fails(ActionException.IMPOSSIBLE_EVIDENCE, "query", "{'evidence': {'Disease': 'yes'}}");
	}

	/** Findings whose probability is far below the end of a float get the right answer (#2923). */
	@Test
	public void extremelyImprobableEvidenceIsAnswered() {
		StringBuilder nodes = new StringBuilder("{'name': 'T', 'states': ['a', 'b', 'c'], 'cpt': [{'probabilities': [0.2, 0.3, 0.5]}]}");
		StringBuilder evidence = new StringBuilder();
		for (int i = 0; i < 180; i++) {
			StringBuilder rows = new StringBuilder();
			for (int s = 0; s < 3; s++) {
				rows.append(s == 0 ? "" : ", ").append("{'given': {'T': '").append("abc".charAt(s)).append("'}, 'probabilities': ")
						.append(s == i / 60 ? "[0.98, 0.02]}" : "[0.01, 0.99]}");
			}
			nodes.append(", {'name': 'R").append(i).append("', 'states': ['y', 'n'], 'parents': ['T'], 'cpt': [")
					.append(rows).append("]}");
			evidence.append(i == 0 ? "" : ", ").append("'R").append(i).append("': 'y'");
		}
		ok("create_network", "{'name': 'extreme', 'nodes': [" + nodes + "]}");
		// 60 findings for each state, and 120 against it: together they tell nothing about T
		double[] answer = posterior(ok("query", "{'evidence': {" + evidence + "}}"), "T");
		assertEquals(0.2, answer[0], 1e-4);
		assertEquals(0.3, answer[1], 1e-4);
		assertEquals("the next query is right", 0.2, posterior(ok("query", null), "T")[0], EPS);
	}

	/** Bad findings are reported with the node's states in the hint. */
	@Test
	public void badFindings() {
		buildDiseaseTest();
		ActionException e = fails(ActionException.UNKNOWN_STATE, "set_evidence", "{'evidence': {'Test': 'maybe'}}");
		assertTrue(e.getHint(), e.getHint().contains("positive"));
		fails(ActionException.UNKNOWN_NODE, "set_evidence", "{'evidence': {'Nope': 'yes'}}");
		fails(ActionException.INVALID_EVIDENCE, "set_evidence", "{'evidence': {'Test': {'likelihood': [1]}}}");
		fails(ActionException.INVALID_EVIDENCE, "set_evidence", "{'evidence': {'Test': {'likelihood': [0, 0]}}}");
		fails(ActionException.INVALID_EVIDENCE, "set_evidence", "{'evidence': {'Test': 3}}");
		fails(ActionException.INVALID_ARGUMENTS, "set_evidence", "{'evidence': {}}");
	}

	/** clear_evidence removes listed nodes, or all. */
	@Test
	public void clearEvidence() {
		buildDiseaseTest();
		ok("set_evidence", "{'evidence': {'Test': 'positive', 'Disease': 'yes'}}");
		JSONObject c = ok("clear_evidence", "{'nodes': ['Test']}");
		assertEquals(1, c.getJSONArray("cleared").length());
		assertEquals(1, session.getEvidence().size());
		ok("clear_evidence", null);
		assertTrue(session.getEvidence().isEmpty());
		fails(ActionException.UNKNOWN_NODE, "clear_evidence", "{'nodes': ['Nope']}");
	}

	/** Editing after a query recompiles; evidence on a removed node is dropped. */
	@Test
	public void editsInvalidateTheTreeAndPruneEvidence() {
		buildDiseaseTest();
		ok("set_evidence", "{'evidence': {'Test': 'positive'}}");
		ok("query", null);
		assertTrue(session.isCompiled());
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.5, 0.5]}");
		assertFalse(session.isCompiled());
		JSONObject q = ok("query", null);
		assertTrue(q.getBoolean("compiledNow"));
		assertEquals(0.45 / (0.45 + 0.025), posterior(q, "Disease")[0], EPS);
		JSONObject removed = ok("remove_node", "{'name': 'Test'}");
		assertEquals(1, removed.getJSONArray("notes").length());
		assertTrue(session.getEvidence().isEmpty());
	}

	/** compile reports problems before inference: default tables, bad tables, empty networks. */
	@Test
	public void compileChecks() {
		ok("new_network", "{'name': 'N'}");
		fails(ActionException.COMPILE_FAILED, "compile", null);
		ok("add_node", "{'name': 'A', 'states': ['a1', 'a2']}");
		JSONObject c = ok("compile", null);
		assertEquals(1, c.getJSONArray("defaultTables").length());
		assertTrue(ok("query", null).getJSONArray("defaultTables").length() == 1);
		// a table written directly, bypassing set_cpt, that is not a distribution
		new CptLayoutAccess(session, "A").set(0, 0, 0.7f);
		fails(ActionException.INVALID_TABLE, "compile", null);
	}

	/**
	 * Pathfinder.net holds float noise such as -1.1920929E-7 in FOLLICLE's table. The desktop app
	 * compiles it, so the action layer does too (#714).
	 */
	@Test
	public void pathfinderCompilesAsInTheDesktopApp() {
		File pathfinder = new File("examples/bn/net/Pathfinder.net");
		ok("open_network", "{'path': '" + pathfinder.getAbsolutePath() + "'}");
		ok("compile", null);
		double[] follicle = posterior(ok("query", "{'targets': ['FOLLICLE']}"), "FOLLICLE");
		double sum = 0;
		for (double p : follicle) {
			sum += p;
		}
		assertEquals(1, sum, EPS);
	}

	/**
	 * A value a little below 0 from float rounding is accepted; a real negative value is refused,
	 * and the message names the cell and its value rather than a rounded sum (#714).
	 */
	@Test
	public void tinyNegativeNoiseIsAcceptedButRealNegativesAreNamed() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['a1', 'a2']}");
		CptLayoutAccess a = new CptLayoutAccess(session, "A");
		a.set(0, 0, 1.0000001f);
		a.set(0, 1, -1.1920929E-7f);
		ok("compile", null);

		a.set(0, 0, 1.01f);
		a.set(0, 1, -0.01f);
		ActionException negative = fails(ActionException.INVALID_TABLE, "compile", null);
		assertTrue(negative.getMessage(), negative.getMessage().contains("a2"));
		assertTrue(negative.getMessage(), negative.getMessage().contains("-0.01"));

		a.set(0, 0, 0.5f);
		a.set(0, 1, Float.NaN);
		ActionException nan = fails(ActionException.INVALID_TABLE, "compile", null);
		assertTrue(nan.getMessage(), nan.getMessage().contains("NaN"));
	}

	/** A disconnected network compiles and queries: each part on its own. */
	@Test
	public void disconnectedNetwork() {
		buildDiseaseTest();
		ok("add_node", "{'name': 'Coin', 'states': ['heads', 'tails']}");
		ok("set_cpt", "{'node': 'Coin', 'probabilities': [0.5, 0.5]}");
		JSONObject q = ok("query", "{'evidence': {'Test': 'positive'}}");
		assertEquals(0.5, posterior(q, "Coin")[0], EPS);
		assertEquals(0.009 / 0.0585, posterior(q, "Disease")[0], EPS);
	}

	/** The asia network from the examples: the known prior P(Tuberculosis = yes) = 0.0104. */
	@Test
	public void asiaFromFile() {
		File asia = new File("examples/bn/net/asia.net");
		JSONObject open = ok("open_network", "{'path': '" + asia.getAbsolutePath() + "'}");
		assertEquals(8, open.getJSONArray("nodes").length());
		JSONObject q = ok("query", null);
		assertEquals(8, q.getJSONArray("posteriors").length());
		assertEquals(0.0104, posterior(q, "T")[0], 1e-4);
		assertEquals(0.055, posterior(q, "L")[0], 1e-4);
		JSONObject compiled = ok("compile", null);
		assertTrue(compiled.getInt("cliques") > 1);
	}

	/** Reaches into a table to break it on purpose. */
	private static final class CptLayoutAccess {
		private final CptLayout layout;

		CptLayoutAccess(NetworkSession session, String node) {
			try {
				layout = new CptLayout(session.node(node));
			} catch (ActionException e) {
				throw new AssertionError(e);
			}
		}

		void set(int row, int state, float value) {
			layout.set(row, state, value);
		}
	}

	/**
	 * In an influence diagram probabilityOfEvidence is the number, not null (#936): 1 with no
	 * evidence, and the same in set_evidence, query and query_scenarios once chance evidence is
	 * given. The value must equal the engine's own PET() after propagation.
	 */
	@Test
	public void influenceDiagramReportsProbabilityOfEvidence() {
		ok("open_network", "{'path': '" + new File("examples/bn/net/car_buyer.net").getAbsolutePath() + "'}");
		JSONObject prior = ok("query", null);
		assertFalse("not null", prior.isNull("probabilityOfEvidence"));
		assertEquals(1.0, prior.getDouble("probabilityOfEvidence"), EPS);
		JSONObject set = ok("set_evidence", "{'evidence': {'C5': 'one defect'}}");
		assertFalse("not null after set_evidence", set.isNull("probabilityOfEvidence"));
		double p = set.getDouble("probabilityOfEvidence");
		assertTrue("0 < P(evidence) < 1 but was " + p, p > 0.0 && p < 1.0);
		JSONObject q = ok("query", null);
		assertEquals(p, q.getDouble("probabilityOfEvidence"), EPS);
		assertEquals("the engine's own value", session.getNetwork().PET(), p, EPS);
		JSONObject scenarios = ok("query_scenarios", "{'scenarios': [{'C5': 'one defect'}]}");
		assertEquals(p, scenarios.getJSONArray("scenarios").getJSONObject(0).getDouble("probabilityOfEvidence"), EPS);

		// D1, D2 and D3 are undecided: all three tools say what P(evidence) assumes (#936)
		session.clearEvidence();
		String assumption = "While the decisions D1, D2, D3 are open, P(evidence) and the probabilities are those you'd have if their options had been"
				+ " picked at random, each one equally likely, and you hadn't been told which. To see the probabilities for one option, choose it.";
		assertNote("set_evidence", "{'evidence': {'C5': 'one defect'}}", assumption, true);
		assertNote("query", null, assumption, true);
		assertNote("query_scenarios", "{'scenarios': [{'C5': 'one defect'}]}", assumption, true);
		// with every decision fixed by a finding the number is the true P(e | decisions): no note
		session.clearEvidence();
		// (C5 stays out: with no test done, "one defect" is impossible)
		String all = "{'D1': 'no test', 'D2': 'no test', 'D3': 'buy'}";
		assertNote("set_evidence", "{'evidence': " + all + "}", "picked at random", false);
		assertNote("query", null, "picked at random", false);
		assertNote("query_scenarios", "{'scenarios': [" + all + "]}", "picked at random", false);
		// one decision left open: the note names only that one
		session.clearEvidence();
		ok("set_evidence", "{'evidence': {'D1': 'no test', 'D2': 'no test'}}");
		assertNote("query", null, "While the decision D3 is open, P(evidence) and the probabilities are those you'd have if its option had been", true);
	}

	/** Runs the action; both its notes and its summary contain the text, or (false) neither does. */
	private void assertNote(String action, String args, String text, boolean expected) {
		ActionResult result = actions.run(session, action, args == null ? null : json(args));
		assertTrue(action + " failed: " + result, result.isOk());
		assertEquals(action + " notes: " + result.getData().optJSONArray("notes"), expected,
				containsIn(result.getData().optJSONArray("notes"), text));
		assertEquals(action + " summary: " + result.getSummary(), expected, result.getSummary().contains(text));
	}

	private static boolean containsIn(JSONArray notes, String text) {
		for (int i = 0; notes != null && i < notes.length(); i++) {
			if (notes.getString(i).contains(text)) {
				return true;
			}
		}
		return false;
	}

	/** 40 independent nodes, each with this probability of its first state, and the finding of that state on all. */
	private String improbableFindings(double probability) {
		ok("new_network", "{'name': 'Improbable'}");
		StringBuilder evidence = new StringBuilder("{'evidence': {");
		for (int i = 0; i < 40; i++) {
			ok("add_node", "{'name': 'N" + i + "', 'states': ['yes', 'no']}");
			ok("set_cpt", "{'node': 'N" + i + "', 'probabilities': [" + probability + ", " + (1 - probability) + "]}");
			evidence.append(i == 0 ? "" : ", ").append("'N").append(i).append("': 'yes'");
		}
		return evidence.append("}").toString();
	}

	/** P(evidence) = 0.05^40, about 9e-53, is too small for a float but possible (#2916). */
	@Test
	public void evidenceTooImprobableForAFloatIsNotImpossible() {
		String findings = improbableFindings(0.05);
		double expected = Math.pow(0.05, 40);
		JSONObject q = ok("query", findings + ", 'targets': ['N0']}");
		assertEquals(expected, q.getDouble("probabilityOfEvidence"), expected * 1e-4);
		assertEquals(0, q.getJSONArray("notes").length());
		JSONObject s = ok("query_scenarios", "{'scenarios': [" + findings.substring("{'evidence': ".length())
				+ "], 'targets': ['N0']}");
		assertEquals(expected, s.getJSONArray("scenarios").getJSONObject(0).getDouble("probabilityOfEvidence"),
				expected * 1e-4);
		assertEquals(expected, ok("set_evidence", findings + "}").getDouble("probabilityOfEvidence"), expected * 1e-4);
	}

	/** Below a double's range too, the number is 0 and a note says that the evidence is possible (#2916). */
	@Test
	public void evidenceTooImprobableForADoubleGetsANote() {
		String findings = improbableFindings(1e-9);
		String right = "10^-360.0";
		JSONObject q = ok("query", findings + ", 'targets': ['N0']}");
		assertEquals(0, q.getDouble("probabilityOfEvidence"), 0);
		assertTrue(q.toString(), q.getJSONArray("notes").getString(0).contains(right));
		JSONObject s = ok("query_scenarios", "{'scenarios': [" + findings.substring("{'evidence': ".length())
				+ "], 'targets': ['N0']}");
		assertTrue(s.toString(), s.getJSONArray("notes").getString(0).startsWith("Scenario 1: P(evidence) is about " + right));
		assertTrue(ok("set_evidence", findings + "}").getJSONArray("notes").getString(0).contains(right));
	}
}
