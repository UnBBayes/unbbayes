package unbbayes.learning.mebn;

import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * H9, the export bar (#1758): 20 learned theories, 10 cases each, 5 queries per case, through the engine, against the learner's own
 * answers, within 1e-6. The cases are written by <code>python -m mebn_learning.h9 OUTDIR</code> and are not committed (about 10 MB);
 * run with <code>-Dh9.dir=OUTDIR</code> and, to write the table of the report, <code>-Dh9.out=FILE.md</code>. Without
 * <code>h9.dir</code> the test is skipped.
 */
public class H9Test {

	private static final double TOLERANCE = 1e-6;

	private static JSONObject read(File f) throws Exception {
		return new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
	}

	@Test
	public void twentyTheoriesTenCasesFiveQueriesAgreeWithTheLearnerTo1e6() throws Exception {
		String dir = System.getProperty("h9.dir");
		assumeTrue("set -Dh9.dir=OUTDIR (python -m mebn_learning.h9 OUTDIR) to run H9", dir != null);
		File[] theories = new File(dir).listFiles(f -> f.isDirectory() && f.getName().startsWith("h9-"));
		Arrays.sort(theories);
		StringBuilder table = new StringBuilder("| theory | families | gated | ANY features | cases | queries | largest c | cells (largest) | worst difference |\n"
				+ "|---|---|---|---|---|---|---|---|---|\n");
		int cases = 0, queries = 0, bad = 0;
		double worstAll = 0;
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
			double worst = 0;
			int n = 0, largestC = 0;
			java.math.BigInteger largestCells = java.math.BigInteger.ZERO;
			for (File cf : files) {
				JSONObject fx = read(cf);
				JSONArray order = fx.getJSONObject("states").getJSONArray("order");
				JSONArray qs = fx.getJSONArray("queries");
				for (int q = 0; q < qs.length(); q++) {
					JSONObject query = qs.getJSONObject(q);
					String attr = query.getString("attr");
					List<String> before = new ArrayList<String>();
					for (int k = 0; k < order.length() && !order.getString(k).equals(attr); k++) {
						before.add(order.getString(k));
					}
					TheoryExporter exporter = new TheoryExporter();
					MultiEntityBayesianNetwork mebn = exporter.export(theory, t.getName());
					Findings.load(mebn, fx, before);
					RoundTrip.Result r = RoundTrip.query(mebn, exporter, attr, query.getString("entity"));
					JSONArray expected = query.getJSONArray("expected");
					for (int i = 0; i < expected.length(); i++) {
						double d = Math.abs(expected.getDouble(i) - r.marginals[i]);
						worst = Math.max(worst, d);
						if (d > TOLERANCE) {
							bad++;
							System.out.println("H9 DIFFERENT " + t.getName() + " " + cf.getName() + " " + attr + "(" + query.getString("entity")
									+ ") state " + i + ": " + expected.getDouble(i) + " vs " + r.marginals[i]);
						}
					}
					JSONArray rel = query.getJSONArray("related");
					for (int j = 0; j < rel.length(); j++) {
						largestC = Math.max(largestC, rel.getJSONObject(j).getInt("count"));
					}
					java.math.BigInteger c = RoundTripTest.cells(query);
					if (c.compareTo(largestCells) > 0) {
						largestCells = c;
					}
					n++;
				}
				cases++;
			}
			queries += n;
			worstAll = Math.max(worstAll, worst);
			table.append(String.format("| %s | %d | %d | %d | %d | %d | %d | %s | %.1e |%n", t.getName(), families, gated, any, files.length, n,
					largestC, largestCells, worst));
		}
		String summary = String.format("%d theories, %d cases, %d queries, worst difference %.2e (bar %.0e), %d beyond the bar", theories.length,
				cases, queries, worstAll, TOLERANCE, bad);
		System.out.println("H9>>\n" + table + summary + "\n<<H9");
		String out = System.getProperty("h9.out");
		if (out != null) {
			Files.write(new File(out).toPath(), (table + "\n" + summary + "\n").getBytes(StandardCharsets.UTF_8));
		}
		assertTrue(summary, bad == 0);
		assertTrue(summary, theories.length == 20 && cases == 200 && queries == 1000);
	}
}
