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
