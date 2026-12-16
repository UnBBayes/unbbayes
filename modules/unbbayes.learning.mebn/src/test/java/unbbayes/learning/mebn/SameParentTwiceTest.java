package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * #2086: two features of one family that reach the SAME parent instance by different paths (the SSBN has one parent node, the
 * learner's table is indexed by both features). Z (hidden) is on P; the child Y on C reads Z through f and through g, both of
 * which point from c1 to p1.
 */
public class SameParentTwiceTest {

	static String theory() {
		String path = "[{\"fk\":\"%s\",\"fwd\":true}]";
		return "{\"format\":\"mebn-learning-theory/1\",\"schema\":{\"types\":[\"P\",\"C\"],\"fks\":[{\"name\":\"f\",\"src\":\"C\",\"dst\":\"P\"},{\"name\":\"g\",\"src\":\"C\",\"dst\":\"P\"}],"
				+ "\"attrs\":[{\"name\":\"Z\",\"etype\":\"P\",\"r\":2},{\"name\":\"Y\",\"etype\":\"C\",\"r\":2}],\"subs\":{},\"order\":[\"Z\",\"Y\"]},"
				+ "\"families\":{\"Z\":{\"entity_type\":\"P\",\"states\":2,\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,\"table\":[[0.4,0.6]]}},"
				+ "\"Y\":{\"entity_type\":\"C\",\"states\":2,\"arcs\":[{},{}],\"map\":{\"features\":["
				+ "{\"path\":" + String.format(path, "f") + ",\"attr\":\"Z\",\"agg\":[\"VALUE\"]},"
				+ "{\"path\":" + String.format(path, "g") + ",\"attr\":\"Z\",\"agg\":[\"VALUE\"]}],"
				+ "\"gate\":null,\"table\":[[0.9,0.1],[0.5,0.5],[0.5,0.5],[0.2,0.8]]}}}}";
	}

	static JSONObject findings() throws Exception {
		JSONObject fx = new JSONObject();
		fx.put("entities", new JSONObject().put("P", new JSONArray().put("p1")).put("C", new JSONArray().put("c1")));
		fx.put("relations", new JSONObject().put("f", new JSONArray().put(new JSONArray().put("c1").put("p1")))
				.put("g", new JSONArray().put(new JSONArray().put("c1").put("p1"))));
		fx.put("subclasses", new JSONObject());
		fx.put("states", new JSONObject().put("values", new JSONObject()));
		return fx;
	}

	@Test
	public void twoFeaturesOnTheSameHiddenInstanceAreIndexedTogether() throws Exception {
		JSONObject fx = findings();
		TheoryExporter ex = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = ex.export(new JSONObject(theory()), "S");
		Findings.load(mebn, fx, new ArrayList<String>());
		double[] got = RoundTrip.query(mebn, ex, "Y", "c1").marginals;
		// Z = 0 (0.4): row (0,0) = [0.9, 0.1]; Z = 1 (0.6): row (1,1) = [0.2, 0.8]
		assertEquals(0.4 * 0.9 + 0.6 * 0.2, got[0], 1e-6);
		assertEquals(0.4 * 0.1 + 0.6 * 0.8, got[1], 1e-6);
	}

	/** The copy node is deterministic, and the export says it added it. */
	@Test
	public void theCopyIsReportedAsAddedByTheExporter() throws Exception {
		TheoryExporter ex = new TheoryExporter();
		ex.export(new JSONObject(theory()), "S");
		boolean found = false;
		for (String note : ex.getAddedByExporter()) {
			found |= note.startsWith("Y_v1:") && note.contains("#2086");
		}
		assertTrue(ex.getAddedByExporter().toString(), found);
	}
}
