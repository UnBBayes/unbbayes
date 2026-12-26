package unbbayes.io.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeFalse;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.resources.IoMebnResources;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.util.ResourceController;

/** A save that fails leaves every old file as it was: before, the user's .ubf was empty (#3242). */
public class SafeSaveTest {

	private static final String STARTREK = "../../examples/mebn/StarTrek/StarTrek.ubf";

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	private File folder;
	private MultiEntityBayesianNetwork model;

	@Before
	public void open() throws Exception {
		folder = temporary.newFolder().getCanonicalFile();
		model = UbfIO.getInstance().loadMebn(new File(STARTREK));
	}

	/** The issue's own case: a formula names a node that was deleted. The user can repair it and save again. */
	@Test
	public void aDeletedNodeInAFormulaKeepsTheOldFiles() throws Exception {
		File ubf = new File(folder, "My.ubf");
		UbfIO io = UbfIO.getInstance();
		io.save(ubf, model);
		Map<String, String> before = contents();
		assertEquals("[My.owl, My.repository, My.ubf]", before.keySet().toString());

		model.getDomainResidentNode("StarshipZone").delete();
		String context = null;
		for (int attempt = 0; attempt < 2; attempt++) {
			// first with a new writer, as the window does, which used to empty My.ubf; then with the one that knew the node, which
			// used to write a reference to it
			String message = failingSave(attempt == 0 ? UbfIO.getInstance() : io, ubf);
			assertEquals(before, contents());
			assertTrue(message, message.contains("StarshipZone"));
			assertFalse(message, message.contains("null"));
			context = nodeNamedIn(message);
		}

		for (int left = 10; context != null && left > 0; left--) { // the repair that the message suggests
			for (MFrag mFrag : model.getDomainMFragList()) {
				for (ContextNode node : new ArrayList<ContextNode>(mFrag.getContextNodeList())) {
					if (node.getName().equals(context)) {
						node.delete();
					}
				}
			}
			try {
				io.save(ubf, model);
				context = null;
			} catch (IOException e) {
				context = nodeNamedIn(e.getMessage());
			}
		}
		MultiEntityBayesianNetwork opened = UbfIO.getInstance().loadMebn(ubf);
		assertEquals(null, opened.getDomainResidentNode("StarshipZone"));
		assertEquals(model.getDomainMFragList().size(), opened.getDomainMFragList().size());
		assertEquals(before.keySet(), contents().keySet());
	}

