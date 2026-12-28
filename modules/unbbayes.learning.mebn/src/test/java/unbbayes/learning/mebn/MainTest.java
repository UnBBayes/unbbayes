package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The command line: exit codes, streams, and the posteriors of the round-trip worlds through the files. */
public class MainTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static final class Run {
		int code;
		String out, err;
	}

	private static Run run(String... args) throws Exception {
		ByteArrayOutputStream o = new ByteArrayOutputStream(), e = new ByteArrayOutputStream();
		Run r = new Run();
		r.code = Main.run(args, new PrintStream(o, true, "UTF-8"), new PrintStream(e, true, "UTF-8"));
		r.out = o.toString("UTF-8");
		r.err = e.toString("UTF-8");
		return r;
	}

	private static String res(String world, String file) {
		return new File("src/test/resources/roundtrip/" + world + "/" + file).getAbsolutePath();
	}

	@Test
	public void helpGoesToStdoutWithExitZero() throws Exception {
		Run r = run("--help");
		assertEquals(0, r.code);
		assertTrue(r.out.contains("usage: Main export"));
		assertEquals("", r.err);
		assertEquals(0, run("export", "--help").code);
		// #2496: the usage's built=false sentence names the real limit, not the exporter's 2^20 guard
		String query = r.out.substring(r.out.indexOf("query   loads"), r.out.indexOf("exit codes"));
		assertTrue(query, query.contains("built=false") && query.contains("2^31") && !query.contains("2^20"));
	}

	@Test
	public void aMistakeIsAUsageErrorOnStderrWithExitTwo() throws Exception {
		for (String[] args : new String[][] { {}, { "frobnicate" }, { "export" }, { "export", "a.json", "b.ubf", "--nope", "x" },
				{ "export", "a.json", "b.ubf", "--gate-as", "sideways" }, { "query", "m.ubf", "f.json", "--node", "A0", "--out", "o.json" } }) {
			Run r = run(args);
			assertEquals(String.join(" ", args), 2, r.code);
			assertTrue(r.err.startsWith("error: "));
			assertEquals("", r.out);
		}
	}

	@Test
	public void aMissingFileFailsWithExitOneAndAMessage() throws Exception {
		Run r = run("export", new File(tmp.getRoot(), "nope.json").getPath(), new File(tmp.getRoot(), "o.ubf").getPath());
		assertEquals(1, r.code);
		assertTrue(r.err, r.err.contains("no such file"));
	}

	@Test
	public void exportThenQueryGivesTheLearnersPosteriorsAndTheReport() throws Exception {
		File ubf = new File(tmp.getRoot(), "world-e.ubf");
		File report = new File(tmp.getRoot(), "report.json");
		Run e = run("export", res("world-e", "theory.json"), ubf.getPath(), "--report", report.getPath());
		assertEquals(e.err, 0, e.code);
		assertTrue(ubf.length() > 0);
		JSONObject rep = new JSONObject(new String(Files.readAllBytes(report.toPath()), StandardCharsets.UTF_8));
		assertEquals(false, rep.getBoolean("approximated"));
		assertTrue(rep.getJSONObject("families").has("A0"));

		JSONObject fx = new JSONObject(new String(Files.readAllBytes(new File(res("world-e", "roundtrip.json")).toPath()), StandardCharsets.UTF_8));
		JSONObject query = fx.getJSONArray("queries").getJSONObject(0);
		String attr = query.getString("attr");
		java.util.List<String> before = new java.util.ArrayList<String>();
		org.json.JSONArray order = fx.getJSONObject("states").getJSONArray("order");
		for (int k = 0; k < order.length() && !order.getString(k).equals(attr); k++) {
			before.add(order.getString(k));
		}
		for (String model : new String[] { ubf.getPath(), res("world-e", "theory.json") }) { // from the UBF and from the theory
			File posteriors = new File(tmp.getRoot(), "p-" + new File(model).getName() + ".json");
			Run q = run("query", model, res("world-e", "roundtrip.json"), "--node", attr, "--entity", query.getString("entity"),
					"--observe", String.join(",", before), "--out", posteriors.getPath());
			assertEquals(q.err, 0, q.code);
			JSONObject got = new JSONObject(new String(Files.readAllBytes(posteriors.toPath()), StandardCharsets.UTF_8)).getJSONArray("queries")
					.getJSONObject(0);
			assertTrue(got.getBoolean("built"));
			for (int i = 0; i < got.getJSONArray("probabilities").length(); i++) {
				assertEquals(model + " state " + i, query.getJSONArray("expected").getDouble(i), got.getJSONArray("probabilities").getDouble(i),
						RoundTripTest.TOLERANCE);
			}
		}
	}

	/**
	 * #2471: which error a network too large to build gives depends on the heap (an OutOfMemoryError with a small one, as on CI's runners;
	 * the core's TableTooLargeException above 2^31 cells with a large one, as on a 32 GB default heap). Each is a query not built.
	 */
	@Test
	public void everyWayANetworkIsTooLargeIsAQueryNotBuilt() throws Exception {
		Class<?> tooLarge;
		try {
			tooLarge = Class.forName(Main.TABLE_TOO_LARGE);
		} catch (ClassNotFoundException e) {
			org.junit.Assume.assumeNoException("a core released before #2244 has no TableTooLargeException", e);
			return;
		}
		Throwable t = (Throwable) tooLarge.getConstructor(long.class).newInstance(3221225472L);
		String reason = Main.notBuiltReason(t);
		assertTrue(reason, reason != null && reason.contains("TableTooLargeException") && reason.contains("3221225472"));
		assertTrue(reason, reason.contains("too large to build") && reason.contains("2^31"));
		String oom = Main.notBuiltReason(new OutOfMemoryError());
		assertTrue(oom, oom.contains("ran out of memory") && oom.contains("OutOfMemoryError"));
		for (Throwable other : new Throwable[] { new NegativeArraySizeException(), new ArrayIndexOutOfBoundsException() }) {
			String r = Main.notBuiltReason(other);
			assertTrue(r, r.contains("too large to index") && r.contains(other.getClass().getSimpleName()));
		}
		// #2496: 2^20 is the exporter's guard, not a limit of the engine, so no reason names it
		for (Throwable any : new Throwable[] { t, new OutOfMemoryError(), new NegativeArraySizeException(), new ArrayIndexOutOfBoundsException() }) {
			assertTrue(Main.notBuiltReason(any), !Main.notBuiltReason(any).contains("2^20"));
		}
		// any other IllegalStateException is still an error of the command
		assertEquals(null, Main.notBuiltReason(new IllegalStateException("not a size")));
	}

	/**
	 * #2471, through the command itself and on any heap: the core's TableTooLargeException is raised inside the SSBN build of a small query
	 * (from the generator, through {@link RoundTrip#pruneProbe}, where the real one comes from a table being added) and the query is listed
	 * as not built, with exit 0. On a large heap the world-big query of the next test reaches the real exception; on a small one (CI) it runs
	 * out of memory first, so without this test CI would never take this branch.
	 */
	@Test
	public void theCoresTableTooLargeErrorInTheBuildIsAQueryNotBuilt() throws Exception {
		Class<?> tooLarge;
		try {
			tooLarge = Class.forName(Main.TABLE_TOO_LARGE);
		} catch (ClassNotFoundException e) {
			org.junit.Assume.assumeNoException("a core released before #2244 has no TableTooLargeException", e);
			return;
		}
		JSONObject got = queryThatThrows((RuntimeException) tooLarge.getConstructor(long.class).newInstance(3221225472L));
		assertEquals(false, got.getBoolean("built"));
		assertEquals("TOO_LARGE", got.getString("code"));
		assertTrue(got.getString("error"), got.getString("error").contains("TableTooLargeException") && got.getString("error").contains("3221225472"));
	}

	/** #3239: an index error can be any defect, so {@code ask} must not take it for a question that is too large and leave rows out. */
	@Test
	public void anIndexErrorInTheBuildIsNotCalledTooLarge() throws Exception {
		JSONObject got = queryThatThrows(new ArrayIndexOutOfBoundsException(7));
		assertEquals(false, got.getBoolean("built"));
		assertEquals("NOT_BUILT", got.getString("code"));
		for (Throwable size : new Throwable[] { new OutOfMemoryError(), new NegativeArraySizeException() }) {
			assertEquals("TOO_LARGE", Main.notBuiltCode(size));
		}
	}

	/** The record of a small query whose SSBN build throws {@code thrown}; the command itself succeeds. */
	private JSONObject queryThatThrows(final RuntimeException thrown) throws Exception {
		JSONObject fx = new JSONObject(new String(Files.readAllBytes(new File(res("world-e", "roundtrip.json")).toPath()), StandardCharsets.UTF_8));
		JSONObject query = fx.getJSONArray("queries").getJSONObject(0);
		File posteriors = new File(tmp.getRoot(), "too-large.json");
		RoundTrip.pruneProbe = ssbn -> {
			throw thrown;
		};
		Run q;
		try {
			q = run("query", res("world-e", "theory.json"), res("world-e", "roundtrip.json"), "--node", query.getString("attr"), "--entity",
					query.getString("entity"), "--out", posteriors.getPath());
		} finally {
			RoundTrip.pruneProbe = null;
		}
		assertEquals(q.err, 0, q.code);
		return new JSONObject(new String(Files.readAllBytes(posteriors.toPath()), StandardCharsets.UTF_8)).getJSONArray("queries").getJSONObject(0);
	}

	@Test
	public void aQueryTheEngineCannotBuildIsListedNotAnError() throws Exception {
		JSONObject fx = new JSONObject(new String(Files.readAllBytes(new File(res("world-big", "roundtrip.json")).toPath()), StandardCharsets.UTF_8));
		org.json.JSONArray queries = fx.getJSONArray("queries");
		JSONObject big = null;
		for (int i = 0; i < queries.length() && big == null; i++) {
			if (queries.getJSONObject(i).getString("attr").equals("A2") && queries.getJSONObject(i).getString("entity").equals("T0x1")) {
				big = queries.getJSONObject(i);
			}
		}
		assertTrue(big != null);
		File posteriors = new File(tmp.getRoot(), "big.json");
		// the MEBN plug-in's counting chains (#2593) would build it, see theSameQueryBuildsWithTheEnginesCountingChains
		String before = System.setProperty(COUNTING_CHAINS, "off");
		Run q;
		try {
			q = run("query", res("world-big", "theory.json"), res("world-big", "roundtrip.json"), "--node", "A2", "--entity", "T0x1",
					"--observe", "A0,A1", "--out", posteriors.getPath());
		} finally {
			restore(COUNTING_CHAINS, before);
		}
		assertEquals(q.err, 0, q.code);
		JSONObject got = new JSONObject(new String(Files.readAllBytes(posteriors.toPath()), StandardCharsets.UTF_8)).getJSONArray("queries")
				.getJSONObject(0);
		assertEquals(false, got.getBoolean("built"));
		assertEquals("TOO_LARGE", got.getString("code"));
		String error = got.getString("error"); // #2496: names the real cause (heap or 2^31), never the exporter's 2^20 guard
		assertTrue(error, error.contains("too large") && error.contains("UnBBayes") && !error.contains("2^20"));
	}

	/** The MEBN plug-in's property that turns its counting chains on and off (#2593). */
	private static final String COUNTING_CHAINS = "unbbayes.mebn.countingChains";

	private static void restore(String key, String value) {
		if (value == null) {
			System.clearProperty(key);
		} else {
			System.setProperty(key, value);
		}
	}

	/**
	 * #2593: the MEBN plug-in builds counting chains itself where a table is over its budget, so the query that
	 * {@link #aQueryTheEngineCannotBuildIsListedNotAnError()} could not build is answered, and as with the exporter's own chain.
	 */
	@Test
	public void theSameQueryBuildsWithTheEnginesCountingChains() throws Exception {
		org.json.JSONArray engine = probabilitiesOfTheBigQuery("engine.json");
		org.json.JSONArray exporter = probabilitiesOfTheBigQuery("exporter.json", "--any-as", "chain");
		assertEquals(exporter.length(), engine.length());
		for (int i = 0; i < engine.length(); i++) {
			assertEquals("state " + i, exporter.getDouble(i), engine.getDouble(i), 1e-6);
		}
	}

	private org.json.JSONArray probabilitiesOfTheBigQuery(String file, String... more) throws Exception {
		File posteriors = new File(tmp.getRoot(), file);
		java.util.List<String> args = new java.util.ArrayList<String>(java.util.Arrays.asList("query", res("world-big", "theory.json"),
				res("world-big", "roundtrip.json"), "--node", "A2", "--entity", "T0x1", "--observe", "A0,A1", "--out", posteriors.getPath()));
		args.addAll(java.util.Arrays.asList(more));
		Run q = run(args.toArray(new String[0]));
		assertEquals(q.err, 0, q.code);
		JSONObject got = new JSONObject(new String(Files.readAllBytes(posteriors.toPath()), StandardCharsets.UTF_8)).getJSONArray("queries")
				.getJSONObject(0);
		assertTrue(got.toString(), got.getBoolean("built"));
		return got.getJSONArray("probabilities");
	}

	@Test
	public void theSameQueryBuildsWithTheChain() throws Exception {
		File posteriors = new File(tmp.getRoot(), "chain.json");
		Run q = run("query", res("world-big", "theory.json"), res("world-big", "roundtrip.json"), "--node", "A2", "--entity", "T0x1",
				"--observe", "A0,A1", "--any-as", "chain", "--out", posteriors.getPath());
		assertEquals(q.err, 0, q.code);
		JSONObject got = new JSONObject(new String(Files.readAllBytes(posteriors.toPath()), StandardCharsets.UTF_8)).getJSONArray("queries")
				.getJSONObject(0);
		assertTrue(got.toString(), got.getBoolean("built"));
	}

	@Test
	public void anyAsIsRefusedForAUbf() throws Exception {
		File ubf = new File(tmp.getRoot(), "m.ubf");
		Run e = run("export", res("world-a", "theory.json"), ubf.getPath());
		assertEquals(e.err, 0, e.code);
		Run q = run("query", ubf.getPath(), res("world-a", "roundtrip.json"), "--node", "A0", "--entity", "T0x0", "--any-as", "chain", "--out",
				new File(tmp.getRoot(), "x.json").getPath());
		assertEquals(2, q.code);
		assertTrue(q.err, q.err.contains("--any-as"));
	}

	private File write(String name, String text) throws Exception {
		File f = new File(tmp.getRoot(), name);
		Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
		return f;
	}

	private static void assertFailsOnStderr(Run r, String cause) {
		assertEquals(r.err, 1, r.code);
		assertTrue(r.err, r.err.startsWith("error: ") && r.err.contains(cause));
		assertEquals("", r.out);
	}

	@Test
	public void aTheoryThatIsNotJsonFailsWithExitOneAndNamesIt() throws Exception {
		File bad = write("bad.json", "{ not json");
		assertFailsOnStderr(run("export", bad.getPath(), new File(tmp.getRoot(), "o.ubf").getPath()), "is not valid JSON");
		assertFailsOnStderr(run("query", bad.getPath(), res("world-e", "roundtrip.json"), "--node", "A1", "--entity", "T0x0", "--out",
				new File(tmp.getRoot(), "p.json").getPath()), "is not valid JSON");
	}

	@Test
	public void aSubclassShareOutsideZeroAndOneIsRefusedWithExitOne() throws Exception {
		JSONObject theory = new JSONObject(new String(Files.readAllBytes(new File(res("world-e", "theory.json")).toPath()), StandardCharsets.UTF_8));
		String sub = "T0_s"; // the subclass that gates A0 in world-e (a share is only written for a gate subclass)
		theory.getJSONObject("subclass_shares").put(sub, 1.5);
		File bad = write("share.json", theory.toString());
		File ubf = new File(tmp.getRoot(), "o.ubf");
		assertFailsOnStderr(run("export", bad.getPath(), ubf.getPath()), "share");
		assertTrue(!ubf.exists());
	}

	@Test
	public void queryWithAMissingModelOrFindingsFileFailsWithExitOneAndNamesIt() throws Exception {
		String out = new File(tmp.getRoot(), "p.json").getPath();
		assertFailsOnStderr(run("query", new File(tmp.getRoot(), "gone.ubf").getPath(), res("world-e", "roundtrip.json"), "--node", "A1",
				"--entity", "T0x0", "--out", out), "no such file");
		assertFailsOnStderr(run("query", res("world-e", "theory.json"), new File(tmp.getRoot(), "gone.json").getPath(), "--node", "A1",
				"--entity", "T0x0", "--out", out), "gone.json");
		assertFailsOnStderr(run("query", res("world-e", "theory.json"), res("world-e", "roundtrip.json"), "--node", "NoSuchNode", "--entity",
				"T0x0", "--out", out), "no node NoSuchNode");
		assertTrue(!new File(out).exists());
	}

	/** Findings of a Site with one Sensor per number in {@code readings}: the state of its {@code attribute}. */
	private File sensors(String attribute, int... readings) throws Exception {
		org.json.JSONArray sensors = new org.json.JSONArray(), at = new org.json.JSONArray(), values = new org.json.JSONArray();
		for (int i = 0; i < readings.length; i++) {
			sensors.put("n" + i);
			at.put(new org.json.JSONArray().put("n" + i).put("site"));
			values.put(readings[i]);
		}
		JSONObject findings = new JSONObject().put("entities", new JSONObject().put("Site", new org.json.JSONArray().put("site")).put("Sensor", sensors))
				.put("relations", new JSONObject().put("at", at)).put("subclasses", new JSONObject())
				.put("states", new JSONObject().put("order", new org.json.JSONArray().put(attribute)).put("values", new JSONObject().put(attribute, values)));
		File f = tmp.newFile();
		Files.write(f.toPath(), findings.toString().getBytes(StandardCharsets.UTF_8));
		return f;
	}

	private Run ask(String node, String observed, File findings, File out) throws Exception {
		return run("query", new File("src/test/resources/improbable-findings/theory.json").getAbsolutePath(), findings.getPath(), "--node", node,
				"--entity", "site", "--observe", observed, "--out", out.getPath());
	}

	/** n findings of 0 and {@code ones} of 1: the zeros first, the ones first, and alternating. */
	private static int[][] orders(int n, int ones) {
		int[] zerosFirst = new int[n + ones], onesFirst = new int[n + ones], alternating = new int[n + ones];
		for (int i = 0; i < n + ones; i++) {
			zerosFirst[i] = i < n ? 0 : 1;
			onesFirst[i] = i < ones ? 1 : 0;
			alternating[i] = (i + 1) % 2;
		}
		return new int[][] { zerosFirst, onesFirst, alternating };
	}

	private void assertAnswer(String node, String observed, int[] readings, double... expected) throws Exception {
		File out = new File(tmp.getRoot(), "answer.json");
		Run q = ask(node, observed, sensors(observed, readings), out);
		assertEquals(q.err, 0, q.code);
		JSONObject got = new JSONObject(new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8)).getJSONArray("queries").getJSONObject(0);
		for (int k = 0; k < expected.length; k++) { // every state: an answer that lost one can still sum to one
			assertEquals(readings.length + " findings, state " + k, expected[k], got.getJSONArray("probabilities").getDouble(k), 1e-4);
		}
		// a core with #2923 finds these answers itself; an older one needs the pass in double precision, and the output says so. No other warning.
		for (Object warning : got.getJSONArray("warnings")) {
			assertTrue("only the pass in double precision may be reported: " + got, warning.toString().startsWith("answered in double precision"));
		}
	}

	/**
	 * #2712: n sensors that read 0 and n + 1 that read 1 pull the site's state opposite ways with ordinary probabilities (0.01 and 0.89), and the
	 * engine's floats underflow to zeros, which the command gave as the answer. The pairs cancel, so one reading of 1 is left to compute by hand.
	 * With all the zeros first, one state leaves the range of a double from about n = 165, before the ones bring it back (review of #2915).
	 */
	@Test
	public void contradictingFindingsAreAnsweredExactlyInAnyOrder() throws Exception {
		double dry = 0.75 * 0.89, wet = 0.25 * 0.01;
		for (int n : new int[] { 5, 60, 200, 400 }) {
			for (int[] readings : orders(n, n + 1)) {
				assertAnswer("Wet", "Reading", readings, dry / (dry + wet), wet / (dry + wet));
			}
		}
	}

	/** The same with three states, where the floats lose one state while the others still sum to one: 0.8 x 0.05 = 0.2 x 0.2, so all pairs cancel. */
	@Test
	public void contradictingFindingsLoseNoneOfThreeStates() throws Exception {
		for (int n : new int[] { 5, 25, 35, 40, 60, 200 }) {
			for (int[] readings : orders(n, n)) {
				assertAnswer("Soil", "Probe", readings, 0.5, 0.25, 0.25);
			}
		}
	}

	/** #2712: a reading that the model gives probability zero has no posterior: an error that names it, and no file with zeros. */
	@Test
	public void impossibleFindingsAreAnErrorNotZeros() throws Exception {
		File out = new File(tmp.getRoot(), "impossible.json");
		Run q = ask("Wet", "Reading", sensors("Reading", 1, 3), out);
		assertEquals(q.out, 1, q.code);
		assertTrue(q.err, q.err.contains("probability zero") && q.err.contains("Wet(site)") && q.err.contains("Reading__n1"));
		assertTrue("no answer is written", !out.exists());
	}

	private static JSONObject first(File out) throws Exception {
		return new JSONObject(new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8)).getJSONArray("queries").getJSONObject(0);
	}

	/**
	 * #3015: a state that is null isn't known, so it changes nothing: one sensor that reads 1 and three that don't say answer as the one
	 * does. {@code --check always} adds the numbers of the pass in logarithms, also when no node has a finding.
	 */
	@Test
	public void anUnknownStateIsNoFindingAndTheCheckAlwaysRuns() throws Exception {
		String model = new File("src/test/resources/improbable-findings/theory.json").getAbsolutePath();
		JSONObject findings = new JSONObject(new String(Files.readAllBytes(sensors("Reading", 0, 1, 0, 0).toPath()), StandardCharsets.UTF_8));
		org.json.JSONArray states = findings.getJSONObject("states").getJSONObject("values").getJSONArray("Reading");
		double dry = 0.75 * 0.89, wet = 0.25 * 0.01;
		for (double[] expected : new double[][] { { dry / (dry + wet), wet / (dry + wet) }, { 0.75, 0.25 } }) {
			for (int i : new int[] { 0, 2, 3 }) {
				states.put(i, JSONObject.NULL);
			}
			File f = tmp.newFile(), out = new File(tmp.getRoot(), "checked.json");
			Files.write(f.toPath(), findings.toString().getBytes(StandardCharsets.UTF_8));
			Run plain = ask("Wet", "Reading", f, out);
			assertEquals(plain.err, 0, plain.code);
			assertTrue("only on request: the file is as in 0.2.0", !first(out).has("exact"));
			Run q = run("query", model, f.getPath(), "--node", "Wet", "--entity", "site", "--observe", "Reading", "--check", "always", "--out", out.getPath());
			assertEquals(q.err, 0, q.code);
			for (int k = 0; k < 2; k++) {
				assertEquals(expected[k], first(out).getJSONArray("exact").getDouble(k), 1e-6);
			}
			states.put(1, JSONObject.NULL); // and then nothing is known
		}
		assertEquals(2, run("query", model, "f.json", "--node", "Wet", "--entity", "site", "--check", "never", "--out", "x.json").code);
	}

	/** #2712: 100 findings that agree aren't improbable, yet the engine's floats can give NaN for them (Uber TL, #2926). */
	@Test
	public void manyFindingsThatAgreeAreAnswered() throws Exception {
		for (int n : new int[] { 100, 200 }) {
			assertAnswer("Soil", "Probe", new int[n], 1, 0, 0);
			int[] ones = new int[n];
			java.util.Arrays.fill(ones, 1);
			assertAnswer("Wet", "Reading", ones, 1, 0);
		}
	}

	/** #2712: when the pass in logarithms can't run, nothing vouches for the floats, so there is no answer, even if they look like one. */
	@Test
	public void withoutTheSecondPassThereIsNoAnswer() {
		java.util.List<String> warnings = new java.util.ArrayList<String>();
		for (double[] floats : new double[][] { { 0, 0 }, { 0, 1 }, { 0.25, 0.75 } }) {
			try {
				RoundTrip.choose("Wet(site)", floats, null, "out of memory", warnings);
				org.junit.Assert.fail("answered " + java.util.Arrays.toString(floats));
			} catch (IllegalStateException e) {
				assertTrue(e.getMessage(), e.getMessage().contains("can't answer Wet(site) safely") && e.getMessage().contains("out of memory"));
				assertEquals("not listed as a query that was not built, so the command exits 1", null, Main.notBuiltReason(e));
			}
		}
	}

	/** #2712: floats that differ from the pass in logarithms are replaced by its answer, and the output says so; floats that agree stay, silently. */
	@Test
	public void theSecondPassReplacesFloatsThatDiffer() {
		java.util.List<String> warnings = new java.util.ArrayList<String>();
		double[] right = { 0.25, 0.75 }, floats = { 0.25000001, 0.74999999 };
		assertTrue(RoundTrip.choose("Wet(site)", floats, right, null, warnings) == floats);
		assertTrue(warnings.toString(), warnings.isEmpty());
		assertTrue(RoundTrip.choose("Wet(site)", new double[] { 0, 1 }, right, null, warnings) == right);
		assertTrue(warnings.toString(), warnings.size() == 1 && warnings.get(0).startsWith("answered in double precision"));
	}

	/** #2712: the error names the reason, and what the user can do about it (Uber TL's condition on #2915). */
	@Test
	public void theErrorSaysWhyTheCheckCouldNotRunAndWhatToDo() throws Exception {
		unbbayes.prs.bn.ProbabilisticNetwork net = new unbbayes.prs.bn.ProbabilisticNetwork("one node");
		unbbayes.prs.bn.ProbabilisticNode wet = new unbbayes.prs.bn.ProbabilisticNode();
		wet.setName("Wet");
		wet.appendState("no");
		wet.appendState("yes");
		wet.getProbabilityFunction().addVariable(wet);
		wet.getProbabilityFunction().setValue(0, .5f);
		wet.getProbabilityFunction().setValue(1, .5f);
		net.addNode(wet);
		net.compile();
		String big = RoundTrip.whyUnchecked(net, new OutOfMemoryError("Java heap space"));
		assertTrue(big, big.contains("too big") && big.contains("fewer entities") && big.contains("JAVA_TOOL_OPTIONS=-Xmx8g"));
		String clique = RoundTrip.whyUnchecked(net, new IllegalStateException("a clique with at least 3000000000 cells does not fit in one array"));
		assertTrue(clique, clique.contains("too big") && clique.contains("fewer entities") && !clique.contains("Xmx"));
		String other = RoundTrip.whyUnchecked(net, new IllegalStateException("the network has no junction tree"));
		assertTrue(other, other.contains("no junction tree") && other.contains("report it"));
		wet.addLikeliHood(new float[] { .5f, 1f });
		try {
			LogPosterior.of(net, wet);
			org.junit.Assert.fail("read a likelihood");
		} catch (IllegalStateException e) {
			String soft = RoundTrip.whyUnchecked(net, e);
			assertTrue(soft, soft.contains("soft evidence") && soft.contains("Wet") && soft.contains("one observed state"));
		}
	}

	/** #2712: Protege's .repository file beside the .owl holds the absolute path of the PR-OWL file on this computer; the export opens without it. */
	@Test
	public void anExportLeavesNoFileWithAPathOfThisComputer() throws Exception {
		File ubf = new File(tmp.newFolder("exported"), "sites.ubf");
		Run e = run("export", new File("src/test/resources/improbable-findings/theory.json").getAbsolutePath(), ubf.getPath());
		assertEquals(e.err, 0, e.code);
		String[] files = ubf.getParentFile().list();
		java.util.Arrays.sort(files);
		assertEquals("[sites.owl, sites.ubf]", java.util.Arrays.toString(files));
		for (File f : ubf.getParentFile().listFiles()) {
			String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
			assertTrue(f.getName(), !text.contains(System.getProperty("user.home")) && !text.contains(tmp.getRoot().getCanonicalPath()));
		}
		assertTrue(unbbayes.io.mebn.UbfIO.getInstance().loadMebn(ubf.getCanonicalFile()).getDomainResidentNode("Reading") != null);
	}
}
