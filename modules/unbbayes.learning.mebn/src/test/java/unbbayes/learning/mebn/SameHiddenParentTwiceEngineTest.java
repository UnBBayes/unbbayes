package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * The MEBN engine's table compiler with two inputs of one resident node that bind to the SAME
 * SSBN node (issue #2086). The theory is the issue's minimal case, exported plainly, so the LPD
 * script of {@code Y} reads the hidden {@code Z} of one {@code P} entity twice, once through the
 * foreign key {@code f} and once through {@code g}, and both keys point from {@code c1} to
 * {@code p1}. In the SSBN, {@code Z(p1)} is the only parent of {@code Y(c1)}, so each of its
 * states must pick the table row where both inputs take that state:
 * <pre>
 *   P(Y=0) = P(Z=0) * row(0,0)[0] + P(Z=1) * row(1,1)[0] = 0.4 * 0.9 + 0.6 * 0.2 = 0.48
 * </pre>
 * Before the fix the compiler gave 0.32: for {@code Z = 0} it took the mixed row (0,1).
 * <p>
 * This test lives with the exporter because building the theory by hand in the engine's own
 * module would repeat the exporter; the code it checks is
 * {@code unbbayes.prs.mebn.compiler.Compiler}.
 */
public class SameHiddenParentTwiceEngineTest {

	/** Z on P (prior 0.4/0.6); Y on C reads Z through f and through g. */
	static String theory() {
		String path = "[{\"fk\":\"%s\",\"fwd\":true}]";
		return "{\"format\":\"mebn-learning-theory/1\",\"schema\":{\"types\":[\"P\",\"C\"],"
				+ "\"fks\":[{\"name\":\"f\",\"src\":\"C\",\"dst\":\"P\"},{\"name\":\"g\",\"src\":\"C\",\"dst\":\"P\"}],"
				+ "\"attrs\":[{\"name\":\"Z\",\"etype\":\"P\",\"r\":2},{\"name\":\"Y\",\"etype\":\"C\",\"r\":2}],"
				+ "\"subs\":{},\"order\":[\"Z\",\"Y\"]},"
				+ "\"families\":{\"Z\":{\"entity_type\":\"P\",\"states\":2,\"arcs\":[],"
				+ "\"map\":{\"features\":[],\"gate\":null,\"table\":[[0.4,0.6]]}},"
				+ "\"Y\":{\"entity_type\":\"C\",\"states\":2,\"arcs\":[{},{}],\"map\":{\"features\":["
				+ "{\"path\":" + String.format(path, "f") + ",\"attr\":\"Z\",\"agg\":[\"VALUE\"]},"
				+ "{\"path\":" + String.format(path, "g") + ",\"attr\":\"Z\",\"agg\":[\"VALUE\"]}],"
				+ "\"gate\":null,\"table\":[[0.9,0.1],[0.5,0.5],[0.5,0.5],[0.2,0.8]]}}}}";
	}

	/** One P (p1) and one C (c1), with f(c1) = g(c1) = p1, and nothing observed. */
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
	public void twoInputsBoundToOneNodeTakeTheSameState() throws Exception {
		TheoryExporter ex = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = ex.export(new JSONObject(theory()), "S");
		Findings.load(mebn, findings(), new ArrayList<String>());
		double[] got = RoundTrip.query(mebn, ex, "Y", "c1").marginals;
		assertEquals(0.4 * 0.9 + 0.6 * 0.2, got[0], 1e-6);
		assertEquals(0.4 * 0.1 + 0.6 * 0.8, got[1], 1e-6);
	}

	/**
	 * The ordinary case is unchanged: f and g point to two different P entities, so Y(c1) has two
	 * parents, Z(p1) and Z(p2), each read by one input, and every combination is a row of the table.
	 */
	@Test
	public void inputsBoundToTwoNodesStillCombineAllRows() throws Exception {
		JSONObject fx = findings();
		fx.put("entities", new JSONObject().put("P", new JSONArray().put("p1").put("p2"))
				.put("C", new JSONArray().put("c1")));
		fx.put("relations", new JSONObject().put("f", new JSONArray().put(new JSONArray().put("c1").put("p1")))
				.put("g", new JSONArray().put(new JSONArray().put("c1").put("p2"))));
		TheoryExporter ex = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = ex.export(new JSONObject(theory()), "S");
		Findings.load(mebn, fx, new ArrayList<String>());
		double[] got = RoundTrip.query(mebn, ex, "Y", "c1").marginals;
		// Z(p1) and Z(p2) are independent, each 0.4 / 0.6
		double expected = 0.4 * 0.4 * 0.9 + 0.4 * 0.6 * 0.5 + 0.6 * 0.4 * 0.5 + 0.6 * 0.6 * 0.2;
		assertEquals(expected, got[0], 1e-6);
	}

	/** With Z(p1) observed, both inputs read the observed state: row (1,1) when Z = 1. */
	@Test
	public void anObservedSharedParentPicksTheMatchingRow() throws Exception {
		TheoryExporter ex = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = ex.export(new JSONObject(theory()), "S");
		Findings.load(mebn, findings(), new ArrayList<String>());
		Findings.observe(mebn, "Z", "p1", 1);
		double[] got = RoundTrip.query(mebn, ex, "Y", "c1").marginals;
		assertEquals(0.2, got[0], 1e-6);
		assertEquals(0.8, got[1], 1e-6);
	}
}
