package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Random;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * #1759: an ANY over a to-many slot is a Boolean helper that reads a Boolean indicator of each related instance and has the chain option,
 * so that c related instances cost c nodes of two parents, not r^c cells. The answer is the learner's row (ANY true: 0.8, 0.2; false:
 * 0.3, 0.7) for every c, with the true instance in every position.
 */
public class AnyChainTest {

	static String theory(int r) {
		StringBuilder t = new StringBuilder("[");
		for (int i = 0; i < r; i++) {
			t.append(i > 0 ? "," : "").append(1.0 / r);
		}
		return "{\"format\":\"mebn-learning-theory/1\",\"schema\":{\"types\":[\"P\",\"C\"],\"fks\":[{\"name\":\"f\",\"src\":\"C\",\"dst\":\"P\"}],"
				+ "\"attrs\":[{\"name\":\"Cause\",\"etype\":\"C\",\"r\":" + r + "},{\"name\":\"Y\",\"etype\":\"P\",\"r\":2}],\"subs\":{},\"order\":[\"Cause\",\"Y\"]},"
				+ "\"families\":{\"Cause\":{\"entity_type\":\"C\",\"states\":" + r + ",\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,\"table\":[" + t + "]]}},"
				+ "\"Y\":{\"entity_type\":\"P\",\"states\":2,\"arcs\":[{}],\"map\":{\"features\":[{\"path\":[{\"fk\":\"f\",\"fwd\":false}],\"attr\":\"Cause\",\"agg\":[\"ANY\",1]}],"
				+ "\"gate\":null,\"table\":[[0.3,0.7],[0.8,0.2]]}}}}";
	}

	static JSONObject findings(int[] causes) throws Exception {
		JSONObject fx = new JSONObject();
		JSONArray cs = new JSONArray(), pairs = new JSONArray(), values = new JSONArray();
		for (int i = 0; i < causes.length; i++) {
			cs.put("c" + i);
			pairs.put(new JSONArray().put("c" + i).put("p1"));
			values.put(causes[i]);
		}
		fx.put("entities", new JSONObject().put("P", new JSONArray().put("p1")).put("C", cs));
		fx.put("relations", new JSONObject().put("f", pairs));
		fx.put("subclasses", new JSONObject());
		fx.put("states", new JSONObject().put("values", new JSONObject().put("Cause", values)));
		return fx;
	}

	static double[] query(int r, int[] causes, boolean chain) throws Exception {
		TheoryExporter ex = new TheoryExporter();
		ex.setAnyChain(chain);
		MultiEntityBayesianNetwork mebn = ex.export(new JSONObject(theory(r)), "S");
		Findings.load(mebn, findings(causes), Arrays.asList("Cause"));
		return RoundTrip.query(mebn, ex, "Y", "p1").marginals;
	}

	@Test
	public void theChainGivesTheLearnersRowWhereverTheTrueInstanceIs() throws Exception {
		for (int r : new int[] { 2, 3 }) {
			for (int c : new int[] { 0, 1, 2, 3, 4, 5, 9 }) {
				for (int pos = -1; pos < c; pos++) {
					int[] causes = new int[c];
					if (pos >= 0) {
						causes[pos] = 1;
					}
					double[] got = query(r, causes, true);
					double[] want = pos >= 0 ? new double[] { 0.8, 0.2 } : new double[] { 0.3, 0.7 };
					assertEquals("r=" + r + " c=" + c + " true at " + pos, want[0], got[0], 1e-6);
					assertEquals("r=" + r + " c=" + c + " true at " + pos, want[1], got[1], 1e-6);
				}
			}
		}
	}

	@Test
	public void aHundredRelatedInstancesBuildAndAgreeWithTheDirectRowAtSmallC() throws Exception {
		Random rnd = new Random(1759);
		for (int c : new int[] { 40, 100 }) {
			int[] causes = new int[c];
			boolean any = false;
			for (int i = 0; i < c; i++) {
				causes[i] = rnd.nextInt(5) == 0 ? 1 : 0;
				any |= causes[i] == 1;
			}
			double[] got = query(2, causes, true);
			assertEquals("c=" + c, any ? 0.8 : 0.3, got[0], 1e-6);
		}
		// the same slot with a state other than the tested one is false
		assertTrue(query(3, new int[] { 2, 2, 2, 0, 0, 2 }, true)[0] > 0.29);
	}
}
