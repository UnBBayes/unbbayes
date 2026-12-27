package unbbayes.learning.mebn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * #3684: the most common value (MODE) of related rows as a parent, written exactly through a helper node. C rows belong to a P row through f. Y on P has the
 * parents Other, on the same row, and the most common Cause of its C rows; Z has the most common Cause only, with a gate; Sib on C has the most common
 * Cause of the other C rows of the same P. Every answer is compared with a count over all the values that aren't known.
 */
public class ModeHelperTest {

	private static final double TOL = 1e-6;
	private static final String DOWN = "[{\"fk\":\"f\",\"fwd\":false}]", ACROSS = "[{\"fk\":\"f\",\"fwd\":true},{\"fk\":\"f\",\"fwd\":false}]";

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** The probability of the first state in a row of a table: another one for each row. */
	private static double first(int row) {
		return (1 + row) / 32.0;
	}

	private static double prior(int state, int r) {
		return 2.0 * (state + 1) / (r * (r + 1));
	}

	private static String rows(int n) {
		StringBuilder s = new StringBuilder("[");
		for (int i = 0; i < n; i++) {
			s.append(i > 0 ? "," : "").append(String.format(Locale.ROOT, "[%.12f,%.12f]", first(i), 1 - first(i)));
		}
		return s.append("]").toString();
	}

	private static String family(String name, String type, String features, String gate, int rows) {
		return "\"" + name + "\":{\"entity_type\":\"" + type + "\",\"states\":2,\"arcs\":[{}],\"map\":{\"features\":[" + features + "],\"gate\":" + gate + ",\"table\":" + rows(rows) + "}}";
	}

	private static JSONObject theory(int r) throws Exception {
		StringBuilder cause = new StringBuilder("[[");
		for (int s = 0; s < r; s++) {
			cause.append(s > 0 ? "," : "").append(String.format(Locale.ROOT, "%.12f", prior(s, r)));
		}
		String mode = "{\"path\":" + DOWN + ",\"attr\":\"Cause\",\"agg\":[\"MODE\"]}";
		return new JSONObject("{\"format\":\"mebn-learning-theory/1\",\"schema\":{\"types\":[\"P\",\"C\"],\"fks\":[{\"name\":\"f\",\"src\":\"C\",\"dst\":\"P\"}],"
				+ "\"attrs\":[{\"name\":\"Cause\",\"etype\":\"C\",\"r\":" + r + "},{\"name\":\"Other\",\"etype\":\"P\",\"r\":2},{\"name\":\"Y\",\"etype\":\"P\",\"r\":2},"
				+ "{\"name\":\"Z\",\"etype\":\"P\",\"r\":2},{\"name\":\"Sib\",\"etype\":\"C\",\"r\":2}],\"subs\":{\"P\":[\"P_s\"]},"
				+ "\"order\":[\"Cause\",\"Other\",\"Y\",\"Z\",\"Sib\"]},\"subclass_shares\":{\"P_s\":0.3},\"families\":{"
				+ "\"Cause\":{\"entity_type\":\"C\",\"states\":" + r + ",\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,\"table\":" + cause + "]]}},"
				+ "\"Other\":{\"entity_type\":\"P\",\"states\":2,\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,\"table\":[[0.4,0.6]]}},"
				+ family("Y", "P", "{\"path\":[],\"attr\":\"Other\",\"agg\":[\"VALUE\"]}," + mode, "null", 2 * (r + 1)) + ","
				+ family("Z", "P", mode, "{\"sub\":\"P_s\",\"positive\":true}", r + 2) + ","
				+ family("Sib", "C", mode.replace(DOWN, ACROSS), "null", r + 1) + "}}");
	}

