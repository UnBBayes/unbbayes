package unbbayes.prs.mebn.golden;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

/**
 * Golden tests of the shipped MEBN examples (#1771): every case of {@code golden/cases.json} loads its example (UBF model and
 * PR-OWL 1 ontology, with its PowerLoom facts when the case names them), asks the questions {@link GoldenCases} derives from
 * the model, and compares every answer with the committed expected file {@code golden/expected/<id>.json}: the same
 * questions, the same SSBN size, the same states and the same posteriors within 1e-6, each answer divided by its own sum,
 * which must be 1 within 5e-5 (#2851); a question the engine cannot answer must fail with the same error code.
 *
 * <p>The same run checks the LPD tables (#2012): every table the compiler filled in those SSBNs must equal the stored one in
 * {@code golden/tables/<id>.json} within 1e-12, and each stored table's SHA-256 must match its stored values. The same keys
 * must be there: a table that appears or disappears is a change too.</p>
 *
 * <p>The expected files are regression values: they hold what the engine answers today, so any change in a posterior shows
 * up here. Where a known bug moves them, the case lists the issue. Where values were derived without UnBBayes, the derivation
 * is its own test ({@code VehicleIdentificationByHandTest}, the VehicleIdentification and StarTrek checks of
 * {@code HeadlessMebnTest}).</p>
 *
 * <p>To rewrite the expected files on purpose (an engine change that moves posteriors for a reason, or a new case):
 * {@code mvn test -Dtest=MebnExampleGoldenTest -Dgolden.regenerate=true} in this module, then review the diff. See
 * {@code docs/developer/mebn-golden-tests.md}.</p>
 */
@RunWith(Parameterized.class)
public class MebnExampleGoldenTest {

	private final JSONObject golden;

	/** @param id the case id, for the test name; @param golden the case entry */
	public MebnExampleGoldenTest(String id, JSONObject golden) {
		this.golden = golden;
	}

	/** @return one {id, case} pair per case of the list */
	@Parameters(name = "{0}")
	public static Collection<Object[]> cases() throws Exception {
		List<Object[]> out = new ArrayList<Object[]>();
		JSONArray cases = GoldenCases.list().getJSONArray("cases");
		for (int i = 0; i < cases.length(); i++) {
			JSONObject c = cases.getJSONObject(i);
			out.add(new Object[] { c.getString("id"), c });
		}
		return out;
	}

	/** The engine's answers to the case's questions equal the expected file's. */
	@Test
	public void answersMatchTheExpectedFile() throws Exception {
		JSONObject actual = GoldenCases.run(golden);
		JSONArray tables = (JSONArray) actual.remove("tables");
		assertTrue(golden.getString("id") + " asks no question: its model and knowledge base have no entity of any node's"
				+ " argument types (give the case a knowledge base, or exclude the file)", actual.getJSONArray("answers").length() > 0);
		File file = GoldenCases.expectedFile(golden);
		File tablesFile = GoldenCases.tablesFile(golden);
		if (GoldenCases.regenerate()) {
			Files.write(file.toPath(), (actual.toString(1) + "\n").getBytes(StandardCharsets.UTF_8));
			GoldenCases.TABLES.mkdirs();
			Files.write(tablesFile.toPath(), GoldenCases.tablesFileText(golden.getString("id"), tables).getBytes(StandardCharsets.UTF_8));
			return;
		}
		assertTrue("No expected file " + file + " for case " + golden.getString("id")
				+ ": run with -D" + GoldenCases.REGENERATE + "=true to write it", file.isFile());
		compare(new JSONObject(GoldenCases.read(file)), actual);
		assertTrue("No tables file " + tablesFile + " for case " + golden.getString("id")
				+ ": run with -D" + GoldenCases.REGENERATE + "=true to write it", tablesFile.isFile());
		compareTables(golden.getString("id"), new JSONObject(GoldenCases.read(tablesFile)).getJSONArray("tables"), tables);
	}

