package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.json.JSONObject;
import org.junit.Test;

/** The one-query entry point of the R27 harness: a committed H9 query gives the learner's posterior and the junction tree's sizes. */
public class H9QueryTest {

	@Test
	public void oneQueryReportsItsDifferenceAndItsCliqueSizes() throws Exception {
		JSONObject r = H9Query.run(new File("src/test/resources/h9"), "h9-01", "case-00", 0);
		assertEquals("h9-01:case-00:0", r.getString("key"));
		assertTrue(r.toString(), r.getDouble("difference") <= 1e-6);
		assertTrue(r.toString(), r.getLong("largest_clique_cells") > 0);
		assertTrue(r.toString(), r.getLong("total_clique_cells") >= r.getLong("largest_clique_cells"));
		assertTrue(r.getString("kind").length() > 0 && r.getDouble("seconds") >= 0);
		// R43: the double-precision posterior is recorded beside the float32 one, for the memory run and for each form of the comparison
		assertTrue(r.toString(), r.getDouble("double_vs_learner") <= 1e-6 && r.isNull("double_error"));
		assertTrue(r.toString(), r.getJSONArray("double_marginals").length() > 0);
		for (boolean hub : new boolean[] { true, false }) {
			JSONObject f = H9Query.form(new File("src/test/resources/h9"), "h9-01", "case-00", 0, hub);
			assertTrue(f.toString(), f.getDouble("double_vs_learner") <= 1e-6 && f.getDouble("vs_learner") <= 1e-6 && f.isNull("double_error"));
			assertEquals(f.toString(), f.getJSONArray("marginals").length(), f.getJSONArray("double_marginals").length());
		}
	}

	/** R43: a posterior that cannot be computed in double is recorded as null with the reason, never as a number and never silently. */
	@Test
	public void aDoublePosteriorThatWasNotComputedIsNullWithItsReason() {
		JSONObject r = H9Query.withDouble(new JSONObject(), null, "out_of_memory", new org.json.JSONArray(new double[] { 0.5, 0.5 }));
		assertTrue(r.toString(), r.isNull("double_vs_learner") && r.isNull("double_marginals") && "out_of_memory".equals(r.getString("double_error")));
		JSONObject ok = H9Query.withDouble(new JSONObject(), new double[] { 0.25, 0.75 }, null, new org.json.JSONArray(new double[] { 0.5, 0.5 }));
		assertEquals(0.25, ok.getDouble("double_vs_learner"), 1e-15);
		assertTrue(ok.isNull("double_error"));
	}

	/** The size before inference is the engine's own triangulation, so it is the largest clique that the full run then builds. */
	@Test
	public void theLargestCliqueBeforeInferenceIsWhatTheRunBuilds() throws Exception {
		File dir = new File("src/test/resources/h9");
		for (int q = 0; q < 5; q++) {
			JSONObject before = H9Query.sizes(dir, "h9-05", "case-00", q);
			JSONObject hub = H9Query.run(dir, "h9-05", "case-00", q); // the JVM's default: the hub form
			JSONObject direct;
			System.setProperty("h9.hubcounts", "false");
			try {
				direct = H9Query.run(dir, "h9-05", "case-00", q);
			} finally {
				System.clearProperty("h9.hubcounts");
			}
			assertEquals("hub", hub.getString("form"));
			assertEquals("direct", direct.getString("form"));
			// R45: each form's size is what that form's run builds, and the cap's value is the larger of the two
			sameSize(before, "direct_largest_clique_cells", "triangulation", direct);
			sameSize(before, "hub_largest_clique_cells", "hub_triangulation", hub);
			assertEquals(before.toString(), Math.max(direct.getLong("largest_clique_cells"), hub.getLong("largest_clique_cells")), before.getLong("largest_clique_cells"));
		}
	}