	/** Rows c0, c1, ... of p1; -1 is a value that isn't known. */
	private static JSONObject findings(int[] causes, int other, boolean inSub) throws Exception {
		JSONArray cs = new JSONArray(), pairs = new JSONArray(), values = new JSONArray();
		for (int i = 0; i < causes.length; i++) {
			cs.put("c" + i);
			pairs.put(new JSONArray().put("c" + i).put("p1"));
			values.put(causes[i] < 0 ? JSONObject.NULL : (Object) causes[i]);
		}
		return new JSONObject().put("entities", new JSONObject().put("P", new JSONArray().put("p1")).put("C", cs)).put("relations", new JSONObject().put("f", pairs))
				.put("subclasses", new JSONObject().put("P_s", new JSONArray().put(inSub)))
				.put("states", new JSONObject().put("values", new JSONObject().put("Cause", values).put("Other", new JSONArray().put(other))));
	}

	private static TheoryExporter exporter() {
		TheoryExporter exporter = new TheoryExporter();
		exporter.setModeHelpers(true);
		return exporter;
	}

	private static double[] ask(int r, String node, String of, int[] causes, int other, boolean inSub) throws Exception {
		TheoryExporter exporter = exporter();
		MultiEntityBayesianNetwork mebn = exporter.export(theory(r), "M");
		assertEquals(Collections.emptyList(), exporter.getNotExported());
		Findings.load(mebn, findings(causes, other, inSub), Arrays.asList("Other", "Cause"));
		return RoundTrip.queryWithEngineBudgets(mebn, RoundTrip.nativeGates(exporter), node, of).marginals;
	}

	/** The mode as the learner has it: the first of the largest counts, or r with no row. */
	private static int mode(int[] counts) {
		int best = 0, all = 0;
		for (int s = 0; s < counts.length; s++) {
			all += counts[s];
			best = counts[s] > counts[best] ? s : best;
		}
		return all == 0 ? counts.length : best;
	}

	/** The probability of each mode, from every way to fill in what isn't known. */
	private static double[] modes(int r, int[] causes) {
		double[] p = new double[r + 1];
		fill(r, causes, 0, 1, new int[r], p);
		return p;
	}

	private static void fill(int r, int[] causes, int at, double weight, int[] counts, double[] p) {
		if (at == causes.length) {
			p[mode(counts)] += weight;
			return;
		}
		for (int s = 0; s < r; s++) {
			if (causes[at] < 0 || causes[at] == s) {
				counts[s]++;
				fill(r, causes, at + 1, causes[at] < 0 ? weight * prior(s, r) : weight, counts, p);
				counts[s]--;
			}
		}
	}

	private static double[] expected(int r, int[] causes, int offset) {
		double[] m = modes(r, causes);
		double yes = 0;
		for (int s = 0; s <= r; s++) {
			yes += m[s] * first(offset + s);
		}
		return new double[] { yes, 1 - yes };
	}

	private static void check(int r, int[] causes) throws Exception {
		String at = r + " states, " + Arrays.toString(causes);
		for (int other = 0; other < 2; other++) {
			assertArrayEquals("Y, " + at + ", Other " + other, expected(r, causes, other * (r + 1)), ask(r, "Y", "p1", causes, other, true), TOL);
		}
		assertArrayEquals("Z in its class, " + at, expected(r, causes, 0), ask(r, "Z", "p1", causes, 0, true), TOL);
		assertArrayEquals("Z not in its class, " + at, new double[] { first(r + 1), 1 - first(r + 1) }, ask(r, "Z", "p1", causes, 0, false), TOL);
	}

	@Test
	public void noRelatedRowIsACaseOfItsOwnAndKeepsTheOtherParent() throws Exception {
		for (int r : new int[] { 2, 3, 5 }) {
			check(r, new int[0]);
		}
	}

	@Test
	public void aTieGivesTheFirstStateAndEveryAnswerIsTheCountsOwn() throws Exception {
		check(2, new int[] { 1, 0 });
		check(2, new int[] { 1, 1, 0 });
		check(3, new int[] { 2, 1 });
		check(3, new int[] { 2, 2, 1, 1, 0 });
		check(5, new int[] { 4, 3, 4, 3, 1 });
		check(5, new int[] { 4 });
	}