	/**
	 * Fails on the first difference between the stored and the actual LPD tables of a case (#2012): the same keys in the same
	 * order, the same variables and cell count, and then either (a table stored with its values) each stored SHA-256 equal to
	 * the one computed from its stored values and every cell within {@link GoldenCases#TABLE_TOL}, or (a larger table, stored
	 * by its SHA-256 only) the same SHA-256, which is exact equality.
	 */
	static void compareTables(String id, JSONArray expected, JSONArray actual) {
		List<String> ek = new ArrayList<String>();
		List<String> ak = new ArrayList<String>();
		for (int i = 0; i < expected.length(); i++) {
			ek.add(expected.getJSONObject(i).getString("key"));
		}
		for (int i = 0; i < actual.length(); i++) {
			ak.add(actual.getJSONObject(i).getString("key"));
		}
		assertEquals(id + ": the tables (a node or a parent appeared or disappeared)", ek, ak);
		for (int i = 0; i < expected.length(); i++) {
			JSONObject e = expected.getJSONObject(i);
			JSONObject a = actual.getJSONObject(i);
			String t = id + ": table " + e.getString("key");
			assertEquals(t + ": variables", e.getJSONArray("variables").toString(), a.getJSONArray("variables").toString());
			assertEquals(t + ": number of cells", e.getInt("cells"), a.getInt("cells"));
			if (!e.has("values")) {
				assertEquals(t + ": the table (" + e.getInt("cells") + " cells, stored by its SHA-256 only) changed; regenerate in a"
						+ " scratch copy and compare the cells to see where", e.getString("sha256"), a.getString("sha256"));
				continue;
			}
			assertEquals(t + ": the stored SHA-256 does not match the stored values (edited by hand?)", e.getString("sha256"),
					GoldenCases.sha256(e.getJSONArray("variables"), e.getJSONArray("values")));
			JSONArray ev = e.getJSONArray("values");
			JSONArray av = a.getJSONArray("values");
			assertEquals(t + ": number of cells", ev.length(), av.length());
			for (int c = 0; c < ev.length(); c++) {
				if (Math.abs(ev.getDouble(c) - av.getDouble(c)) > GoldenCases.TABLE_TOL) {
					fail(t + ": cell " + c + " is " + av.getDouble(c) + ", expected " + ev.getDouble(c) + " (within "
							+ GoldenCases.TABLE_TOL + ")");
				}
			}
		}
	}

	/** Fails on the first difference between an expected and an actual case result. */
	static void compare(JSONObject expected, JSONObject actual) {
		String id = expected.getString("id");
		assertEquals(id + ": model", expected.getString("model"), actual.getString("model"));
		assertEquals(id + ": knowledge base", String.valueOf(expected.get("kb")), String.valueOf(actual.get("kb")));
		JSONArray e = expected.getJSONArray("answers");
		JSONArray a = actual.getJSONArray("answers");
		List<String> eq = new ArrayList<String>();
		List<String> aq = new ArrayList<String>();
		for (int i = 0; i < e.length(); i++) {
			eq.add(GoldenCases.label(e.getJSONObject(i)));
		}
		for (int i = 0; i < a.length(); i++) {
			aq.add(GoldenCases.label(a.getJSONObject(i)));
		}
		assertEquals(id + ": the questions (the model's nodes or entities changed?)", eq, aq);
		for (int i = 0; i < e.length(); i++) {
			JSONObject ea = e.getJSONObject(i);
			JSONObject aa = a.getJSONObject(i);
			String q = id + ": " + GoldenCases.label(ea);
			if (ea.has("error") || aa.has("error")) {
				assertEquals(q + ": error code", ea.optString("error", "(an answer)"), aa.optString("error", "(an answer)"));
				continue;
			}
			assertEquals(q + ": SSBN nodes", ea.getInt("ssbnNodes"), aa.getInt("ssbnNodes"));
			assertEquals(q + ": states", ea.getJSONArray("states").toString(), aa.getJSONArray("states").toString());
			JSONArray ep = ea.getJSONArray("marginals");
			JSONArray ap = aa.getJSONArray("marginals");
			assertEquals(q + ": number of probabilities", ep.length(), ap.length());
			double wantSum = sum(q + ": the stored answer", ep);
			double gotSum = sum(q + ": the answer", ap);
			for (int s = 0; s < ep.length(); s++) {
				double want = ep.getDouble(s) / wantSum;
				double got = ap.getDouble(s) / gotSum;
				if (!(Math.abs(want - got) <= GoldenCases.TOL)) {
					fail(q + ": P(" + ea.getJSONArray("states").getString(s) + ") is " + got + ", expected " + want
							+ " (within " + GoldenCases.TOL + "; each answer divided by its sum)");
				}
			}
		}
	}

	/** @return the sum of an answer's probabilities, which must be 1 within {@link GoldenCases#SUM_TOL} */
	private static double sum(String what, JSONArray probabilities) {
		double sum = 0;
		for (int s = 0; s < probabilities.length(); s++) {
			sum += probabilities.getDouble(s);
		}
		if (!(Math.abs(sum - 1) <= GoldenCases.SUM_TOL)) {
			fail(what + " " + probabilities + " sums to " + sum + ", not to 1 (within " + GoldenCases.SUM_TOL + ")");
		}
		return sum;
	}
}
