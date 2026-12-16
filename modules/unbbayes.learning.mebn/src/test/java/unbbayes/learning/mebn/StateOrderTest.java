package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * #2182: UnBBayes lists a categorical node's states sorted by name, so a node with 13 states lists S_s0 S_s1 S_s10 S_s11 S_s12 S_s2 ... S_s9. The exporter used to read a
 * state by its position in that list, which is the learner's state k only below 11 states. With 13 states used as a VALUE parent, as an ANY(11) parent and as the node
 * queried, the exported network must give the learner's numbers, computed here by hand, at the bar of H9 (1e-6).
 */
public class StateOrderTest {

	private static final int R = 13;

	private static double[] marginal(double scale) {
		double[] p = new double[R];
		double sum = 0;
		for (int k = 0; k < R; k++) {
			p[k] = 1 + k * scale;
			sum += p[k];
		}
		for (int k = 0; k < R; k++) {
			p[k] /= sum;
		}
		return p;
	}

	private static double a(int k) {
		return (k + 1) / 20.0;
	}

	private static String row(double[] p) {
		StringBuilder sb = new StringBuilder("[");
		for (int k = 0; k < p.length; k++) {
			sb.append(k == 0 ? "" : ",").append(p[k]);
		}
		return sb.append("]").toString();
	}

	/** S on P (13 states); T on C (13 states); Y on C reads S through the foreign key (VALUE); Z on P reads T over the children (ANY of state 11). */
	private static JSONObject theory() throws Exception {
		StringBuilder yTable = new StringBuilder("[");
		for (int k = 0; k < R; k++) {
			yTable.append(k == 0 ? "" : ",").append("[").append(1 - a(k)).append(",").append(a(k)).append("]");
		}
		yTable.append("]");
		return new JSONObject("{\"format\":\"mebn-learning-theory/1\","
				+ "\"schema\":{\"types\":[\"P\",\"C\"],\"fks\":[{\"name\":\"fa\",\"src\":\"C\",\"dst\":\"P\"}],"
				+ "\"attrs\":[{\"name\":\"S\",\"etype\":\"P\",\"r\":13},{\"name\":\"T\",\"etype\":\"C\",\"r\":13},{\"name\":\"Y\",\"etype\":\"C\",\"r\":2},{\"name\":\"Z\",\"etype\":\"P\",\"r\":2}],"
				+ "\"subs\":{},\"order\":[\"S\",\"T\",\"Y\",\"Z\"]},\"families\":{"
				+ "\"S\":{\"entity_type\":\"P\",\"states\":13,\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,\"table\":[" + row(marginal(1)) + "]}},"
				+ "\"T\":{\"entity_type\":\"C\",\"states\":13,\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,\"table\":[" + row(marginal(2)) + "]}},"
				+ "\"Y\":{\"entity_type\":\"C\",\"states\":2,\"arcs\":[{}],\"map\":{\"features\":[{\"path\":[{\"fk\":\"fa\",\"fwd\":true}],\"attr\":\"S\",\"agg\":[\"VALUE\"]}],\"gate\":null,\"table\":"
				+ yTable + "}},"
				+ "\"Z\":{\"entity_type\":\"P\",\"states\":2,\"arcs\":[{}],\"map\":{\"features\":[{\"path\":[{\"fk\":\"fa\",\"fwd\":false}],\"attr\":\"T\",\"agg\":[\"ANY\",11]}],\"gate\":null,"
				+ "\"table\":[[0.9,0.1],[0.2,0.8]]}}}}");
	}

	private static JSONObject world() throws Exception {
		JSONObject fx = new JSONObject();
		fx.put("entities", new JSONObject().put("P", new JSONArray().put("p0")).put("C", new JSONArray().put("c0").put("c1")));
		fx.put("relations", new JSONObject().put("fa", new JSONArray().put(new JSONArray().put("c0").put("p0")).put(new JSONArray().put("c1").put("p0"))));
		fx.put("subclasses", new JSONObject());
		fx.put("states", new JSONObject().put("values", new JSONObject()));
		return fx;
	}

	private static double[] answer(String attr, String entity, String[][] observed) throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(theory(), "O");
		Findings.load(mebn, world(), new ArrayList<String>());
		for (String[] o : observed) {
			Findings.observe(mebn, o[0], o[1], Integer.parseInt(o[2]));
		}
		return RoundTrip.query(mebn, exporter, attr, entity).marginals;
	}

	@Test
	public void aValueParentOfThirteenStatesIsReadByItsLearnerIndex() throws Exception {
		for (int k : new int[] { 0, 2, 10, 11, 12 }) {
			double[] got = answer("Y", "c0", new String[][] { { "S", "p0", "" + k } });
			assertEquals("Y given S = " + k + ", state 1", a(k), got[1], 1e-6);
			assertEquals("Y given S = " + k + ", state 0", 1 - a(k), got[0], 1e-6);
		}
	}

	@Test
	public void anAnyParentOfStateElevenIsTrueForStateElevenOnly() throws Exception {
		double[] yes = answer("Z", "p0", new String[][] { { "T", "c0", "11" }, { "T", "c1", "3" } });
		assertEquals(0.8, yes[1], 1e-6);
		// state 8 is where position 11 of the sorted list is (T_s0 T_s1 T_s10 T_s11 T_s12 T_s2 ... T_s8): it must not count; state 10 sorts before 11 and must not count either
		double[] no = answer("Z", "p0", new String[][] { { "T", "c0", "8" }, { "T", "c1", "10" } });
		assertEquals(0.1, no[1], 1e-6);
	}

	@Test
	public void theQueriedNodeAnswersInTheLearnersStateOrder() throws Exception {
		double[] want = marginal(1);
		double[] got = answer("S", "p0", new String[0][]);
		for (int k = 0; k < R; k++) {
			assertEquals("S(p0) state " + k, want[k], got[k], 1e-6);
		}
	}
}
