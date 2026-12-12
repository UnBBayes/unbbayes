package unbbayes.io;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * A .net file cut inside a plain {@code %} comment line must fail with an {@link IOException},
 * not hang (issue #846). {@code NetIO.readTillEOL} used to wait for an end-of-line token that
 * never comes at the end of the stream. Every test has a time limit, so a regression shows up as
 * a failure instead of a stuck build.
 */
public class NetCommentTruncationTest {

	/** Writes the text to a temp .net file and loads it; returns normally if it loads. */
	private static void load(String text) throws Exception {
		File f = File.createTempFile("trunc", ".net");
		f.deleteOnExit();
		Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
		new NetIO().load(f);
	}

	/** The smallest case: the file ends in the middle of a comment line inside the net header. */
	@Test(timeout = 10000)
	public void cutInsideACommentInTheHeaderFailsFast() throws Exception {
		try {
			load("net\n{\n     node_size = (50 50);\n     % a comment that never ends");
			fail("a truncated file must not load");
		} catch (IOException expected) {
			// the checked exception is the contract: LoadException is an IOException
		}
	}

	/** A comment line after a node, cut at the very first character after the percent sign. */
	@Test(timeout = 10000)
	public void cutRightAfterThePercentSignFailsFast() throws Exception {
		try {
			load("net\n{\n}\n\nnode A\n{\n     states = (\"a\" \"b\");\n     %");
			fail("a truncated file must not load");
		} catch (IOException expected) {
			// fine
		}
	}

	/**
	 * Sweep over a real file with plain comment lines: cut at every few characters inside each
	 * comment line. Each cut must throw an IOException (or, for a cut that leaves a complete file,
	 * load); the time limit catches a hang.
	 */
	@Test(timeout = 120000)
	public void sweepOverCommentLinesOfARealFileNeverHangs() throws Exception {
		String base = System.getProperty("basedir", System.getProperty("user.dir"));
		String text = new String(Files.readAllBytes(new File(base, "examples/bn/net/Cardio7Final4.net").toPath()),
				StandardCharsets.UTF_8);
		int checked = 0;
		int pos = 0;
		while ((pos = text.indexOf('%', pos)) >= 0) {
			int end = text.indexOf('\n', pos);
			if (end < 0) {
				end = text.length();
			}
			// up to 6 cut points spread over the comment line, including the one right after '%'
			int step = Math.max(1, (end - pos) / 6);
			for (int cut = pos + 1; cut < end; cut += step) {
				try {
					load(text.substring(0, cut));
				} catch (IOException expected) {
					// fine: reported as a load error
				}
				checked++;
			}
			pos = end;
		}
		assertTrue("the sample has no comment lines to cut", checked > 0);
	}
}
