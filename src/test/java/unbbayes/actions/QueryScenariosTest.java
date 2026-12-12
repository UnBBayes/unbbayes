package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.io.CSVMultiEvidenceIO;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;

/** Tests of query_scenarios (issue #962), against the desktop's CSV multi-evidence path. */
public class QueryScenariosTest extends ActionTestSupport {

	private static final File ASIA = new File("examples/bn/net/asia.net");
	private static final File CSV = new File("src/test/resources/testCases/asia-scenarios.csv");

	/**
	 * Each row of a CSV of Asia cases gives, bit for bit, what the desktop gives: the rows read by
	 * CSVMultiEvidenceIO, each entered alone with addFinding and propagated.
	 */
	@Test
	public void matchesTheDesktopOnAsiaCases() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(ASIA);
		CSVMultiEvidenceIO io = new CSVMultiEvidenceIO();
		io.loadEvidences(CSV, net);
		List<Map<String, Integer>> rows = io.getLastEvidencesRead();
		assertEquals(6, rows.size());

		ok("open_network", "{'path': '" + ASIA.getAbsolutePath() + "'}");
		JSONArray scenarios = new JSONArray();
		for (Map<String, Integer> row : rows) {
			JSONObject findings = new JSONObject();
			for (Map.Entry<String, Integer> e : row.entrySet()) {
				findings.put(e.getKey(), net.getNode(e.getKey()).getStateAt(e.getValue()));
			}
			scenarios.put(findings);
		}
		JSONObject data = ok("query_scenarios", new JSONObject().put("scenarios", scenarios).toString());
		JSONArray results = data.getJSONArray("scenarios");
		assertEquals(rows.size(), results.length());

		JunctionTreeAlgorithm desktop = new JunctionTreeAlgorithm(net);
		desktop.run();
		for (int r = 0; r < rows.size(); r++) {
			desktop.reset();
			for (Map.Entry<String, Integer> e : rows.get(r).entrySet()) {
				((TreeVariable) net.getNode(e.getKey())).addFinding(e.getValue());
			}
			desktop.propagate();
			JSONArray posteriors = results.getJSONObject(r).getJSONArray("posteriors");
			for (int p = 0; p < posteriors.length(); p++) {
				JSONObject posterior = posteriors.getJSONObject(p);
				TreeVariable node = (TreeVariable) net.getNode(posterior.getString("node"));
				for (int s = 0; s < node.getStatesSize(); s++) {
					assertEquals("row " + r + " " + node.getName(),
							NetworkSession.decimal(node.getMarginalAt(s)),
							posterior.getJSONArray("probabilities").getDouble(s), 0);
				}
			}
		}
	}

	/** The session's evidence is left out of each scenario and stays as it was. */
	@Test
	public void leavesTheSessionEvidenceAlone() {
		buildDiseaseTest();
		ok("set_evidence", "{'evidence': {'Test': 'positive'}}");
		JSONObject data = ok("query_scenarios", "{'scenarios': [{}, {'Test': 'negative'}], 'targets': ['Disease']}");
		JSONArray results = data.getJSONArray("scenarios");
		assertEquals(0.01, results.getJSONObject(0).getJSONArray("posteriors").getJSONObject(0)
				.getJSONArray("probabilities").getDouble(0), 1e-6);
		assertEquals("Disease", data.getJSONArray("targets").getJSONObject(0).getString("node"));
		assertEquals("positive", ok("describe_network", null).getJSONObject("evidence").getString("Test"));
	}

	/** An impossible scenario gets an error entry; the others still run. Bad input fails the call. */
	@Test
	public void impossibleRowsAndBadInput() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Test', 'rows': ["
				+ "{'given': {'Disease': 'yes'}, 'probabilities': [1, 0]},"
				+ "{'given': {'Disease': 'no'}, 'probabilities': [0.05, 0.95]}]}");
		JSONObject data = ok("query_scenarios", "{'scenarios': [{'Disease': 'yes', 'Test': 'negative'}, {'Disease': 'yes'}]}");
		JSONArray results = data.getJSONArray("scenarios");
		assertTrue(results.getJSONObject(0).has("error"));
		assertTrue(results.getJSONObject(1).has("posteriors"));
		fails(ActionException.UNKNOWN_STATE, "query_scenarios", "{'scenarios': [{'Disease': 'maybe'}]}");
		fails(ActionException.INVALID_ARGUMENTS, "query_scenarios", "{'scenarios': [5]}");
		JSONArray many = new JSONArray();
		for (int i = 0; i <= QueryScenarios.MAX_SCENARIOS; i++) {
			many.put(new JSONObject());
		}
		fails(ActionException.TOO_LARGE, "query_scenarios", new JSONObject().put("scenarios", many).toString());
	}

}
