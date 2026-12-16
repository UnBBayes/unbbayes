package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assume.assumeNotNull;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * #2186: H9 sizes a query (the sizes pass behind {@code --cliques-only} and {@code h9 --cap}) and runs it through separate paths. On a query whose first-order largest
 * clique is above 2^20 cells (the threshold of #2151's seeded min-fill restarts) both paths must report the same restart outcome: the same first-order and kept largest
 * clique, the same number of restarts run, the same chosen restart and the same {@code safety_net_fired}. It skips on a core without #2151 (no triangulation report).
 */
public class RestartOutcomeTest {

	private static final int SIDE = 6, STATES = 8;

	/**
	 * A SIDE x SIDE grid of attributes of one entity, each with STATES states and the attributes above it and to its left as VALUE parents: a small table per node, and a
	 * moral graph whose treewidth makes the first-order largest clique STATES^(SIDE+2) = 16,777,216 cells, above 2^20 = 1,048,576.
	 */
	private static JSONObject theory() throws Exception {
		StringBuilder attrs = new StringBuilder(), order = new StringBuilder(), families = new StringBuilder();
		for (int i = 0; i < SIDE; i++) {
			for (int j = 0; j < SIDE; j++) {
				String name = "G" + i + j;
				java.util.List<String> parents = new java.util.ArrayList<String>();
				if (i > 0) {
					parents.add("G" + (i - 1) + j);
				}
				if (j > 0) {
					parents.add("G" + i + (j - 1));
				}
				attrs.append(attrs.length() == 0 ? "" : ",").append("{\"name\":\"").append(name).append("\",\"etype\":\"C\",\"r\":").append(STATES).append("}");
				order.append(order.length() == 0 ? "" : ",").append("\"").append(name).append("\"");
				int rows = 1;
				StringBuilder features = new StringBuilder(), arcs = new StringBuilder();
				for (String parent : parents) {
					rows *= STATES;
					features.append(features.length() == 0 ? "" : ",").append("{\"path\":[],\"attr\":\"").append(parent).append("\",\"agg\":[\"VALUE\"]}");
					arcs.append(arcs.length() == 0 ? "" : ",").append("{}");
				}
				StringBuilder table = new StringBuilder("[");
				for (int row = 0; row < rows; row++) {
					table.append(row == 0 ? "" : ",").append("[");
					for (int k = 0; k < STATES; k++) {
						table.append(k == 0 ? "" : ",").append(k == row % STATES ? 0.65 : 0.05);
					}
					table.append("]");
				}
				table.append("]");
				families.append(families.length() == 0 ? "" : ",").append("\"").append(name).append("\":{\"entity_type\":\"C\",\"states\":").append(STATES).append(",\"arcs\":[")
						.append(arcs).append("],\"map\":{\"features\":[").append(features).append("],\"gate\":null,\"table\":").append(table).append("}}");
			}
		}
		return new JSONObject("{\"format\":\"mebn-learning-theory/1\",\"schema\":{\"types\":[\"C\"],\"fks\":[],\"attrs\":[" + attrs + "],\"subs\":{},\"order\":[" + order
				+ "]},\"families\":{" + families + "}}");
	}

	private static MultiEntityBayesianNetwork mebn(TheoryExporter exporter) throws Exception {
		MultiEntityBayesianNetwork mebn = exporter.export(theory(), "R");
		JSONObject fx = new JSONObject();
		fx.put("entities", new JSONObject().put("C", new JSONArray().put("c0")));
		fx.put("relations", new JSONObject());
		fx.put("subclasses", new JSONObject());
		fx.put("states", new JSONObject().put("values", new JSONObject()));
		Findings.load(mebn, fx, new java.util.ArrayList<String>());
		return mebn;
	}

	@Test
	public void sizingAndRunningReportTheSameRestartOutcomeAbove2To20() throws Exception {
		RoundTrip.lastTriangulation = null;
		TheoryExporter sizing = new TheoryExporter();
		long cells = RoundTrip.largestCliqueBeforeInference(mebn(sizing), sizing, "G55", "c0");
		JSONObject sized = RoundTrip.lastTriangulation;
		assumeNotNull(sized); // a core without #2151 has no triangulation report
		assertTrue("the first-order largest clique must be above 2^20 cells, it is " + sized.getLong("first_largest_clique_cells"),
				sized.getLong("first_largest_clique_cells") > 1L << 20);

		RoundTrip.lastTriangulation = null;
		TheoryExporter running = new TheoryExporter();
		RoundTrip.Result result = RoundTrip.query(mebn(running), running, "G55", "c0");
		JSONObject ran = RoundTrip.lastTriangulation;
		assertNotNull("the sizing path reported a triangulation, so the running path must too", ran);

		assertTrue("restarts must have run on both paths (first-order clique above 2^20), sized " + sized.getInt("restarts_run") + ", ran " + ran.getInt("restarts_run"),
				sized.getInt("restarts_run") > 0 && ran.getInt("restarts_run") > 0);
		for (String key : new String[] { "first_largest_clique_cells", "chosen_largest_clique_cells", "restarts_run", "chosen_restart", "safety_net_fired" }) {
			assertEquals(key + " of the sizing path and of the running path", sized.get(key), ran.get(key));
		}
		assertEquals("the size the sizing path reports is the largest clique of the kept order", sized.getLong("chosen_largest_clique_cells"), cells);
		assertEquals("the queried node answers a distribution", 1.0, java.util.Arrays.stream(result.marginals).sum(), 1e-6);
	}
}
