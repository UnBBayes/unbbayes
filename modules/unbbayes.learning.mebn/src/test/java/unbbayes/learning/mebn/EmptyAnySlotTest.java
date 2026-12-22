package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * #1756 slice 7: an ANY over a to-many slot with no related instance (c = 0) next to another parent. Before the fix the family's MFrag
 * kept the path context, which failed for such an entity and dropped every other parent of the family (the other feature, the gate): the
 * last else row came back, silently. Each ANY over a to-many slot is now a helper resident node of its own, deterministic, with "false" as the
 * default distribution. Hand-made theory with exact tables; c = 0, 1 and 2, the gate true and false, the other feature observed in both states.
 */
public class EmptyAnySlotTest {

	private static final double TOL = 1e-4;

	/** P entities (the parents), C entities (children of a P through f); Y: VALUE(Other) then ANY(Cause = 1); Z: ANY(Cause = 1) gated by P_s. */
	private static final String THEORY = "{\"format\":\"mebn-learning-theory/1\","
			+ "\"schema\":{\"types\":[\"P\",\"C\"],\"fks\":[{\"name\":\"f\",\"src\":\"C\",\"dst\":\"P\"}],"
			+ "\"attrs\":[{\"name\":\"Cause\",\"etype\":\"C\",\"r\":2},{\"name\":\"Other\",\"etype\":\"P\",\"r\":2},"
			+ "{\"name\":\"Y\",\"etype\":\"P\",\"r\":3},{\"name\":\"Z\",\"etype\":\"P\",\"r\":3}],"
			+ "\"subs\":{\"P\":[\"P_s\"]},\"order\":[\"Cause\",\"Other\",\"Y\",\"Z\"]},"
			+ "\"subclass_shares\":{\"P_s\":0.3},\"families\":{"
			+ "\"Cause\":{\"entity_type\":\"C\",\"states\":2,\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,\"table\":[[0.5,0.5]]}},"
			+ "\"Other\":{\"entity_type\":\"P\",\"states\":2,\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,\"table\":[[0.4,0.6]]}},"
			+ "\"Y\":{\"entity_type\":\"P\",\"states\":3,\"arcs\":[{},{}],\"map\":{\"features\":["
			+ "{\"path\":[],\"attr\":\"Other\",\"agg\":[\"VALUE\"]},"
			+ "{\"path\":[{\"fk\":\"f\",\"fwd\":false}],\"attr\":\"Cause\",\"agg\":[\"ANY\",1]}],\"gate\":null,"
			+ "\"table\":[[0.7,0.2,0.1],[0.1,0.2,0.7],[0.3,0.3,0.4],[0.05,0.05,0.9]]}},"
			+ "\"Z\":{\"entity_type\":\"P\",\"states\":3,\"arcs\":[{}],\"map\":{\"features\":["
			+ "{\"path\":[{\"fk\":\"f\",\"fwd\":false}],\"attr\":\"Cause\",\"agg\":[\"ANY\",1]}],"
			+ "\"gate\":{\"sub\":\"P_s\",\"positive\":true},\"gate_probability\":0.5,"
			+ "\"table\":[[0.6,0.3,0.1],[0.2,0.2,0.6],[0.1,0.8,0.1]]}}}}";

	private static final double[][] Y = { { 0.7, 0.2, 0.1 }, { 0.1, 0.2, 0.7 }, { 0.3, 0.3, 0.4 }, { 0.05, 0.05, 0.9 } };
	private static final double[][] Z = { { 0.6, 0.3, 0.1 }, { 0.2, 0.2, 0.6 }, { 0.1, 0.8, 0.1 } };

	/** The Cause states of the children of p1; the cases cover c = 0, 1 and 2, with the slot true and false. */
	private static final int[][] CHILDREN = { {}, { 0 }, { 1 }, { 0, 0 }, { 1, 0 }, { 1, 1 } };

