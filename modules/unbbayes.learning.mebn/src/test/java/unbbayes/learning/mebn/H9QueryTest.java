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
	}

	/** The size before inference is the engine's own triangulation, so it is the largest clique that the full run then builds. */
	@Test
	public void theLargestCliqueBeforeInferenceIsWhatTheRunBuilds() throws Exception {
		File dir = new File("src/test/resources/h9");
		for (int q = 0; q < 5; q++) {
			JSONObject before = H9Query.sizes(dir, "h9-05", "case-00", q);
			JSONObject run = H9Query.run(dir, "h9-05", "case-00", q);
			assertTrue(before + " vs " + run, before.getLong("largest_clique_cells") > 0);
			assertEquals(before.toString(), run.getLong("largest_clique_cells"), before.getLong("largest_clique_cells"));
			// with a core that has the restarts (#2151), sizing and running also agree on the plain order, the kept order and the restarts
			if (!before.isNull("triangulation")) {
				JSONObject a = before.getJSONObject("triangulation");
				JSONObject b = run.getJSONObject("triangulation");
				assertEquals(a + " vs " + b, a.toString(), b.toString());
				assertEquals(a.toString(), before.getLong("largest_clique_cells"), a.getLong("chosen_largest_clique_cells"));
				assertTrue(a.toString(), !a.getBoolean("safety_net_fired"));
			} else {
				assertTrue(run.toString(), run.isNull("triangulation"));
			}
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

	/** R28's comparison of the two forms (#2297): both answer, each is within 1e-6 of the learner, and the measured difference between them is reported. */
	@Test
	public void theComparisonReportsTheMeasuredDifferenceBetweenTheHubAndTheDirectForm() throws Exception {
		java.util.List<JSONObject> halves = new java.util.ArrayList<JSONObject>();
		JSONObject r = H9Query.compare(new File("src/test/resources/h9"), "h9-05", "case-00", 0, halves::add);
		assertEquals(r.toString(), "h9-05:case-00:0", r.getString("key"));
		assertTrue(r.toString(), r.has("hub_vs_direct") && r.getDouble("hub_vs_direct") <= 1e-6);
		assertTrue(r.toString(), r.getDouble("hub_vs_learner") <= 1e-6 && r.getDouble("direct_vs_learner") <= 1e-6);
		assertTrue(r.toString(), r.getLong("hub_largest_clique_cells") > 0 && r.getLong("direct_largest_clique_cells") > 0);
		assertTrue(r.toString(), !r.has("hub_error") && !r.has("direct_error"));
		assertEquals("the hub half is reported before the direct half runs", 1, halves.size());
		assertTrue(halves.get(0).toString(), halves.get(0).has("hub_vs_learner") && !halves.get(0).has("direct_vs_learner"));
		assertEquals("the form switch is restored", null, System.getProperty("h9.hubcounts"));
	}

	/** The retry of a direct half that ran out of memory runs the direct form first; the record is the same but for the order. */
	@Test
	public void theDirectFirstOrderGivesTheSameDifferences() throws Exception {
		File dir = new File("src/test/resources/h9");
		JSONObject a = H9Query.compare(dir, "h9-05", "case-00", 1, null);
		JSONObject b = H9Query.compare(dir, "h9-05", "case-00", 1, true, null);
		assertEquals("hub_first", a.getString("order"));
		assertEquals("direct_first", b.getString("order"));
		assertEquals(a.getDouble("hub_vs_direct"), b.getDouble("hub_vs_direct"), 1e-12);
		assertEquals(a.getLong("hub_largest_clique_cells"), b.getLong("hub_largest_clique_cells"));
		assertEquals(a.getLong("direct_largest_clique_cells"), b.getLong("direct_largest_clique_cells"));
	}

	/** A query that cannot be built is not "did not fit" (R34): the form's record says {@code not_built}, not {@code out_of_memory}. */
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
		JSONObject r = H9Query.compare(tmp, "h9-05", "case-00", 0, null);
		for (String form : new String[] { "hub", "direct" }) {
			assertEquals(r.toString(), "not_built", r.getString(form + "_error_kind"));
			assertTrue(r.toString(), !r.getString(form + "_error").contains("OutOfMemory"));
		}
		assertTrue(r.toString(), !r.has("hub_vs_direct"));
	}
}
