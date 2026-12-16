package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * #2118, interim: a relation finding that is left out is read by UnBBayes as UNKNOWN (open world), while the learner never has a null key. The
 * query must say so, and a complete case must not warn. (The closed-world reading itself is the rest of #2118.)
 */
public class NullForeignKeyTest {

	private static JSONObject read(String name) throws Exception {
		try (InputStream in = NullForeignKeyTest.class.getResourceAsStream("/same-parent/" + name)) {
			return new JSONObject(new String(in.readAllBytes(), StandardCharsets.UTF_8));
		}
	}

	private RoundTrip.Result run(JSONObject theory, JSONObject fx) throws Exception {
		JSONObject query = fx.getJSONArray("queries").getJSONObject(0);
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(theory, "S");
		Findings.load(mebn, fx, new ArrayList<String>());
		JSONArray ev = query.getJSONArray("evidence");
		for (int e = 0; e < ev.length(); e++) {
			JSONObject o = ev.getJSONObject(e);
			Findings.observe(mebn, o.getString("attr"), o.getString("entity"), o.getInt("state"));
		}
		return RoundTrip.query(mebn, exporter, query.getString("attr"), query.getString("entity"));
	}

	@Test
	public void aCompleteCaseHasNoRelationWarning() throws Exception {
		for (String w : run(read("theory.json"), read("case.json")).warnings) {
			assertTrue(w, !w.startsWith("the relation "));
		}
	}

	@Test
	public void aMissingRelationFindingIsWarnedAboutAndChangesTheAnswer() throws Exception {
		JSONObject theory = read("theory.json");
		RoundTrip.Result full = run(theory, read("case.json"));
		JSONObject fx = read("case.json");
		// T3x8 is the queried entity of the first query: its f2 and f4 findings go away (a null key in a world the learner could not have)
		for (String fk : new String[] { "f2", "f4" }) {
			JSONArray kept = new JSONArray();
			JSONArray pairs = fx.getJSONObject("relations").getJSONArray(fk);
			for (int i = 0; i < pairs.length(); i++) {
				if (!pairs.getJSONArray(i).getString(0).equals("T3x8")) {
					kept.put(pairs.getJSONArray(i));
				}
			}
			fx.getJSONObject("relations").put(fk, kept);
		}
		RoundTrip.Result open = run(theory, fx);
		boolean f2 = false, f4 = false;
		for (String w : open.warnings) {
			f2 |= w.startsWith("the relation f2(T3x8) has no finding");
			f4 |= w.startsWith("the relation f4(T3x8) has no finding");
		}
		assertTrue("warns about f2(T3x8): " + open.warnings, f2);
		assertTrue("warns about f4(T3x8): " + open.warnings, f4);
		boolean differs = false;
		for (int i = 0; i < full.marginals.length; i++) {
			differs |= Math.abs(full.marginals[i] - open.marginals[i]) > 1e-6;
		}
		assertTrue("the open-world answer is not the learner's", differs);
		assertEquals(full.marginals.length, open.marginals.length);
	}

	@Test
	public void manyMissingRelationsAreListedUpToACapWithACount() throws Exception {
		JSONObject fx = read("case.json");
		int dropped = fx.getJSONObject("relations").getJSONArray("f2").length(); // every f2 finding goes
		fx.getJSONObject("relations").put("f2", new JSONArray());
		assertTrue(dropped > RoundTrip.MAX_RELATION_WARNINGS);
		int listed = 0;
		String tail = null;
		for (String w : run(read("theory.json"), fx).warnings) {
			if (w.startsWith("the relation ")) {
				listed++;
			} else if (w.startsWith("... and ")) {
				tail = w;
			}
		}
		assertEquals(RoundTrip.MAX_RELATION_WARNINGS, listed);
		assertTrue(String.valueOf(tail), tail != null && tail.startsWith("... and " + (dropped - RoundTrip.MAX_RELATION_WARNINGS) + " more relations"));
	}
}
