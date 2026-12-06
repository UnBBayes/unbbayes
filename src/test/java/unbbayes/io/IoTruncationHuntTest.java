package unbbayes.io;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNetwork;

/** Truncated files must fail with an IO/Load exception, not an unchecked one and not load silently. */
public class IoTruncationHuntTest {

	private void sweep(String fmt, String sample, boolean wantUnchecked) throws Exception {
		String base = System.getProperty("basedir", System.getProperty("user.dir"));
		String text = new String(Files.readAllBytes(new File(base, sample).toPath()), StandardCharsets.UTF_8);
		StringBuilder bad = new StringBuilder();
		int silent = 0, runtime = 0, step = Math.max(1, text.length() / 150);
		int firstSilent = -1;
		for (int cut = step; cut < text.length() - 20; cut += step) {
			File f = File.createTempFile("trunc", "." + fmt);
			f.deleteOnExit();
			Files.write(f.toPath(), text.substring(0, cut).getBytes(StandardCharsets.UTF_8));
			try {
				ProbabilisticNetwork n = fmt.equals("net") ? (ProbabilisticNetwork) new NetIO().load(f) : new XMLBIFIO().load(f);
				silent++;
				if (firstSilent < 0) firstSilent = cut;
			} catch (java.io.IOException e) {
				// fine
			} catch (Throwable t) {
				runtime++;
				if (runtime < 4) bad.append("\n  cut=" + cut + " " + t);
			}
		}
		if (wantUnchecked ? runtime > 0 : silent > 0) {
			throw new AssertionError(fmt + " " + sample + " of " + text.length() + " chars: silent loads=" + silent
					+ " (first at " + firstSilent + "), unchecked exceptions=" + runtime + bad);
		}
	}

	/*
	 * Expected: every prefix of ChestClinic.net that is cut mid-file fails with a checked
	 * IOException (LoadException). Actual: 144 of ~150 prefixes throw NullPointerException
	 * from NetIO (st.sval is null at end of stream, e.g. NetIO.java:277, 695-697, 717).
	 */
	@Test public void truncatedNetFailsWithCheckedException() throws Exception { sweep("net", "examples/bn/net/ChestClinic.net", true); }

	/*
	 * Expected: a .net file cut off before all potentials are read is rejected.
	 * Actual: 13 prefixes (first at char 324) load without any error, with missing/partial CPTs.
	 */
	@Test public void truncatedNetIsNotLoadedSilently() throws Exception { sweep("net", "examples/bn/net/ChestClinic.net", false); }

	/** Passes on main (XMLBIF handles truncation with checked exceptions). Kept as a control. */
	@Test public void truncatedXmlbifControl() throws Exception { sweep("xmlbif", "examples/bn/xml-bif/AsiaDescricao.xml", true); }
}
