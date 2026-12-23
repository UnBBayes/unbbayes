package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * Golden tests of the learned models (#1760): twenty theories (G-main, development seeds 1 to 20, learned with VALUE and ANY) are
 * exported, loaded with their findings and queried through the SSBN; every posterior is compared with a committed one, within
 * {@link #GOLDEN_TOLERANCE}, the tolerance of the MEBN golden tests (#1771). A later change in MEBN that moves what a learned model answers fails here.
 * The committed posteriors are UnBBayes's own; at the time they were recorded each agreed with the learner's within {@code RoundTripTest.TOLERANCE}.
 * <p>
 * To record them again on purpose (after a change you have checked): {@code mvn test -Dtest=GoldenTheoriesTest -DargLine=-Dgolden.regenerate=true}.
 * A theory directory without a {@code golden.json} fails the test; so does one that is not in the list of twenty.
 */
public class GoldenTheoriesTest {

	static final double GOLDEN_TOLERANCE = 1e-6;
	static final String DIR = "src/test/resources/golden-theories";

	private static JSONObject read(File f) throws Exception {
		return new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
	}

	private static List<String> theories() {
		List<String> names = new ArrayList<String>();
		String[] listed = new File(DIR).list();
		Arrays.sort(listed);
		for (String n : listed) {
			if (new File(DIR, n).isDirectory()) {
				names.add(n);
			}
		}
		return names;
	}

	/** Where the MEBN golden tests (#1771) keep their tolerance: test code of another module, so it is read from the source. */
	static final String MEBN_GOLDEN_SOURCE = "../unbbayes.prs.mebn/src/test/java/unbbayes/prs/mebn/golden/GoldenCases.java";

	/**
	 * #1760: the learned models are held to the tolerance of the MEBN golden tests ({@code GoldenCases.TOL}). Both run in the same CI
	 * run whenever the MEBN plug-in changes (tools/ci/test_select_jobs.py pins that); if the MEBN suite changes its tolerance, this fails
	 * until {@link #GOLDEN_TOLERANCE} follows.
	 */
	@Test
	public void theToleranceIsTheMebnGoldenTestsOne() throws Exception {
		File source = new File(MEBN_GOLDEN_SOURCE);
		org.junit.Assume.assumeTrue("the MEBN module's sources are not beside this one", source.isFile());
		java.util.regex.Matcher m = java.util.regex.Pattern.compile("static final double TOL = ([0-9.eE+-]+);")
				.matcher(new String(Files.readAllBytes(source.toPath()), StandardCharsets.UTF_8));
		assertTrue("no TOL in " + source, m.find());
		assertEquals(Double.parseDouble(m.group(1)), GOLDEN_TOLERANCE, 0.0);
	}

	@Test
	public void theTwentyTheoriesAreThere() {
		assertEquals(20, theories().size());
	}

	@After
	public void dropTheProbe() {
		RoundTrip.networkProbe = null;
	}

	/** The posteriors, and the LPD tables behind them (#2602): the scripts the exporter writes must keep compiling to the same tables. */
	@Test
	public void everyPosteriorOfTheTwentyTheoriesIsTheGoldenOne() throws Exception {
		boolean regenerate = Boolean.getBoolean("golden.regenerate");
		int compared = 0, skipped = 0;
		double worst = 0;
		for (String name : theories()) {
			File dir = new File(DIR, name);
			JSONObject theory = read(new File(dir, "theory.json"));
			JSONObject fx = read(new File(dir, "findings.json"));
			File goldenFile = new File(dir, "golden.json");
			JSONObject golden = regenerate ? new JSONObject() : read(goldenFile);
			LpdTables tables = new LpdTables(name);
			RoundTrip.networkProbe = tables;
			JSONArray order = fx.getJSONObject("states").getJSONArray("order");
			JSONArray queries = fx.getJSONArray("queries");
			TheoryExporter probe = new TheoryExporter();
			probe.export(theory, name);
			assertTrue(name + ": every family exports exactly", probe.getNotExported().isEmpty());
			for (int q = 0; q < queries.length(); q++) {
				JSONObject query = queries.getJSONObject(q);
				String attr = query.getString("attr"), entity = query.getString("entity");
				String key = attr + "(" + entity + ")";
				if (RoundTripTest.cells(query).compareTo(java.math.BigInteger.valueOf(RoundTripTest.MAX_CELLS)) > 0) {
					skipped++; // an engine limit (R3): neither a match nor a failure
					continue;
				}
				List<String> before = new ArrayList<String>();
				for (int k = 0; k < order.length() && !order.getString(k).equals(attr); k++) {
					before.add(order.getString(k));
				}
				TheoryExporter exporter = new TheoryExporter();
				MultiEntityBayesianNetwork mebn = exporter.export(theory, name);
				Findings.load(mebn, fx, before);
				double[] got = RoundTrip.query(mebn, exporter, attr, entity).marginals;
				if (regenerate) {
					for (int i = 0; i < got.length; i++) {
						assertEquals(name + " " + key + " state " + i + " against the learner", query.getJSONArray("expected").getDouble(i), got[i],
								RoundTripTest.TOLERANCE);
					}
					golden.put(key, new JSONArray(got));
					continue;
				}
				assertTrue(name + ": no golden posterior for " + key, golden.has(key));
				JSONArray want = golden.getJSONArray(key);
				assertEquals(name + " " + key, want.length(), got.length);
				for (int i = 0; i < got.length; i++) {
					worst = Math.max(worst, Math.abs(want.getDouble(i) - got[i]));
					assertEquals(name + " " + key + " state " + i, want.getDouble(i), got[i], GOLDEN_TOLERANCE);
				}
				compared++;
			}
			if (regenerate) {
				Files.write(goldenFile.toPath(), (golden.toString(1) + "\n").getBytes(StandardCharsets.UTF_8));
			}
			tables.check(new File(dir, "tables.json"), regenerate);
		}
		System.out.println("GOLDEN>> " + compared + " posteriors compared with the golden ones, worst difference " + worst + ", " + skipped
				+ " beyond the table limit " + (regenerate ? "(REGENERATED)" : "") + " <<GOLDEN");
		assertTrue(regenerate || compared > 400);
	}
}
