package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * #2592: the MEBN plug-in refuses an SSBN over its cell budgets before any table is built. H9's queries and the sizes pass turn the budgets
 * off (and so does the sample Grounder: GrounderTest.aWorldOverTheMebnCellBudgetsIsStillGrounded), so they measure every query as before and do not depend on the heap; only {@code Main query} keeps them. The budgets are set here to
 * 1 cell through their system properties, so every SSBN is over them.
 */
public class EngineBudgetsTest {

	private static final String TABLE = "unbbayes.mebn.maxTableCells";
	private static final String TREE = "unbbayes.mebn.maxJunctionTreeCells";
	private String oldTable, oldTree;

	@Before
	public void tinyBudgets() {
		try {
			Class.forName("unbbayes.prs.mebn.ssbn.exception.SSBNTableTooLargeException");
		} catch (ClassNotFoundException e) {
			Assume.assumeNoException("a MEBN plug-in before 1.23.0 has no cell budgets", e);
		}
		oldTable = System.getProperty(TABLE);
		oldTree = System.getProperty(TREE);
		System.setProperty(TABLE, "1");
		System.setProperty(TREE, "1");
	}

	@After
	public void restore() {
		put(TABLE, oldTable);
		put(TREE, oldTree);
	}

	private static void put(String key, String value) {
		if (value == null) {
			System.clearProperty(key);
		} else {
			System.setProperty(key, value);
		}
	}

	private MultiEntityBayesianNetwork mebn;
	private TheoryExporter exporter;
	private JSONObject query;

	private void load() throws Exception {
		File dir = new File("src/test/resources/h9");
		JSONObject theory = new JSONObject(new String(Files.readAllBytes(new File(dir, "h9-05/theory.json").toPath()), StandardCharsets.UTF_8));
		JSONObject fx = new JSONObject(new String(Files.readAllBytes(new File(dir, "h9-05/case-00.json").toPath()), StandardCharsets.UTF_8));
		query = fx.getJSONArray("queries").getJSONObject(1);
		exporter = new TheoryExporter();
		mebn = exporter.export(theory, "h9-05");
		Findings.load(mebn, fx, new ArrayList<String>());
	}

	/** The sizes pass still sizes an SSBN over both budgets. */
	@Test
	public void theSizesPassIgnoresTheBudgets() throws Exception {
		load();
		long cells = RoundTrip.largestCliqueBeforeInference(mebn, exporter, query.getString("attr"), query.getString("entity"));
		assertTrue("a size: " + cells, cells > 1);
	}

	/** H9's query (the exporter form) still answers an SSBN over both budgets. */
	@Test
	public void h9QueriesIgnoreTheBudgets() throws Exception {
		load();
		RoundTrip.Result r = RoundTrip.query(mebn, exporter, query.getString("attr"), query.getString("entity"));
		double sum = 0;
		for (double p : r.marginals) {
			sum += p;
		}
		assertEquals("the engine works in floats", 1.0, sum, 1e-5);
	}

	/** Main's query keeps them: the same SSBN is refused with the plug-in's error. */
	@Test
	public void mainsQueryKeepsTheBudgets() throws Exception {
		load();
		try {
			RoundTrip.queryWithEngineBudgets(mebn, RoundTrip.nativeGates(exporter), query.getString("attr"), query.getString("entity"));
			fail("a 1-cell budget refuses every SSBN");
		} catch (Exception e) {
			assertEquals(e.toString(), Main.SSBN_TABLE_TOO_LARGE, e.getClass().getName());
			assertTrue(Main.notBuiltReason(e), Main.notBuiltReason(e).contains("cell budget"));
			assertEquals("TOO_LARGE", Main.notBuiltCode(e));
		}
	}
}
