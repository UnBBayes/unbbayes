package unbbayes.io.umpst;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.file.Files;

import org.junit.Test;

import unbbayes.io.exception.LoadException;
import unbbayes.model.umpst.project.UMPSTProject;

/**
 * The {@code .ump} I/O used by the UnBBayes File menu (issue #372).
 */
public class UmpIOTest {

	/**
	 * A project in the XML format FileSave writes: generationOfPOPlugin/examples/RelatedToPreviousParticipants.ump
	 * with that plug-in's ncNodeFormulaTreeUMP tag renamed to this plug-in's ncNodeFormulaTree.
	 */
	static File xmlExample() throws Exception {
		return new File(UmpIOTest.class.getResource("related-participants.ump").toURI());
	}

	@Test
	public void supportsOnlyUmpFiles() {
		UmpIO io = new UmpIO();
		assertTrue(io.supports(new File("a.ump"), true));
		assertTrue(io.supports(new File("A.UMP"), false));
		assertFalse(io.supports(new File("a.net"), true));
		assertEquals("ump", io.getSupportedFileExtensions(true)[0]);
	}

	@Test
	public void loadsSavesAndReloadsAnXmlProject() throws Exception {
		UmpIO io = new UmpIO();
		File example = xmlExample();
		UMPSTProject loaded = (UMPSTProject) io.load(example);
		assertEquals(example.getAbsolutePath(), loaded.getFileName());
		assertEquals(3, loaded.getMapEntity().size());
		assertEquals(2, loaded.getMapRules().size());
		assertEquals(4, loaded.getMapGroups().size());

		File saved = File.createTempFile("example", ".ump");
		try {
			io.save(saved, loaded);
			UMPSTProject reloaded = (UMPSTProject) io.load(saved);
			// FileSave names the model after the file, so the model name is not compared
			assertEquals(loaded.getMapGoal().keySet(), reloaded.getMapGoal().keySet());
			assertEquals(loaded.getMapHypothesis().keySet(), reloaded.getMapHypothesis().keySet());
			assertEquals(loaded.getMapEntity().keySet(), reloaded.getMapEntity().keySet());
			assertEquals(loaded.getMapAtribute().keySet(), reloaded.getMapAtribute().keySet());
			assertEquals(loaded.getMapRelationship().keySet(), reloaded.getMapRelationship().keySet());
			assertEquals(loaded.getMapRules().keySet(), reloaded.getMapRules().keySet());
			assertEquals(loaded.getMapGroups().keySet(), reloaded.getMapGroups().keySet());
		} finally {
			saved.delete();
		}
	}

	@Test
	public void namesTheOldTextFormatOfExamplesProcurementUmp() throws Exception {
		try {
			new UmpIO().load(new File("examples/procurement.ump"));
			fail("expected a LoadException");
		} catch (LoadException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("older text format"));
		}
	}

	@Test
	public void reportsAnXmlFileThatIsNotAProjectAsALoadException() throws Exception {
		File other = File.createTempFile("other", ".ump");
		try {
			Files.write(other.toPath(), "<?xml version=\"1.0\"?><something/>".getBytes("UTF-8"));
			new UmpIO().load(other);
			fail("expected a LoadException");
		} catch (LoadException expected) {
			// ok
		} finally {
			other.delete();
		}
	}
}
