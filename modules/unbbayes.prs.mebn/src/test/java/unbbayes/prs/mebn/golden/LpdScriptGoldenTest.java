package unbbayes.prs.mebn.golden;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Translator;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic;
import unbbayes.prs.mebn.compiler.lpd.LpdParser;
import unbbayes.prs.mebn.ssbn.HeadlessMebn;
import unbbayes.prs.mebn.ssbn.HeadlessMebn.HeadlessMebnException;

/**
 * Golden tables of single LPD scripts (#2602): the forms of the language that no shipped example's SSBN exercises, so
 * {@link MebnExampleGoldenTest} cannot hold them.
 *
 * <p>Each case of {@code golden/scripts.json} puts its {@code script} on one resident node of a small test model, asks for
 * that node, and compares the table the compiler filled with the stored one in {@code golden/script-tables.json}, with the
 * same rules as the examples' tables ({@link MebnExampleGoldenTest#compareTables}). A case with an {@code error} must be
 * refused with that code instead. A case with a {@code kb} names a shipped example and its situation file, both from the
 * repository's root, instead of a test model; one with a {@code table} stores that SSBN node's table instead of the asked one's.
 * {@code otherInLpd2} says why the script translated to LPD 2 gives another table on purpose.
 * {@code pins} says which behaviour the case is there for.</p>
 *
 * <p>To rewrite the stored tables on purpose, run this class with {@code golden.regenerate=true} and review the diff; see
 * {@code docs/developer/mebn-golden-tests.md}.</p>
 */
@RunWith(Parameterized.class)
public class LpdScriptGoldenTest {

	private static final File SCRIPTS = new File("src/test/resources/golden/scripts.json");
	private static final File STORED = new File("src/test/resources/golden/script-tables.json");

	private final JSONObject script;

	/** @param id the case id, for the test name; @param script the case entry */
	public LpdScriptGoldenTest(String id, JSONObject script) {
		this.script = script;
	}

	/** @return one {id, case} pair per case of the list */
	@Parameters(name = "{0}")
	public static Collection<Object[]> cases() throws Exception {
		List<Object[]> out = new ArrayList<Object[]>();
		JSONArray cases = new JSONObject(GoldenCases.read(SCRIPTS)).getJSONArray("cases");
		for (int i = 0; i < cases.length(); i++) {
			out.add(new Object[] { cases.getJSONObject(i).getString("id"), cases.getJSONObject(i) });
		}
		return out;
	}

	/** The table the compiler fills from the script equals the stored one, or the script is refused with the stored code. */
	@Test
	public void theTableIsTheStoredOne() throws Exception {
		check(script.getString("script"), GoldenCases.regenerate());
	}

	/** The script that the syntax tree prints gives the same table, so the tree has everything the table depends on, grouped the same way. */
	@Test
	public void theSyntaxTreeMeansTheSame() throws Exception {
		LpdParser.Result parsed = LpdParser.parse(script.getString("script"));
		if (parsed.getScript() == null) {
			assertTrue(parsed.getErrors().toString(), script.has("error"));
			return;
		}
		check(parsed.getScript().toString(), false);
	}

	/** The script translated to LPD 2 gives the same table (#3164). A script that the old compiler refuses isn't translated. */
	@Test
	public void theTranslationMeansTheSame() throws Exception {
		HeadlessMebn.Model model = model();
		Lpd2Translator.Result translated = Lpd2Translator.translate(script.getString("script"),
				model.getMebn().getDomainResidentNode(script.getString("node")));
		if (translated.getScript() == null) {
			assertTrue(translated.getReason().getMessage(), script.has("error"));
			return;
		}
		boolean warned = false;
		for (LpdDiagnostic warning : translated.getWarnings()) {
			warned |= warning.getCode() == LpdDiagnostic.Code.CAN_CHANGE;
		}
		try {
			check(translated.getScript(), false);
		} catch (AssertionError e) {
			if (script.has("otherInLpd2")) {
				assertTrue("a table that changes needs a warning", warned);
				return;
			}
			throw new AssertionError(script.getString("script") + "\n" + translated.getScript() + "\n" + e.getMessage(), e);
		}
		assertTrue("the table must be another in LPD 2", !script.has("otherInLpd2"));
	}

	private HeadlessMebn.Model model() throws Exception {
		return script.has("kb")
				? HeadlessMebn.load(new File(GoldenCases.REPO, script.getString("model")), new File(GoldenCases.REPO, script.getString("kb")))
				: HeadlessMebn.load(new File("src/test/resources", script.getString("model")));
	}

	private void check(String text, boolean regenerate) throws Exception {
		String id = script.getString("id");
		HeadlessMebn.Model model = model();
		String name = script.getString("node");
		ResidentNode node = model.getMebn().getDomainResidentNode(name);
		assertNotNull(id + ": no node " + name, node);
		node.setTableFunction(text);
		JSONArray a = script.getJSONArray("args");
		String[] args = new String[a.length()];
		for (int i = 0; i < args.length; i++) {
			args[i] = a.getString(i);
		}
		HeadlessMebn.Result result;
		try {
			result = HeadlessMebn.query(model, GoldenCases.entities(script), findings(),
					Collections.singletonList(new HeadlessMebn.Question(name, args)),
					new HeadlessMebn.Options().timeoutMillis(GoldenCases.QUERY_TIMEOUT_MS).nodeTables(true));
		} catch (HeadlessMebnException e) {
			assertEquals(id + ": " + e.getMessage(), script.optString("error", "(a table)"), e.getCode().name());
			return;
		}
		assertTrue(id + ": must be refused with " + script.optString("error"), !script.has("error"));
		HeadlessMebn.NodeTable table = result.getNodeTables().get(script.optString("table", name + "__" + String.join("_", args)));
		assertNotNull(id + ": no table for the node in " + result.getNodeTables().keySet(), table);
		JSONObject actual = GoldenCases.tableEntry(table);
		if (regenerate) {
			store(id, actual);
			return;
		}
		JSONObject stored = stored();
		assertTrue(id + ": no stored table; run with -D" + GoldenCases.REGENERATE + "=true to write it", stored.has(id));
		MebnExampleGoldenTest.compareTables(id, new JSONArray().put(stored.getJSONObject(id)), new JSONArray().put(actual));
	}

	/** The findings of the script, each as [node, argument, state]: what the facts of the example don't say (#4183). */
	private java.util.List<HeadlessMebn.Finding> findings() throws Exception {
		java.util.List<HeadlessMebn.Finding> out = new java.util.ArrayList<HeadlessMebn.Finding>();
		JSONArray all = script.optJSONArray("findings");
		for (int i = 0; all != null && i < all.length(); i++) {
			JSONArray each = all.getJSONArray(i);
			out.add(new HeadlessMebn.Finding(each.getString(0), new String[] { each.getString(1) }, each.getString(2)));
		}
		return out;
	}

	private static JSONObject stored() throws Exception {
		return STORED.isFile() ? new JSONObject(GoldenCases.read(STORED)) : new JSONObject();
	}

	/** Rewrites the stored file with this case's table: one line per case, in the order of the list. */
	private static void store(String id, JSONObject table) throws Exception {
		JSONObject all = stored().put(id, table);
		StringBuilder text = new StringBuilder("{");
		for (Object[] c : cases()) {
			if (all.has((String) c[0])) {
				text.append(text.length() == 1 ? "\n " : ",\n ").append(JSONObject.quote((String) c[0])).append(": ")
						.append(all.getJSONObject((String) c[0]));
			}
		}
		Files.write(STORED.toPath(), text.append("\n}\n").toString().getBytes(StandardCharsets.UTF_8));
	}
}
