package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * R28 (#2175): an ANY over the children of a hub (or over the other children of the entity's own hub) is written as shared count nodes.
 * Each posterior is compared with the learner's value: the family's table row of the ANY values computed here, directly, from the
 * children (an entity never counts itself when it is one of the children, which the learner does by subtracting its own state).
 * Covers: hubs with 0, 1, 2 and 3 or more children, with and without a child in the state; the own term with a shared key (fa = fa),
 * with two keys that agree for the entity and that differ; the down shape; one count node read by three families; one family with two
 * hub features on different keys.
 */
public class HubCountTest {

	private static final double TOL = 1e-6;

	/** P hubs; C children with two foreign keys to P (fa, fb) and Cause (3 states). W, V on C; Q on P. */
	static final String THEORY = "{\"format\":\"mebn-learning-theory/1\","
			+ "\"schema\":{\"types\":[\"P\",\"C\"],\"fks\":[{\"name\":\"fa\",\"src\":\"C\",\"dst\":\"P\"},{\"name\":\"fb\",\"src\":\"C\",\"dst\":\"P\"}],"
			+ "\"attrs\":[{\"name\":\"Cause\",\"etype\":\"C\",\"r\":3},{\"name\":\"W\",\"etype\":\"C\",\"r\":2},{\"name\":\"V\",\"etype\":\"C\",\"r\":2},"
			+ "{\"name\":\"Q\",\"etype\":\"P\",\"r\":2}],\"subs\":{},\"order\":[\"Cause\",\"W\",\"V\",\"Q\"]},"
			+ "\"families\":{"
			+ "\"Cause\":{\"entity_type\":\"C\",\"states\":3,\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,\"table\":[[0.3,0.3,0.4]]}},"
			+ "\"W\":{\"entity_type\":\"C\",\"states\":2,\"arcs\":[{},{}],\"map\":{\"features\":["
			+ "{\"path\":[{\"fk\":\"fa\",\"fwd\":true},{\"fk\":\"fa\",\"fwd\":false}],\"attr\":\"Cause\",\"agg\":[\"ANY\",1]},"
			+ "{\"path\":[{\"fk\":\"fa\",\"fwd\":true},{\"fk\":\"fb\",\"fwd\":false}],\"attr\":\"Cause\",\"agg\":[\"ANY\",2]}],\"gate\":null,"
			+ "\"table\":[[0.9,0.1],[0.6,0.4],[0.3,0.7],[0.05,0.95]]}},"
			+ "\"V\":{\"entity_type\":\"C\",\"states\":2,\"arcs\":[{}],\"map\":{\"features\":["
			+ "{\"path\":[{\"fk\":\"fa\",\"fwd\":true},{\"fk\":\"fa\",\"fwd\":false}],\"attr\":\"Cause\",\"agg\":[\"ANY\",1]}],\"gate\":null,"
			+ "\"table\":[[0.8,0.2],[0.1,0.9]]}},"
			+ "\"Q\":{\"entity_type\":\"P\",\"states\":2,\"arcs\":[{},{}],\"map\":{\"features\":["
			+ "{\"path\":[{\"fk\":\"fa\",\"fwd\":false}],\"attr\":\"Cause\",\"agg\":[\"ANY\",1]},"
			+ "{\"path\":[{\"fk\":\"fb\",\"fwd\":false}],\"attr\":\"Cause\",\"agg\":[\"ANY\",2]}],\"gate\":null,"
			+ "\"table\":[[0.6,0.4],[0.5,0.5],[0.2,0.8],[0.1,0.9]]}}}}";

	private static final double[][] W = { { 0.9, 0.1 }, { 0.6, 0.4 }, { 0.3, 0.7 }, { 0.05, 0.95 } };
	private static final double[][] V = { { 0.8, 0.2 }, { 0.1, 0.9 } };
	private static final double[][] Q = { { 0.6, 0.4 }, { 0.5, 0.5 }, { 0.2, 0.8 }, { 0.1, 0.9 } };

	/** A world: n children, each with its fa, fb (index of a hub) and Cause. */
	static final class World {
		int hubs;
		int[] fa, fb, cause;

		int n() {
			return cause.length;
		}

		/** Does x have a child y of fkB-hub equal to x's fkA-hub, in the state, other than x itself? (the learner's up-down count) */
		boolean upDown(int x, int[] fkA, int[] fkB, int state) {
			for (int y = 0; y < n(); y++) {
				if (y != x && fkB[y] == fkA[x] && cause[y] == state) {
					return true;
				}
			}
			return false;
		}

		boolean down(int hub, int[] fkB, int state) {
			for (int y = 0; y < n(); y++) {
				if (fkB[y] == hub && cause[y] == state) {
					return true;
				}
			}
			return false;
		}
	}

	static JSONObject findings(World w) throws Exception {
		JSONObject fx = new JSONObject();
		JSONArray cs = new JSONArray(), ps = new JSONArray(), a = new JSONArray(), b = new JSONArray(), causes = new JSONArray();
		for (int h = 0; h < w.hubs; h++) {
			ps.put("p" + h);
		}
		for (int i = 0; i < w.n(); i++) {
			cs.put("c" + i);
			a.put(new JSONArray().put("c" + i).put("p" + w.fa[i]));
			b.put(new JSONArray().put("c" + i).put("p" + w.fb[i]));
			causes.put(w.cause[i]);
		}
		fx.put("entities", new JSONObject().put("P", ps).put("C", cs));
		fx.put("relations", new JSONObject().put("fa", a).put("fb", b));
		fx.put("subclasses", new JSONObject());
		fx.put("states", new JSONObject().put("values", new JSONObject().put("Cause", causes)));
		return fx;
	}

	private static void assertRow(String what, double[] want, double[] got) {
		for (int i = 0; i < want.length; i++) {
			assertEquals(what + " state " + i, want[i], got[i], TOL);
		}
	}

	private static void check(World w, String label) throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(THEORY), "H");
		Findings.load(mebn, findings(w), java.util.Arrays.asList("Cause"));
		for (int x = 0; x < w.n(); x++) {
			int a0 = w.upDown(x, w.fa, w.fa, 1) ? 1 : 0, a1 = w.upDown(x, w.fa, w.fb, 2) ? 1 : 0;
			assertRow(label + " W(c" + x + ")", W[a0 * 2 + a1], RoundTrip.query(mebn, exporter, "W", "c" + x).marginals);
			assertRow(label + " V(c" + x + ")", V[a0], RoundTrip.query(mebn, exporter, "V", "c" + x).marginals);
		}
		for (int h = 0; h < w.hubs; h++) {
			int q0 = w.down(h, w.fa, 1) ? 1 : 0, q1 = w.down(h, w.fb, 2) ? 1 : 0;
			assertRow(label + " Q(p" + h + ")", Q[q0 * 2 + q1], RoundTrip.query(mebn, exporter, "Q", "p" + h).marginals);
		}
	}

	static World world(int hubs, int[] fa, int[] fb, int[] cause) {
		World w = new World();
		w.hubs = hubs;
		w.fa = fa;
		w.fb = fb;
		w.cause = cause;
		return w;
	}

	@Test
	public void hubsWithZeroOneTwoAndManyChildrenAnswerLikeTheLearner() throws Exception {
		// p0 has no child; p1 has one (c0, fa = fb = p1); p2 has two (c1, c2); p3 has five (c3..c7), three of them in state 1
		check(world(4, new int[] { 1, 2, 2, 3, 3, 3, 3, 3 }, new int[] { 1, 2, 2, 3, 3, 3, 3, 3 }, new int[] { 1, 0, 1, 0, 1, 1, 2, 1 }), "counts");
		// the only child in the state is the entity itself: nobody else is
		check(world(2, new int[] { 0, 0, 1 }, new int[] { 0, 0, 1 }, new int[] { 1, 0, 0 }), "own only");
		// no child in the state
		check(world(2, new int[] { 0, 0, 1, 1 }, new int[] { 0, 0, 1, 1 }, new int[] { 0, 2, 2, 0 }), "none");
	}

	/**
	 * The LPD tables of the shared count nodes, their indicators and the families that read them (#2174, #2602), for hubs with 0, 1, 2 and
	 * 3 children and for two keys that agree for some entities and differ for others.
	 */
	@Test
	public void theCountNodesScriptsCompileToTheStoredTables() throws Exception {
		LpdTables tables = new LpdTables("hub counts");
		RoundTrip.networkProbe = tables;
		try {
			check(world(4, new int[] { 1, 2, 2, 3, 3, 3 }, new int[] { 1, 2, 2, 3, 3, 0 }, new int[] { 1, 0, 1, 2, 1, 1 }), "tables");
		} finally {
			RoundTrip.networkProbe = null;
		}
		tables.check(new java.io.File("src/test/resources/golden/hub-count-tables.json"), Boolean.getBoolean("golden.regenerate"));
	}

	@Test
	public void theTwoKeysAgreeForSomeEntitiesAndDifferForOthers() throws Exception {
		// c0: fa = fb = p0 (in its own group by fb); c1: fa = p0, fb = p1 (not in the fb group of p0); c2: fa = p1, fb = p0; c3: fa = fb = p1
		check(world(2, new int[] { 0, 0, 1, 1 }, new int[] { 0, 1, 0, 1 }, new int[] { 2, 2, 1, 1 }), "keys");
		check(world(2, new int[] { 0, 0, 1, 1, 0 }, new int[] { 1, 0, 0, 1, 1 }, new int[] { 2, 1, 2, 0, 1 }), "keys 2");
	}

	@Test
	public void randomWorldsAnswerLikeTheLearner() throws Exception {
		Random random = new Random(2175);
		for (int t = 0; t < 12; t++) {
			int hubs = 1 + random.nextInt(3), n = 1 + random.nextInt(7);
			int[] fa = new int[n], fb = new int[n], cause = new int[n];
			for (int i = 0; i < n; i++) {
				fa[i] = random.nextInt(hubs);
				fb[i] = random.nextInt(4) == 0 ? random.nextInt(hubs) : fa[i];
				cause[i] = random.nextInt(3);
			}
			check(world(hubs, fa, fb, cause), "random " + t);
		}
	}

	@Test
	public void oneCountNodeIsReadByEveryFeatureWithTheSameKeyAndTheReportSaysSo() throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(THEORY), "H");
		JSONArray hubs = exporter.getHubReport();
		assertEquals(hubs.toString(), 5, hubs.length()); // W.f0, W.f1, V.f0, Q.f0, Q.f1: every ANY over a to-many slot
		Set<String> counts = new HashSet<String>(), indicators = new HashSet<String>(), owns = new HashSet<String>();
		for (int i = 0; i < hubs.length(); i++) {
			counts.add(hubs.getJSONObject(i).getString("hub_count"));
			indicators.add(hubs.getJSONObject(i).getString("indicator"));
			if (hubs.getJSONObject(i).has("own_in")) {
				owns.add(hubs.getJSONObject(i).getString("own_in"));
			}
		}
		// the key is (hub type, relation of the children, attribute, state): Cause=1 by fa (W.f0, V.f0, Q.f0), Cause=2 by fb (W.f1, Q.f1)
		// W.f1 and Q.f1 read the same key but W.f1 goes up through fa and comes down through fb: its hub is P and its children are by fb: shared
		assertEquals(counts.toString(), 2, counts.size());
		assertEquals(indicators.toString(), 2, indicators.size());
		assertEquals(owns.toString(), 2, owns.size()); // own-in: (fa, fa, Cause=1) shared by W.f0 and V.f0; (fa, fb, Cause=2) for W.f1
		for (String c : counts) {
			TheoryExporter.checkScript(mebn.getDomainResidentNode(c));
		}
		assertTrue(exporter.getReport().toString(), exporter.getReport().getJSONArray("hub_counts").length() == 5);
	}

	@Test
	public void theDirectFormIsStillThereAndAgrees() throws Exception {
		Random random = new Random(7);
		for (int t = 0; t < 4; t++) {
			int n = 1 + random.nextInt(5);
			int[] fa = new int[n], fb = new int[n], cause = new int[n];
			for (int i = 0; i < n; i++) {
				fa[i] = random.nextInt(2);
				fb[i] = fa[i];
				cause[i] = random.nextInt(3);
			}
			World w = world(2, fa, fb, cause);
			TheoryExporter direct = new TheoryExporter();
			direct.setHubCounts(false);
			MultiEntityBayesianNetwork mebn = direct.export(new JSONObject(THEORY), "D");
			assertEquals(0, direct.getHubReport().length());
			Findings.load(mebn, findings(w), java.util.Arrays.asList("Cause"));
			for (int x = 0; x < n; x++) {
				int a0 = w.upDown(x, fa, fa, 1) ? 1 : 0;
				assertRow("direct V(c" + x + ")", V[a0], RoundTrip.query(mebn, direct, "V", "c" + x).marginals);
			}
		}
	}

	/** The cell guard (2^20) of the hub count: the entity is one of the children of its own hub, so the own shape reads c + 1 indicators. */
	private static boolean buildable(int related0) throws Exception {
		JSONObject theory = new JSONObject(THEORY);
		JSONObject w = theory.getJSONObject("families").getJSONObject("W").getJSONObject("map");
		w.put("related", new JSONArray().put(new JSONObject().put("max", related0)).put(new JSONObject().put("max", 1)));
		TheoryExporter exporter = new TheoryExporter();
		exporter.export(theory, "H");
		return exporter.getReport().getJSONObject("families").getJSONObject("W").getBoolean("buildable_on_training_data");
	}

	@Test
	public void theGuardCountsTheEntityItselfAsOneMoreChildOfItsOwnHub() throws Exception {
		// 3 x 2^(c+1) cells: c = 17 gives 3 x 2^18 (buildable), c = 18 gives 3 x 2^19 (above 2^20); counting only c would let 18 through
		assertEquals(true, buildable(17));
		assertEquals(false, buildable(18));
	}
	static java.util.List<unbbayes.prs.mebn.ResidentNode> residents(MultiEntityBayesianNetwork mebn) {
		java.util.List<unbbayes.prs.mebn.ResidentNode> all = new java.util.ArrayList<unbbayes.prs.mebn.ResidentNode>();
		for (unbbayes.prs.mebn.MFrag m : mebn.getDomainMFragList()) {
			all.addAll(m.getResidentNodeList());
		}
		return all;
	}

	/** #2258: a helper node has the two states true and false, in both forms, because "absurd" carries no mass in any of their tables. */
	private static void assertHelpersAreTwoState(boolean hubCounts) throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		exporter.setHubCounts(hubCounts);
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(THEORY), "S");
		int helpers = 0;
		for (unbbayes.prs.mebn.ResidentNode node : residents(mebn)) {
			String n = node.getName();
			if (n.matches(".*_(is\\d+|own\\d+_.*|any\\d+)")) {
				helpers++;
				assertEquals(n, unbbayes.prs.mebn.IResidentNode.CATEGORY_RV_STATES, node.getTypeOfStates());
				assertEquals(n, 2, node.getPossibleValueList().size());
				for (unbbayes.prs.mebn.entity.Entity e : node.getPossibleValueList()) {
					assertTrue(n + " has the state " + e.getName(), e.getName().equals(n + "_true") || e.getName().equals(n + "_false"));
				}
				assertTrue(n, !node.getTableFunction().contains("absurd"));
			}
		}
		assertTrue("the theory has helper nodes in this form", helpers > 0);
	}

	private static unbbayes.prs.mebn.ResidentNode residentNamed(MultiEntityBayesianNetwork mebn, String name) {
		for (unbbayes.prs.mebn.ResidentNode r : residents(mebn)) {
			if (r.getName().equals(name)) {
				return r;
			}
		}
		throw new IllegalArgumentException(name);
	}

	@Test
	public void helperNodesHaveTwoStatesInTheHubForm() throws Exception {
		assertHelpersAreTwoState(true);
	}

	@Test
	public void helperNodesHaveTwoStatesInTheDirectForm() throws Exception {
		assertHelpersAreTwoState(false);
	}

	@Test
	public void theGuardReadsTheStateCountOfTheNodesItBuilds() throws Exception {
		// #2259: the hub count has (its own states) x (indicator states)^(c+1) cells; the report must agree with the counts of the built nodes,
		// two-state indicators by default and the old Boolean ones (three states) with the switch off
		for (boolean twoState : new boolean[] { true, false }) {
			JSONObject theory = new JSONObject(THEORY);
			JSONObject w = theory.getJSONObject("families").getJSONObject("W").getJSONObject("map");
			int c = 5;
			w.put("related", new JSONArray().put(new JSONObject().put("max", c)).put(new JSONObject().put("max", 1)));
			TheoryExporter exporter = new TheoryExporter();
			exporter.setTwoStateHelpers(twoState);
			MultiEntityBayesianNetwork mebn = exporter.export(theory, "G");
			int s = residentNamed(mebn, "Cause_is1").getPossibleValueList().size();
			assertEquals(twoState ? 2 : 3, s);
			String countName = exporter.getHubReport().getJSONObject(0).getString("hub_count");
			int countStates = residentNamed(mebn, countName).getPossibleValueList().size();
			int[] table = new int[1 + c + 1];
			java.util.Arrays.fill(table, s);
			table[0] = countStates;
			double bits = exporter.getReport().getJSONObject("families").getJSONObject("W").getDouble("hub_count_table_cells_log2");
			assertEquals(TheoryExporter.cellsLog2(table), bits, 1e-9);
		}
	}

	@Test
	public void theCellCountOfMixedParentsIsExactAndTheLimitIsExact() {
		// 2-, 3- and k-state parents: the product of the state counts
		assertEquals(Math.log(6.0 * 1000) / Math.log(2), TheoryExporter.cellsLog2(2, 3, 1000), 1e-9);
		// exactly 2^20 cells is accepted, one cell more (a table of 2^20 + 1 cells) is refused
		assertTrue(TheoryExporter.withinCellLimit(TheoryExporter.cellsLog2(2, 4, 131072)));
		assertTrue(TheoryExporter.withinCellLimit(TheoryExporter.cellsLog2(1 << 20)));
		assertEquals(false, TheoryExporter.withinCellLimit(TheoryExporter.cellsLog2((1 << 20) + 1)));
		assertEquals(false, TheoryExporter.withinCellLimit(TheoryExporter.cellsLog2(2, 4, 131073)));
		// a three-state parent where a two-state one was priced would let a table over the limit through: 3 x 349525 = 1048575 fits, 3 x 349526 does not
		assertTrue(TheoryExporter.withinCellLimit(TheoryExporter.cellsLog2(3, 349525)));
		assertEquals(false, TheoryExporter.withinCellLimit(TheoryExporter.cellsLog2(3, 349526)));
	}
}
