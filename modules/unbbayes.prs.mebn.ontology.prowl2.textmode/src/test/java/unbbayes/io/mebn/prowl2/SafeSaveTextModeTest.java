package unbbayes.io.mebn.prowl2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeFalse;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.UbfIO;
import unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/** A text mode save that fails leaves every old file as it was: before, the user's .ubf was empty (#3256). */
public class SafeSaveTextModeTest {

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	private File folder;
	private File ubf;
	private MultiEntityBayesianNetwork model;

	@Before
	public void open() throws Exception {
		folder = temporary.newFolder().getCanonicalFile();
		ubf = new File(folder, "My.ubf");
		model = UbfIO.getInstance().loadMebn(new File("../../examples/mebn/StarTrek/StarTrek.ubf"));
	}

	@Test
	public void aDeletedNodeInAFormulaKeepsTheOldFiles() throws Exception {
		UbfIO2Simple.getInstance().save(ubf, model);
		Map<String, String> before = contents();
		assertEquals("[My.owl, My.ubf]", before.keySet().toString());
		assertTrue(before.get("My.ubf").contains("\"My.owl\""));
		assertFalse("the temporary name leaked", before.toString().contains("unbbayes-save"));
		model.getDomainResidentNode("StarshipZone").delete();
		String message = failingSave(UbfIO2Simple.getInstance());
		assertTrue(message, message.contains("StarshipZone") && message.contains("MFrag"));
		assertUnchanged(before);
	}

	/** The .owl can't be written: the old .ubf keeps what it has. */
	@Test
	public void aProtectedOwlKeepsTheUbf() throws Exception {
		UbfIO2Simple.getInstance().save(ubf, model);
		Map<String, String> before = contents();
		model.setName("Other");
		protect(new File(folder, "My.owl"));
		failingSave(UbfIO2Simple.getInstance());
		assertUnchanged(before);
	}

	/** The .owl was written, and then the .ubf can't be: the old .owl comes back. */
	@Test
	public void aProtectedUbfKeepsTheOwl() throws Exception {
		UbfIO2Simple.getInstance().save(ubf, model);
		Map<String, String> before = contents();
		model.setName("Other");
		protect(ubf);
		failingSave(UbfIO2Simple.getInstance());
		assertUnchanged(before);
	}

	/** The save of the .owl stops halfway, as on a full disk: the old one comes back, and a new one is taken away. */
	@Test
	public void anOwlThatStopsHalfway() throws Exception {
		UbfIO2Simple.getInstance().save(ubf, model);
		UbfIO2Simple io = (UbfIO2Simple) UbfIO2Simple.getInstance();
		io.setProwlIO(new OWLAPICompatiblePROWL2IO() {
			@Override
			public void saveMebn(File file, MultiEntityBayesianNetwork mebn) throws IOException {
				Files.write(file.toPath(), new byte[] { '<' });
				throw new IOException("on purpose");
			}
		});
		Map<String, String> before = contents();
		assertTrue(failingSave(io).contains("on purpose"));
		assertUnchanged(before);
		ubf = new File(folder, "New.ubf");
		assertTrue(failingSave(io).contains("on purpose"));
		assertUnchanged(before);
	}

	/** A model saved as .owl alone goes the same way. */
	@Test
	public void anOwlFileAloneIsKeptToo() throws Exception {
		File owl = new File(folder, "My.owl");
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) ((UbfIO2Simple) UbfIO2Simple.getInstance()).getProwlIO();
		io.save(owl, model);
		Map<String, String> before = contents();
		model.getDomainResidentNode("StarshipZone").delete();
		try {
			io.save(owl, model);
			fail("a formula names a deleted node");
		} catch (IOException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("StarshipZone"));
		}
		assertUnchanged(before);
	}

	@Test
	public void aFolderThatCannotBeWritten() throws Exception {
		UbfIO2Simple.getInstance().save(ubf, model);
		Map<String, String> before = contents();
		model.setName("Other");
		assumeTrue(folder.setWritable(false));
		try {
			assumeFalse(folder.canWrite());
			failingSave(UbfIO2Simple.getInstance());
		} finally {
			folder.setWritable(true);
		}
		assertUnchanged(before);
	}

	/** A model saved in a folder that is reached through a link names its .owl without a path, and opens again. */
	@Test
	public void aLinkedFolder() throws Exception {
		Path link = temporary.getRoot().toPath().resolve("linked");
		try {
			Files.createSymbolicLink(link, folder.toPath());
		} catch (IOException | UnsupportedOperationException e) {
			assumeTrue("no links here", false);
		}
		File throughLink = new File(link.toFile(), "My.ubf");
		UbfIO2Simple.getInstance().save(throughLink, model);
		assertTrue(contents().get("My.ubf").contains("\"My.owl\""));
		MultiEntityBayesianNetwork opened = UbfIO2Simple.getInstance().loadMebn(throughLink); // once, because it takes seconds
		assertEquals(model.getDomainMFragList().size(), opened.getDomainMFragList().size());
	}

	private static void protect(File file) {
		assumeTrue(file.setWritable(false));
		assumeFalse(file.canWrite()); // an administrator can always write
	}

	private String failingSave(UbfIO io) {
		try {
			io.save(ubf, model);
		} catch (IOException e) {
			return String.valueOf(e.getMessage());
		}
		throw new AssertionError("the save must fail");
	}

	/** Compares the lengths first, because a file that was emptied is easier to see there than in the texts. */
	private void assertUnchanged(Map<String, String> before) throws IOException {
		Map<String, String> after = contents();
		assertEquals(lengths(before), lengths(after));
		assertEquals(before, after);
	}

	private static Map<String, Integer> lengths(Map<String, String> contents) {
		Map<String, Integer> lengths = new TreeMap<String, Integer>();
		for (Map.Entry<String, String> file : contents.entrySet()) {
			lengths.put(file.getKey(), file.getValue().length());
		}
		return lengths;
	}

	/** @return every file of the folder, hidden ones too, with what is in it */
	private Map<String, String> contents() throws IOException {
		Map<String, String> contents = new TreeMap<String, String>();
		for (File file : folder.listFiles()) {
			contents.put(file.getName(), new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1));
		}
		return contents;
	}
}
