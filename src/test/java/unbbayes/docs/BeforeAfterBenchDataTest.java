package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/**
 * Guards the before/after benchmark data of issue #1030 ({@code docs/research/performance/data/before-after-839-840.csv},
 * written by {@code tools/bench/before-after.sh}): the file has the documented columns, both builds ran
 * every workload the same number of rounds, and the speed-ups quoted in the performance note hold in the
 * data (so editing the table or the CSV alone is caught).
 */
public class BeforeAfterBenchDataTest {

	private static final String CSV = "docs/research/performance/data/before-after-839-840.csv";
	private static final String NOTE = "docs/research/performance/inference-performance.md";

	/** Median of the {@code median_ms} column (index 6) of a build's rows for one workload. */
	private static double median(List<String[]> rows, String build, String workload) {
		List<Double> v = new ArrayList<Double>();
		for (String[] r : rows) {
			if (r[0].equals(build) && r[3].equals(workload)) {
				v.add(Double.valueOf(r[6]));
			}
		}
		assertEquals("rounds of " + build + " " + workload, 3, v.size());
		Collections.sort(v);
		return v.get(1);
	}

	private static List<String[]> rows() throws IOException {
		List<String> lines = Files.readAllLines(Paths.get(CSV), StandardCharsets.UTF_8);
		assertEquals("build,round,network,workload,param,samples,median_ms,min_ms,max_ms,per_unit_us,unit", lines.get(0));
		List<String[]> rows = new ArrayList<String[]>();
		for (String l : lines.subList(1, lines.size())) {
			if (!l.startsWith("#") && !l.isEmpty()) {
				rows.add(l.split(",", -1));
			}
		}
		return rows;
	}

	/** The speed-ups in the note's table are the ratios of the medians in the CSV, to the rounding shown. */
	@Test
	public void theNoteQuotesTheSpeedUpsOfTheData() throws IOException {
		List<String[]> rows = rows();
		String note = new String(Files.readAllBytes(Paths.get(NOTE)), StandardCharsets.UTF_8);
		double lw = median(rows, "before", "lw-unbbayes") / median(rows, "after", "lw-unbbayes");
		double so = median(rows, "before", "second-order") / median(rows, "after", "second-order");
		double ev = median(rows, "before", "eval-lw") / median(rows, "after", "eval-lw");
		assertTrue("lw " + lw, note.contains(String.format("**%.1f×**", lw)));
		assertTrue("so " + so, note.contains(String.format("**%.1f×**", so)));
		assertTrue("eval-lw " + ev, note.contains(String.format("**%.1f×**", ev)));
		// the exact evaluation is unchanged by #839 and #840: within 10 %
		double exact = median(rows, "before", "eval-exact") / median(rows, "after", "eval-exact");
		assertTrue("eval-exact " + exact, exact > 0.9 && exact < 1.1);
	}
}
