package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.file.Files;

import org.json.JSONObject;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

public class TheoryExporterTest {

	private static final String THEORY = "{\"format\":\"mebn-learning-theory/1\","
			+ "\"schema\":{\"types\":[\"Person\",\"Course\"],\"fks\":[],\"attrs\":[],\"subs\":{},\"order\":[]},"
			+ "\"families\":{}}";

	@Test
	public void theEntityTypesBecomeObjectEntities() {
		MultiEntityBayesianNetwork mebn = new TheoryExporter().export(new JSONObject(THEORY), "T");
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("Person"));
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("Course"));
	}

	@Test
	public void theMTheoryIsSavedAsUbfAndLoadsBack() throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(THEORY), "T");
		File dir = Files.createTempDirectory("export").toFile();
		File ubf = new File(dir, "T.ubf");
		exporter.save(mebn, ubf);
		assertTrue(ubf.exists());
		MultiEntityBayesianNetwork loaded = UbfIO.getInstance().loadMebn(ubf);
		assertNotNull(loaded.getObjectEntityContainer().getObjectEntityByName("Person"));
		assertNotNull(loaded.getObjectEntityContainer().getObjectEntityByName("Course"));
		assertEquals(mebn.getName(), loaded.getName());
	}

	@Test
	public void anotherFormatIsRefused() {
		try {
			new TheoryExporter().export(new JSONObject("{\"format\":\"other/2\"}"), "T");
			fail("expected IllegalArgumentException");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage().contains("other/2"));
		}
	}

	@Test
	public void aDuplicateEntityTypeIsRefused() {
		String dup = THEORY.replace("\"Course\"", "\"Person\"");
		try {
			new TheoryExporter().export(new JSONObject(dup), "T");
			fail("expected IllegalArgumentException");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage().contains("Duplicate"));
		}
	}
}
