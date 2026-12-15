package unbbayes.learning.mebn;

import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;

/**
 * #1759: how many related instances compile, with time and memory. A measurement, not a claim: it runs only with
 * <code>-Dscale.out=FILE.md</code> and writes the table of docs/export-mtheory.md. One node Y with c related instances of an
 * r-state parent, read by (a) <code>ANY</code> written over the instances (the engine tabulates r^c columns), (b) <code>MODE</code> of two states as a
 * CARDINALITY script over the instances (the same tabulation), (c) <code>ANY</code> as a chain helper (c nodes of two parents).
 * "VALUE" reads one parent instance, so its cost is that of one instance whatever c; it is the c = 1 row.
 */
public class ScalingMeasureTest {

	private static final int[] DIRECT_C = { 1, 2, 4, 6, 8, 10, 12, 14, 16, 18, 20, 22, 24 };
	private static final int[] CHAIN_C = { 1, 10, 20, 50, 100, 200, 500 };

	private static String modeScript(int c) {
		int h = c / 2;
		return "if any oC have ( Cause = Cause_s1 ) [\n   Y_s0 = (1 - MIN(MAX(CARDINALITY(oC) - " + h + "; 0); 1)),\n   Y_s1 = MIN(MAX(CARDINALITY(oC) - " + h
				+ "; 0); 1)\n]\nelse [\n   Y_s0 = 1.0,\n   Y_s1 = 0.0\n]";
	}

	private String run(int r, int c, String variant) throws Exception {
		int[] causes = new int[c];
		causes[c - 1] = 1;
		TheoryExporter ex = new TheoryExporter();
		ex.setAnyChain(variant.equals("ANY, chain"));
		ex.anyHelpers = variant.equals("ANY, chain");
		MultiEntityBayesianNetwork mebn = ex.export(new JSONObject(AnyChainTest.theory(r)), "S");
		ResidentNode y = mebn.getDomainResidentNode("Y");
		if (variant.equals("MODE (CARDINALITY)")) {
			y.setTableFunction(modeScript(c));
		}
		Findings.load(mebn, AnyChainTest.findings(causes), Arrays.asList("Cause"));
		System.gc();
		Runtime rt = Runtime.getRuntime();
		long before = rt.totalMemory() - rt.freeMemory();
		long t0 = System.nanoTime();
		try {
			RoundTrip.query(mebn, ex, "Y", "p1");
		} catch (Throwable e) {
			return "| " + variant + " | " + r + " | " + c + " | not built: " + String.valueOf(e.getMessage()).replaceAll("\\s+", " ").substring(0,
					Math.min(60, String.valueOf(e.getMessage()).length())) + " | | |\n";
		}
		long ms = (System.nanoTime() - t0) / 1000000;
		long mb = Math.max(0, (rt.totalMemory() - rt.freeMemory() - before) / 1048576);
		return "| " + variant + " | " + r + " | " + c + " | built | " + ms + " | " + mb + " |\n";
	}

	@Test
	public void measure() throws Exception {
		String out = System.getProperty("scale.out");
		assumeTrue("measurement: set -Dscale.out=FILE.md", out != null);
		StringBuilder t = new StringBuilder("| script | r | related instances c | result | time (ms) | memory (MB, heap growth) |\n|---|---|---|---|---|---|\n");
		for (String variant : new String[] { "ANY, over the instances", "MODE (CARDINALITY)", "ANY, chain" }) {
			for (int r : new int[] { 2, 3 }) {
				if (variant.startsWith("MODE") && r == 3) {
					continue;
				}
				for (int c : variant.equals("ANY, chain") ? CHAIN_C : DIRECT_C) {
					if (!variant.equals("ANY, chain") && r == 3 && c > 14) {
						continue;
					}
					String line = run(r, c, variant);
					t.append(line);
					if (line.contains("not built")) {
						break;
					}
				}
			}
		}
		Files.write(new File(out).toPath(), t.toString().getBytes(StandardCharsets.UTF_8));
	}
}