	/** One form's size from the sizes pass against the run of that form: the same largest clique and, with the restarts (#2151), the same triangulation. */
	private static void sameSize(JSONObject before, String cellsKey, String triangulationKey, JSONObject run) {
		assertTrue(before + " vs " + run, before.getLong(cellsKey) > 0);
		assertEquals(before + " vs " + run, run.getLong("largest_clique_cells"), before.getLong(cellsKey));
		// with a core that has the restarts (#2151), sizing and running also agree on the plain order, the kept order and the restarts
		if (!before.isNull(triangulationKey)) {
			JSONObject a = before.getJSONObject(triangulationKey);
			JSONObject b = run.getJSONObject("triangulation");
			assertEquals(a + " vs " + b, a.toString(), b.toString());
			assertEquals(a.toString(), before.getLong(cellsKey), a.getLong("chosen_largest_clique_cells"));
			assertTrue(a.toString(), !a.getBoolean("safety_net_fired"));
		} else {
			assertTrue(run.toString(), run.isNull("triangulation"));
		}
	}

	/**
	 * The engine report tells what is on the class path, as the H9 run reads it before it starts: the MEBN plug-in is built from source in the
	 * reactor and has #2093; whether the core has #2124 depends on where it is loaded from (the released 4.49.0 jar does not), so this test
	 * checks that the report agrees with the classes themselves and does not assume either.
	 */
	@Test
	public void theEngineReportAgreesWithTheClassesOnThePath() throws Exception {
		JSONObject e = H9Query.engine();
		boolean tolerance = true;
		try {
			unbbayes.prs.bn.PotentialTable.class.getDeclaredField("NORMALIZE_TOLERANCE");
		} catch (NoSuchFieldException x) {
			tolerance = false;
		}
		assertEquals(e.toString(), tolerance, e.getBoolean("core_has_2124_tolerance"));
		boolean minFill = true;
		try {
			unbbayes.prs.bn.JunctionTreeAlgorithm.class.getDeclaredMethod("getMinFillNode", java.util.List.class);
		} catch (NoSuchMethodException x) {
			minFill = false;
		}
		assertEquals(e.toString(), minFill, e.getBoolean("core_has_2109_min_fill"));
		boolean restarts = true;
		try {
			unbbayes.prs.bn.JunctionTreeAlgorithm.class.getMethod("getLastTriangulationReport");
		} catch (NoSuchMethodException x) {
			restarts = false;
		}
		assertEquals(e.toString(), restarts, e.getBoolean("core_has_2151_restarts"));
		assertEquals(e.toString(), restarts, e.getJSONObject("triangulation_constants").length() == 5);
		assertTrue(e.toString(), e.getBoolean("exporter_hub_counts_default"));
		assertTrue(e.toString(), e.getBoolean("plugin_has_2093"));
		assertTrue(e.toString(), e.getString("core_source").length() > 0 && e.getString("plugin_source").length() > 0);
	}

	/** Sizing builds the SSBN and triangulates it, and stops there: no junction tree is compiled, so no clique table exists and nothing is propagated. */
	@Test
	public void sizingRunsNoInference() throws Exception {
		File dir = new File("src/test/resources/h9");
		org.json.JSONObject theory = new org.json.JSONObject(new String(java.nio.file.Files.readAllBytes(new File(dir, "h9-05/theory.json").toPath()),
				java.nio.charset.StandardCharsets.UTF_8));
		org.json.JSONObject fx = new org.json.JSONObject(new String(java.nio.file.Files.readAllBytes(new File(dir, "h9-05/case-00.json").toPath()),
				java.nio.charset.StandardCharsets.UTF_8));
		org.json.JSONObject q = fx.getJSONArray("queries").getJSONObject(1);
		TheoryExporter exporter = new TheoryExporter();
		unbbayes.prs.mebn.MultiEntityBayesianNetwork mebn = exporter.export(theory, "h9-05");
		java.util.List<String> before = new java.util.ArrayList<String>();
		Findings.load(mebn, fx, before);
		RoundTrip.SizesReached r = RoundTrip.sizesOnly(mebn, exporter, q.getString("attr"), q.getString("entity"));
		assertTrue(r.largestCliqueCells > 0);
		assertTrue("no junction tree must exist after sizing", r.network.getJunctionTree() == null);
	}

