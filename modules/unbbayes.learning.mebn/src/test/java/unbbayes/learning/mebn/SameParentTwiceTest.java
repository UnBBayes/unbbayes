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
		return findings(true);
	}

	/** @param withG false: c1 has no g relation (a nullable foreign key), so the second feature's path is empty */
	static JSONObject findings(boolean withG) throws Exception {
		JSONObject fx = new JSONObject();
		fx.put("entities", new JSONObject().put("P", new JSONArray().put("p1")).put("C", new JSONArray().put("c1")));
		fx.put("relations", new JSONObject().put("f", new JSONArray().put(new JSONArray().put("c1").put("p1")))
				.put("g", withG ? new JSONArray().put(new JSONArray().put("c1").put("p1")) : new JSONArray()));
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

	/**
	 * #2090: the copy's default distribution (its last block, which UnBBayes uses when the path context fails) is state 0, because the learner
	 * reads state 0 for a VALUE on an empty slot; the tests run from the last state down to state 1. The theory has 3 states for Z here.
	 */
	@Test
	public void theCopyFallsBackToStateZero() throws Exception {
		String t = theory().replace("\"r\":2},{\"name\":\"Y\"", "\"r\":3},{\"name\":\"Y\"")
				.replace("\"Z\":{\"entity_type\":\"P\",\"states\":2,\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,\"table\":[[0.4,0.6]]}}",
						"\"Z\":{\"entity_type\":\"P\",\"states\":3,\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,\"table\":[[0.2,0.3,0.5]]}}")
				.replace("\"table\":[[0.9,0.1],[0.5,0.5],[0.5,0.5],[0.2,0.8]]",
						"\"table\":[[0.9,0.1],[0.8,0.2],[0.7,0.3],[0.6,0.4],[0.5,0.5],[0.4,0.6],[0.3,0.7],[0.2,0.8],[0.1,0.9]]");
		TheoryExporter ex = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = ex.export(new JSONObject(t), "S");
		String script = mebn.getDomainResidentNode("Y_v1").getTableFunction();
		int first = script.indexOf("if any");
		int last = script.lastIndexOf("else");
		assertTrue(script, first >= 0 && last > first);
		String tail = script.substring(last);
		// the last block is the row of state 0: the copy is s0 with probability 1
		assertTrue(tail, tail.matches("(?s)else\\s*\\[\\s*Y_v1_s0\\s*=\\s*1(\\.0*)?\\b.*"));
	}

	/**
	 * Marker for the engine bug behind #2086, which is fixed in the core source (#2093) but not in the released core 4.49.0 that the 0.2.0 bridge jar
	 * is built on (#2100). Without the copy node the engine gives either the old wrong row [0.32, 0.68] (4.49.0) or the learner's [0.48, 0.52] (a core
	 * with #2093); anything else is a new bug. The copy stays the default export until the pin moves to a release with the fix; the day the module
	 * builds on such a release and this test reports the fixed row, remove the copy node (and this test) (#2120).
	 */
	@Test
	public void withoutTheCopyTheEngineGivesTheOldRowOrTheLearnersRow() throws Exception {
		TheoryExporter ex = new TheoryExporter();
		ex.copyForSameParent = false;
		MultiEntityBayesianNetwork mebn = ex.export(new JSONObject(theory()), "S");
		Findings.load(mebn, findings(), new ArrayList<String>());
		double[] got = RoundTrip.query(mebn, ex, "Y", "c1").marginals;
		double old = 0.4 * 0.5 + 0.6 * 0.2; // the engine bug of #2086
		double fixed = 0.4 * 0.9 + 0.6 * 0.2; // the learner's row
		boolean isOld = Math.abs(got[0] - old) < 1e-6;
		boolean isFixed = Math.abs(got[0] - fixed) < 1e-6;
		assertTrue("neither the old engine's " + old + " nor the learner's " + fixed + ": " + got[0], isOld || isFixed);
		assertEquals(1.0, got[0] + got[1], 1e-6);
		System.out.println("SAMEPARENT engine without the copy: " + (isFixed ? "fixed (#2093 is in this core)" : "old row (#2086 still in this core)"));
	}

	/** #2090: the second feature is an ANY (state 1) over a to-one path, read through a copy. Same hidden parent, so the same answer as for VALUE. */
	@Test
	public void anAnyOverAToOnePathThroughACopyIsExact() throws Exception {
		TheoryExporter ex = new TheoryExporter();
		String t = theory().replace("{\"path\":[{\"fk\":\"g\",\"fwd\":true}],\"attr\":\"Z\",\"agg\":[\"VALUE\"]}",
				"{\"path\":[{\"fk\":\"g\",\"fwd\":true}],\"attr\":\"Z\",\"agg\":[\"ANY\",1]}");
		assertTrue("the theory has an ANY feature", t.contains("\"ANY\",1"));
		MultiEntityBayesianNetwork mebn = ex.export(new JSONObject(t), "S");
		Findings.load(mebn, findings(), new ArrayList<String>());
		double[] got = RoundTrip.query(mebn, ex, "Y", "c1").marginals;
		// rows (VALUE of f, ANY(g = 1)): Z = 0 -> (0, false) = [0.9, 0.1]; Z = 1 -> (1, true) = [0.2, 0.8]
		assertEquals(0.4 * 0.9 + 0.6 * 0.2, got[0], 1e-6);
		assertEquals(0.4 * 0.1 + 0.6 * 0.8, got[1], 1e-6);
	}
}