	@Test
	public void valuesThatArentKnownAreAddedUp() throws Exception {
		check(2, new int[] { -1, -1, 1, 0 });
		check(3, new int[] { -1, 2, -1, -1 });
		check(5, new int[] { -1, -1, 4, 0 });
	}

	@Test
	public void aRowDoesNotCountItself() throws Exception {
		for (int[] causes : new int[][] { { 2 }, { 2, 1 }, { 2, 0, 1 }, { 2, -1, 1, -1 } }) {
			assertArrayEquals(Arrays.toString(causes), expected(3, Arrays.copyOfRange(causes, 1, causes.length), 0), ask(3, "Sib", "c0", causes, 0, true), TOL);
		}
	}

	/** (states + 1) x states^rows cells at most 2^20: 18 rows with 2 states, 11 with 3, 7 with 5. */
	@Test
	public void theLargestTablesThatAreOfferedAnswer() throws Exception {
		for (int[] size : new int[][] { { 2, 18 }, { 3, 11 }, { 5, 7 } }) {
			int[] causes = new int[size[1]];
			Arrays.fill(causes, -1);
			causes[0] = size[0] - 1;
			assertArrayEquals(size[0] + " states", expected(size[0], causes, 0), ask(size[0], "Y", "p1", causes, 0, true), TOL);
		}
	}

	@Test
	public void theReportHasTheTableOfTheHelper() throws Exception {
		JSONObject theory = theory(2);
		JSONObject map = theory.getJSONObject("families").getJSONObject("Y").getJSONObject("map");
		for (int rows : new int[] { 18, 19 }) {
			map.put("related", new JSONArray("[{\"max\":1},{\"max\":" + rows + "}]"));
			TheoryExporter exporter = exporter();
			exporter.export(theory, "M");
			JSONObject y = exporter.getReport().getJSONObject("families").getJSONObject("Y");
			assertEquals("exact", y.getString("fidelity"));
			assertEquals(rows + Math.log(3) / Math.log(2), y.getDouble("mode_table_cells_log2"), 1e-9);
			assertEquals("the family's own table reads Other and the helper: 2 x 2 x 3 cells", Math.log(12) / Math.log(2), y.getDouble("table_cells_log2"), 1e-9);
			assertEquals(rows + " rows", rows == 18, y.getBoolean("buildable_on_training_data"));
		}
	}