	private static JSONObject findings(int[] children, int other, boolean inSub) throws Exception {
		JSONObject fx = new JSONObject();
		JSONArray cs = new JSONArray(), pairs = new JSONArray(), causes = new JSONArray();
		for (int i = 0; i < children.length; i++) {
			cs.put("c" + i);
			pairs.put(new JSONArray().put("c" + i).put("p1"));
			causes.put(children[i]);
		}
		fx.put("entities", new JSONObject().put("P", new JSONArray().put("p1")).put("C", cs));
		fx.put("relations", new JSONObject().put("f", pairs));
		fx.put("subclasses", new JSONObject().put("P_s", new JSONArray().put(inSub)));
		fx.put("states", new JSONObject().put("values", new JSONObject().put("Cause", causes).put("Other", new JSONArray().put(other))));
		return fx;
	}

	private boolean chain = false;

	private RoundTrip.Result query(String attr, int[] children, int other, boolean inSub, boolean nativeGate) throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		exporter.setAnyChain(chain);
		exporter.setNativeGates(nativeGate);
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(THEORY), "E");
		Findings.load(mebn, findings(children, other, inSub), java.util.Arrays.asList("Other", "Cause"));
		return RoundTrip.query(mebn, exporter, attr, "p1");
	}

	private static int any(int[] children) {
		for (int c : children) {
			if (c == 1) {
				return 1;
			}
		}
		return 0;
	}

	private static void assertRow(String what, double[] want, double[] got) {
		for (int i = 0; i < want.length; i++) {
			assertEquals(what + " state " + i, want[i], got[i], TOL);
		}
	}

	@Test
	public void theHelperIsDeterministicAndItsDefaultIsFalse() throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(THEORY), "E");
		String script = mebn.getDomainResidentNode("Y_any1").getTableFunction();
		assertTrue(script, script.contains("Y_any1_true = 1.000000000") && script.contains("Y_any1_true = 0.000000000"));
		// the last else, the default distribution of the MFrag, is [true 0, false 1]; the helper has two states, no absurd (#2258)
		String dflt = script.substring(script.lastIndexOf("else"));
		assertTrue(dflt, dflt.contains("Y_any1_true = 0.000000000") && dflt.contains("Y_any1_false = 1.000000000") && !dflt.contains("absurd"));
		boolean noted = false;
		for (String n : exporter.getAddedByExporter()) {
			noted |= n.startsWith("Y_any1:") && n.contains("added by the exporter, deterministic, not learned");
		}
		assertTrue("the report lists the helper", noted);
		// the family's MFrag holds no context node for the to-many slot
		assertEquals(0, mebn.getMFragByName("Y_MFrag").getContextNodeList().size());
	}

	@Test
	public void aSecondFeatureWithAnEmptySlotStillSeesTheFirst() throws Exception {
		for (int other = 0; other <= 1; other++) {
			for (int[] children : CHILDREN) {
				RoundTrip.Result r = query("Y", children, other, false, true);
				assertRow("Y other=" + other + " children=" + java.util.Arrays.toString(children), Y[other * 2 + any(children)], r.marginals);
			}
		}
	}

	@Test
	public void aGateStillAppliesWhenTheAnySlotIsEmpty() throws Exception {
		for (boolean inSub : new boolean[] { true, false }) {
			for (int[] children : CHILDREN) {
				RoundTrip.Result r = query("Z", children, 0, inSub, false); // gate as an input node: the ANY first feature cannot be native
				assertRow("Z inSub=" + inSub + " children=" + java.util.Arrays.toString(children), inSub ? Z[any(children)] : Z[2], r.marginals);
			}
		}
	}

	/** The same cases with the chain (#1759): a second feature and a gate beside the chained ANY, c = 0, 1 and 2. */
	@Test
	public void theChainKeepsTheSecondFeatureAndTheGateToo() throws Exception {
		chain = true;
		aSecondFeatureWithAnEmptySlotStillSeesTheFirst();
		aGateStillAppliesWhenTheAnySlotIsEmpty();
	}

	@Test
	public void aQueryWhereAPathContextFailedIsLogged() throws Exception {
		assertTrue("c = 0 fails the helper's path context (expected: its default is false)", !query("Y", new int[] {}, 0, false, true).contextFailures.isEmpty());
		assertTrue("c = 2: nothing failed", query("Y", new int[] { 1, 0 }, 0, false, true).contextFailures.isEmpty());
	}

	/** A lone ANY (nothing else in the family) goes through the helper too, and at c = 0 still gives the ANY-false row. */
	@Test
	public void aLoneAnyAtZeroInstancesGivesTheFalseRowThroughTheHelper() throws Exception {
		String lone = THEORY.replace("\"Y\":{\"entity_type\":\"P\",\"states\":3,\"arcs\":[{},{}],\"map\":{\"features\":["
				+ "{\"path\":[],\"attr\":\"Other\",\"agg\":[\"VALUE\"]},", "\"Y\":{\"entity_type\":\"P\",\"states\":3,\"arcs\":[{}],\"map\":{\"features\":[")
				.replace("[[0.7,0.2,0.1],[0.1,0.2,0.7],[0.3,0.3,0.4],[0.05,0.05,0.9]]", "[[0.7,0.2,0.1],[0.1,0.2,0.7]]");
		for (int[] children : CHILDREN) {
			TheoryExporter exporter = new TheoryExporter();
			MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(lone), "L");
			assertTrue(mebn.getDomainResidentNode("Y_any0") != null);
			assertEquals(0, mebn.getMFragByName("Y_MFrag").getContextNodeList().size());
			Findings.load(mebn, findings(children, 0, false), java.util.Arrays.asList("Cause"));
			assertRow("lone Y children=" + java.util.Arrays.toString(children), new double[][] { { 0.7, 0.2, 0.1 }, { 0.1, 0.2, 0.7 } }[any(children)],
					RoundTrip.query(mebn, exporter, "Y", "p1").marginals);
		}
	}

	@Test
	public void theTwoQueriesThatWereWrongAreRight() throws Exception {
		// golden-11 A10(T3x11) (gate as an input node with an empty ANY slot) and golden-19 A13(T3x24) (a second feature with an empty slot)
		for (String[] q : new String[][] { { "golden-11", "A10", "T3x11" }, { "golden-19", "A13", "T3x24" } }) {
			File dir = new File("src/test/resources/empty-any-slot", q[0]);
			JSONObject theory = new JSONObject(new String(java.nio.file.Files.readAllBytes(new File(dir, "theory.json").toPath()), java.nio.charset.StandardCharsets.UTF_8));
			JSONObject fx = new JSONObject(new String(java.nio.file.Files.readAllBytes(new File(dir, "findings.json").toPath()), java.nio.charset.StandardCharsets.UTF_8));
			JSONArray order = fx.getJSONObject("states").getJSONArray("order");
			java.util.List<String> before = new java.util.ArrayList<String>();
			for (int k = 0; k < order.length() && !order.getString(k).equals(q[1]); k++) {
				before.add(order.getString(k));
			}
			JSONObject query = null;
			for (int i = 0; i < fx.getJSONArray("queries").length(); i++) {
				JSONObject c = fx.getJSONArray("queries").getJSONObject(i);
				if (c.getString("attr").equals(q[1]) && c.getString("entity").equals(q[2])) {
					query = c;
				}
			}
			TheoryExporter exporter = new TheoryExporter();
			MultiEntityBayesianNetwork mebn = exporter.export(theory, q[0]);
			Findings.load(mebn, fx, before);
			double[] got = RoundTrip.query(mebn, exporter, q[1], q[2]).marginals;
			for (int i = 0; i < got.length; i++) {
				assertEquals(q[0] + " " + q[1] + "(" + q[2] + ") state " + i, query.getJSONArray("expected").getDouble(i), got[i], TOL);
			}
		}
	}
}