	/** The same for a model saved as PR-OWL alone. */
	@Test
	public void anOwlFileAloneIsKeptToo() throws Exception {
		File owl = new File(folder, "My.owl");
		PrOwlIO io = new PrOwlIO();
		io.save(owl, model);
		Map<String, String> before = contents();
		model.getDomainResidentNode("StarshipZone").delete();
		try {
			io.save(owl, model);
			fail("the formula names a deleted node");
		} catch (IOException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("StarshipZone"));
		}
		assertEquals(before, contents());
	}

	/** A new model that can't be saved leaves nothing behind. */
	@Test
	public void aFailedFirstSaveLeavesNoFile() throws Exception {
		model.getDomainResidentNode("StarshipZone").delete();
		failingSave(UbfIO.getInstance(), new File(folder, "New.ubf"));
		assertEquals("[]", contents().keySet().toString());
	}

	/** The message about a file in use names the file, in both languages. */
	@Test
	public void theMessageForAFileInUseNamesItInBothLanguages() {
		for (Object[][] texts : new Object[][][] { new unbbayes.io.mebn.resources.IoMebnResources().getContents(),
				new unbbayes.io.mebn.resources.IoMebnResources_pt().getContents() }) {
			String text = null;
			for (Object[] entry : texts) {
				text = entry[0].equals("FileNotReplaced") ? (String) entry[1] : text;
			}
			String shown = java.text.MessageFormat.format(text, "a.owl");
			assertTrue(shown, shown.contains(" a.owl "));
			assertFalse(shown, shown.contains("{"));
		}
	}

	/** Both languages say which MFrag and which context node. */
	@Test
	public void theMessageHasItsThreeNamesInBothLanguages() {
		for (Object[][] texts : new Object[][][] { new unbbayes.io.mebn.resources.IoMebnResources().getContents(),
				new unbbayes.io.mebn.resources.IoMebnResources_pt().getContents() }) {
			String text = null;
			for (Object[] entry : texts) {
				text = entry[0].equals("DeletedNodeInFormula") ? (String) entry[1] : text;
			}
			String shown = java.text.MessageFormat.format(text, "TheMFrag", "TheContext", "TheNode");
			assertTrue(shown, shown.contains("TheMFrag") && shown.contains("TheContext") && shown.contains("TheNode"));
			assertFalse(shown, shown.contains("{"));
		}
	}

	@Test
	public void aFolderThatCannotBeWritten() throws Exception {
		File ubf = new File(folder, "My.ubf");
		UbfIO.getInstance().save(ubf, model);
		Map<String, String> before = contents();
		assumeTrue(folder.setWritable(false));
		try {
			assumeFalse(folder.canWrite()); // an administrator can always write
			String message = failingSave(UbfIO.getInstance(), ubf);
			assertTrue(message, message.contains(folder.getName()));
		} finally {
			folder.setWritable(true);
		}
		assertEquals(before, contents());
	}

	/** One old file is protected: the others aren't replaced either. */
	@Test
	public void aProtectedOldFileKeepsAllOfThem() throws Exception {
		for (String locked : new String[] { "My.ubf", "My.owl" }) {
			File ubf = new File(folder, "My.ubf");
			UbfIO.getInstance().save(ubf, model);
			model.setName("Other_" + locked.replace('.', '_'));
			Map<String, String> before = contents();
			File file = new File(folder, locked);
			assumeTrue(file.setWritable(false));
			assumeFalse(file.canWrite());
			failingSave(UbfIO.getInstance(), ubf);
			assertEquals(before, contents());
			file.setWritable(true);
		}
	}

	/** The last file can't be replaced after the others were: they are put back, and a new one is taken away. */
	@Test
	public void aReplacementThatFailsIsUndone() throws Exception {
		Files.write(folder.toPath().resolve("a.owl"), bytes("old owl"));
		Files.write(folder.toPath().resolve("a.ubf"), bytes("old ubf"));
		Map<String, String> before = contents();
		try {
			SafeSave.write(new File(folder, "a.ubf"), file -> {
				Files.write(file.toPath().resolveSibling("a.owl"), bytes("new owl"));
				Files.write(file.toPath().resolveSibling("a.repository"), bytes("new repository"));
				// a.ubf isn't written, so there is nothing to put in its place
			});
			fail("a.ubf is missing");
		} catch (IOException expected) {
			assertEquals(before, contents());
		}
	}

	/** Another program has a file open, as Windows allows: it can't be replaced nor put back, but it never left its place. */
	@Test
	public void aFileInUseStaysAndNothingIsLeftBehind() throws Exception {
		Files.write(folder.toPath().resolve("a.owl"), bytes("old owl"));
		Files.write(folder.toPath().resolve("a.ubf"), bytes("old ubf"));
		Map<String, String> before = contents();
		for (String held : new String[] { "a.owl", "a.ubf" }) { // the first move is refused; the last one, after another worked
			List<String> moved = new ArrayList<String>();
			String message = failingReplacement((from, to) -> {
				if (to.endsWith(held)) {
					throw new IOException("held by another program");
				}
				moved.add(from.getParent().getFileName() + "/" + from.getFileName());
				Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
			});
			assertEquals(held.equals("a.owl") ? "[]" : "[new/a.owl, old/a.owl]", moved.toString());
			assertEquals(before, contents());
			assertEquals(MessageFormat.format(ResourceController.newInstance().getBundle(IoMebnResources.class.getName())
					.getString("FileNotReplaced"), held), message);
		}
	}

	/** The copy of an old file fails: on a full disk the message says so, and it names another program only if the file can't be read (#3792). */
	@Test
	public void aFullDiskIsNotBlamedOnAnotherProgram() throws Exception {
		File owl = Files.write(folder.toPath().resolve("a.owl"), bytes("old owl")).toFile();
		Files.write(folder.toPath().resolve("a.ubf"), bytes("old ubf"));
		Map<String, String> before = contents();
		assertEquals(shown("FileNotWritten", "a.owl", "No space left on device"), failingCopy(new FileSystemException(owl.getPath(), "copy", "No space left on device")));
		assertEquals(shown("FileNotWrittenNoReason", "a.owl"), failingCopy(new IOException()));
		assertEquals(before, contents());

		assumeTrue(owl.setReadable(false));
		try {
			assumeFalse(owl.canRead()); // an administrator can always read
			assertEquals(shown("FileNotReplaced", "a.owl"), failingCopy(new FileSystemException(owl.getPath())));
		} finally {
			owl.setReadable(true);
		}
		assertEquals(before, contents());
	}

	/** Protege only lists an error when it can't write the .owl. The message had a class name instead of the reason. */
	@Test
	public void anOwlThatCannotBeWrittenGivesTheSystemsReason() throws Exception {
		File ubf = new File(folder, "My.ubf");
		UbfIO.getInstance().save(ubf, model);
		Map<String, String> before = contents();
		try {
			SafeSave.write(ubf, file -> { // the folder where My.owl is written can't be used
				File staging = file.getParentFile();
				assumeTrue(staging.setWritable(false));
				try {
					assumeFalse(staging.canWrite());
					new SaverPrOwlIO().saveMebn(new File(staging, "My.owl"), model);
				} finally {
					staging.setWritable(true);
				}
			});
			fail("My.owl can't be written");
		} catch (IOException e) {
			assertFalse(e.getMessage(), e.getMessage().contains("MessageError"));
			assertTrue(String.valueOf(SafeSave.firstCause(e)), e.getCause() != null && SafeSave.firstCause(e) instanceof IOException);
			String message = SafeSave.notWritten("My.owl", e).getMessage();
			assertTrue(message, message.contains("My.owl could not be written") || message.contains("My.owl não pôde ser gravado"));
			assertFalse(message, message.contains(folder.getName()));
		}
		assertEquals(before, contents());
	}

	/** The .ubf can't be opened, or it breaks off in the middle or only when it is closed, which a PrintStream doesn't report. */
	/** A knowledge base is one file. PowerLoom emptied the old one and said nothing (#3865). */
	@Test
	public void aFileThatCantBeWrittenCompletelyLeavesTheOldOne() throws Exception {
		File file = new File(folder, "mine.plm");
		SafeSave.write(file, "old".getBytes(StandardCharsets.UTF_8));
		try {
			SafeSave.write(file, "a new one".getBytes(StandardCharsets.UTF_8), target -> new FileOutputStream(target) {
				@Override
				public void write(byte[] bytes) throws IOException {
					write(bytes, 0, 3);
					throw new IOException("No space left on device");
				}
			});
			fail("no error");
		} catch (SafeSave.NotWrittenException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("mine.plm") && e.getMessage().contains("No space left on device"));
		}
		assertEquals("old", new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
		assertEquals("nothing is left beside it", 1, folder.list().length);
		SafeSave.write(file, "a new one".getBytes(StandardCharsets.UTF_8));
		assertEquals("a new one", new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
	}

	@Test
	public void aTextFileThatBreaksOffIsNoticed() throws Exception {
		File file = new File(folder, "a.ubf");
		SafeSave.Opener closed = target -> {
			throw new FileNotFoundException(target + " (No space left on device)");
		};
		SafeSave.Opener full = target -> new FileOutputStream(target) {
			@Override
			public void write(byte[] bytes, int offset, int length) throws IOException {
				throw new IOException("No space left on device");
			}
		};
		SafeSave.Opener fullAtClose = target -> new FileOutputStream(target) {
			@Override
			public void close() throws IOException { // a network drive can report a full disk only here
				super.close();
				throw new IOException("No space left on device");
			}
		};
		for (SafeSave.Opener opener : new SafeSave.Opener[] { closed, full, fullAtClose }) {
			try {
				SafeSave.print(file, out -> out.println("a new text"), opener);
				fail("the disk is full");
			} catch (IOException e) {
				assertEquals(opener == closed ? shown("FileNotWritten", "a.ubf", "No space left on device") : shown("FileNotWrittenNoReason", "a.ubf"), e.getMessage());
			}
		}
	}

	private static String shown(String key, Object... values) {
		return MessageFormat.format(ResourceController.newInstance().getBundle(IoMebnResources.class.getName()).getString(key), values);
	}

	private String failingCopy(IOException error) {
		try {
			SafeSave.write(new File(folder, "a.ubf"), file -> {
				Files.write(file.toPath().resolveSibling("a.owl"), bytes("new owl"));
				Files.write(file.toPath(), bytes("new ubf"));
			}, (from, to) -> fail("nothing may be moved"), (from, to) -> {
				throw error;
			});
		} catch (IOException e) {
			return e.getMessage();
		}
		throw new AssertionError("an old file can't be copied");
	}

	/** A move that stops halfway changes the old file, so it has to be put back, although the move failed. */
	@Test
	public void aMoveThatStopsHalfwayIsUndone() throws Exception {
		Files.write(folder.toPath().resolve("a.owl"), bytes("old owl"));
		Files.write(folder.toPath().resolve("a.ubf"), bytes("old ubf"));
		Map<String, String> before = contents();
		failingReplacement((from, to) -> {
			if (from.endsWith("new/a.owl")) {
				Files.write(to, bytes("new")); // the rest is missing
				throw new IOException("the disk is gone");
			}
			Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
		});
		assertEquals(before, contents());

		String message = failingReplacement((from, to) -> {
			Files.write(to, bytes("old 0wl")); // as long as the old one
			throw new IOException("the disk is gone");
		});
		assertTrue(message, message.contains(".unbbayes-save-"));
		Map<String, String> left = contents();
		assertEquals("old 0wl", left.remove("a.owl"));
		assertEquals("old ubf", left.remove("a.ubf"));
		File old = new File(new File(folder, left.keySet().iterator().next()), "old");
		assertEquals("old owl", new String(Files.readAllBytes(new File(old, "a.owl").toPath()), StandardCharsets.UTF_8));
	}

	/** Saves new a.owl and a.ubf with this way to move files, which must fail. */
	private String failingReplacement(SafeSave.Mover mover) {
		try {
			SafeSave.write(new File(folder, "a.ubf"), file -> {
				Files.write(file.toPath().resolveSibling("a.owl"), bytes("new owl"));
				Files.write(file.toPath(), bytes("new ubf"));
			}, mover);
		} catch (IOException e) {
			return e.getMessage();
		}
		throw new AssertionError("a file can't be replaced");
	}

	/** An old file that can't be put back isn't deleted: it stays in the temporary folder, and the message says where. */
	@Test
	public void anOldFileThatCannotBePutBackIsKept() throws Exception {
		File owl = new File(folder, "a.owl");
		Files.write(owl.toPath(), bytes("old owl"));
		Files.write(folder.toPath().resolve("a.ubf"), bytes("old ubf"));
		try {
			SafeSave.write(new File(folder, "a.ubf"), file -> {
				Files.write(file.toPath().resolveSibling("a.owl"), bytes("new owl"));
				Files.write(file.toPath(), bytes("new ubf"));
			}, (from, to) -> {
				if (from.endsWith("new/a.ubf") || from.endsWith("old/a.owl")) {
					throw new IOException("held by another program");
				}
				Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
			});
			fail("a.ubf can't be replaced");
		} catch (SafeSave.OldFilesKeptException e) {
			assertEquals("held by another program", e.getCause().getMessage());
			Map<String, String> left = contents();
			assertEquals("new owl", left.remove("a.owl"));
			assertEquals("old ubf", left.remove("a.ubf"));
			assertEquals(left.toString(), 1, left.size());
			File old = new File(new File(folder, left.keySet().iterator().next()), "old");
			assertTrue(e.getMessage(), e.getMessage().contains("a.owl") && e.getMessage().contains(old.getPath()));
			assertFalse(e.getMessage(), e.getMessage().contains("a.ubf") || e.getMessage().contains("{"));
			assertEquals("[a.owl]", Arrays.toString(old.list()));
			assertEquals("old owl", new String(Files.readAllBytes(new File(old, "a.owl").toPath()), StandardCharsets.UTF_8));
			assertEquals("[old]", Arrays.toString(old.getParentFile().list()));
		}
	}

	/** Old files that are links stay links, and a model saved in a linked folder opens again. */
	@Test
	public void linksStayLinks() throws Exception {
		File real = temporary.newFolder().getCanonicalFile();
		Path target = Files.write(real.toPath().resolve("Real.ubf"), bytes("old"));
		File ubf = new File(folder, "My.ubf");
		Path linkedFolder = temporary.getRoot().toPath().resolve("linked");
		try {
			Files.createSymbolicLink(ubf.toPath(), target);
			Files.createSymbolicLink(linkedFolder, folder.toPath());
		} catch (IOException | UnsupportedOperationException e) {
			assumeTrue("no links here", false);
		}
		File throughLink = new File(linkedFolder.toFile(), "My.ubf");
		UbfIO.getInstance().save(throughLink, model);
		assertTrue(Files.isSymbolicLink(ubf.toPath()));
		assertTrue(new String(Files.readAllBytes(target), StandardCharsets.UTF_8).contains("\"My.owl\""));
		Files.delete(ubf.toPath());
		UbfIO.getInstance().save(throughLink, model);
		assertEquals(model.getName(), UbfIO.getInstance().loadMebn(throughLink).getName());
	}

	/** A folder that doesn't exist is still a FileNotFoundException, as before. */
	@Test(expected = FileNotFoundException.class)
	public void noSuchFolder() throws Exception {
		UbfIO.getInstance().save(new File(new File(folder, "none"), "My.ubf"), model);
	}

	private String failingSave(UbfIO io, File file) {
		try {
			io.save(file, model);
		} catch (IOException e) {
			return String.valueOf(e.getMessage());
		}
		throw new AssertionError("the save must fail");
	}

	/** @return the context node that the message names */
	private String nodeNamedIn(String message) {
		for (MFrag mFrag : model.getDomainMFragList()) {
			for (ContextNode node : mFrag.getContextNodeList()) {
				if (Arrays.asList(message.split("[ .]+")).contains(node.getName())) {
					assertTrue(message, message.contains(mFrag.getName()));
					return node.getName();
				}
			}
		}
		throw new AssertionError("no context node in: " + message);
	}

	/** @return every file of the folder, hidden ones too, with what is in it */
	private Map<String, String> contents() throws IOException {
		Map<String, String> contents = new TreeMap<String, String>();
		for (File file : folder.listFiles()) {
			contents.put(file.getName(), file.isDirectory() ? "folder" : new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1));
		}
		return contents;
	}

	private static byte[] bytes(String text) {
		return text.getBytes(StandardCharsets.UTF_8);
	}
}
