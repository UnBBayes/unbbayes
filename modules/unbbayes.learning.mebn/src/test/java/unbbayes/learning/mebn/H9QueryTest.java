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
}