	@Test
	public void itIsStillNotExportedUnlessAsked() throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		exporter.export(theory(2), "M");
		assertEquals(3, exporter.getNotExported().size());
		assertTrue(exporter.getReport().getBoolean("approximated"));
	}

	@Test
	public void theCommandWritesItOnlyWithItsOption() throws Exception {
		File dir = tmp.newFolder(), theory = new File(dir, "theory.json"), facts = new File(dir, "findings.json"), ubf = new File(dir, "M.ubf"), out = new File(dir, "out.json");
		int[] causes = { 1, 2, -1 };
		Files.write(theory.toPath(), theory(3).toString().getBytes(StandardCharsets.UTF_8));
		Files.write(facts.toPath(), findings(causes, 1, true).toString().getBytes(StandardCharsets.UTF_8));
		assertTrue(main(0, "export", theory.getPath(), ubf.getPath()).contains("approximated: "));
		assertTrue(main(0, "export", theory.getPath(), ubf.getPath(), "--mode-as", "helper").contains("every family exact"));
		main(2, "export", theory.getPath(), ubf.getPath(), "--mode-as", "chain");
		String[] ask = { "--node", "Y", "--entity", "p1", "--observe", "Other,Cause", "--out", out.getPath() };
		String[] both = { theory.getPath(), ubf.getPath() };
		for (String model : both) {
			List<String> args = new ArrayList<String>(Arrays.asList("query", model, facts.getPath()));
			args.addAll(Arrays.asList(ask));
			if (model.endsWith(".json")) {
				args.addAll(Arrays.asList("--mode-as", "helper"));
			}
			main(0, args.toArray(new String[0]));
			JSONArray p = new JSONObject(new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8)).getJSONArray("queries").getJSONObject(0).getJSONArray("probabilities");
			assertArrayEquals(model, expected(3, causes, 4), new double[] { p.getDouble(0), p.getDouble(1) }, TOL);
		}
	}

	private static String main(int code, String... args) {
		ByteArrayOutputStream out = new ByteArrayOutputStream(), err = new ByteArrayOutputStream();
		assertEquals(err.toString(), code, Main.run(args, new PrintStream(out), new PrintStream(err)));
		return out.toString();
	}

	/** A table called r gives the variable "or", and a column can be called "case": both are words of the table language. */
	@Test
	public void tablesAndColumnsCanBeCalledLikeWordsOfTheLanguage() throws Exception {
		int[] causes = { 2, -1, 1, 1 };
		TheoryExporter exporter = exporter();
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(renamed(theory(3))), "M");
		String script = mebn.getDomainResidentNode("Y_mode1").getTableFunction();
		assertTrue(script, script.contains("{ `or` : `case`(`or`) = "));
		Findings.load(mebn, new JSONObject(renamed(findings(causes, 1, true))), Arrays.asList("Other", "case"));
		assertArrayEquals(script, expected(3, causes, 4), RoundTrip.queryWithEngineBudgets(mebn, RoundTrip.nativeGates(exporter), "Y", "p1").marginals, TOL);
	}

	private static String renamed(JSONObject json) {
		return json.toString().replace("\"C\"", "\"r\"").replace("\"Cause\"", "\"case\"");
	}

	@Test
	public void theNoteAboutNoRelatedRowSaysThatThisIsRight() throws Exception {
		TheoryExporter exporter = exporter();
		MultiEntityBayesianNetwork mebn = exporter.export(theory(3), "M");
		Findings.load(mebn, findings(new int[0], 1, true), Arrays.asList("Other", "Cause"));
		List<String> notes = RoundTrip.queryWithEngineBudgets(mebn, RoundTrip.nativeGates(exporter), "Y", "p1").contextFailures;
		assertEquals(1, notes.size());
		assertTrue(notes.get(0), notes.get(0).startsWith("Y_mode1") && notes.get(0).contains("as the learner reads it"));
	}

	/** The words of both table languages as values, saved and opened again. */
	@Test
	public void valuesOfTheUsersTablesKeepTheirNamesAlsoInAFile() throws Exception {
		JSONObject labels = new JSONObject("{\"Cause\":[\"rest\",\"else\",\"S\\u00e3o Paulo\"],\"Other\":[\"in\",\"count\"],\"Y\":[\"yes\",\"no\"],\"Z\":[\"yes\",\"no\"],\"Sib\":[\"yes\",\"no\"]}");
		TheoryExporter exporter = exporter();
		File ubf = new File(tmp.newFolder(), "M.ubf");
		MultiEntityBayesianNetwork named = exporter.export(theory(3), "M", labels);
		exporter.save(named, ubf);
		String script = named.getDomainResidentNode("Y_mode1").getTableFunction();
		assertTrue(script, script.startsWith("lpd2") && script.contains("Sao_Paulo") && !script.contains("Cause_s"));
		MultiEntityBayesianNetwork mebn = UbfIO.getInstance().loadMebn(ubf);
		StateNames.read(mebn, exporter.getMapping());
		int[] causes = { 2, 1, -1, 1, 2 };
		Findings.load(mebn, findings(causes, 1, true), Arrays.asList("Other", "Cause"));
		double[] found = RoundTrip.queryWithEngineBudgets(mebn, RoundTrip.nativeGatesOf(mebn), "Y", "p1").marginals;
		assertFalse(found.length == 0);
		assertArrayEquals(script, expected(3, causes, 4), found, TOL);
	}
}
