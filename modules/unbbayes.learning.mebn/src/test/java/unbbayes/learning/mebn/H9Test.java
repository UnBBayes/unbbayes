package unbbayes.learning.mebn;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * H9, the export bar (#1758): 20 learned theories, 10 cases each, 5 queries per case, through the engine, against the learner's own
 * answers, within 1e-6. The cases are written by <code>python -m mebn_learning.h9 OUTDIR</code> and committed under
 * <code>src/test/resources/h9</code> (about 2.5 MB, development seeds 1 to 20, so they are fixed); <code>-Dh9.dir=OUTDIR</code> runs
 * others and <code>-Dh9.out=FILE.md</code> writes the table of the report; <code>-Dh9.slice=K/N</code> runs part K of N of the theories (CI runs two parts in two shards, #2533). The test always runs: it does not skip.
 * <p>
 * <b>Two forms, one verdict</b> (Rommel's "B for H9", R45 on #2076): every query is answered in the <b>direct form</b>
 * (<code>h9.hubcounts=false</code>), which is the one judged against the bar, and again in the <b>hub form</b> (the exporter's default), which is
 * reported beside it as secondary. A hub-form answer past the bar, or a hub form that throws or runs out of memory, is a secondary finding, not
 * a refutation, and does not fail the test; the summary says so and counts each. Each form is set on its own exporter, so <code>-Dh9.hubcounts</code> does not change which form is judged.
 */
public class H9Test {

	/** Each test's time limit, from test-timeouts.properties (#2600): a hang fails fast and names the theory, case and query it was on. */
	@Rule
	public final TimeoutBudget budget = TimeoutBudget.of(H9Test.class);

	private static final double TOLERANCE = 1e-6;

	private static JSONObject read(File f) throws Exception {
		return new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
	}

	/** One form's answer to one query; the test answers the hub form through one of these so a test can make it fail (#2410). */
	interface Form {
		double[] answer(JSONObject theory, String theoryName, JSONObject fx, JSONObject query) throws Exception;
	}

	/** The hub form, as the registered run answers it. */
	static final Form HUB = (theory, name, fx, query) -> answer(theory, name, fx, query, true);

	/** What one pass over the theories found: the counts the test asserts, and the table and summary it prints. */
	static final class Run {
		int theories, cases, queries, bad, hubBad, hubNoAnswer, skipped, notDrawn;
		String table, summary;
	}

	@Test
	public void twentyTheoriesTenCasesFiveQueriesAgreeWithTheLearnerTo1e6() throws Exception {
		String dir = System.getProperty("h9.dir", "src/test/resources/h9");
		File[] theories = new File(dir).listFiles(f -> f.isDirectory() && f.getName().startsWith("h9-"));
		Arrays.sort(theories);
		String slice = System.getProperty("h9.slice");
		requireAllTheories(theories);
		final File[] mine = slice == null ? theories : slice(theories, slice);
		Run r = judge(mine, HUB);
		System.out.println("H9>>\n" + r.table + r.summary + "\n<<H9");
		String out = System.getProperty("h9.out");
		if (out != null) {
			Files.write(new File(out).toPath(), (r.table + "\n" + r.summary + "\n").getBytes(StandardCharsets.UTF_8));
		}
		assertTrue(r.summary, r.bad == 0);
		// the bar's totals: 20 theories, 200 cases, 1000 queries; a slice (CI runs the theories in parts, #2533) owes its share of them
		int n = mine.length;
		long mySkips = SKIP.keySet().stream().filter(k -> Arrays.stream(mine).anyMatch(t -> k.startsWith(t.getName() + ":"))).count();
		assertTrue(r.summary, r.theories == n && r.cases == 10 * n && r.queries + r.skipped == 50 * n - r.notDrawn && r.skipped == mySkips);
	}

	/** The bar is 20 theories, in every run and every part: a missing theory must fail, not pass as 9 + 9 (#2533). */
	static void requireAllTheories(File[] all) {
		if (all == null || all.length != 20) {
			throw new AssertionError("H9 needs all 20 theories, found " + (all == null ? "none" : String.valueOf(all.length)));
		}
	}

	/**
	 * One part of the sorted theories for {@code -Dh9.slice=K/N} (K from 1): the theories whose position modulo N is K - 1. The parts are disjoint and together
	 * are every theory, so N CI shards that each run one part run H9 in full, in about 1/N of the time (#2533). Nothing is skipped or sampled.
	 */
	static File[] slice(File[] sorted, String spec) {
		String[] kn = spec.split("/");
		int k = Integer.parseInt(kn[0].trim()), n = Integer.parseInt(kn[1].trim());
		if (n < 1 || k < 1 || k > n) {
			throw new IllegalArgumentException("h9.slice must be K/N with 1 <= K <= N: " + spec);
		}
		List<File> part = new ArrayList<File>();
		for (int i = 0; i < sorted.length; i++) {
			if (i % n == k - 1) {
				part.add(sorted[i]);
			}
		}
		return part.toArray(new File[0]);
	}

	/** A list of 19 theories fails before any slice is taken, so 9 + 9 cannot pass for 20 (#2533). */
	@Test
	public void aListOfNineteenTheoriesFailsInEveryRun() {
		File[] nineteen = new File[19];
		for (int i = 0; i < 19; i++) {
			nineteen[i] = new File(String.format("h9-%02d", i + 1));
		}
		try {
			requireAllTheories(nineteen);
			throw new IllegalStateException("19 theories passed");
		} catch (AssertionError expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("19"));
		}
		requireAllTheories(new File[20]);
	}

	/** The slices are disjoint, cover every theory once, and keep sorted order (#2533). */
	@Test
	public void theSlicesAreDisjointAndCoverEveryTheory() {
		File[] all = new File[20];
		for (int i = 0; i < 20; i++) {
			all[i] = new File(String.format("h9-%02d", i + 1));
		}
		for (int n = 1; n <= 4; n++) {
			List<String> seen = new ArrayList<String>();
			for (int k = 1; k <= n; k++) {
				File[] part = slice(all, k + "/" + n);
				assertTrue(part.length >= 20 / n && part.length <= (20 + n - 1) / n);
				for (File f : part) {
					seen.add(f.getName());
				}
			}
			assertTrue("every theory once for n=" + n, seen.size() == 20 && new java.util.HashSet<String>(seen).size() == 20);
		}
	}

	/**
	 * R45: a hub form that cannot be built, throws, or runs out of memory is a secondary finding, like one past the bar, and does not fail H9 (review of
	 * #2418). One real case (h9-01 case-00) is judged with a hub form that runs out of memory on its first query and throws on its second: the direct
	 * form still answers every query within the bar, the two are counted as "hub form: no answer", and the rest of the hub answers are still compared.
	 */
	@Test
	public void aHubFormThatFailsIsSecondaryAndDoesNotFailTheJudgedForm() throws Exception {
		File src = new File(System.getProperty("h9.dir", "src/test/resources/h9"), "h9-01");
		File t = new File(Files.createTempDirectory("h9-hub-fails").toFile(), "h9-01");
		assertTrue(t.mkdirs());
		Files.copy(new File(src, "theory.json").toPath(), new File(t, "theory.json").toPath());
		Files.copy(new File(src, "case-00.json").toPath(), new File(t, "case-00.json").toPath());
		int[] calls = { 0 };
		Form failing = (theory, name, fx, query) -> {
			calls[0]++;
			if (calls[0] == 1) {
				throw new OutOfMemoryError("forced for the test: the hub form does not fit");
			}
			if (calls[0] == 2) {
				throw new IllegalStateException("forced for the test: the hub form cannot be built");
			}
			return HUB.answer(theory, name, fx, query);
		};
		Run r = judge(new File[] { t }, failing);
		assertTrue(r.summary, r.bad == 0);
		assertTrue(r.summary, r.queries == 5 - r.notDrawn - r.skipped && r.queries >= 3);
		assertTrue(r.summary, r.hubNoAnswer == 2 && r.hubBad == 0);
		assertTrue(r.summary, r.summary.contains("2 with no answer (hub form: no answer"));
		assertTrue(r.summary, calls[0] == r.queries);
	}

	/**
	 * The secondary hub answer: null, with the reason printed and added to {@code reasons}, when the hub form throws or runs out of memory (R45: a
	 * hub form that does not fit is a secondary finding, not a refutation). The direct form is never answered through here: its failures fail H9.
	 */
	static double[] secondary(Form hub, JSONObject theory, String theoryName, JSONObject fx, JSONObject query, String where, List<String> reasons) {
		try {
			return hub.answer(theory, theoryName, fx, query);
		} catch (Exception | OutOfMemoryError e) {
			reasons.add(where + ": " + e);
			System.out.println("H9 NO ANSWER (hub form, secondary: not a refutation) " + where + ": " + e);
			return null;
		}
	}

	/** Judges every query of {@code theories} in the direct form and reports {@code hub} beside it (R45). */
	static Run judge(File[] theories, Form hub) throws Exception {
		StringBuilder table = new StringBuilder("| theory | families | gated | ANY features | cases | candidate queries | excluded (> 2^20 cells) | queries run | largest c | cells (largest built) | worst difference, direct form (judged) | worst difference, hub form (secondary) |\n"
				+ "|---|---|---|---|---|---|---|---|---|---|---|---|\n");
		List<String> hubReasons = new ArrayList<String>();
		int cases = 0, queries = 0, bad = 0, hubBad = 0, totalCandidates = 0, totalExcluded = 0, notDrawn = 0, skipped = 0;
		java.math.BigInteger largestBuilt = java.math.BigInteger.ZERO;
		double worstAll = 0, worstHubAll = 0;
		java.util.Map<String, double[]> byKind = new java.util.TreeMap<String, double[]>(); // kind -> {queries, worst}
		for (File t : theories) {
			JSONObject theory = read(new File(t, "theory.json"));
			TheoryExporter probe = new TheoryExporter();
			probe.export(theory, t.getName());
			int families = theory.getJSONObject("families").length(), gated = probe.getGateAs().size(), any = 0;
			for (String attr : theory.getJSONObject("families").keySet()) {
				JSONArray fs = theory.getJSONObject("families").getJSONObject(attr).getJSONObject("map").getJSONArray("features");
				for (int j = 0; j < fs.length(); j++) {
					any += "ANY".equals(fs.getJSONObject(j).getJSONArray("agg").getString(0)) ? 1 : 0;
				}
			}
			assertTrue(t.getName() + " has a family that is not exported exactly: " + probe.getNotExported(), probe.getNotExported().isEmpty());
			File[] files = t.listFiles(f -> f.getName().startsWith("case-"));
			Arrays.sort(files);
			double worst = 0, worstHub = 0;
			int n = 0, largestC = 0, candidates = 0, excluded = 0;
			java.math.BigInteger largestCells = java.math.BigInteger.ZERO;
			for (File cf : files) {
				JSONObject fx = read(cf);
				candidates += fx.getJSONObject("selection").getInt("candidates");
				excluded += fx.getJSONObject("selection").getInt("excluded_over_2^20_cells");
				JSONArray order = fx.getJSONObject("states").getJSONArray("order");
				JSONArray qs = fx.getJSONArray("queries");
				int[] split = new int[3]; // all causes, hidden cause, descendant
				for (int k = 0; k < qs.length(); k++) {
					String kd = qs.getJSONObject(k).getString("kind");
					split[kd.equals("all_causes") ? 0 : kd.equals("hidden_cause") ? 1 : 2]++;
				}
				String problem = shapeProblem(split, fx.getJSONObject("selection").optJSONArray("size_not_drawn"));
				assertTrue(t.getName() + " " + cf.getName() + ": " + problem, problem == null);
				notDrawn += 5 - qs.length();
				for (int q = 0; q < qs.length(); q++) {
					JSONObject query = qs.getJSONObject(q);
					if (SKIP.containsKey(t.getName() + ":" + cf.getName().replace(".json", "") + ":" + q)) {
						skipped++;
						continue;
					}
					TimeoutBudget.at(t.getName() + " " + cf.getName() + " query " + q + " (" + query.getString("attr") + ")");
					String attr = query.getString("attr");
					JSONArray expected = query.getJSONArray("expected");
					double[] direct = answer(theory, t.getName(), fx, query, false);
					for (int i = 0; i < expected.length(); i++) {
						double d = Math.abs(expected.getDouble(i) - direct[i]);
						worst = Math.max(worst, d);
						double[] k = byKind.computeIfAbsent(kindOf(query), x -> new double[2]);
						k[1] = Math.max(k[1], d);
						if (!(d <= TOLERANCE)) {
							bad++;
							System.out.println("H9 DIFFERENT (direct form, judged) " + t.getName() + " " + cf.getName() + " " + attr + "(" + query.getString("entity")
									+ ") state " + i + ": " + expected.getDouble(i) + " vs " + direct[i]);
						}
					}
					double[] hubAnswer = secondary(hub, theory, t.getName(), fx, query, t.getName() + ":" + cf.getName().replace(".json", "") + ":" + q, hubReasons);
					for (int i = 0; hubAnswer != null && i < expected.length(); i++) {
						double d = Math.abs(expected.getDouble(i) - hubAnswer[i]);
						worstHub = Math.max(worstHub, d);
						if (!(d <= TOLERANCE)) {
							hubBad++;
							System.out.println("H9 DIFFERENT (hub form, secondary: not a refutation) " + t.getName() + " " + cf.getName() + " " + attr + "("
									+ query.getString("entity") + ") state " + i + ": " + expected.getDouble(i) + " vs " + hubAnswer[i]);
						}
					}
					byKind.computeIfAbsent(kindOf(query), x -> new double[2])[0]++;
					JSONArray rel = query.getJSONArray("related");
					for (int j = 0; j < rel.length(); j++) {
						largestC = Math.max(largestC, rel.getJSONObject(j).getInt("count"));
					}
					java.math.BigInteger c = RoundTripTest.cells(query);
					if (c.compareTo(largestBuilt) > 0) {
						largestBuilt = c;
					}
					if (c.compareTo(largestCells) > 0) {
						largestCells = c;
					}
					n++;
				}
				cases++;
			}
			queries += n;
			worstAll = Math.max(worstAll, worst);
			worstHubAll = Math.max(worstHubAll, worstHub);
			totalCandidates += candidates;
			totalExcluded += excluded;
			table.append(String.format("| %s | %d | %d | %d | %d | %d | %d | %d | %d | %s | %.1e | %.1e |%n", t.getName(), families, gated, any, files.length,
					candidates, excluded, n, largestC, largestCells, worst, worstHub));
		}
		String summary = String.format("%d theories, %d cases, %d queries run of %d candidates (%d excluded for exceeding 2^20 cells), largest table built %s cells; "
				+ "direct form (judged): worst difference %.2e (bar %.0e), %d beyond the bar", theories.length, cases, queries, totalCandidates, totalExcluded, largestBuilt,
				worstAll, TOLERANCE, bad);
		for (java.util.Map.Entry<String, double[]> e : byKind.entrySet()) {
			summary += String.format("%n- %s: %d queries, worst difference %.2e (direct form)", e.getKey(), (int) e.getValue()[0], e.getValue()[1]);
		}
		summary += String.format("%nhub form (secondary, reported beside the direct form; a difference past the bar, or a hub form that does not fit, is a secondary finding, "
				+ "not a refutation): worst difference %.2e, %d beyond the bar, %d with no answer (hub form: no answer%s)", worstHubAll, hubBad, hubReasons.size(),
				hubReasons.isEmpty() ? "" : ": " + hubReasons);
		summary += "\n" + engine();
		if (!SKIP.isEmpty()) {
			summary += "\nrefused (R29, not run): " + skipped + " of " + SKIP.size() + " listed: " + SKIP;
		}
		Run r = new Run();
		r.theories = theories.length;
		r.cases = cases;
		r.queries = queries;
		r.bad = bad;
		r.hubBad = hubBad;
		r.hubNoAnswer = hubReasons.size();
		r.skipped = skipped;
		r.notDrawn = notDrawn;
		r.table = table.toString();
		r.summary = summary;
		return r;
	}

	/**
	 * The posterior of one query in one form: {@code hubCounts} false is the direct form (the one H9 judges, R45), true the hub form (secondary). The
	 * form is set on the exporter itself, so the JVM's {@code h9.hubcounts} property does not decide it.
	 */
	static double[] answer(JSONObject theory, String theoryName, JSONObject fx, JSONObject query, boolean hubCounts) throws Exception {
		String attr = query.getString("attr");
		JSONArray order = fx.getJSONObject("states").getJSONArray("order");
		List<String> before = new ArrayList<String>();
		for (int k = 0; k < order.length() && !order.getString(k).equals(attr); k++) {
			before.add(order.getString(k));
		}
		TheoryExporter exporter = new TheoryExporter();
		exporter.setHubCounts(hubCounts);
		MultiEntityBayesianNetwork mebn = exporter.export(theory, theoryName);
		if (query.has("evidence")) {
			Findings.load(mebn, fx, new ArrayList<String>());
			JSONArray ev = query.getJSONArray("evidence");
			for (int e = 0; e < ev.length(); e++) {
				JSONObject o = ev.getJSONObject(e);
				Findings.observe(mebn, o.getString("attr"), o.getString("entity"), o.getInt("state"));
			}
		} else {
			Findings.load(mebn, fx, before);
		}
		return RoundTrip.query(mebn, exporter, attr, query.getString("entity")).marginals;
	}

	/**
	 * The shape of a case: 1 query with every cause observed, 3 with a hidden cause, 1 with evidence on a descendant (plan, H9). A shortfall is
	 * accepted only when the size cap left those queries out and the case says so (amendment 4: a query that reaches the maximum number of attempts is
	 * reported as not drawn): <code>size_not_drawn</code> must list, by kind, exactly the queries that are missing, no more and no fewer. Anything
	 * else is a problem. Returns the problem, or null when the shape is right.
	 *
	 * @param split queries of the case by kind: all causes, hidden cause, descendant
	 * @param notDrawn the case's <code>selection.size_not_drawn</code>: objects with a <code>kind</code> and a number <code>missing</code>; null if absent
	 */
	static String shapeProblem(int[] split, JSONArray notDrawn) {
		String[] kinds = { "all_causes", "hidden_cause", "descendant" };
		int[] wanted = { 1, 3, 1 };
		int[] listed = new int[3];
		if (notDrawn != null) {
			for (int i = 0; i < notDrawn.length(); i++) {
				JSONObject n = notDrawn.getJSONObject(i);
				int k = java.util.Arrays.asList(kinds).indexOf(n.optString("kind"));
				if (k < 0) {
					return "size_not_drawn lists an unknown kind: " + n;
				}
				listed[k] += n.getInt("missing");
			}
		}
		for (int k = 0; k < 3; k++) {
			if (split[k] + listed[k] != wanted[k]) {
				return kinds[k] + ": " + split[k] + " queries and " + listed[k] + " listed as not drawn, but " + wanted[k] + " are required";
			}
		}
		return null;
	}

	/** Queries refused in a development run (R29): one <code>theory:case-NN:index CELLS</code> per line of <code>-Dh9.skip=FILE</code>, for example the queries whose largest clique is too big to infer with pruning off (#2069). Empty by default. A refusal is not a failure: the test then asserts equal + refused == 1000 (the refusals are printed with their sizes), and still fails on any difference above the bar. */
	static final java.util.Map<String, String> SKIP = skipList();

	static java.util.Map<String, String> skipList() {
		java.util.Map<String, String> keys = new java.util.TreeMap<String, String>();
		String f = System.getProperty("h9.skip");
		if (f != null) {
			try {
				for (String l : java.nio.file.Files.readAllLines(new File(f).toPath())) {
					String[] parts = l.trim().split("\\s+", 2);
					if (!parts[0].isEmpty()) {
						keys.put(parts[0], parts.length > 1 ? parts[1] : "?");
					}
				}
			} catch (java.io.IOException e) {
				throw new IllegalStateException(e);
			}
		}
		return keys;
	}

	/**
	 * Which engine this run met (#2130): the one line the H9 harness prints, {@link H9Query#engine()} (where the core and the plug-in are loaded from
	 * and whether they have #2124, #2116, #2151 and #2093, with the restart constants), with the home folder written as <code>~</code> so the line can be
	 * pasted. The module is pinned to a released core, so a green run on an old core says so here instead of looking the same as a run on the fixed one.
	 */
	static String engine() {
		String home = System.getProperty("user.home");
		String line = "engine: " + H9Query.engine();
		return home == null || home.isEmpty() ? line : line.replace(home, "~");
	}

	/** The kind of a query; a hidden-cause query is split by whether it has any other evidence (the doc reports both parts). */
	static String kindOf(JSONObject query) {
		String kind = query.optString("kind", "all_causes");
		if (kind.equals("hidden_cause")) {
			return query.getJSONArray("evidence").length() == 0 ? "hidden_cause, no other evidence" : "hidden_cause, with evidence";
		}
		return kind;
	}
}
