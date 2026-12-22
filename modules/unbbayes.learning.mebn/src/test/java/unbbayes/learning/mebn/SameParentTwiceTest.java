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

	/** Whether the MEBN plug-in on the class path has the fix of #2086 (#2093), which added {@code SSBNNode.getAllArgumentsForMFrag}. */
	static boolean engineHasTheFixOf2086() {
		try {
			unbbayes.prs.mebn.ssbn.SSBNNode.class.getMethod("getAllArgumentsForMFrag", unbbayes.prs.mebn.MFrag.class);
			return true;
		} catch (NoSuchMethodException e) {
			return false;
		}
	}

	/**
	 * Marker for the engine bug behind #2086, per class path. The fix (#2093) is in the MEBN plug-in (not the core). A build in the reactor (CI) has
	 * the plug-in's source and so the fix; a standalone build and the 0.2.0 bridge jar use the plug-in released as 1.20.20 (#2100), which does not,
	 * and the source and the release share that version number: so the test looks for the fix itself (the method #2093 added). Without the copy
	 * node, a plug-in with the fix must give the learner's row [0.48, 0.52] (a regression of #2086 fails here), and one without it the old wrong
	 * row [0.32, 0.68]. The copy node and this test go when the plug-in moves to 1.21.0, the first release with the fix: change the module POM and
	 * MEBN_PLUGIN_VERSION in python/mebn-learning/bridge/build_bridge.py together (#2120).
	 */
	@Test
	public void withoutTheCopyTheEngineGivesTheRowOfItsVersion() throws Exception {
		TheoryExporter ex = new TheoryExporter();
		ex.copyForSameParent = false;
		MultiEntityBayesianNetwork mebn = ex.export(new JSONObject(theory()), "S");
		Findings.load(mebn, findings(), new ArrayList<String>());
		double[] got = RoundTrip.query(mebn, ex, "Y", "c1").marginals;
		if (engineHasTheFixOf2086()) {
			assertEquals("a MEBN plug-in with the fix of #2086 must give the learner's row: #2086 is back", 0.4 * 0.9 + 0.6 * 0.2, got[0], 1e-6);
			assertEquals(0.4 * 0.1 + 0.6 * 0.8, got[1], 1e-6);
		} else {
			assertEquals("remove the copy when the plug-in moves to 1.21.0, which has #2093 (the released 1.20.20's row)", 0.4 * 0.5 + 0.6 * 0.2, got[0],
					1e-6);
		}
		System.out.println("SAMEPARENT engine without the copy: " + (engineHasTheFixOf2086() ? "MEBN plug-in has the fix of #2086 (#2093)" : "MEBN plug-in is the old one, #2086 still in it"));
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
