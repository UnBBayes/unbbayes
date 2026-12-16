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
		}
	}
}