	/**
	 * R45 (#2076): the sizes pass sizes both forms of a query, and the value the cap compares with L is the larger of the two. h9-02 case-03 query 0
	 * is a query whose direct form has the larger clique (32 cells against the hub form's 12 on the development runs at 7996f19cc): a cap that sized
	 * only the hub form would keep it under an L of 12.
	 */
	@Test
	public void theSizesPassSizesBothFormsAndReportsTheLarger() throws Exception {
		JSONObject s = H9Query.sizes(new File("src/test/resources/h9"), "h9-02", "case-03", 0);
		long direct = s.getLong("direct_largest_clique_cells"), hub = s.getLong("hub_largest_clique_cells");
		assertTrue(s.toString(), direct > hub && hub > 0);
		assertEquals(s.toString(), direct, s.getLong("largest_clique_cells"));
		assertEquals("direct", s.getString("larger_form"));
		assertTrue("each form has its own triangulation report", s.has("triangulation") && s.has("hub_triangulation"));
		assertEquals("the sizes pass leaves the form switch alone", null, System.getProperty("h9.hubcounts"));
	}

	/** R45: the memory run's record names the form it was answered in, so a JVM started for the direct form can be checked to be one. */
	@Test
	public void theMemoryRecordNamesItsForm() throws Exception {
		File dir = new File("src/test/resources/h9");
		assertEquals("hub", H9Query.run(dir, "h9-05", "case-00", 0).getString("form"));
		System.setProperty("h9.hubcounts", "false");
		try {
			JSONObject direct = H9Query.run(dir, "h9-05", "case-00", 0);
			assertEquals("direct", direct.getString("form"));
			assertTrue(direct.toString(), direct.getDouble("difference") <= 1e-6);
		} finally {
			System.clearProperty("h9.hubcounts");
		}
	}

	/** R28's comparison (#2297): each form is answered on its own, within 1e-6 of the learner, and the two posteriors agree. */
	@Test
	public void eachFormIsAnsweredOnItsOwnAndTheTwoPosteriorsAgree() throws Exception {
		File dir = new File("src/test/resources/h9");
		JSONObject hub = H9Query.form(dir, "h9-05", "case-00", 0, true);
		JSONObject direct = H9Query.form(dir, "h9-05", "case-00", 0, false);
		assertEquals("hub", hub.getString("form"));
		assertEquals("direct", direct.getString("form"));
		assertTrue(hub.toString(), hub.getDouble("vs_learner") <= 1e-6 && direct.getDouble("vs_learner") <= 1e-6);
		assertTrue(hub.toString(), hub.getLong("largest_clique_cells") > 0 && direct.getLong("largest_clique_cells") > 0);
		assertTrue(!hub.has("error") && !direct.has("error"));
		assertEquals("the form switch is restored", null, System.getProperty("h9.hubcounts"));
		assertTrue("the triangulation report is in the record (the safety net is visible)", hub.has("triangulation") && direct.has("triangulation"));
		if (!hub.isNull("triangulation")) {
			assertTrue(hub.toString(), !hub.getJSONObject("triangulation").getBoolean("safety_net_fired"));
		}
		for (int i = 0; i < hub.getJSONArray("marginals").length(); i++) {
			assertEquals(hub.getJSONArray("marginals").getDouble(i), direct.getJSONArray("marginals").getDouble(i), 1e-6);
		}
	}

