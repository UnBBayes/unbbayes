package unbbayes.io.mebn;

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
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.gui.mebn.ontology.protege.resources.Resources;
import unbbayes.gui.mebn.ontology.protege.resources.Resources_pt;
import unbbayes.io.mebn.owlapi.KeepOldFile;
import unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/** A PR-OWL 2 save that fails leaves every old file as it was: before, the user's .ubf was empty (#3242). */
public class SafeSave2Test {

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	private File folder;
	private MultiEntityBayesianNetwork model;

	@Before
	public void open() throws Exception {
		folder = temporary.newFolder().getCanonicalFile();
		model = UbfIO.getInstance().loadMebn(new File("../../examples/mebn/StarTrek/StarTrek.ubf"));
	}

	@Test
	public void aDeletedNodeInAFormulaKeepsTheOldFiles() throws Exception {
		File ubf = new File(folder, "My.ubf");
		UbfIO2.getInstance().save(ubf, model);
		Map<String, String> before = contents();
		assertTrue(before.keySet().toString(), before.containsKey("My.ubf") && before.containsKey("My.owl"));
		assertTrue(before.get("My.ubf").contains("\"My.owl\""));
		assertFalse("the temporary name leaked", before.toString().contains("unbbayes-save"));
		model.getDomainResidentNode("StarshipZone").delete();
		String message = failingSave(UbfIO2.getInstance(), ubf);
		assertTrue(message, message.contains("StarshipZone") && message.contains("MFrag"));
		assertEquals(before, contents());
	}

	@Test
	public void anOwlFileAloneIsKeptToo() throws Exception {
		File owl = new File(folder, "My.owl");
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) UbfIO2.getInstance().getProwlIO();
		io.save(owl, model);
		Map<String, String> before = contents();
		model.getDomainResidentNode("StarshipZone").delete();
		try {
			io.save(owl, model);
			fail("a formula names a deleted node");
		} catch (IOException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("StarshipZone"));
		}
		assertEquals(before, contents());
	}

	/**
	 * A node with an input node as its parent, deleted alone or with that parent, is nowhere in the files, so no arc names it
	 * (#3425). The text is read because opening the file again takes seconds.
	 */
	@Test
	public void aDeletedNodeIsNowhereInTheFiles() throws Exception {
		Pattern name = Pattern.compile("DangerToOthers(?!_MFrag)");
		for (String order : new String[] {"", "node", "node, parent", "parent, node"}) {
			model = UbfIO.getInstance().loadMebn(new File("../../examples/mebn/StarTrek/StarTrek.ubf"));
			MFrag mfrag = model.getMFragByName("DangerToOthers_MFrag");
			for (String which : order.split(", ")) {
				if (which.equals("node")) {
					model.getDomainResidentNode("DangerToOthers").delete();
				} else if (which.equals("parent")) {
					mfrag.getInputNodeList().get(0).delete();
				}
			}
			assertEquals(order, order.isEmpty() ? 1 : 0, mfrag.getEdges().size());
			UbfIO2.getInstance().save(new File(folder, "My.ubf"), model);
			for (Map.Entry<String, String> file : contents().entrySet()) {
				assertEquals(order + ": " + file.getKey(), order.isEmpty(), name.matcher(file.getValue()).find());
			}
		}
	}

	/** The PR-OWL 2 formats tell the model that it was saved, so that closing doesn't ask again (#3068). */
	@Test
	public void savingTakesTheUnsavedChangesAway() throws Exception {
		model.startTrackingChanges();
		model.setDescription("new");
		assertTrue(model.hasUnsavedChanges());
		UbfIO2.getInstance().save(new File(folder, "My.ubf"), model);
		assertFalse(model.hasUnsavedChanges());

		model.setDescription("newer");
		((OWLAPICompatiblePROWL2IO) UbfIO2.getInstance().getProwlIO()).save(new File(folder, "My.owl"), model);
		assertFalse(model.hasUnsavedChanges());
	}

	/** The .owl was written, and then the .ubf can't be: the old .owl comes back. */
	@Test
	public void aProtectedUbfKeepsTheOwl() throws Exception {
		File ubf = new File(folder, "My.ubf");
		UbfIO2.getInstance().save(ubf, model);
		Map<String, String> before = contents();
		model.setName("Other");
		assumeTrue(ubf.setWritable(false));
		assumeFalse(ubf.canWrite()); // an administrator can always write
		failingSave(UbfIO2.getInstance(), ubf);
		assertEquals(before, contents());
	}

	@Test
	public void aFolderThatCannotBeWritten() throws Exception {
		File ubf = new File(folder, "My.ubf");
		UbfIO2.getInstance().save(ubf, model);
		Map<String, String> before = contents();
		assumeTrue(folder.setWritable(false));
		try {
			assumeFalse(folder.canWrite());
			failingSave(UbfIO2.getInstance(), ubf);
		} finally {
			folder.setWritable(true);
		}
		assertEquals(before, contents());
	}

	/** A model saved in a folder that is reached through a link opens again, through the link and without it (#3244). */
	@Test
	public void aLinkedFolder() throws Exception {
		Path link = temporary.getRoot().toPath().resolve("linked");
		try {
			Files.createSymbolicLink(link, folder.toPath());
		} catch (IOException | UnsupportedOperationException e) {
			assumeTrue("no links here", false);
		}
		File throughLink = new File(link.toFile(), "My.ubf");
		UbfIO2.getInstance().save(throughLink, model);
		assertTrue(contents().get("My.ubf").contains("\"My.owl\""));
		for (File file : new File[] { throughLink, new File(folder, "My.ubf") }) {
			MultiEntityBayesianNetwork opened = UbfIO2.getInstance().loadMebn(file);
			assertEquals(model.getDomainMFragList().size(), opened.getDomainMFragList().size());
		}
	}

	/** A first save that fails after its .owl was written leaves no .owl. */
	@Test
	public void aNewFileIsTakenAway() throws Exception {
		File owl = new File(folder, "New.owl");
		try {
			KeepOldFile.restoreIfFails(owl, () -> {
				Files.write(owl.toPath(), new byte[] { 1 });
				throw new IOException("on purpose");
			});
			fail("the step failed");
		} catch (IOException e) {
			assertEquals("on purpose", e.getMessage());
		}
		assertEquals("[]", contents().keySet().toString());
	}

	@Test
	public void bothLanguagesHaveTheMessage() {
		String english = new Resources().getString("DeletedNodeInFormula");
		String portuguese = new Resources_pt().getString("DeletedNodeInFormula");
		assertFalse(english.equals(portuguese));
		for (String text : new String[] { english, portuguese }) {
			assertTrue(text, text.contains("{0}") && text.contains("{1}") && text.contains("{2}") && !text.contains("'"));
		}
		// a text that only the English file has is still found
		assertEquals("No mappings", unbbayes.util.ResourceController.newInstance()
				.getBundle(Resources.class.getName(), new Locale("pt"), Resources.class.getClassLoader()).getString("NoMappings"));
	}

	private String failingSave(UbfIO2 io, File file) {
		try {
			io.save(file, model);
		} catch (IOException e) {
			return String.valueOf(e.getMessage());
		}
		throw new AssertionError("the save must fail");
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
