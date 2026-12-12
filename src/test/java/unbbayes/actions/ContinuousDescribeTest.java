package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * describe_network on a hybrid network (#1206): the continuous nodes come through flagged
 * read-only, with their distribution; discrete nodes are described as before.
 */
public class ContinuousDescribeTest extends ActionTestSupport {

	private static final String CN = "src/test/resources/testCases/net/CN.xml";

	private JSONObject node(JSONObject described, String name) {
		JSONArray nodes = described.getJSONArray("nodes");
		for (int i = 0; i < nodes.length(); i++) {
			if (nodes.getJSONObject(i).getString("name").equals(name)) {
				return nodes.getJSONObject(i);
			}
		}
		throw new AssertionError("no node " + name);
	}

	/** Opening CN.xml keeps all four nodes; the three continuous ones are read-only with a distribution. */
	@Test
	public void continuousNodesAreReadOnlyWithTheirDistribution() {
		JSONObject opened = ok("open_network", "{'path': '" + new File(CN).getAbsolutePath() + "'}");
		assertEquals(4, opened.getJSONArray("nodes").length());

		// a root: one normal, no parents
		JSONObject c0 = node(opened, "C0");
		assertEquals("continuous", c0.getString("type"));
		assertTrue(c0.getBoolean("readOnly"));
		JSONObject f0 = c0.getJSONObject("distribution").getJSONArray("functions").getJSONObject(0);
		assertEquals(10.0, f0.getDouble("mean"), 0);
		assertEquals(10.0, f0.getDouble("variance"), 0);
		assertEquals(0, f0.getJSONArray("constants").length());

		// C2 has a discrete parent (C3) and two continuous ones: one function per state of C3
		JSONObject d2 = node(opened, "C2").getJSONObject("distribution");
		assertEquals("normal", d2.getString("kind"));
		assertEquals("C3", d2.getJSONArray("discreteParents").getString(0));
		assertEquals("C0", d2.getJSONArray("continuousParents").getString(0));
		assertEquals("C1", d2.getJSONArray("continuousParents").getString(1));
		JSONArray functions = d2.getJSONArray("functions");
		assertEquals(2, functions.length());
		assertEquals(1.0, functions.getJSONObject(0).getJSONArray("constants").getDouble(0), 0);
		assertEquals(0.0, functions.getJSONObject(1).getJSONArray("constants").getDouble(1), 0);
		assertTrue(functions.getJSONObject(0).getJSONObject("given").has("C3"));
		assertFalse(functions.getJSONObject(0).getJSONObject("given").getString("C3")
				.equals(functions.getJSONObject(1).getJSONObject("given").getString("C3")));

		// the discrete node is described as before
		JSONObject c3 = node(opened, "C3");
		assertEquals("chance", c3.getString("type"));
		assertFalse(c3.has("readOnly"));
		assertFalse(c3.has("distribution"));
	}
}
