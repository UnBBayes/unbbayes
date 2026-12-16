package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * #2086 on a real case: a case of the H9 development set (theory h9-01 learned on G-main/200, a world, five queries with hidden causes and a
 * descendant) in which a family reads one attribute through two features that reach the same hidden parent. The exported network gives the
 * learner's ground network's posteriors (exact variable elimination in Python, stored in the case) at the bar of H9, 1e-6.
 */
public class SameParentCaseTest {

	private static JSONObject read(String name) throws Exception {
		try (InputStream in = SameParentCaseTest.class.getResourceAsStream("/same-parent/" + name)) {
			return new JSONObject(new String(in.readAllBytes(), StandardCharsets.UTF_8));
		}
	}

	@Test
	public void theCopyNodeIsExactOnACaseWithTheStructure() throws Exception {
		JSONObject theory = read("theory.json");
		JSONObject fx = read("case.json");
		JSONArray queries = fx.getJSONArray("queries");
		double worst = 0;
		for (int q = 0; q < queries.length(); q++) {
			JSONObject query = queries.getJSONObject(q);
			TheoryExporter exporter = new TheoryExporter();
			MultiEntityBayesianNetwork mebn = exporter.export(theory, "S");
			Findings.load(mebn, fx, new ArrayList<String>());
			JSONArray ev = query.getJSONArray("evidence");
			for (int e = 0; e < ev.length(); e++) {
				JSONObject o = ev.getJSONObject(e);
				Findings.observe(mebn, o.getString("attr"), o.getString("entity"), o.getInt("state"));
			}
			double[] got = RoundTrip.query(mebn, exporter, query.getString("attr"), query.getString("entity")).marginals;
			for (int i = 0; i < got.length; i++) {
				double d = Math.abs(query.getJSONArray("expected").getDouble(i) - got[i]);
				worst = Math.max(worst, d);
				assertEquals(query.getString("attr") + "(" + query.getString("entity") + ") state " + i,
						query.getJSONArray("expected").getDouble(i), got[i], 1e-6);
			}
		}
		System.out.println("SAMEPARENT worst difference " + worst);
	}
}
