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
 * questions, the same SSBN size, the same states and the same posteriors within 1e-6; a question the engine cannot answer
 * must fail with the same error code.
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
 * {@code mvn test -Dtest='MebnExampleGolden*Test' -Dgolden.regenerate=true} in this module, then review the diff. See
 * {@code docs/developer/mebn-golden-tests.md}.</p>
 *
 * <p>The cases are run in {@link #PARTS} parts, this class and {@link MebnExampleGoldenPart2Test}, so that the module's two
 * Surefire forks run them side by side (#2689): one class took 108 of the module's 155 s on CI. Every case is in exactly one
 * part ({@code MebnExampleListTest} checks it), and each is run and asserted the same way as before.</p>
 */
@RunWith(Parameterized.class)
public class MebnExampleGoldenTest {

	private final JSONObject golden;

	/** @param id the case id, for the test name; @param golden the case entry */
	public MebnExampleGoldenTest(String id, JSONObject golden) {
		this.golden = golden;
	}

	/** The number of classes the cases are split over: this one and {@link MebnExampleGoldenPart2Test}. */
	static final int PARTS = 2;

	/** @return one {id, case} pair per case of part 1 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> cases() throws Exception {
		return part(1);
	}

	/**
	 * The cases of one part: case i (counted from 0 in {@code cases.json}) is in part {@code i % PARTS + 1}. Taking every
	 * other case, not the first half, spreads the slow examples (the StarTrek and Lahore cases are next to each other in the
	 * list) over both parts.
	 *
	 * @param k the part, 1 to {@link #PARTS}
	 * @return one {id, case} pair per case of that part
	 */
	static List<Object[]> part(int k) throws Exception {
		if (k < 1 || k > PARTS) {
			throw new IllegalArgumentException("part " + k + " is not 1 to " + PARTS);
		}
		List<Object[]> out = new ArrayList<Object[]>();
		JSONArray cases = GoldenCases.list().getJSONArray("cases");
		for (int i = 0; i < cases.length(); i++) {
			if (i % PARTS + 1 == k) {
				JSONObject c = cases.getJSONObject(i);
				out.add(new Object[] { c.getString("id"), c });
			}
		}
		return out;
	}

	/** The engine's answers to the case's questions equal the expected file's. */
	@Test
	public void answersMatchTheExpectedFile() throws Exception {
		check(golden);
	}

	/**
	 * Runs one case and compares it with its expected file and tables file, or rewrites both with
	 * {@code -Dgolden.regenerate=true}: the whole test of a case, shared by every part.
	 *
	 * @param golden the case entry of {@code cases.json}
	 */
	static void check(JSONObject golden) throws Exception {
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
			for (int s = 0; s < ep.length(); s++) {
				double want = ep.getDouble(s);
				double got = ap.getDouble(s);
				if (Math.abs(want - got) > GoldenCases.TOL) {
					fail(q + ": P(" + ea.getJSONArray("states").getString(s) + ") is " + got + ", expected " + want
							+ " (within " + GoldenCases.TOL + ")");
				}
			}
		}
	}
}
