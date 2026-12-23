package unbbayes.io.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * #2620: several readers claim .ubf files (UnBBayes File, PR-OWL 2.0, PR-OWL 2 RL), so with the PR-OWL 2 plug-ins
 * installed File &gt; Open of any .ubf asked which reader to use. Each reader now claims only the files that declare
 * its version in their first line. These tests cover the UnBBayes File reader ({@link UbfIO}) and the header sniff;
 * the PR-OWL 2 readers are tested in their own modules.
 */
public class UbfVersionClaimTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** A .ubf whose header is the given text, as the readers write it. */
	private File ubf(String name, String header) throws IOException {
		File f = tmp.newFile(name);
		Files.write(f.toPath(), (header + "\nMTheory=Test\n").getBytes(StandardCharsets.ISO_8859_1));
		return f;
	}

	@Test
	public void theVersionIsReadAfterTheHeaderComment() throws IOException {
		assertEquals(Double.valueOf(0.04), UbfIO.readDeclaredUbfVersion(ubf("old.ubf", "% UBF file header\nVersion=0.04")));
		assertEquals(Double.valueOf(2.0), UbfIO.readDeclaredUbfVersion(ubf("two.ubf", "% UBF file header\nVersion=2.0")));
		assertEquals(Double.valueOf(2.5), UbfIO.readDeclaredUbfVersion(ubf("rl.ubf", "\n% x\n  Version = 2.5")));
		// the Portuguese header of old files, in ISO-8859-1
		assertEquals(Double.valueOf(0.02), UbfIO.readDeclaredUbfVersion(ubf("pt.ubf", "% Cabe\u00e7alho UBF\nVersion=0.02")));
	}

	@Test
	public void noReadableVersionGivesNull() throws IOException {
		assertNull(UbfIO.readDeclaredUbfVersion(ubf("none.ubf", "% header\nMTheory=X")));
		assertNull(UbfIO.readDeclaredUbfVersion(ubf("empty.ubf", "")));
		assertNull(UbfIO.readDeclaredUbfVersion(new File(tmp.getRoot(), "missing.ubf")));
	}

	@Test
	public void theUnBBayesFileReaderOpensOnlyOldVersions() throws IOException {
		UbfIO io = new UbfIO();
		assertTrue(io.supports(ubf("old.ubf", "Version=0.04"), true));
		assertTrue(io.supports(ubf("older.ubf", "Version=0.02"), true));
		assertFalse("a PR-OWL 2 file belongs to the PR-OWL 2 reader", io.supports(ubf("two.ubf", "Version=2.0"), true));
		assertFalse("a PR-OWL 2 RL file belongs to its reader", io.supports(ubf("rl.ubf", "Version=2.5"), true));
	}

	/** Where the version cannot be told, the reader behaves as before: by the file extension. */
	@Test
	public void withoutAVersionTheExtensionDecides() throws IOException {
		UbfIO io = new UbfIO();
		assertTrue(io.supports(ubf("none.ubf", "% no version"), true));
		assertTrue("a file not written yet", io.supports(new File(tmp.getRoot(), "new.ubf"), true));
		assertTrue("saving is unchanged", io.supports(ubf("two-save.ubf", "Version=2.0"), false));
		assertFalse(io.supports(ubf("net.net", "Version=0.04"), true));
	}

	/** A reader that subclasses UbfIO as the readers released before #2620 do, with no rule of its own. */
	static class OldStyleReader extends UbfIO {
	}

	/** A reader that subclasses UbfIO and declares its own rule, as the PR-OWL 2 readers do since #2620. */
	static class TwoPointZeroReader extends UbfIO {
		@Override
		protected boolean claimsUbfVersion(double declared) {
			return declared == 2.0;
		}
	}

	/** A reader below one that declares the rule, as PR-OWL 2 RL's reader is below PR-OWL 2's. */
	static class BelowTwoPointZeroReader extends TwoPointZeroReader {
	}

	/**
	 * MEBN ships on its own: with this MEBN, a PR-OWL 2 reader released before #2620 (PR-OWL 2 1.2.14, TextMode 1.1.0,
	 * RL 1.0.10) has no rule of its own, and UbfIO's "up to 0.04" would make it refuse its own files, leaving no reader
	 * for them. Such a reader keeps claiming every .ubf, as before.
	 */
	@Test
	public void aReaderWithNoRuleOfItsOwnClaimsEveryUbfAsBefore() throws IOException {
		UbfIO old = new OldStyleReader();
		assertTrue(old.supports(ubf("two.ubf", "Version=2.0"), true));
		assertTrue(old.supports(ubf("rl.ubf", "Version=2.5"), true));
		assertTrue(old.supports(ubf("old.ubf", "Version=0.04"), true));
		assertFalse(UbfIO.declaresUbfVersionRule(OldStyleReader.class));
		assertTrue(UbfIO.declaresUbfVersionRule(UbfIO.class));
	}

	/** A reader that declares the rule, or extends one that does, follows it. */
	@Test
	public void aReaderWithItsOwnRuleFollowsIt() throws IOException {
		for (UbfIO io : new UbfIO[] { new TwoPointZeroReader(), new BelowTwoPointZeroReader() }) {
			assertTrue(io.supports(ubf(io.getClass().getSimpleName() + "-two.ubf", "Version=2.0"), true));
			assertFalse(io.supports(ubf(io.getClass().getSimpleName() + "-old.ubf", "Version=0.04"), true));
			assertFalse(io.supports(ubf(io.getClass().getSimpleName() + "-rl.ubf", "Version=2.5"), true));
		}
	}

	/** The repository's own examples: the old ones open with this reader, the PR-OWL 2 one does not. */
	@Test
	public void theExamplesGoToTheirReader() {
		File root = new File("../../examples/mebn");
		org.junit.Assume.assumeTrue("examples folder", root.isDirectory());
		UbfIO io = new UbfIO();
		assertTrue(io.supports(new File(root, "Asia/asia3.ubf"), true));
		assertFalse(io.supports(new File(root, "ProcurementRedFlags/ProcurementRedFlags.ubf"), true));
	}
}