	/** A query that cannot be built is not "did not fit" (R34): the form's record says {@code not_built} with its error, not {@code out_of_memory}. */
	@Test
	public void aFormThatCannotBeBuiltIsNotBuiltAndNotOutOfMemory() throws Exception {
		File tmp = java.nio.file.Files.createTempDirectory("h9cmp").toFile();
		File dir = new File(tmp, "h9-05");
		dir.mkdirs();
		File src = new File("src/test/resources/h9/h9-05");
		for (String name : new String[] { "theory.json", "case-00.json" }) {
			String text = new String(java.nio.file.Files.readAllBytes(new File(src, name).toPath()), java.nio.charset.StandardCharsets.UTF_8);
			if (name.startsWith("case")) {
				JSONObject fx = new JSONObject(text);
				fx.getJSONArray("queries").getJSONObject(0).put("attr", "NoSuchAttribute");
				text = fx.toString();
			}
			java.nio.file.Files.write(new File(dir, name).toPath(), text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
		}
		for (boolean hub : new boolean[] { true, false }) {
			JSONObject r = H9Query.form(tmp, "h9-05", "case-00", 0, hub);
			assertEquals(r.toString(), "not_built", r.getString("error_kind"));
			assertTrue(r.toString(), !r.getString("error").contains("OutOfMemory") && !r.has("marginals"));
		}
	}

	/** R31: the pruning input of a query goes to the core's pruner and to a second one; the same pruner twice gives the same removed set, in both forms. */
	@Test
	public void thePrunerIdentityProbeComparesTwoPrunersOnTheSameInput() throws Exception {
		File dir = new File("src/test/resources/h9");
		String before = System.getProperty("h9.oldpruner");
		System.setProperty("h9.oldpruner", "unbbayes.util.dseparation.impl.MSeparationUtilityIncludingSeparators");
		try {
			for (boolean hub : new boolean[] { true, false }) {
				JSONObject r = H9Query.prune(dir, "h9-02", "case-00", 0, hub, 60000L);
				assertEquals(r.toString(), "identical", r.getString("status"));
				assertEquals(r.toString(), hub ? "hub" : "direct", r.getString("form"));
				assertTrue(r.toString(), r.getInt("nodes") > 0 && r.getJSONObject("new").getInt("removed") > 0);
				assertEquals(r.toString(), r.getJSONObject("new").getString("removed_sha256"), r.getJSONObject("old").getString("removed_sha256"));
				assertEquals(r.toString(), r.getInt("nodes"), r.getJSONObject("new").getInt("removed") + r.getJSONObject("new").getInt("kept"));
			}
			assertEquals("the probe is removed afterwards", null, RoundTrip.pruneProbe);
		} finally {
			if (before == null) {
				System.clearProperty("h9.oldpruner");
			} else {
				System.setProperty("h9.oldpruner", before);
			}
		}
	}

	/** Without a second pruner the record has the core's pruner only; a pruner that removes another set is reported as different. */
	@Test
	public void theProbeSaysWhenThereIsNoSecondPrunerAndWhenTheSetsDiffer() throws Exception {
		File dir = new File("src/test/resources/h9");
		String before = System.getProperty("h9.oldpruner");
		try {
			System.clearProperty("h9.oldpruner");
			assertEquals("no_old_pruner", H9Query.prune(dir, "h9-02", "case-00", 0, true, 1000L).getString("status"));
			System.setProperty("h9.oldpruner", NeverRemoves.class.getName());
			JSONObject r = H9Query.prune(dir, "h9-02", "case-00", 0, true, 60000L);
			assertEquals(r.toString(), "different", r.getString("status"));
			assertEquals(r.toString(), 0, r.getJSONObject("old").getInt("removed"));
		} finally {
			if (before == null) {
				System.clearProperty("h9.oldpruner");
			} else {
				System.setProperty("h9.oldpruner", before);
			}
		}
	}

	/** A d-separation utility that removes nothing: the set of a pruner that differs from the core's. */
	public static class NeverRemoves extends unbbayes.util.dseparation.impl.MSeparationUtilityIncludingSeparators {
		public static NeverRemoves newInstance() {
			return new NeverRemoves();
		}

		@Override
		public java.util.Set<unbbayes.prs.INode> getAllDSeparatedNodes(java.util.Set<unbbayes.prs.INode> considered, java.util.Set<unbbayes.prs.INode> from,
				java.util.Set<unbbayes.prs.INode> separators) {
			return new java.util.HashSet<unbbayes.prs.INode>();
		}
	}
}
