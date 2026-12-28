package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.OutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Test;

import unbbayes.evaluation.EvidenceEvaluation;
import unbbayes.evaluation.ExactEvaluation;
import unbbayes.evaluation.FastLWApproximateEvaluation;
import unbbayes.evaluation.IEvaluation;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Tests of evaluate (issue #968): the desktop's network evaluation through the action layer. */
public class EvaluateTest extends ActionTestSupport {

	private static final File ASIA = new File("examples/bn/net/asia.net");

	private final long timeLimit = Evaluate.timeLimitMillis;

	@After
	public void restoreTimeLimit() {
		Evaluate.timeLimitMillis = timeLimit;
	}

	/**
	 * Asia, target L from A, S and X given D = yes, 20,000 trials with seed 61: the desktop's
	 * numbers (its dialog runs {@link FastLWApproximateEvaluation} on the network with the
	 * condition as a finding), every matrix cell and every evidence row.
	 */
	@Test
	public void approximateMatchesTheDesktopWithASeed() throws Exception {
		ok("open_network", "{'path': '" + ASIA.getAbsolutePath() + "'}");
		JSONObject data = ok("evaluate", "{'target': 'L', 'evidence': ['A', 'S', 'X'], 'sampleSize': 20000, "
				+ "'seed': 61, 'conditions': {'D': 'yes'}, 'costs': {'X': 30, 'S': 1}}");

		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(ASIA);
		((ProbabilisticNode) net.getNode("D")).addFinding(0);
		FastLWApproximateEvaluation desktop = new FastLWApproximateEvaluation(20000, 61L);
		quietly(desktop, net, "L", "A", "S", "X");
		assertSameAsDesktop(desktop, data, costs("X", 30f, "S", 1f));
		assertEquals(NetworkSession.decimal(desktop.getError()), data.getDouble("standardError"), 0);
		assertEquals(20000, data.getInt("sampleSize"));
		assertEquals(61, data.getLong("seed"));
		assertEquals("yes", data.getJSONObject("conditions").getString("D"));
	}

	/** The exact method is the desktop's {@link ExactEvaluation}, with no sample fields. */
	@Test
	public void exactMatchesTheDesktop() throws Exception {
		ok("open_network", "{'path': '" + ASIA.getAbsolutePath() + "'}");
		JSONObject data = ok("evaluate", "{'target': 'T', 'evidence': ['A', 'X', 'D'], 'method': 'exact'}");
		ExactEvaluation desktop = new ExactEvaluation();
		quietly(desktop, (ProbabilisticNetwork) new NetIO().load(ASIA), "T", "A", "X", "D");
		assertSameAsDesktop(desktop, data, costs());
		assertFalse(data.has("sampleSize"));
		assertEquals(Arrays.asList("yes", "no"), toList(data.getJSONArray("states")));
	}

	/** The session's network, evidence and posteriors are as before. */
	@Test
	public void changesNothing() {
		ok("open_network", "{'path': '" + ASIA.getAbsolutePath() + "'}");
		ok("set_evidence", "{'evidence': {'S': 'yes'}}");
		double[] before = posterior(ok("query", "{}"), "L");
		ok("evaluate", "{'target': 'L', 'evidence': ['X'], 'sampleSize': 500, 'seed': 1, 'conditions': {'D': 'no'}}");
		assertEquals(before[0], posterior(ok("query", "{}"), "L")[0], 0);
		assertEquals(1, session.getEvidence().size());
	}

	@Test
	public void refusesBadArguments() {
		ok("open_network", "{'path': '" + ASIA.getAbsolutePath() + "'}");
		fails(ActionException.INVALID_ARGUMENTS, "evaluate", "{'target': 'L', 'evidence': []}");
		fails(ActionException.INVALID_ARGUMENTS, "evaluate", "{'target': 'L', 'evidence': ['L']}");
		fails(ActionException.INVALID_ARGUMENTS, "evaluate", "{'target': 'L', 'evidence': ['X', 'X']}");
		fails(ActionException.INVALID_ARGUMENTS, "evaluate", "{'target': 'L', 'evidence': ['X'], 'conditions': {'X': 'yes'}}");
		fails(ActionException.UNKNOWN_STATE, "evaluate", "{'target': 'L', 'evidence': ['X'], 'conditions': {'D': 'maybe'}}");
		fails(ActionException.INVALID_ARGUMENTS, "evaluate", "{'target': 'L', 'evidence': ['X'], 'costs': {'D': 1}}");
		fails(ActionException.INVALID_ARGUMENTS, "evaluate", "{'target': 'L', 'evidence': ['X'], 'costs': {'X': -1}}");
		fails(ActionException.INVALID_ARGUMENTS, "evaluate", "{'target': 'L', 'evidence': ['X'], 'sampleSize': 0}");
		fails(ActionException.INVALID_ARGUMENTS, "evaluate", "{'target': 'L', 'evidence': ['X'], 'sampleSize': 2.5}");
		fails(ActionException.INVALID_ARGUMENTS, "evaluate", "{'target': 'L', 'evidence': ['X'], 'method': 'exact', 'seed': 3}");
		fails(ActionException.INVALID_ARGUMENTS, "evaluate", "{'target': 'L', 'evidence': ['X'], 'method': 'guess'}");
		fails(ActionException.UNKNOWN_NODE, "evaluate", "{'target': 'Nope', 'evidence': ['X']}");
	}

	/** The exact method would drop conditions (it compiles per configuration), so it refuses them (TL review). */
	@Test
	public void exactRefusesConditions() {
		ok("open_network", "{'path': '" + ASIA.getAbsolutePath() + "'}");
		fails(ActionException.INVALID_ARGUMENTS, "evaluate",
				"{'target': 'T', 'evidence': ['X'], 'method': 'exact', 'conditions': {'A': 'yes'}}");
		// without conditions it runs
		ok("evaluate", "{'target': 'T', 'evidence': ['X'], 'method': 'exact'}");
	}

	/** Conditions with probability 0 are refused up front, not answered with an internal error (TL review). */
	@Test
	public void refusesImpossibleConditions() {
		ok("open_network", "{'path': '" + ASIA.getAbsolutePath() + "'}");
		// E is "T or L", so E = no with T = yes is impossible
		fails(ActionException.IMPOSSIBLE_EVIDENCE, "evaluate",
				"{'target': 'L', 'evidence': ['X'], 'conditions': {'E': 'no', 'T': 'yes'}, 'sampleSize': 1000, 'seed': 1}");
		// and the session is left as it was
		ok("evaluate", "{'target': 'L', 'evidence': ['X'], 'conditions': {'E': 'yes'}, 'sampleSize': 1000, 'seed': 1}");
	}

	/** An evaluation that runs past the time limit stops with too_large. */
	@Test
	public void stopsAtTheTimeLimit() {
		ok("open_network", "{'path': '" + ASIA.getAbsolutePath() + "'}");
		Evaluate.timeLimitMillis = 1;
		ActionException e = fails(ActionException.TOO_LARGE, "evaluate",
				"{'target': 'L', 'evidence': ['A', 'S', 'X', 'D', 'B'], 'sampleSize': 1000000}");
		assertTrue(e.getMessage(), e.getMessage().contains("stopped"));
	}

	/** A node with these states and, for each state of its parents, a row of probabilities. */
	private void node(String name, String states, String rows, String... parents) {
		ok("add_node", "{'name': '" + name + "', 'states': " + states + "}");
		for (String parent : parents) {
			ok("add_edge", "{'from': '" + parent + "', 'to': '" + name + "'}");
		}
		ok("set_cpt", "{'node': '" + name + "', 'probabilities': " + rows + "}");
	}

	private static void assertMatrix(double[][] expected, JSONObject data, double delta) {
		for (int i = 0; i < expected.length; i++) {
			for (int j = 0; j < expected.length; j++) {
				assertEquals("CM " + i + "," + j, expected[i][j], data.getJSONArray("confusionMatrix").getJSONArray(i).getDouble(j), delta);
			}
		}
	}

	/**
	 * A target state that can't happen (#3803): the exact method used to end in an internal error, and
	 * the sample counted the state as never recognised. By hand: P(x | b1) = 0.4 / 0.55 and
	 * P(x | b2) = 0.1 / 0.45, so CM[x][x] = 0.8 * 0.4 / 0.55 + 0.2 * 0.1 / 0.45, and y gives the same.
	 */
	@Test
	public void leavesOutAStateThatCannotHappen() {
		ok("new_network", "{'name': 'n'}");
		node("A", "['x', 'y', 'z']", "[[0.5, 0.5, 0]]");
		node("B", "['b1', 'b2']", "[[0.8, 0.2], [0.3, 0.7], [0.6, 0.4]]", "A");
		double right = 0.8 * 0.4 / 0.55 + 0.2 * 0.1 / 0.45;
		double[][] matrix = { { right, 1 - right, 0 }, { 1 - right, right, 0 }, { 0, 0, 0 } };
		String asked = "{'target': 'A', 'evidence': ['B'], ";

		JSONObject exact = ok("evaluate", asked + "'method': 'exact'}");
		assertMatrix(matrix, exact, 1e-6);
		assertEquals(right, exact.getDouble("pcc"), 1e-6);
		JSONObject row = exact.getJSONArray("evidence").getJSONObject(0);
		assertEquals(right, row.getDouble("individualPcc"), 1e-6);
		assertEquals(0.5, row.getDouble("marginalPcc"), 1e-6); // without B it's a guess between two states, not three
		assertEquals(right - 0.5, row.getDouble("marginalImprovement"), 1e-6);
		assertEquals(Arrays.asList("z"), toList(exact.getJSONArray("impossibleStates")));

		JSONObject sample = ok("evaluate", asked + "'sampleSize': 20000, 'seed': 3}");
		assertMatrix(matrix, sample, 0.01);
		assertEquals(right, sample.getDouble("pcc"), 4 * sample.getDouble("standardError")); // a number, where it was null
		assertEquals(0.5, sample.getJSONArray("evidence").getJSONObject(0).getDouble("marginalPcc"), 1e-6);
		assertEquals(Arrays.asList("z"), toList(sample.getJSONArray("impossibleStates")));
		assertEquals(0, sample.getJSONArray("unsampledStates").length());
	}

	/** Only one state is possible: it's always recognised, with or without evidence. */
	@Test
	public void oneStateThatCanHappen() {
		ok("new_network", "{'name': 'n'}");
		node("A", "['x', 'y', 'z']", "[[0, 1, 0]]");
		node("B", "['b1', 'b2']", "[[0.8, 0.2], [0.3, 0.7], [0.6, 0.4]]", "A");
		for (String method : new String[] { "'method': 'exact'", "'sampleSize': 1000, 'seed': 3" }) {
			JSONObject data = ok("evaluate", "{'target': 'A', 'evidence': ['B'], " + method + "}");
			assertEquals(method, 1, data.getDouble("pcc"), 1e-6);
			assertMatrix(new double[][] { { 0, 0, 0 }, { 0, 1, 0 }, { 0, 0, 0 } }, data, 1e-6);
			assertEquals(method, 0, data.getJSONArray("evidence").getJSONObject(0).getDouble("marginalImprovement"), 1e-6);
			assertEquals(method, Arrays.asList("x", "z"), toList(data.getJSONArray("impossibleStates")));
		}
	}

	/** A condition rules z out; without it, z can happen and counts. */
	@Test
	public void aConditionMakesAStateImpossible() {
		ok("new_network", "{'name': 'n'}");
		node("C", "['c1', 'c2']", "[[0.5, 0.5]]");
		node("A", "['x', 'y', 'z']", "[[0.5, 0.5, 0], [0.2, 0.2, 0.6]]", "C");
		node("B", "['b1', 'b2']", "[[0.8, 0.2], [0.3, 0.7], [0.6, 0.4]]", "A");
		String asked = "{'target': 'A', 'evidence': ['B'], 'sampleSize': 20000, 'seed': 3";
		JSONObject data = ok("evaluate", asked + ", 'conditions': {'C': 'c1'}}");
		assertEquals(Arrays.asList("z"), toList(data.getJSONArray("impossibleStates")));
		assertEquals(0, data.getJSONArray("unsampledStates").length());
		assertEquals(0.8 * 0.4 / 0.55 + 0.2 * 0.1 / 0.45, data.getDouble("pcc"), 4 * data.getDouble("standardError"));

		data = ok("evaluate", asked + "}");
		assertEquals(0, data.getJSONArray("impossibleStates").length());
		assertTrue(data.getJSONArray("confusionMatrix").getJSONArray(2).getDouble(2) > 0);
	}

	/** A state that can happen, but that the sample didn't meet, still counts as 0 and is named apart. */
	@Test
	public void aStateTheSampleMissedIsNotImpossible() {
		ok("new_network", "{'name': 'n'}");
		node("A", "['x', 'y', 'rare', 'never']", "[[0.5, 0.499999, 0.000001, 0]]");
		node("B", "['b1', 'b2']", "[[0.8, 0.2], [0.3, 0.7], [0.6, 0.4], [0.5, 0.5]]", "A");
		JSONObject data = ok("evaluate", "{'target': 'A', 'evidence': ['B'], 'sampleSize': 200, 'seed': 3}");
		assertEquals(Arrays.asList("rare"), toList(data.getJSONArray("unsampledStates")));
		assertEquals(Arrays.asList("never"), toList(data.getJSONArray("impossibleStates")));
		assertTrue(data.isNull("standardError"));
		JSONArray matrix = data.getJSONArray("confusionMatrix");
		assertEquals((matrix.getJSONArray(0).getDouble(0) + matrix.getJSONArray(1).getDouble(1)) / 3, data.getDouble("pcc"), 1e-6);
	}

	/** Where every state can happen, the numbers are those of the version before #3803, to the last digit. */
	@Test
	public void sameNumbersWhereEveryStateCanHappen() throws Exception {
		ExactEvaluation exact = new ExactEvaluation();
		quietly(exact, (ProbabilisticNetwork) new NetIO().load(ASIA), "B", "X", "D", "S");
		assertEquals(0.74617887f, exact.getEvidenceSetPCC(), 0);
		EvidenceEvaluation best = exact.getBestMarginalImprovement().get(0);
		assertEquals(0.5454545f, best.getMarginalPCC(), 0);
		assertEquals(0.7302178f, best.getIndividualPCC(), 0);
		FastLWApproximateEvaluation sample = new FastLWApproximateEvaluation(20000, 61L);
		quietly(sample, (ProbabilisticNetwork) new NetIO().load(ASIA), "B", "X", "D", "S");
		assertEquals(0.74297345f, sample.getEvidenceSetPCC(), 0);
		assertEquals(0.0018027689f, sample.getError(), 0);
		assertTrue(exact.getImpossibleTargetStates().isEmpty() && sample.getImpossibleTargetStates().isEmpty());
	}

	private static void assertSameAsDesktop(IEvaluation desktop, JSONObject data, java.util.Map<String, Float> costs) throws Exception {
		float[][] cm = desktop.getEvidenceSetCM();
		JSONArray matrix = data.getJSONArray("confusionMatrix");
		assertEquals(cm.length, matrix.length());
		for (int i = 0; i < cm.length; i++) {
			for (int j = 0; j < cm[i].length; j++) {
				assertEquals("CM " + i + "," + j, NetworkSession.decimal(cm[i][j]),
						matrix.getJSONArray(i).getDouble(j), 0);
			}
		}
		assertEquals(NetworkSession.decimal(desktop.getEvidenceSetPCC()), data.getDouble("pcc"), 0);
		JSONArray rows = data.getJSONArray("evidence");
		List<EvidenceEvaluation> ranked = desktop.getBestMarginalImprovement();
		assertEquals(ranked.size(), rows.length());
		for (int i = 0; i < ranked.size(); i++) {
			EvidenceEvaluation expected = ranked.get(i);
			JSONObject row = rows.getJSONObject(i);
			assertEquals(expected.getName(), row.getString("node"));
			assertEquals(NetworkSession.decimal(expected.getMarginalPCC()), row.getDouble("marginalPcc"), 0);
			assertEquals(NetworkSession.decimal(expected.getMarginalImprovement()), row.getDouble("marginalImprovement"), 0);
			assertEquals(NetworkSession.decimal(expected.getIndividualPCC()), row.getDouble("individualPcc"), 0);
			float cost = costs.containsKey(expected.getName()) ? costs.get(expected.getName()) : 0f;
			assertEquals(cost, row.getDouble("cost"), 0);
			assertEquals(NetworkSession.decimal(cost / (expected.getIndividualPCC() * 100)), row.getDouble("costRate"), 0);
		}
	}

	private static void quietly(IEvaluation evaluation, ProbabilisticNetwork net, String target, String... evidence)
			throws Exception {
		PrintStream out = System.out;
		System.setOut(new PrintStream(OutputStream.nullOutputStream()));
		try {
			evaluation.evaluate(net, new ArrayList<String>(Arrays.asList(target)),
					new ArrayList<String>(Arrays.asList(evidence)), false);
		} finally {
			System.setOut(out);
		}
	}

	private static java.util.Map<String, Float> costs(Object... pairs) {
		java.util.Map<String, Float> ret = new java.util.HashMap<String, Float>();
		for (int i = 0; i < pairs.length; i += 2) {
			ret.put((String) pairs[i], (Float) pairs[i + 1]);
		}
		return ret;
	}

	private static List<Object> toList(JSONArray array) {
		return array.toList();
	}
}
