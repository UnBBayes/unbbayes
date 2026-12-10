package unbbayes.io;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.util.Arrays;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.SingleEntityNetwork;

/**
 * The savers write a file all or nothing (issue #1035): an error in the middle of a save leaves
 * the file that was there as it was, and no temporary file behind.
 */
public class AtomicSaveTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private ProbabilisticNetwork asia() throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/asia.net"));
	}

	/** Nothing but the target is left in the folder (no ".tmp" file). */
	private void assertOnly(File target) {
		assertEquals(Arrays.asList(target.getName()), Arrays.asList(target.getParentFile().list()));
	}

	/** A NET save that fails after the header and the first node keeps the old file. */
	@Test
	public void aNetSaveThatFailsHalfWayKeepsTheOldFile() throws Exception {
		File target = tmp.newFile("net.net");
		new NetIO().save(target, asia());
		byte[] before = Files.readAllBytes(target.toPath());
		assertTrue(before.length > 100);

		NetIO failing = new NetIO() {
			@Override
			protected void saveNodeDeclaration(PrintStream stream, Node node, SingleEntityNetwork net) {
				super.saveNodeDeclaration(stream, node, net);
				throw new IllegalStateException("disk on fire");
			}
		};
		try {
			failing.save(target, asia());
			fail("the save should fail");
		} catch (IllegalStateException expected) {
			assertEquals("disk on fire", expected.getMessage());
		}
		assertArrayEquals("the old file is untouched", before, Files.readAllBytes(target.toPath()));
		assertOnly(target);
	}

	/** The same for DNE. */
	@Test
	public void aDneSaveThatFailsHalfWayKeepsTheOldFile() throws Exception {
		File target = tmp.newFile("net.dne");
		new DneIO().save(target, asia());
		byte[] before = Files.readAllBytes(target.toPath());

		DneIO failing = new DneIO() {
			@Override
			protected void saveNodeDeclaration(PrintStream stream, Node node, java.util.Map<Node, String> ids) {
				super.saveNodeDeclaration(stream, node, ids);
				throw new IllegalStateException("disk on fire");
			}
		};
		try {
			failing.save(target, asia());
			fail("the save should fail");
		} catch (IllegalStateException expected) {
			// as the saver reports it
		}
		assertArrayEquals(before, Files.readAllBytes(target.toPath()));
		assertOnly(target);
	}

	/** A successful save replaces the file with the complete new one, in each format, with no leftovers. */
	@Test
	public void aSuccessfulSaveReplacesTheFileAndLeavesNothingBehind() throws Exception {
		String[] extensions = { "net", "dne", "xml" };
		BaseIO[] ios = { new NetIO(), new DneIO(), new XMLBIFIO() };
		for (int i = 0; i < ios.length; i++) {
			BaseIO io = ios[i];
			String ext = extensions[i];
			File target = tmp.newFolder().toPath().resolve("n." + ext).toFile();
			Files.write(target.toPath(), "old content".getBytes("UTF-8"));
			io.save(target, asia());
			String saved = new String(Files.readAllBytes(target.toPath()), "UTF-8");
			assertFalse(ext, saved.contains("old content"));
			assertEquals(ext + ": reloads", 8, ((ProbabilisticNetwork) io.load(target)).getNodeCount());
			assertOnly(target);
		}
	}

	/** A file that did not exist is created with the usual permissions (not owner-only). */
	@Test
	public void aNewFileGetsTheNormalPermissions() throws Exception {
		File target = new File(tmp.newFolder(), "new.net");
		File reference = new File(target.getParentFile(), "reference.txt");
		assertTrue(reference.createNewFile());
		new NetIO().save(target, asia());
		try {
			assertEquals(Files.getPosixFilePermissions(reference.toPath()), Files.getPosixFilePermissions(target.toPath()));
		} catch (UnsupportedOperationException notPosix) {
			// Windows: nothing to compare
		}
	}

	/** A folder that does not exist is still a FileNotFoundException, as before. */
	@Test(expected = FileNotFoundException.class)
	public void aMissingFolderIsStillFileNotFound() throws Exception {
		new NetIO().save(new File(tmp.getRoot(), "nope/x.net"), asia());
	}

	/** The helper: a writer that fails after writing leaves the target and no temporary file. */
	@Test
	public void theHelperRemovesItsTemporaryFileWhenTheWriterFails() throws Exception {
		File target = tmp.newFile("t.txt");
		Files.write(target.toPath(), "keep".getBytes("UTF-8"));
		try {
			AtomicFileWrite.write(target, new AtomicFileWrite.Writer() {
				public void write(File file) throws IOException {
					Files.write(file.toPath(), "half".getBytes("UTF-8"));
					throw new IOException("boom");
				}
			});
			fail();
		} catch (IOException expected) {
			assertEquals("boom", expected.getMessage());
		}
		assertEquals("keep", new String(Files.readAllBytes(target.toPath()), "UTF-8"));
		assertOnly(target);
	}
}
