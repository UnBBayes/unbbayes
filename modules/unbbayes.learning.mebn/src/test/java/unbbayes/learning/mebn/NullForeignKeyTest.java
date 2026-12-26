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
 * A relation finding that is left out is read by UnBBayes as unknown, and the answer is the average over the entities that it could be (#4173),
 * while the learner never has a null key. The query must say so, and a complete case must not warn (#2118).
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
		JSONObject fx = read("case.json");
		// A10(T3x8) reads A0 over f4 and f3, so T0x0 and T0x1 get two values
		JSONArray evidence = fx.getJSONArray("queries").getJSONObject(0).getJSONArray("evidence");
		for (int e = 0; e < evidence.length(); e++) {
			if (evidence.getJSONObject(e).getString("entity").equals("T0x1")) {
				evidence.getJSONObject(e).put("state", 2);
			}
		}
		RoundTrip.Result full = run(theory, fx);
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
		// By hand: every f2 and f4 that T3x8 could have counts as much as it explains the finding A13(T3x8) = 0. A13 reads A0 over f2.f0 (a) and f4.f1 (b)
		JSONArray a10 = theory.getJSONObject("families").getJSONObject("A10").getJSONObject("map").getJSONArray("table");
		JSONArray a13 = theory.getJSONObject("families").getJSONObject("A13").getJSONObject("map").getJSONArray("table");
		int[] a = { 1, 2, 2, 2 }; // A0 for T1x0 to T1x3
		int[] b = { 1, 1, 2, 2, 1, 1, 2, 1 }; // A0 over f1 for T2x0 to T2x7
		int[] row = { 1, 1, 1, 1, 2, 1, 1, 1 }; // A0 over f3, which A10 reads
		double[] sums = new double[open.marginals.length];
		double all = 0;
		for (int i = 0; i < a.length; i++) {
			for (int j = 0; j < b.length; j++) {
				double weight = a13.getJSONArray(4 * a[i] + b[j]).getDouble(0);
				all += weight;
				for (int s = 0; s < sums.length; s++) {
					sums[s] += weight * a10.getJSONArray(row[j]).getDouble(s);
				}
			}
		}
		for (int s = 0; s < sums.length; s++) {
			assertEquals("by hand, state " + s, sums[s] / all, open.marginals[s], 1e-6);
		}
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
