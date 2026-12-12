package unbbayes.io.umpst;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.xml.sax.SAXException;

import unbbayes.model.umpst.goal.GoalModel;
import unbbayes.model.umpst.project.UMPSTProject;

/**
 * .ump files are parsed without DOCTYPE declarations or external entities (#368).
 */
public class FileLoadXmlSecurityTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** A small project saved by this plug-in's own {@link FileSave}. */
	private File sample() throws Exception {
		UMPSTProject project = new UMPSTProject();
		project.setModelName("sample");
		project.setAuthorModel("author");
		project.setDate("2026-12-04");
		project.getMapGoal().put("1", new GoalModel("1", "First goal", "comments", "author", "2026-12-04", null));
		File file = new File(tmp.getRoot(), "sample.ump");
		new FileSave().saveAsNewFormat(file, project);
		assertTrue(file.isFile());
		return file;
	}

	@Test
	public void savedProjectStillLoads() throws Exception {
		UMPSTProject project = new FileLoad().loadAsNewFormat(sample(), null);
		assertEquals("sample", project.getModelName()); // FileSave names the model after the file
		assertEquals(1, project.getMapGoal().size());
		assertEquals("First goal", project.getMapGoal().get("1").getName());
	}

	@Test
	public void fileWithExternalEntityIsRejected() throws Exception {
		File other = tmp.newFile("other.txt");
		Files.write(other.toPath(), "CONTENT OF ANOTHER FILE".getBytes(StandardCharsets.US_ASCII));

		String xml = new String(Files.readAllBytes(sample().toPath()), StandardCharsets.US_ASCII);
		xml = xml.replaceFirst("\\?>", "?>\n<!DOCTYPE newFormat [<!ENTITY e SYSTEM \""
				+ other.toURI() + "\">]>");
		xml = xml.replace("<modelName>sample</modelName>", "<modelName>&e;</modelName>");
		assertTrue(xml.contains("&e;"));
		File crafted = tmp.newFile("crafted.ump");
		Files.write(crafted.toPath(), xml.getBytes(StandardCharsets.US_ASCII));

		UMPSTProject project;
		try {
			project = new FileLoad().loadAsNewFormat(crafted, null);
		} catch (SAXException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("DOCTYPE"));
			return;
		}
		fail("loaded a file with an external entity; model name: " + project.getModelName());
	}
}
